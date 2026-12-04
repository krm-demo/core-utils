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

    static final Path SAMPLE_XML = resource("jacoco-sample/jacoco.xml");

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
    @DisplayName("th-tool example jacoco-coverage --input jacoco.xml --title ...  -->  nested packages sortable by CSS")
    void jacocoCoverage() {
        assertThat(run("example", "jacoco-coverage", "--input", SAMPLE_XML.toString(), "--title", "Sample coverage")).isZero();
        assertThat(out())
            .contains("<title>Sample coverage</title>", "<h1>Sample coverage</h1>")
            .contains("<b>58%</b> of instructions", "<b>37%</b> of branches")
            .contains(">org.sample</label>", ">app</label>", ">Main.Inner</label>", ">static {...}</span>")
            .contains("body:has(#sort-instructions:checked) .node { order: var(--instructions); }")
            .contains("class=\"node package full\"", "class=\"node class\"")
            .doesNotContain("<script");
    }

    @Test
    @DisplayName("without --input jacoco-coverage looks for the report of Gradle, then of Maven")
    void defaultJacocoXml(@TempDir Path project) throws IOException {
        assertThat(ThymeleafToolExample.defaultJacocoXml(project)).isNull();
        Path maven = write(project.resolve("target/site/jacoco/jacoco.xml"), "<report/>");
        assertThat(ThymeleafToolExample.defaultJacocoXml(project)).isEqualTo(maven);
        Path gradle = write(project.resolve("build/reports/jacoco/test/jacocoTestReport.xml"), "<report/>");
        assertThat(ThymeleafToolExample.defaultJacocoXml(project)).isEqualTo(gradle);
        assertThat(run("example", "jacoco-coverage")).as("the repository root has no report").isEqualTo(2);
    }

    @Test
    @DisplayName("an unknown example is an error; --help lists the examples")
    void unknownAndHelp() {
        assertThat(run("example", "no-such-example")).isEqualTo(2);
        assertThat(run("example", "--help")).isZero();
        assertThat(out()).contains("runtime-info, build-info, jacoco-coverage");
    }

    @Test
    @DisplayName("th-tool --version tells the version of th-tool from its build information")
    void version() {
        assertThat(run("--version")).isZero();
        assertThat(out()).startsWith("th-tool ").contains("built at ", "Java " + Runtime.version());
    }

    @Test
    @DisplayName("th-tool runs anywhere: --vars-dir defaults to site/th-vars only where that directory exists")
    void varsDirDefault(@TempDir Path dir) {
        java.io.File given = dir.resolve("given").toFile();
        java.io.File existing = dir.toFile();
        java.io.File missing = dir.resolve("site/th-vars").toFile();
        assertThat(ThymeleafTool.varsDirOrDefault(given, existing)).as("given wins").isEqualTo(given);
        assertThat(ThymeleafTool.varsDirOrDefault(null, existing)).isEqualTo(existing);
        assertThat(ThymeleafTool.varsDirOrDefault(null, missing)).as("no variables of a directory").isNull();

        ThymeleafTool elsewhere = new ThymeleafTool();
        elsewhere.defaultVarsDir = missing;
        assertThat(new picocli.CommandLine(elsewhere).execute("eval", "'still ' + 'works'")).isZero();
        assertThat(out()).isEqualTo("still works");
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
