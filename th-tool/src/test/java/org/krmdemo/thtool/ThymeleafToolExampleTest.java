package org.krmdemo.thtool;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.krmdemo.core.dump.StringBuilderOut;

import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@code th-tool example <name>} renders the built-in example pages; each test shows one way to call it.
 * The pages are single HTML files without JavaScript.
 */
class ThymeleafToolExampleTest {

    @TempDir
    Path tmp;


    @Test
    @DisplayName("th-tool example runtime-info  -->  this JVM and its host, printed to the standard output")
    void runtimeInfoToStdout() {
        assertThat(run("example", "runtime-info")).isZero();
        assertThat(out())
            .startsWith("<!DOCTYPE html>")
            .contains("<title>Runtime of ", "<td class=\"mono\">" + Runtime.version() + "</td>")
            .doesNotContain("<script");
    }

    @Test
    @DisplayName("th-tool example runtime-info --format text  -->  the same content as sections of names and values")
    void runtimeInfoAsText() {
        assertThat(run("example", "runtime-info", "--format", "text")).isZero();
        assertThat(out()).as("no HTML, no colors outside a terminal")
            .startsWith("Runtime of ").contains("\nJava\n", "\nProcess\n", "\nHost\n", "  version", Runtime.version().toString())
            .doesNotContain("<", "\u001B[");
        assertThat(run("--color=always", "example", "runtime-info", "--format", "text", "--title", "The host")).isZero();
        assertThat(out()).as("colors when asked: a bold title, underlined sections, cyan names")
            .contains("\u001B[1mThe host\u001B[0m", "\u001B[1;4mJava\u001B[0m", "\u001B[36mversion\u001B[0m");
        java.util.NavigableMap<String, java.util.NavigableMap<String, String>> projects = new java.util.TreeMap<>(
            Map.of("g:a", new java.util.TreeMap<>(Map.of("version", "1.0"))));
        assertThat(ThymeleafToolExample.text("x", new org.krmdemo.core.sysinfo.JarFileInfo(Path.of("a.jar"), 2048, java.time.Instant.EPOCH, 1,
            new java.util.TreeMap<>(), new java.util.TreeMap<>(), projects), picocli.CommandLine.Help.Ansi.OFF))
            .contains("a.jar \u00B7 2 KB \u00B7 1 entries", "Maven project g:a\n  version  1.0", "Manifest\n  (none)  this jar has no manifest");
    }

    @Test
    @DisplayName("th-tool example build-info --input some.jar --output page.html  -->  the manifest and Maven projects of the jar")
    void buildInfoOfJar() throws IOException {
        Path jar = sampleJar();
        Path page = tmp.resolve("pages/sub/build-info.html");   // missing directories are created
        assertThat(run("example", "build-info", "--input", jar.toString(), "--output", page.toString())).isZero();
        assertThat(Files.readString(page))
            .contains("<title>Build of sample.jar</title>", "<code>org.sample:sample</code>",
                "<th>version</th><td>1.2</td>", "<th>Implementation-Title</th><td>sample</td>",
                "<code>org/sample/</code>", "<th>Sealed</th><td>true</td>");
    }

    @Test
    @DisplayName("a jar without a manifest says so")
    void buildInfoWithoutManifest() throws IOException {
        Path jar = tmp.resolve("bare.jar");
        new JarOutputStream(Files.newOutputStream(jar)).close();
        assertThat(run("example", "build-info", "--input", jar.toString())).isZero();
        assertThat(out()).contains("This jar has no manifest.");
    }

    @Test
    @DisplayName("without --input build-info shows the jar of th-tool: in the tests th-tool runs from classes, that is an error")
    void buildInfoNotFromJar() {
        assertThat(run("example", "build-info")).isEqualTo(2);
    }

    @Test
    @DisplayName("an unknown example is an error; --help lists the examples")
    void unknownAndHelp() {
        assertThat(run("example", "no-such-example")).isEqualTo(2);
        assertThat(run("example", "--help")).isZero();
        assertThat(out()).contains("runtime-info, build-info");
    }

    @Test
    @DisplayName("th-tool --version tells the version of th-tool from its build information")
    void version() {
        assertThat(run("--version")).isZero();
        assertThat(out()).startsWith("th-tool ").contains("built at ", "Java " + Runtime.version());
    }

    // ------------------------------------------------------------------------------------------------

    private Path sampleJar() throws IOException {
        Manifest manifest = new Manifest();
        manifest.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
        manifest.getMainAttributes().putValue("Implementation-Title", "sample");
        Attributes section = new Attributes();
        section.putValue("Sealed", "true");
        manifest.getEntries().put("org/sample/", section);
        Path jar = tmp.resolve("sample.jar");
        try (OutputStream out = Files.newOutputStream(jar); JarOutputStream jarOut = new JarOutputStream(out, manifest)) {
            jarOut.putNextEntry(new JarEntry("META-INF/maven/org.sample/sample/pom.properties"));
            jarOut.write("version=1.2\n".getBytes(StandardCharsets.UTF_8));
            jarOut.closeEntry();
        }
        return jar;
    }

    private static Path write(Path file, String content) throws IOException {
        Files.createDirectories(file.getParent());
        return Files.writeString(file, content);
    }

    static Path resource(String name) {
        try {
            return Path.of(ThymeleafToolExampleTest.class.getClassLoader().getResource(name).toURI());
        } catch (Exception ex) {
            throw new IllegalStateException(name, ex);
        }
    }

    private int run(String... args) {
        sbOut.clear();
        return ThymeleafTool.executeMain(args);
    }

    private String out() {
        return sbOut.toString();
    }

    final static StringBuilderOut sbOut = StringBuilderOut.create();
    final static PrintStream stdOut = System.out;

    @BeforeEach
    void captureOutput() {
        System.setOut(sbOut);
    }

    @AfterEach
    void restoreOutput() {
        System.setOut(stdOut);
    }
}
