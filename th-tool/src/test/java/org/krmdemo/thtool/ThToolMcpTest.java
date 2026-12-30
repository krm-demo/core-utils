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
        assertThat(tools.length()).as("the three tools as JSON, about 4 characters a token: under 1,000 tokens")
            .isLessThan(4000);
        assertThat(McpServer.cut("x".repeat(10_000))).hasSizeLessThanOrEqualTo(McpServer.MAX_TEXT);
        assertThat(tools).doesNotContain("eval", "template");
    }

    @Test
    void theHelpSaysWhatItDoes() {
        assertThat(ThToolHelp.plainHelp("mcp")).contains("draw_formula", "draw_plot", "compare_data", "--output-dir");
        assertThat(Files.exists(dir)).isTrue();
    }
}
