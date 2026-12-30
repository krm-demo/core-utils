package org.krmdemo.thtool;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;
import tools.jackson.dataformat.yaml.YAMLMapper;
import org.krmdemo.core.dump.CuReconcile;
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
        return JSON.objectNode().put("name", "th-tool").put("title", "th-tool: formulas, plots, data diffs")
            .put("version", version);
    }

    static final String INSTRUCTIONS = "Draws LaTeX formulas and function plots as pictures, and compares two JSON or "
        + "YAML texts. Data only: it runs no code.";

    // ------------------------------------------------------------------------------------------------ the tools

    /** @return the three tools with their descriptions and input schemas (kept short: they cost tokens in every chat) */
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
