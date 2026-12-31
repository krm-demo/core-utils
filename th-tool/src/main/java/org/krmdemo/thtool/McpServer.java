package org.krmdemo.thtool;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;
import tools.jackson.dataformat.yaml.YAMLMapper;
import org.krmdemo.core.dump.CuReconcile;
import org.krmdemo.core.plot.CuChain;
import org.krmdemo.core.plot.CuGlobe;
import org.krmdemo.core.plot.CuPlot;
import org.krmdemo.core.plot.LaTeX;
import tools.jackson.core.JacksonException;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

/**
 * A small MCP server (<a href="https://modelcontextprotocol.io">Model Context Protocol</a>) over standard input and
 * output, for desktop chat apps: one JSON-RPC message per line, nothing else on the output. Three tools, data only:
 * {@code draw_formula} (LaTeX to a picture), {@code draw_plot} (the JSON of {@code cu.plotOf} to a picture) and
 * {@code compare_data} (what changed between two JSON or YAML texts). There is no {@code eval} and no template on
 * purpose: an expression of {@code cu} reaches the JDK and the environment, so a chat could run code on the machine.
 * <p>
 * A picture goes back as PNG (chat clients take no SVG); with an output directory the SVG is saved there too and the
 * answer names the file. The server answers the clients of both versions of MCP: those that open with
 * {@code initialize}, and the newer ones that send the version with each request and may ask {@code server/discover}.
 * Jackson trees only, no reflection: it runs the same in the native binary.
 */
final class McpServer {

    /** the versions of MCP it speaks, the newest first */
    static final List<String> VERSIONS = List.of("2026-07-28", "2025-11-25", "2025-06-18", "2025-03-26");

    /** the longest text of an answer; a longer one is cut and says so */
    static final int MAX_TEXT = 4000;

    private static final JsonNodeFactory JSON = JsonNodeFactory.instance;
    private static final ObjectMapper MAPPER = new JsonMapper();
    private static final YAMLMapper YAML = new YAMLMapper();

    private final Path outputDir;
    private final String version;

    /**
     * @param outputDir where the SVG of each picture is saved, or {@code null}: only the PNG goes back
     * @param version   the version of th-tool, for {@code serverInfo}
     */
    McpServer(Path outputDir, String version) {
        this.outputDir = outputDir;
        this.version = version;
    }

    /**
     * Answers every message of {@code in} on {@code out} until the input ends.
     *
     * @param in  the messages of the client, one per line
     * @param out the answers, one per line, and nothing else
     * @throws IOException when the input cannot be read
     */
    void serve(InputStream in, PrintStream out) throws IOException {
        BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        for (String line = reader.readLine(); line != null; line = reader.readLine()) {
            if (line.isBlank()) {
                continue;
            }
            JsonNode answer = answer(line);
            if (answer != null) {
                out.print(MAPPER.writeValueAsString(answer) + "\n");
                out.flush();
            }
        }
    }

    /**
     * @param line one message of the client
     * @return the answer, or {@code null} for a notification (a message without an id)
     */
    JsonNode answer(String line) {
        JsonNode msg;
        try {
            msg = MAPPER.readTree(line);
        } catch (JacksonException ex) {
            return error(JSON.nullNode(), -32700, "not JSON: " + ex.getMessage().lines().findFirst().orElse(""));
        }
        JsonNode id = msg.get("id");
        String method = msg.path("method").asString("");
        if (id == null || id.isNull()) {
            return null;                    // notifications/initialized, notifications/cancelled: nothing to answer
        }
        if (method.isEmpty()) {
            return null;                    // an answer to us: we never ask the client anything
        }
        JsonNode params = msg.path("params");
        try {
            return switch (method) {
                case "initialize" -> result(id, initialize(params));
                case "server/discover" -> result(id, discover());
                case "ping" -> result(id, JSON.objectNode());
                case "tools/list" -> result(id, JSON.objectNode().set("tools", tools()));
                case "tools/call" -> result(id, call(params.path("name").asString(""), params.path("arguments")));
                default -> error(id, -32601, "no such method: " + method);
            };
        } catch (IllegalArgumentException ex) {
            return error(id, -32602, ex.getMessage());
        }
    }

    private ObjectNode initialize(JsonNode params) {
        String asked = params.path("protocolVersion").asString("");
        ObjectNode result = JSON.objectNode();
        result.put("protocolVersion", VERSIONS.contains(asked) ? asked : VERSIONS.get(1));
        result.set("capabilities", capabilities());
        result.set("serverInfo", serverInfo());
        result.put("instructions", INSTRUCTIONS);
        return result;
    }

    private ObjectNode discover() {
        ObjectNode result = JSON.objectNode();
        ArrayNode versions = result.putArray("supportedVersions");
        VERSIONS.forEach(versions::add);
        result.set("capabilities", capabilities());
        result.set("serverInfo", serverInfo());
        result.put("instructions", INSTRUCTIONS);
        return result;
    }

    private static ObjectNode capabilities() {
        ObjectNode caps = JSON.objectNode();
        caps.putObject("tools").put("listChanged", false);
        return caps;
    }

    private ObjectNode serverInfo() {
        return JSON.objectNode().put("name", "th-tool").put("title", "th-tool: formulas, plots, chains, globes, data diffs")
            .put("version", version);
    }

    static final String INSTRUCTIONS = "Draws LaTeX formulas, function plots, hanging chains and bridges, and the Earth with places as pictures, "
        + "and compares two JSON or YAML texts. Data only: it runs no code.";

    // ------------------------------------------------------------------------------------------------ the tools

    /** @return the five tools with their descriptions and input schemas (kept short: they cost tokens in every chat) */
    static ArrayNode tools() {
        ArrayNode tools = JSON.arrayNode();
        tools.add(tool("draw_formula", "Draw a formula",
            "Draw a LaTeX math formula as a picture (PNG). Example: \\frac{-b \\pm \\sqrt{b^2-4ac}}{2a}.",
            props(JSON.objectNode()
                .set("latex", str("the formula in LaTeX math mode, without $ signs"))), "latex"));
        ObjectNode plotProps = JSON.objectNode();
        plotProps.set("plot", JSON.objectNode().put("type", "object").put("description",
            "{\"title\": \"y = x^2 - 2x - 3\", \"x\": [-3, 5], \"functions\": [{\"f\": \"x^2 - 2x - 3\"}], "
                + "\"markIntercepts\": true, \"markExtrema\": true}. By default the picture frames the roots and "
                + "extrema; give \"y\": [-5, 13] when the whole curve must show. Also \"labels\", \"points\": "
                + "[{\"data\": [[0, 1], [1, 2]], \"label\": \"measured\"}], \"marks\": [{\"x\": 1, \"y\": -4, "
                + "\"label\": \"vertex\"}]. Functions as people write them: sin(x)/x, e^(-x^2/2). Labels take LaTeX."));
        tools.add(tool("draw_plot", "Draw a plot",
            "Draw a plot of functions y = f(x) and data points as a picture (PNG), with roots and extrema found "
                + "and labelled.", props(plotProps), "plot"));
        ObjectNode cmpProps = JSON.objectNode();
        cmpProps.set("before", str("the first JSON or YAML text"));
        cmpProps.set("after", str("the second JSON or YAML text"));
        cmpProps.set("match_by", list("match list items by a key, not by position: \"$.users=id\""));
        cmpProps.set("ignore", list("JsonPaths not to compare, like \"$..updatedAt\""));
        cmpProps.set("unordered", list("JsonPaths of lists whose order does not matter, like \"$.tags\""));
        ObjectNode chainProps = JSON.objectNode();
        chainProps.set("chain", JSON.objectNode().put("type", "object").put("description",
            "{\"span\": 100, \"rise\": 20, \"length\": 135}: the right end 20 higher; or \"sag\" or \"a\" instead of "
                + "\"length\". \"kind\": chain (a catenary), suspension (a parabola) or stayed; \"look\": rope, chain, "
                + "footbridge, bridge; \"scene\": gorge, river, valley, none; \"links\": 8, \"cabins\": 2, \"marks\": true "
                + "(a, s, h, 45°), \"parabola\": true, \"stays\": \"harp\", \"size\": [640, 360]."));
        chainProps.set("svg", JSON.objectNode().put("type", "boolean").put("description", "also return the SVG text"));
        tools.add(tool("draw_chain", "Draw a chain or a bridge",
            "Draw a hanging chain, a suspension or a cable-stayed bridge as a picture (PNG), with a, the length, the sag "
                + "and the tension.", props(chainProps), "chain"));
        ObjectNode globeProps = JSON.objectNode();
        globeProps.set("globe", JSON.objectNode().put("type", "object").put("description",
            "{\"places\": [{\"name\": \"Paris\", \"at\": [48.86, 2.35]}, {\"name\": \"Tokyo\", \"at\": [35.68, 139.69]}]}: "
                + "turned to the places unless \"center\": [lat, lon]. \"fromSun\": \"2026-12-30T18:00\" seen "
                + "from the Sun at that UTC time, \"fromOrbit\" from the side, day and night; \"transparent\": 0.4 the far side; \"style\": atlas, paper, ink; \"grid\": 15, "
                + "\"tropics\": true, \"size\": 480."));
        globeProps.set("svg", JSON.objectNode().put("type", "boolean").put("description", "also return the SVG text"));
        tools.add(tool("draw_globe", "Draw the Earth with places",
            "Draw the Earth as a globe with named places as a picture (PNG); a turning globe only as a file, "
                + "the answer says how.", props(globeProps), "globe"));
        tools.add(tool("compare_data", "Compare data",
            "Say what was added, removed and changed between two JSON or YAML documents, compared as data: "
                + "one change per line with its JsonPath.", props(cmpProps), "before", "after"));
        return tools;
    }

    private static ObjectNode tool(String name, String title, String description, ObjectNode schema, String... required) {
        ArrayNode req = schema.putArray("required");
        for (String r : required) {
            req.add(r);
        }
        ObjectNode tool = JSON.objectNode().put("name", name).put("title", title).put("description", description);
        tool.set("inputSchema", schema);
        tool.putObject("annotations").put("readOnlyHint", true).put("openWorldHint", false);
        return tool;
    }

    private static ObjectNode props(ObjectNode properties) {
        ObjectNode schema = JSON.objectNode().put("type", "object");
        schema.set("properties", properties);
        return schema;
    }

    private static ObjectNode str(String description) {
        return JSON.objectNode().put("type", "string").put("description", description);
    }

    private static ObjectNode list(String description) {
        ObjectNode node = JSON.objectNode().put("type", "array").put("description", description);
        node.putObject("items").put("type", "string");
        return node;
    }

    /**
     * @param name      the tool
     * @param arguments its arguments
     * @return the result: a picture and a line of text, or the text of a comparison; {@code isError} when it failed
     */
    ObjectNode call(String name, JsonNode arguments) {
        try {
            return switch (name) {
                case "draw_formula" -> formula(required(arguments, "latex").asString());
                case "draw_plot" -> plot(required(arguments, "plot"));
                case "draw_chain" -> chain(required(arguments, "chain"), arguments.path("svg").asBoolean(false));
                case "draw_globe" -> globe(required(arguments, "globe"), arguments.path("svg").asBoolean(false));
                case "compare_data" -> compare(arguments);
                default -> throw new IllegalArgumentException("no such tool: " + name);
            };
        } catch (IllegalArgumentException ex) {
            if (ex.getMessage() != null && ex.getMessage().startsWith("no such tool")) {
                throw ex;
            }
            return failed(ex.getMessage());
        } catch (RuntimeException | IOException ex) {
            return failed(ex.getClass().getSimpleName() + ": " + ex.getMessage());
        }
    }

    private ObjectNode formula(String latex) throws IOException {
        LaTeX formula = LaTeX.of(latex);
        String svg = formula.size(28).svg();
        return picture(formula.size(28).png(), svg, "formula", formula.plain());
    }

    private ObjectNode plot(JsonNode spec) throws IOException {
        if (!spec.isObject()) {
            throw new IllegalArgumentException("plot is a JSON object, like {\"functions\": [{\"f\": \"sin(x)\"}]}");
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> map = MAPPER.convertValue(spec, Map.class);
        CuPlot plot = CuPlot.plotOf(map).theme("light");
        String svg = plot.svg();
        return picture(plot.png(), svg, "plot", "the plot" + (spec.has("title") ? " " + spec.get("title").asString() : ""));
    }

    private ObjectNode chain(JsonNode spec, boolean withSvg) throws IOException {
        if (!spec.isObject()) {
            throw new IllegalArgumentException("chain is a JSON object, like {\"span\": 100, \"length\": 130}");
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> map = MAPPER.convertValue(spec, Map.class);
        CuChain chain = CuChain.chainOf(map);
        String svg = chain.svg();
        String what = chain.toString();
        if (!"stayed".equals(map.get("kind"))) {
            double[] low = chain.lowest();
            double[] angles = chain.angles();
            what += String.format(java.util.Locale.ROOT, ". The lowest point (%.2f, %.2f), the angles at the ends %.1f° and %.1f°, "
                + "the horizontal tension %.2f, at the ends %.2f and %.2f", low[0], low[1], angles[0], angles[1],
                chain.horizontalTension(), chain.tension(0), chain.tension(span(map)));
        }
        ObjectNode result = picture(chain.png(), svg, "chain", what.substring(0, 1).toLowerCase(java.util.Locale.ROOT) + what.substring(1));
        return withSvg ? withSvg(result, "chain", svg) : result;
    }

    private ObjectNode withSvg(ObjectNode result, String kind, String svg) {
        String hash = HexFormat.of().formatHex(sha256(svg)).substring(0, 10);
        ((ArrayNode) result.get("content")).addObject().put("type", "resource").putObject("resource")
            .put("uri", "th-tool://" + kind + "-" + hash + ".svg").put("mimeType", "image/svg+xml").put("text", svg);
        return result;
    }

    private ObjectNode globe(JsonNode spec, boolean withSvg) throws IOException {
        if (!spec.isObject()) {
            throw new IllegalArgumentException("globe is a JSON object, like {\"places\": [{\"name\": \"Paris\", \"at\": [48.86, 2.35]}]}");
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> map = new java.util.LinkedHashMap<>(MAPPER.convertValue(spec, Map.class));
        List<double[]> at = new ArrayList<>();
        List<String> names = new ArrayList<>();
        if (map.get("places") instanceof List<?> places) {
            for (Object item : places) {
                if (item instanceof Map<?, ?> place && place.get("at") instanceof List<?> ll && ll.size() == 2
                        && ll.get(0) instanceof Number lat && ll.get(1) instanceof Number lon) {
                    at.add(new double[]{lat.doubleValue(), lon.doubleValue()});
                    names.add(String.valueOf(place.get("name")));
                }
            }
        }
        boolean turned = false;
        if (!at.isEmpty() && !map.containsKey("center") && !map.containsKey("fromSun")
            && !map.containsKey("fromOrbit")) {
            map.put("center", middle(at));
            turned = true;
        }
        CuGlobe globe = CuGlobe.globeOf(map);
        String svg = globe.svg();
        StringBuilder what = new StringBuilder(globe.toString().replace("The Earth", "the Earth"));
        if (!names.isEmpty()) {
            what.append(" with ").append(String.join(", ", names)).append(turned ? " (turned to them)" : "");
            List<String> hidden = new ArrayList<>();
            double[] eye = eye(map);
            for (int i = 0; i < at.size(); i++) {
                double[] p = unit(at.get(i)[0], at.get(i)[1]);
                if (p[0] * eye[0] + p[1] * eye[1] + p[2] * eye[2] < 0) {
                    hidden.add(names.get(i));
                }
            }
            if (!hidden.isEmpty()) {
                what.append(". On the far side: ").append(String.join(", ", hidden))
                    .append(map.containsKey("transparent") ? "" : " (\"transparent\": 0.4 shows them)");
            }
        }
        what.append(". A turning globe as a file: th-tool eval --output globe.svg \"").append(spinCommand(map))
            .append("\" (about 1 MB; 144 frames a day, fewer for a phone, 360 for a smooth turn on a large screen)");
        ObjectNode result = picture(globe.png(), svg, "globe", what.toString());
        return withSvg ? withSvg(result, "globe", svg) : result;
    }

    /** the direction to the eye: the center of the globe, or that of "fromSun" or "fromOrbit" at its time */
    private static double[] eye(Map<String, Object> map) {
        if (map.get("center") instanceof List<?> c && c.size() == 2 && c.get(0) instanceof Number lat && c.get(1) instanceof Number lon) {
            return unit(lat.doubleValue(), lon.doubleValue());
        }
        for (String key : List.of("fromSun", "fromOrbit")) {
            if (!map.containsKey(key)) {
                continue;
            }
            CuGlobe sun = CuGlobe.globeOf(Map.of(key, map.get(key)));
            String where = sun.toString();   // "The Earth from above 23.4°S, 90°W"
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("([\\d.]+)°([NS]?), ([\\d.]+)°([EW]?)").matcher(where);
            if (m.find()) {
                double lat = Double.parseDouble(m.group(1)) * ("S".equals(m.group(2)) ? -1 : 1);
                double lon = Double.parseDouble(m.group(3)) * ("W".equals(m.group(4)) ? -1 : 1);
                return unit(lat, lon);
            }
        }
        return unit(25, 15);
    }

    private static double[] unit(double lat, double lon) {
        double phi = Math.toRadians(lat), lambda = Math.toRadians(lon);
        return new double[]{Math.cos(phi) * Math.cos(lambda), Math.cos(phi) * Math.sin(lambda), Math.sin(phi)};
    }

    /** the middle of places on the sphere: the direction of the sum of their unit vectors, as [latitude, longitude] */
    static List<Double> middle(List<double[]> places) {
        double x = 0, y = 0, z = 0;
        for (double[] p : places) {
            double[] u = unit(p[0], p[1]);
            x += u[0];
            y += u[1];
            z += u[2];
        }
        double lat = Math.toDegrees(Math.atan2(z, Math.hypot(x, y)));
        double lon = Math.hypot(x, y) < 1e-9 ? places.getFirst()[1] : Math.toDegrees(Math.atan2(y, x));
        return List.of(Math.round(lat * 10) / 10.0, Math.round(lon * 10) / 10.0);
    }

    /** the same globe in the words of th-tool, turning: cu.globe().center(..).place(..)...spin() */
    static String spinCommand(Map<String, Object> map) {
        StringBuilder sb = new StringBuilder("cu.globe()");
        if (map.get("fromSun") != null) {
            sb.append(".fromSun('").append(map.get("fromSun")).append("')");
        } else if (map.get("fromOrbit") != null) {
            sb.append(".fromOrbit('").append(map.get("fromOrbit")).append("')");
        } else if (map.get("center") instanceof List<?> c && c.size() == 2) {
            sb.append(".center(").append(num(c.get(0))).append(", ").append(num(c.get(1))).append(')');
        }
        if (map.get("transparent") instanceof Number t) {
            sb.append(".transparent(").append(num(t)).append(')');
        }
        if (map.get("style") != null) {
            sb.append(".style('").append(map.get("style")).append("')");
        }
        if (map.get("places") instanceof List<?> places) {
            for (Object item : places) {
                if (item instanceof Map<?, ?> place && place.get("at") instanceof List<?> ll && ll.size() == 2) {
                    sb.append(".place('").append(String.valueOf(place.get("name")).replace("'", "''")).append("', ")
                        .append(num(ll.get(0))).append(", ").append(num(ll.get(1))).append(')');
                }
            }
        }
        return sb.append(".spin(144, 14.4)").toString();
    }

    private static String num(Object value) {
        if (value instanceof Number n) {
            double d = n.doubleValue();
            return d == Math.rint(d) ? String.valueOf((long) d) : String.valueOf(d);
        }
        return String.valueOf(value);
    }

    private static double span(Map<String, Object> map) {
        return map.get("span") instanceof Number n ? n.doubleValue() : 100;
    }

    private ObjectNode picture(byte[] png, String svg, String kind, String what) throws IOException {
        ObjectNode result = JSON.objectNode();
        ArrayNode content = result.putArray("content");
        content.addObject().put("type", "image").put("mimeType", "image/png")
            .put("data", Base64.getEncoder().encodeToString(png));
        String text = "Drew " + what + ".";
        if (outputDir != null) {
            Files.createDirectories(outputDir);
            String hash = HexFormat.of().formatHex(sha256(svg)).substring(0, 10);
            Path file = outputDir.resolve(kind + "-" + hash + ".svg").toAbsolutePath();
            Files.writeString(file, svg, StandardCharsets.UTF_8);
            text += " The SVG is saved as " + file + ".";
        }
        content.addObject().put("type", "text").put("text", cut(text));
        result.put("isError", false);
        return result;
    }

    private static byte[] sha256(String text) {
        try {
            return java.security.MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
        } catch (java.security.NoSuchAlgorithmException ex) {
            throw new IllegalStateException("no SHA-256 in this JVM", ex);
        }
    }

    private ObjectNode compare(JsonNode args) {
        JsonNode before = data(required(args, "before").asString(), "before");
        JsonNode after = data(required(args, "after").asString(), "after");
        CuReconcile rec = CuReconcile.of(before, after);
        for (JsonNode match : args.path("match_by")) {
            String[] pathKeys = match.asString().split("=", 2);
            if (pathKeys.length != 2) {
                throw new IllegalArgumentException("match_by is JSONPATH=KEY, like $.users=id: " + match.asString());
            }
            rec = rec.matchBy(pathKeys[0], pathKeys[1].split(","));
        }
        List<String> ignore = strings(args.path("ignore"));
        if (!ignore.isEmpty()) {
            rec = rec.ignore(ignore.toArray(String[]::new));
        }
        List<String> unordered = strings(args.path("unordered"));
        if (!unordered.isEmpty()) {
            rec = rec.unordered(unordered.toArray(String[]::new));
        }
        StringBuilder text = new StringBuilder(rec.isEqual() ? "No differences." : rec.summary() + ":\n");
        rec.changes().forEach(change -> text.append(change).append('\n'));
        ObjectNode result = JSON.objectNode();
        result.putArray("content").addObject().put("type", "text").put("text", cut(text.toString().strip()));
        result.put("isError", false);
        return result;
    }

    private static JsonNode data(String text, String name) {
        try {
            return YAML.readTree(text);          // YAML reads JSON too
        } catch (JacksonException ex) {
            throw new IllegalArgumentException(name + " is not JSON or YAML: " + ex.getMessage().lines().findFirst().orElse(""));
        }
    }

    private static List<String> strings(JsonNode array) {
        List<String> list = new ArrayList<>();
        array.forEach(node -> list.add(node.asString()));
        return list;
    }

    private static JsonNode required(JsonNode args, String name) {
        JsonNode value = args.get(name);
        if (value == null || value.isNull() || value.isString() && value.asString().isBlank()) {
            throw new IllegalArgumentException("the argument \"" + name + "\" is missing");
        }
        return value;
    }

    private static ObjectNode failed(String message) {
        ObjectNode result = JSON.objectNode();
        result.putArray("content").addObject().put("type", "text").put("text", cut(String.valueOf(message)));
        result.put("isError", true);
        return result;
    }

    static String cut(String text) {
        return text.length() <= MAX_TEXT ? text : text.substring(0, MAX_TEXT - 40) + "\n… (cut: " + text.length() + " characters)";
    }

    private static ObjectNode result(JsonNode id, JsonNode result) {
        ObjectNode msg = JSON.objectNode().put("jsonrpc", "2.0");
        msg.set("id", id);
        msg.set("result", result);
        return msg;
    }

    private static ObjectNode error(JsonNode id, int code, String message) {
        ObjectNode msg = JSON.objectNode().put("jsonrpc", "2.0");
        msg.set("id", id);
        msg.putObject("error").put("code", code).put("message", message);
        return msg;
    }
}
