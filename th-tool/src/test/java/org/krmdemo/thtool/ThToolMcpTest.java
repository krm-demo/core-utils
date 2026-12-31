package org.krmdemo.thtool;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@code th-tool mcp}: the answers of {@link McpServer} line by line, the size of its tools and its help, in every
 * build. The server called through the official MCP Java client is {@code ThToolMcpClientTest}
 * ({@code src/test-mcp/java}), in CI by default (#276).
 */
class ThToolMcpTest {

    private static final ObjectMapper MAPPER = new JsonMapper();

    @TempDir
    Path dir;

    /** the answers line by line: notifications get none, errors are JSON-RPC errors, only JSON on the output */
    @Test
    void protocol() throws Exception {
        String in = String.join("\n",
            "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\",\"params\":{\"protocolVersion\":\"1999-01-01\"}}",
            "{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}",
            "",
            "{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"ping\"}",
            "{\"jsonrpc\":\"2.0\",\"id\":3,\"method\":\"resources/list\"}",
            "not json",
            "{\"jsonrpc\":\"2.0\",\"id\":4,\"method\":\"tools/call\",\"params\":{\"name\":\"eval\",\"arguments\":{}}}",
            "{\"jsonrpc\":\"2.0\",\"id\":5,\"method\":\"tools/call\",\"params\":{\"name\":\"compare_data\","
                + "\"arguments\":{\"before\":\"a: [\",\"after\":\"{}\"}}}") + "\n";
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        new McpServer(null, "1.0").serve(new ByteArrayInputStream(in.getBytes(StandardCharsets.UTF_8)),
            new PrintStream(out, true, StandardCharsets.UTF_8));
        List<JsonNode> answers = out.toString(StandardCharsets.UTF_8).lines().map(line -> {
            try {
                return MAPPER.readTree(line);
            } catch (Exception ex) {
                throw new AssertionError("not JSON on the output: " + line, ex);
            }
        }).toList();
        assertThat(answers).hasSize(6);
        assertThat(answers.get(0).at("/result/protocolVersion").asString()).isEqualTo("2025-11-25");
        assertThat(answers.get(1).get("result").isEmpty()).isTrue();
        assertThat(answers.get(2).at("/error/code").asInt()).isEqualTo(-32601);
        assertThat(answers.get(3).at("/error/code").asInt()).isEqualTo(-32700);
        assertThat(answers.get(4).at("/error/message").asString()).isEqualTo("no such tool: eval");
        assertThat(answers.get(5).at("/result/isError").asBoolean()).isTrue();
        assertThat(answers.get(5).at("/result/content/0/text").asString()).startsWith("before is not JSON or YAML");
    }

    /** small on purpose: the descriptions cost tokens in every chat, the answers in every call */
    @Test
    void smallOnPurpose() throws Exception {
        String tools = MAPPER.writeValueAsString(McpServer.tools());
        assertThat(tools.length()).as("the five tools as JSON, about 4 characters a token: under 1,000 tokens")
            .isLessThan(4000);
        assertThat(McpServer.cut("x".repeat(10_000))).hasSizeLessThanOrEqualTo(McpServer.MAX_TEXT);
        assertThat(tools).doesNotContain("eval", "template");
    }

    @Test
    void theHelpSaysWhatItDoes() {
        assertThat(ThToolHelp.plainHelp("mcp")).contains("draw_formula", "draw_plot", "draw_chain", "draw_globe", "compare_data", "--output-dir");
        assertThat(Files.exists(dir)).isTrue();
    }

    private static JsonNode json(String text) {
        return MAPPER.readTree(text);
    }

    private static String text(JsonNode result) {
        return result.at("/content/" + (result.get("content").size() - 1) + "/text").asString();
    }

    /** what a client asks first: the tools, the versions; an answer sent to the server is not answered */
    @Test
    void listAndDiscover() {
        McpServer server = new McpServer(null, "1.2.3");
        JsonNode list = server.answer("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/list\"}");
        assertThat(list.at("/result/tools").findValuesAsString("name"))
            .containsExactly("draw_formula", "draw_plot", "draw_chain", "draw_globe", "compare_data");
        JsonNode discover = server.answer("{\"jsonrpc\":\"2.0\",\"id\":\"d\",\"method\":\"server/discover\"}");
        assertThat(discover.get("id").asString()).isEqualTo("d");
        assertThat(discover.at("/result/supportedVersions").size()).isGreaterThan(1);
        assertThat(discover.at("/result/serverInfo/version").asString()).isEqualTo("1.2.3");
        assertThat(discover.at("/result/instructions").asString()).isNotBlank();
        assertThat(server.answer("{\"jsonrpc\":\"2.0\",\"id\":9,\"result\":{}}")).as("an answer to us").isNull();
    }

    /** a formula: a PNG for the chat, and the SVG saved under --output-dir, named by its content */
    @Test
    void drawFormula() throws Exception {
        McpServer server = new McpServer(dir.resolve("out"), "1.0");
        JsonNode result = server.call("draw_formula", json("{\"latex\": \"x^2 + \\\\frac{1}{2}\"}"));
        assertThat(result.get("isError").asBoolean()).isFalse();
        assertThat(result.at("/content/0/mimeType").asString()).isEqualTo("image/png");
        byte[] png = java.util.Base64.getDecoder().decode(result.at("/content/0/data").asString());
        assertThat(png).startsWith(0x89, 'P', 'N', 'G');
        assertThat(text(result)).startsWith("Drew x² + 1/2. The SVG is saved as ");
        try (var files = Files.list(dir.resolve("out"))) {
            Path svg = files.findFirst().orElseThrow();
            assertThat(svg.getFileName().toString()).matches("formula-[0-9a-f]{10}\\.svg");
            assertThat(Files.readString(svg)).startsWith("<svg").contains("</svg>");
            assertThat(text(result)).contains(svg.toString());
        }
        // the same formula again: the same file, not a second one
        server.call("draw_formula", json("{\"latex\": \"x^2 + \\\\frac{1}{2}\"}"));
        try (var files = Files.list(dir.resolve("out"))) {
            assertThat(files.count()).isEqualTo(1);
        }
        // without --output-dir: the picture only
        JsonNode bare = new McpServer(null, "1.0").call("draw_formula", json("{\"latex\": \"a+b\"}"));
        assertThat(text(bare)).isEqualTo("Drew a+b.");
        // what is missing or wrong is said, as a result with isError: the model can correct it
        JsonNode missing = server.call("draw_formula", json("{\"latex\": \" \"}"));
        assertThat(missing.get("isError").asBoolean()).isTrue();
        assertThat(text(missing)).isEqualTo("the argument \"latex\" is missing");
    }

    /** a plot from its JSON description, with its title in the line of text */
    @Test
    void drawPlot() {
        McpServer server = new McpServer(null, "1.0");
        JsonNode result = server.call("draw_plot",
            json("{\"plot\": {\"title\": \"waves\", \"functions\": [{\"f\": \"sin(x)\"}]}}"));
        assertThat(result.get("isError").asBoolean()).isFalse();
        assertThat(result.at("/content/0/type").asString()).isEqualTo("image");
        assertThat(text(result)).isEqualTo("Drew the plot waves.");
        JsonNode untitled = server.call("draw_plot", json("{\"plot\": {\"functions\": [{\"f\": \"x\"}]}}"));
        assertThat(text(untitled)).isEqualTo("Drew the plot.");
        JsonNode notAnObject = server.call("draw_plot", json("{\"plot\": \"sin(x)\"}"));
        assertThat(notAnObject.get("isError").asBoolean()).isTrue();
        assertThat(text(notAnObject)).startsWith("plot is a JSON object, like ");
        JsonNode broken = server.call("draw_plot", json("{\"plot\": {\"functions\": [{\"f\": \"sin(\"}]}}"));
        assertThat(broken.get("isError").asBoolean()).as(text(broken)).isTrue();
        assertThat(text(broken)).isNotBlank();
    }

    /** a chain or a bridge from the JSON of cu.chainOf: a PNG, the readings, and the SVG when asked */
    @Test
    void drawChain() throws Exception {
        McpServer server = new McpServer(dir.resolve("chains"), "1.0");
        JsonNode result = server.call("draw_chain", json("{\"chain\": {\"span\": 100, \"length\": 130, \"look\": \"chain\", \"marks\": true}}"));
        assertThat(result.get("isError").asBoolean()).as(text(result)).isFalse();
        assertThat(result.at("/content/0/mimeType").asString()).isEqualTo("image/png");
        assertThat(result.get("content").size()).as("no SVG text unless asked").isEqualTo(2);
        assertThat(text(result)).startsWith("Drew a hanging chain: ends 100 apart, level, length 130, sag 36.9, a = 38.8. "
                + "The lowest point (50.00, -36.88), the angles at the ends 59.1° and 59.1°, the horizontal tension 38.84, at the ends 75.72 and 75.72")
            .contains("The SVG is saved as ").contains("chain-");
        JsonNode withSvg = new McpServer(null, "1.0").call("draw_chain",
            json("{\"chain\": {\"kind\": \"suspension\", \"sag\": 11}, \"svg\": true}"));
        assertThat(withSvg.get("content").size()).isEqualTo(3);
        assertThat(withSvg.at("/content/1/text").asString()).startsWith("Drew a suspension bridge: ");
        assertThat(withSvg.at("/content/2/resource/mimeType").asString()).isEqualTo("image/svg+xml");
        assertThat(withSvg.at("/content/2/resource/uri").asString()).matches("th-tool://chain-[0-9a-f]{10}\\.svg");
        assertThat(withSvg.at("/content/2/resource/text").asString()).startsWith("<svg").contains("class=\"tower\"");
        JsonNode stayed = new McpServer(null, "1.0").call("draw_chain", json("{\"chain\": {\"kind\": \"stayed\", \"stays\": \"harp\"}}"));
        assertThat(text(stayed)).isEqualTo("Drew a cable-stayed bridge: towers 100 apart, a harp of 6 stays.");
        JsonNode tooShort = server.call("draw_chain", json("{\"chain\": {\"span\": 100, \"length\": 90}}"));
        assertThat(tooShort.get("isError").asBoolean()).isTrue();
        assertThat(text(tooShort)).isEqualTo("length(90): the ends are 100 apart, so the chain must be longer than that");
        JsonNode notAnObject = server.call("draw_chain", json("{\"chain\": \"rope\"}"));
        assertThat(text(notAnObject)).startsWith("chain is a JSON object");
    }

    /** the Earth with places: turned to them, the hidden ones named, the SVG when asked, a turning globe as a command */
    @Test
    void drawGlobe() throws Exception {
        McpServer server = new McpServer(dir.resolve("globes"), "1.0");
        JsonNode result = server.call("draw_globe", json("{\"globe\": {\"places\": ["
            + "{\"name\": \"Paris\", \"at\": [48.86, 2.35]}, {\"name\": \"Cairo\", \"at\": [30.04, 31.24]}]}}"));
        assertThat(result.get("isError").asBoolean()).as(text(result)).isFalse();
        assertThat(result.at("/content/0/mimeType").asString()).isEqualTo("image/png");
        assertThat(result.get("content").size()).as("no SVG text unless asked").isEqualTo(2);
        assertThat(text(result)).startsWith("Drew the Earth from above 40.3°N, 18.8°E with Paris, Cairo (turned to them). "
                + "A turning globe as a file: th-tool eval --output globe.svg "
                + "\"cu.globe().center(40.3, 18.8).place('Paris', 48.86, 2.35).place('Cairo', 30.04, 31.24).spin(144, 14.4)\" (about 1 MB; 144 frames a day, fewer for a phone, 360 for a smooth turn on a large screen).")
            .contains("The SVG is saved as ").contains("globe-");

        JsonNode farSide = new McpServer(null, "1.0").call("draw_globe", json("{\"globe\": {\"center\": [50, 10], "
            + "\"places\": [{\"name\": \"Berlin\", \"at\": [52.52, 13.4]}, {\"name\": \"Sydney\", \"at\": [-33.87, 151.21]}]}, \"svg\": true}"));
        assertThat(farSide.get("content").size()).isEqualTo(3);
        assertThat(farSide.at("/content/1/text").asString())
            .contains("with Berlin, Sydney. On the far side: Sydney (\"transparent\": 0.4 shows them).")
            .doesNotContain("turned to them");
        assertThat(farSide.at("/content/2/resource/uri").asString()).matches("th-tool://globe-[0-9a-f]{10}\\.svg");
        assertThat(farSide.at("/content/2/resource/text").asString()).startsWith("<svg").contains("The Earth from above 50°N, 10°E");

        JsonNode lit = new McpServer(null, "1.0").call("draw_globe", json("{\"globe\": {\"fromSun\": \"2026-12-30T12:00\", "
            + "\"places\": [{\"name\": \"Tokyo\", \"at\": [35.68, 139.69]}]}}"));
        assertThat(text(lit)).contains("Drew the Earth from above 23.1°S, 0.6°E with Tokyo. On the far side: Tokyo").contains("cu.globe().fromSun('2026-12-30T12:00').place('Tokyo', 35.68, 139.69).spin(144, 14.4)");

        JsonNode wrong = server.call("draw_globe", json("{\"globe\": {\"planet\": \"Mars\"}}"));
        assertThat(wrong.get("isError").asBoolean()).isTrue();
        assertThat(text(wrong)).startsWith("unknown key \"planet\" of a globe");
        assertThat(text(server.call("draw_globe", json("{\"globe\": \"Earth\"}")))).startsWith("globe is a JSON object");
    }

    @Test
    void drawGlobeFromTheOrbit() throws Exception {
        JsonNode result = new McpServer(null, "1.0").call("draw_globe", json("{\"globe\": {\"fromOrbit\": \"2027-06-21T12:00\", "
            + "\"places\": [{\"name\": \"New York\", \"at\": [40.71, -74.0]}, {\"name\": \"Tokyo\", \"at\": [35.68, 139.69]}]}}"));
        assertThat(result.get("isError").asBoolean()).as(text(result)).isFalse();
        assertThat(text(result)).contains("Drew the Earth from above 0°S, 89.5°W with New York, Tokyo. On the far side: Tokyo")
            .doesNotContain("turned to them")
            .contains("cu.globe().fromOrbit('2027-06-21T12:00').place('New York', 40.71, -74).place('Tokyo', 35.68, 139.69).spin(144, 14.4)");
    }

    @Test
    void sizeOfATurningGlobe(@org.junit.jupiter.api.io.TempDir Path tmp) throws Exception {
        Path small = Files.writeString(tmp.resolve("small.svg"), "<svg/>");
        assertThat(ThymeleafToolEval.sizeNote(small, "cu.globe().spin()")).isEmpty();
        Path big = Files.write(tmp.resolve("big.svg"), new byte[1_300_000]);
        assertThat(ThymeleafToolEval.sizeNote(big, "cu.plotOf(p).svg()")).isEqualTo(" (1.3 MB)");
        assertThat(ThymeleafToolEval.sizeNote(big, "cu.globe().spin(144, 14.4)"))
            .startsWith(" (1.3 MB; the size grows with the frames: .spin(72, 14.4) is about half");
    }

    @Test
    void middleOfPlaces() {
        assertThat(McpServer.middle(java.util.List.of(new double[]{0, 170}, new double[]{0, -170}))).containsExactly(0.0, 180.0);
        assertThat(McpServer.middle(java.util.List.of(new double[]{51.5, -0.1}))).containsExactly(51.5, -0.1);
    }

    /** two documents compared: lists matched by a key, fields ignored, lists in any order */
    @Test
    void compareData() {
        McpServer server = new McpServer(null, "1.0");
        JsonNode same = server.call("compare_data", json("{\"before\": \"a: 1\", \"after\": \"{\\\"a\\\": 1}\"}"));
        assertThat(text(same)).isEqualTo("No differences.");

        String before = "users: [{id: 1, name: Ann, seen: monday}, {id: 2, name: Bob, seen: monday}]\ntags: [x, y]";
        String after = "users: [{id: 2, name: Bob, seen: friday}, {id: 1, name: Anna, seen: friday}]\ntags: [y, x]";
        tools.jackson.databind.node.ObjectNode args = MAPPER.createObjectNode().put("before", before).put("after", after);
        args.putArray("match_by").add("$.users=id");
        args.putArray("ignore").add("$.users[*].seen");
        args.putArray("unordered").add("$.tags");
        JsonNode changed = server.call("compare_data", args);
        assertThat(changed.get("isError").asBoolean()).isFalse();
        assertThat(text(changed)).contains("Ann").contains("Anna").doesNotContain("monday").doesNotContain("tags");
        assertThat(text(changed).lines().count()).as(text(changed)).isEqualTo(2);

        args.putArray("match_by").add("$.users");
        JsonNode bad = server.call("compare_data", args);
        assertThat(bad.get("isError").asBoolean()).isTrue();
        assertThat(text(bad)).isEqualTo("match_by is JSONPATH=KEY, like $.users=id: $.users");
    }
}
