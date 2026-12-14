package org.krmdemo.thtool.maven;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.io.TempDir;
import org.krmdemo.thtool.ThToolExamples;
import org.krmdemo.thtool.ThToolExamples.Example;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Every example of the help of th-tool as an execution of the Maven plugin, as docs/th-tool-everywhere.md shows it
 * ({@code <id>exampleN</id>}, {@code mvn -q th-tool:run@exampleN}), checked like {@code ThToolExamplesIT} checks
 * the command line.
 */
class ThToolMavenPluginExamplesTest {

    @TempDir
    static Path projectDir;

    @BeforeAll
    static void project() throws IOException {
        ThToolMavenPluginTest.findMaven();
        StringBuilder executions = new StringBuilder();
        List<Example> all = ThToolExamples.ALL;
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).piped()) {
                continue;   // it reads a pipe (... | th-tool record): a shell only
            }
            executions.append("<execution><id>example").append(i + 1).append("</id><goals><goal>run</goal></goals>")
                .append("<configuration><args>");
            for (String arg : all.get(i).args()) {
                executions.append("<arg>").append(arg.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;"))
                    .append("</arg>");
            }
            executions.append("</args></configuration></execution>\n");
        }
        Files.writeString(projectDir.resolve("pom.xml"), """
            <project xmlns="http://maven.apache.org/POM/4.0.0">
              <modelVersion>4.0.0</modelVersion>
              <groupId>demo</groupId>
              <artifactId>examples</artifactId>
              <version>1</version>
              <packaging>pom</packaging>
              <pluginRepositories>
                <pluginRepository>
                  <id>this-build</id>
                  <url>%s</url>
                  <snapshots><enabled>true</enabled></snapshots>
                </pluginRepository>
              </pluginRepositories>
              <build><plugins><plugin>
                <groupId>io.github.krm-demo</groupId>
                <artifactId>th-tool-maven-plugin</artifactId>
                <version>%s</version>
                <executions>
              %s
                </executions>
              </plugin></plugins></build>
            </project>
            """.formatted(Path.of(System.getProperty("test-repo")).toUri(), ThToolMavenPluginTest.VERSION, executions),
            StandardCharsets.UTF_8);
    }

    @TestFactory
    Stream<DynamicTest> everyExample() {
        return IntStream.range(0, ThToolExamples.ALL.size()).mapToObj(i -> {
            Example ex = ThToolExamples.ALL.get(i);
            String id = "example" + (i + 1);
            return DynamicTest.dynamicTest(id + ": " + ex.command(), () -> {
                assumeTrue(ThToolMavenPluginTest.mvn != null, "no mvn on the PATH");
                org.junit.jupiter.api.Assumptions.assumeFalse(ex.piped(), "it reads a pipe: a shell only");
                if (!ex.setup().isEmpty()) {
                    run(List.of("bash", "-c", ex.setup()));
                }
                String output = run(List.of(ThToolMavenPluginTest.mvn, "-q", "--batch-mode", "-U",
                    "-Dmaven.repo.local=" + System.getProperty("test-m2"), "th-tool:run@" + id))
                    .replace("\r\n", "\n").replace('\\', '/')
                    // Maven 3.9 itself warns on Java 23+ (sun.misc.Unsafe in its Guice): not from th-tool
                    .lines().filter(line -> !line.startsWith("WARNING: ") && !line.startsWith("Picked up ")).collect(Collectors.joining("\n"))
                    .replaceFirst("^\\s*\\n", "").stripTrailing();   // the leading spaces of a first line are output (twoLine())
                if (ex.output().isEmpty()) {
                    assertThat(output).as(id).isEqualTo(ex.file() == null ? "" : "wrote " + ex.file());
                } else {
                    assertThat(ex.matches(output)).as(id + " printed:\n" + output).isTrue();
                }
                if (ex.file() != null) {
                    assertThat(projectDir.resolve(ex.file())).as(id).isNotEmptyFile();
                }
            });
        });
    }

    /** runs a command in the project, its standard output and error together; it must succeed */
    static String run(List<String> command) throws IOException, InterruptedException {
        ProcessBuilder builder = new ProcessBuilder(command).directory(projectDir.toFile()).redirectErrorStream(true);
        builder.environment().put("MAVEN_OPTS", ThToolMavenPluginTest.jacocoMavenOpts());
        Process process = builder.start();
        process.getOutputStream().close();   // no input: a command that reads it ends instead of waiting forever
        String out = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        assertThat(process.waitFor(5, TimeUnit.MINUTES)).isTrue();
        assertThat(process.exitValue()).as(command + "\n" + out).isZero();
        return out;
    }
}
