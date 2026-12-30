package org.krmdemo.thtool;

import org.krmdemo.core.io.CuProperties;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.ParentCommand;

import java.io.IOException;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.concurrent.Callable;

/**
 * Sub-command {@code mcp} of <b>{@code th-tool}</b>: a small local MCP server for desktop chat apps ({@link McpServer}).
 */
@Command(name = "mcp",
    header = "A small MCP server for desktop chat apps: draw formulas, plots and chains, compare data",
    sortOptions = false,
    usageHelpWidth = ThToolHelp.WIDTH,
    synopsisHeading = "%nUsage: ",
    descriptionHeading = "%n",
    description = {
        "Runs a local MCP server (Model Context Protocol) over the standard input and output, for chat",
        "apps that start one, like the Claude and ChatGPT desktop apps. Its five tools take data only:",
        "@|bold draw_formula|@ (LaTeX to a picture), @|bold draw_plot|@ (the JSON of @|bold cu.plotOf|@ to a picture),",
        "@|bold draw_chain|@ (the JSON of @|bold cu.chainOf|@: a hanging chain or a bridge), @|bold draw_globe|@ (the",
        "JSON of @|bold cu.globeOf|@: the Earth with places) and @|bold compare_data|@ (what changed between two",
        "JSON or YAML texts). No expressions and no templates: a chat cannot run code through it. Pictures",
        "go back as PNG; with @|bold --output-dir|@ the SVG is saved too, and @|bold draw_chain|@ and @|bold draw_globe|@",
        "return the SVG text when asked (@|bold \"svg\": true|@). Nothing but MCP messages",
        "goes to the standard output; the log goes to its file.",
        "It ends when the input ends. The settings for the desktop apps: th-tool/README.md, MCP."
    },
    optionListHeading = "%n@|bold Options:|@%n",
    exitCodeListHeading = "%n@|bold Exit codes:|@%n",
    exitCodeList = {
        "0:the input ended",
        "1:an error while reading the input",
        "2:a wrong command line"
    }
)
public class ThymeleafToolMcp implements Callable<Integer> {

    @ParentCommand
    ThymeleafTool tt;

    @Option(names = {"-o", "--output-dir"}, paramLabel = "DIR",
        description = {"save the SVG of every picture in this directory too (it is created);",
            "the answer names the file"})
    Path outputDir;

    @Option(names = {"-h", "--help"}, usageHelp = true, description = "Show this help message and exit.")
    boolean usageHelpRequested;

    @Override
    public Integer call() {
        PrintStream mcpOut = new PrintStream(new java.io.FileOutputStream(java.io.FileDescriptor.out), true, StandardCharsets.UTF_8);
        PrintStream systemOut = System.out;
        System.setOut(System.err);          // whatever else prints goes to the standard error, never into the protocol
        try {
            String version = CuProperties.propsMapResource(ThymeleafTool.Version.BUILD_INFO)
                .getOrDefault("maven-project.version", "unknown");
            new McpServer(outputDir, version).serve(System.in, mcpOut);
            return 0;
        } catch (IOException ex) {
            throw new UncheckedIOException("could not read the input of the MCP server", ex);
        } finally {
            System.setOut(systemOut);
        }
    }
}
