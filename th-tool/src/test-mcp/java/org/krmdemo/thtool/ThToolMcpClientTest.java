package org.krmdemo.thtool;

import tools.jackson.databind.json.JsonMapper;
import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.ServerParameters;
import io.modelcontextprotocol.client.transport.StdioClientTransport;
import io.modelcontextprotocol.json.jackson3.JacksonMcpJsonMapper;
import io.modelcontextprotocol.spec.McpSchema;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@code th-tool mcp}: the server started as a process and called through the official MCP Java client, both the
 * client of the version 2025-11-25 ({@code initialize}) and the newer one (2026-07-28, {@code server/discover}).
 * <p>
 * The client is a test dependency only, and a rare one: this source folder ({@code src/test-mcp/java}) and the MCP
 * Java SDK are in the build in CI by default, not locally ({@code -Pcu.mcp=true} adds them; #276). The answers of
 * {@link McpServer} line by line are in {@link ThToolMcpTest}, in every build.
 */
class ThToolMcpClientTest {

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
        StdioClientTransport transport = new StdioClientTransport(server(), new JacksonMcpJsonMapper(new JsonMapper()));
        try (McpSyncClient client = McpClient.sync(transport).requestTimeout(Duration.ofSeconds(120)).build()) {
            McpSchema.InitializeResult init = client.initialize();
            assertThat(init.serverInfo().name()).isEqualTo("th-tool");
            assertThat(init.capabilities().tools()).isNotNull();

            List<McpSchema.Tool> tools = client.listTools().tools();
            assertThat(tools).extracting(McpSchema.Tool::name).containsExactly("draw_formula", "draw_plot", "draw_chain", "draw_globe", "compare_data");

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

            McpSchema.CallToolResult chain = call(client, "draw_chain",
                Map.of("chain", Map.of("span", 100, "length", 130), "svg", true));
            assertThat(chain.isError()).isFalse();
            assertPng(chain.content().get(0));
            assertThat(((McpSchema.TextContent) chain.content().get(1)).text()).startsWith("Drew a hanging rope: ");
            McpSchema.ResourceContents svgText = ((McpSchema.EmbeddedResource) chain.content().get(2)).resource();
            assertThat(((McpSchema.TextResourceContents) svgText).text()).startsWith("<svg");

            McpSchema.CallToolResult globe = call(client, "draw_globe", Map.of("globe", Map.of("places",
                List.of(Map.of("name", "Paris", "at", List.of(48.86, 2.35)), Map.of("name", "Tokyo", "at", List.of(35.68, 139.69)))),
                "svg", true));
            assertThat(globe.isError()).isFalse();
            assertPng(globe.content().get(0));
            assertThat(((McpSchema.TextContent) globe.content().get(1)).text()).startsWith("Drew the Earth from above ")
                .contains("with Paris, Tokyo (turned to them)", ".spin(144, 14.4)");
            McpSchema.ResourceContents globeSvg = ((McpSchema.EmbeddedResource) globe.content().get(2)).resource();
            assertThat(((McpSchema.TextResourceContents) globeSvg).text()).startsWith("<svg");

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
            .jsonMapper(new JacksonMcpJsonMapper(new JsonMapper())).start();
        try (transport) {
            var client = io.modelcontextprotocol.modern.client.McpClient.sync(transport)
                .jsonMapper(new JacksonMcpJsonMapper(new JsonMapper()))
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
}
