package org.krmdemo.thtool.gradle;

import org.gradle.testkit.runner.BuildResult;
import org.gradle.testkit.runner.GradleRunner;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.io.TempDir;
import org.krmdemo.thtool.ThToolExamples;
import org.krmdemo.thtool.ThToolExamples.Example;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Every example of the help of th-tool as a task of the Gradle plugin, as docs/th-tool-everywhere.md shows it
 * ({@code exampleN}, {@code ./gradlew -q exampleN}): what it prints and the file it writes are checked like
 * {@code ThToolExamplesIT} checks the command line.
 */
class ThToolPluginExamplesTest {

    @TempDir
    static Path projectDir;

    @BeforeAll
    static void project() throws IOException {
        String classpath = System.getProperty("th-tool.classpath").replace("\\", "/");
        StringBuilder script = new StringBuilder("""
            plugins {
                id("io.github.krm-demo.th-tool")
            }
            dependencies {
                thTool(files(""\"%s""\".split("%s")))
            }
            """.formatted(classpath, File.pathSeparator));
        List<Example> all = ThToolExamples.ALL;
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).piped()) {
                continue;   // it reads a pipe (... | th-tool record): a shell only
            }
            script.append("tasks.register<org.krmdemo.thtool.gradle.ThTool>(\"example").append(i + 1)
                .append("\") {\n    args(").append(all.get(i).args().stream().map(ThToolPluginExamplesTest::kotlinString)
                    .collect(Collectors.joining(", "))).append(")\n}\n");
        }
        Files.writeString(projectDir.resolve("settings.gradle.kts"), "rootProject.name = \"examples\"\n");
        Files.writeString(projectDir.resolve("gradle.properties"), ThToolPluginTest.jacocoGradleProperties());
        Files.writeString(projectDir.resolve("build.gradle.kts"), script.toString());
    }

    static String kotlinString(String text) {
        return "\"" + text.replace("\\", "\\\\").replace("\"", "\\\"").replace("$", "\\$") + "\"";
    }

    @TestFactory
    Stream<DynamicTest> everyExample() {
        return IntStream.range(0, ThToolExamples.ALL.size()).mapToObj(i -> {
            Example ex = ThToolExamples.ALL.get(i);
            String task = "example" + (i + 1);
            return DynamicTest.dynamicTest(task + ": " + ex.command(), () -> {
                org.junit.jupiter.api.Assumptions.assumeFalse(ex.piped(), "it reads a pipe: a shell only");
                if (!ex.setup().isEmpty()) {
                    shell(ex.setup());
                }
                BuildResult result = GradleRunner.create().withProjectDir(projectDir.toFile()).withPluginClasspath()
                    .withArguments(task, "-q", "--configuration-cache").build();
                // the build output has the standard error of th-tool too: "wrote FILE"
                // without the notes of a JVM about its options ("Picked up JAVA_TOOL_OPTIONS: ..."), which a corporate
                // laptop often sets for its proxy and truststore
                String output = result.getOutput().replace("\r\n", "\n").replace('\\', '/').lines()
                    .filter(line -> !line.startsWith("Picked up ")).collect(java.util.stream.Collectors.joining("\n"))
                    .replaceFirst("^\\s*\\n", "").stripTrailing();   // the leading spaces of a first line are output (twoLine())
                if (ex.output().isEmpty()) {
                    assertThat(output).as(task).isEqualTo(ex.file() == null ? "" : "wrote " + ex.file());
                } else {
                    // the output has / for \ (paths of Windows): so has the expected one (the big letters of banner)
                    assertThat(ex.matches(output) || output.equals(ex.output().replace('\\', '/')))
                        .as(task + " printed:\n" + output).isTrue();
                }
                if (ex.file() != null) {
                    assertThat(projectDir.resolve(ex.file())).as(task).isNotEmptyFile();
                }
            });
        });
    }

    /** runs the commands that prepare the files of an example */
    static void shell(String commands) throws IOException, InterruptedException {
        Process process = new ProcessBuilder(new ArrayList<>(List.of("bash", "-c", commands)))
            .directory(projectDir.toFile()).redirectErrorStream(true).start();
        String out = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        assertThat(process.waitFor(1, TimeUnit.MINUTES)).isTrue();
        assertThat(process.exitValue()).as(commands + "\n" + out).isZero();
    }
}
