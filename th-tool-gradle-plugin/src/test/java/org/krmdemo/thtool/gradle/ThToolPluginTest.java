package org.krmdemo.thtool.gradle;

import org.gradle.testkit.runner.BuildResult;
import org.gradle.testkit.runner.GradleRunner;
import org.gradle.testkit.runner.TaskOutcome;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The plugin in real builds (Gradle TestKit), with th-tool of this build as the configuration {@code thTool}
 * (the system property {@code th-tool.classpath}), so nothing comes from Maven Central.
 */
class ThToolPluginTest {

    @TempDir
    Path projectDir;

    /** the build script: the plugin, th-tool of this build, then the given lines */
    void buildScript(String... lines) throws IOException {
        String classpath = System.getProperty("th-tool.classpath").replace("\\", "/");
        List<String> script = new ArrayList<>(List.of(
            "plugins {",
            "    id(\"io.github.krm-demo.th-tool\")",
            "}",
            "dependencies {",
            "    thTool(files(\"\"\"" + classpath + "\"\"\".split(\"" + java.io.File.pathSeparator + "\")))",
            "}"));
        script.addAll(Arrays.asList(lines));
        write("settings.gradle.kts", "rootProject.name = \"demo\"");
        write("gradle.properties", jacocoGradleProperties());
        write("build.gradle.kts", String.join("\n", script));
    }

    /**
     * The JaCoCo agent of this test JVM, for the Gradle daemon of TestKit as gradle.properties: the plugin runs there,
     * and its coverage goes into build/jacoco/testkit.exec (which jacocoTestReport of this module reads). No agent:
     * an empty file.
     */
    static String jacocoGradleProperties() {
        return java.lang.management.ManagementFactory.getRuntimeMXBean().getInputArguments().stream()
            .filter(arg -> arg.startsWith("-javaagent:") && arg.contains("jacoco"))
            .map(arg -> arg.replaceAll("destfile=[^,]*", "destfile=" + Path.of("build/jacoco/testkit.exec").toAbsolutePath())
                + (arg.contains("append=") ? "" : ",append=true"))
            // a daemon with the agent stops when idle for 10 s: then it writes its coverage (the test task waits)
            .map(arg -> "org.gradle.jvmargs=" + arg.replace('\\', '/') + "\norg.gradle.daemon.idletimeout=10000\n")
            .findFirst().orElse("");
    }

    void write(String path, String text) throws IOException {
        Path file = projectDir.resolve(path);
        Files.createDirectories(file.getParent());
        Files.writeString(file, text + "\n", StandardCharsets.UTF_8);
    }

    String read(String path) throws IOException {
        return Files.readString(projectDir.resolve(path), StandardCharsets.UTF_8);
    }

    BuildResult build(String... args) {
        List<String> all = new ArrayList<>(Arrays.asList(args));
        all.add("--configuration-cache");
        all.add("--stacktrace");
        return withoutJvmNotes(GradleRunner.create().withProjectDir(projectDir.toFile()).withPluginClasspath()
            .withArguments(all).forwardOutput().build());
    }

    /**
     * the result without the notes of a JVM about its options in the output ("Picked up JAVA_TOOL_OPTIONS: ..."),
     * which th-tool's JVM prints when the environment sets them, as a corporate laptop often does for its proxy
     */
    static BuildResult withoutJvmNotes(BuildResult result) {
        // a proxy, not a class: BuildResult gets new methods in new Gradle versions (getOutputReader in 9.x)
        return (BuildResult) java.lang.reflect.Proxy.newProxyInstance(BuildResult.class.getClassLoader(),
            new Class<?>[] {BuildResult.class}, (proxy, method, args) -> {
                if (method.getName().equals("getOutput") && method.getParameterCount() == 0) {
                    return result.getOutput().lines().filter(line -> !line.startsWith("Picked up "))
                        .map(line -> line + "\n").collect(java.util.stream.Collectors.joining());
                }
                try {
                    return method.invoke(result, args);
                } catch (java.lang.reflect.InvocationTargetException e) {
                    throw e.getCause();
                }
            });
    }

    // --------------------------------------------------------------------------------------------

    @Test
    void argsFromTheShell() throws IOException {
        buildScript();
        assertThat(build("thTool", "--quiet", "--args=eval '1 + 2 * 3'").getOutput().strip()).isEqualTo("7");
        assertThat(build("thTool", "--quiet", "--args=eval \"'a  b ' + 2\"").getOutput().strip()).isEqualTo("a  b 2");
        assertThat(build("thTool", "--quiet", "--args=--version").getOutput()).startsWith("th-tool ");
    }

    @Test
    void eval() throws IOException {
        buildScript(
            "tasks.register<org.krmdemo.thtool.gradle.ThTool>(\"calc\") {",
            "    args(\"eval\", \"1 + 2 * 3\")",
            "}");
        BuildResult result = build("calc", "--quiet");
        assertThat(result.getOutput().strip()).isEqualTo("7");
    }

    /**
     * where the sample build takes the libraries from: Maven Central, or the repository of -Pcu.repo.url (a corporate
     * mirror), which the build passes as the system property cu.repo.url; TestKit sees no init script of ~/.gradle
     */
    static String mavenRepository() {
        String url = System.getProperty("cu.repo.url", "");
        return url.isBlank() ? "mavenCentral()" : "maven { url = uri(\"" + url + "\") }";
    }

    @Test
    void thToolFromAMavenRepository() throws IOException {
        // as for a user: th-tool and its dependencies resolved by Gradle (here this build's th-tool from
        // build/test-repo, the libraries from Maven Central), in a project without the "java" plugin
        String repo = Path.of(System.getProperty("test-repo")).toUri().toString();
        write("settings.gradle.kts", "rootProject.name = \"demo\"");
        write("gradle.properties", jacocoGradleProperties());
        write("build.gradle.kts", String.join("\n",
            "plugins {",
            "    id(\"io.github.krm-demo.th-tool\")",
            "}",
            "repositories {",
            "    maven { url = uri(\"" + repo + "\") }",
            "    " + mavenRepository(),
            "}",
            "thTool {",
            "    version = \"" + System.getProperty("plugin-version") + "\"",
            "}",
            "tasks.register<org.krmdemo.thtool.gradle.ThTool>(\"calc\") {",
            "    args(\"eval\", \"1 + 2 * 3\")",
            "}"));
        assertThat(build("calc", "--quiet").getOutput().strip()).isEqualTo("7");
    }

    @Test
    void process() throws IOException {
        write("README.md.th", "# [(${cu.capitalize('demo')})]\n\n2 + 3 = [(${2 + 3})]");
        buildScript(
            "tasks.register<org.krmdemo.thtool.gradle.ThTool>(\"readme\") {",
            "    args(\"process\", \"README.md.th\", \"--output\", \"README.md\")",
            "    inputs.file(\"README.md.th\")",
            "    outputs.file(\"README.md\")",
            "}");
        assertThat(build("readme").task(":readme").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
        assertThat(read("README.md")).isEqualToNormalizingNewlines("# Demo\n\n2 + 3 = 5\n");
        assertThat(build("readme").task(":readme").getOutcome()).isEqualTo(TaskOutcome.UP_TO_DATE);
    }

    @Test
    void processDir() throws IOException {
        write("src/site/index.html", "<h1>[(${1 + 1})] [(${site.name})]</h1>");
        write("src/site/docs/page.md", "Two: [(${1 + 1})]");
        write("src/site-vars/var-site.json", "{\"name\": \"Demo\"}");
        buildScript(
            "tasks.register<org.krmdemo.thtool.gradle.ThToolProcessDir>(\"site\") {",
            "    inputDir = layout.projectDirectory.dir(\"src/site\")",
            "    outputDir = layout.buildDirectory.dir(\"site\")",
            "    varsDir = layout.projectDirectory.dir(\"src/site-vars\")",
            "    threads = 2",
            "}");
        assertThat(build("site").task(":site").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
        assertThat(read("build/site/index.html")).contains("<h1>2 Demo</h1>");
        assertThat(read("build/site/docs/page.md")).contains("Two: 2");
    }

    @Test
    void examplePages() throws IOException {
        buildScript(
            "plugins.apply(\"java\")",
            "tasks.register<org.krmdemo.thtool.gradle.ThToolExample>(\"runtime\") {",
            "    example = \"runtime-info\"",
            "    title = \"The runtime of the build\"",
            "    output = layout.buildDirectory.file(\"pages/runtime.html\")",
            "}");
        BuildResult result = build("thToolRuntimeInfo", "thToolBuildInfo", "runtime", "tasks", "--group", "th-tool");
        assertThat(read("build/reports/th-tool/runtime-info.html")).contains("<html");
        // the page of the jar of this project: the jar task ran first
        assertThat(result.task(":jar").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
        assertThat(read("build/reports/th-tool/build-info.html")).contains("<html").contains(".jar");
        assertThat(read("build/pages/runtime.html")).contains("The runtime of the build");
        assertThat(result.getOutput()).contains("thToolRuntimeInfo", "thToolBuildInfo");
    }

    @Test
    void anErrorFailsTheTask() throws IOException {
        buildScript(
            "tasks.register<org.krmdemo.thtool.gradle.ThTool>(\"typo\") {",
            "    args(\"evl\", \"1\")",
            "}");
        BuildResult result = GradleRunner.create().withProjectDir(projectDir.toFile()).withPluginClasspath()
            .withArguments("typo").buildAndFail();
        assertThat(result.getOutput()).contains("did you mean", "eval");
    }
}
