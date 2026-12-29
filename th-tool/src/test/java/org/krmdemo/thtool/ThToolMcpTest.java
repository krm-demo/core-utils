package org.krmdemo.thtool;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.ServerParameters;
import io.modelcontextprotocol.client.transport.StdioClientTransport;
import io.modelcontextprotocol.json.jackson2.JacksonMcpJsonMapper;
import io.modelcontextprotocol.spec.McpSchema;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@code th-tool mcp}: the server started as a process and called through the official MCP Java client (a test
 * dependency only), both the client of the version 2025-11-25 ({@code initialize}) and the newer one (2026-07-28,
 * {@code server/discover}); and the answers of {@link McpServer} line by line.
 */
class ThToolMcpTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @TempDir
    Path dir;

    private ServerParameters server() {
        String java = ProcessHandle.current().info().command().orElse("java");
        return ServerParameters.builder(java)
            .args("-cp", System.getProperty("java.class.path"), ThymeleafTool.class.getName(),
                "mcp", "--output-dir", dir.resolve("svg").toString())
            .build();
    }

    @Test
    void everyToolThroughTheOfficialClient() {
        StdioClientTransport transport = new StdioClientTransport(server(), new JacksonMcpJsonMapper(new ObjectMapper()));
        try (McpSyncClient client = McpClient.sync(transport).requestTimeout(Duration.ofSeconds(120)).build()) {
            McpSchema.InitializeResult init = client.initialize();
            assertThat(init.serverInfo().name()).isEqualTo("th-tool");
            assertThat(init.capabilities().tools()).isNotNull();

            List<McpSchema.Tool> tools = client.listTools().tools();
            assertThat(tools).extracting(McpSchema.Tool::name).containsExactly("draw_formula", "draw_plot", "compare_data");

            McpSchema.CallToolResult formula = call(client, "draw_formula",
                Map.of("latex", "\\frac{-b \\pm \\sqrt{b^2-4ac}}{2a}"));
            assertThat(formula.isError()).isFalse();
            assertPng(formula.content().get(0));
            String text = ((McpSchema.TextContent) formula.content().get(1)).text();
            assertThat(text).startsWith("Drew ").contains("The SVG is saved as ");
            Path svg = Path.of(text.replaceAll("(?s).*saved as (.*\\.svg)\\..*", "$1"));
            assertThat(svg).exists().startsWith(dir.resolve("svg").toAbsolutePath());

            McpSchema.CallToolResult plot = call(client, "draw_plot",
                Map.of("plot", Map.of("title", "y = x^2 - 2x - 3", "functions", List.of(Map.of("f", "x^2 - 2x - 3")),
                    "markIntercepts", true, "markExtrema", true)));
            assertThat(plot.isError()).isFalse();
            assertPng(plot.content().get(0));

            McpSchema.CallToolResult diff = call(client, "compare_data", Map.of(
                "before", "{\"users\": [{\"id\": 7, \"name\": \"Ann\"}, {\"id\": 8, \"name\": \"Bob\"}]}",
                "after", "users:\n- id: 8\n  name: Bob\n- id: 7\n  name: Anna\n",
                "match_by", List.of("$.users=id")));
            assertThat(((McpSchema.TextContent) diff.content().get(0)).text())
                .isEqualTo("0 added, 0 removed, 1 changed:\n~ $.users[?(@.id == 7)].name: \"Ann\" -> \"Anna\"");

            McpSchema.CallToolResult bad = call(client, "draw_formula", Map.of());
            assertThat(bad.isError()).isTrue();
            assertThat(((McpSchema.TextContent) bad.content().get(0)).text()).isEqualTo("the argument \"latex\" is missing");
        }
    }

    @Test
    void theNewerClientDiscoversAndCalls() {
        var transport = io.modelcontextprotocol.modern.client.transport.StdioMcpClientTransport.builder(server())
            .jsonMapper(new JacksonMcpJsonMapper(new ObjectMapper())).start();
        try (transport) {
            var client = io.modelcontextprotocol.modern.client.McpClient.sync(transport)
                .jsonMapper(new JacksonMcpJsonMapper(new ObjectMapper()))
                .callTimeout(Duration.ofSeconds(120)).build();
            assertThat(client.discover().toString()).contains("2026-07-28", "Data only");
            var result = client.tool("compare_data").arguments(Map.of("before", "{\"a\": 1}", "after", "{\"a\": 2}")).call();
            assertThat(result.toString()).contains("~ $.a: 1 -> 2");
        }
    }

    private static McpSchema.CallToolResult call(McpSyncClient client, String name, Map<String, Object> arguments) {
        return client.callTool(McpSchema.CallToolRequest.builder(name).arguments(arguments).build());
    }

    private static void assertPng(McpSchema.Content content) {
        McpSchema.ImageContent image = (McpSchema.ImageContent) content;
        assertThat(image.mimeType()).isEqualTo("image/png");
        byte[] png = Base64.getDecoder().decode(image.data());
        assertThat(png).startsWith(0x89, 'P', 'N', 'G');
    }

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
        assertThat(answers.get(0).at("/result/protocolVersion").asText()).isEqualTo("2025-11-25");
        assertThat(answers.get(1).get("result").isEmpty()).isTrue();
        assertThat(answers.get(2).at("/error/code").asInt()).isEqualTo(-32601);
        assertThat(answers.get(3).at("/error/code").asInt()).isEqualTo(-32700);
        assertThat(answers.get(4).at("/error/message").asText()).isEqualTo("no such tool: eval");
        assertThat(answers.get(5).at("/result/isError").asBoolean()).isTrue();
        assertThat(answers.get(5).at("/result/content/0/text").asText()).startsWith("before is not JSON or YAML");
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
