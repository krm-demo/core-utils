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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.FutureTask;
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

    /**
     * Each example runs in a folder of its own ({@code exampleN/} with a copy of the pom), so the examples cannot see
     * the files of each other, and the runs go in parallel: each is a separate Maven of 1–2 s, and one after another
     * they took most of a minute and a half (#132). The first one runs alone and downloads what all of them need
     * (the plugin of this build with {@code -U}); the others then only read the local repository, which Maven locks
     * by files anyway. The dynamic tests wait for their own run and check it as before.
     */
    @TestFactory
    Stream<DynamicTest> everyExample() throws IOException {
        List<Integer> runnable = IntStream.range(0, ThToolExamples.ALL.size())
            .filter(i -> !ThToolExamples.ALL.get(i).piped()).boxed().toList();
        Map<Integer, Future<String>> runs = new HashMap<>();
        if (ThToolMavenPluginTest.mvn != null && !runnable.isEmpty()) {
            String pom = Files.readString(projectDir.resolve("pom.xml"), StandardCharsets.UTF_8);
            for (int i : runnable) {
                Files.createDirectories(projectDir.resolve("example" + (i + 1)));
                Files.writeString(projectDir.resolve("example" + (i + 1)).resolve("pom.xml"), pom, StandardCharsets.UTF_8);
            }
            int first = runnable.getFirst();
            FutureTask<String> warmUp = new FutureTask<>(() -> runExample(first, true));
            warmUp.run();
            runs.put(first, warmUp);
            ExecutorService pool = Executors.newFixedThreadPool(Math.clamp(Runtime.getRuntime().availableProcessors(), 2, 4),
                task -> { Thread t = new Thread(task, "mvn-example"); t.setDaemon(true); return t; });
            for (int i : runnable.subList(1, runnable.size())) {
                runs.put(i, pool.submit(() -> runExample(i, false)));
            }
            pool.shutdown();   // the submitted runs go on; no new ones
        }
        return IntStream.range(0, ThToolExamples.ALL.size()).mapToObj(i -> {
            Example ex = ThToolExamples.ALL.get(i);
            String id = "example" + (i + 1);
            return DynamicTest.dynamicTest(id + ": " + ex.command(), () -> {
                assumeTrue(ThToolMavenPluginTest.mvn != null, "no mvn on the PATH");
                org.junit.jupiter.api.Assumptions.assumeFalse(ex.piped(), "it reads a pipe: a shell only");
                String output;
                try {
                    output = runs.get(i).get(10, TimeUnit.MINUTES)
                        .replace("\r\n", "\n").replace('\\', '/')
                        // Maven 3.9 itself warns on Java 23+ (sun.misc.Unsafe in its Guice): not from th-tool
                        .lines().filter(line -> !line.startsWith("WARNING: ") && !line.startsWith("Picked up ")).collect(Collectors.joining("\n"))
                        .replaceFirst("^\\s*\\n", "").stripTrailing();   // the leading spaces of a first line are output (twoLine())
                } catch (ExecutionException e) {
                    throw e.getCause();
                }
                if (ex.output().isEmpty()) {
                    assertThat(output).as(id).isEqualTo(ex.file() == null ? "" : "wrote " + ex.file());
                } else {
                    // the output has / for \ (paths of Windows): so has the expected one (the big letters of banner)
                    assertThat(ex.matches(output) || output.equals(ex.output().replace('\\', '/')))
                        .as(id + " printed:\n" + output).isTrue();
                }
                if (ex.file() != null) {
                    assertThat(projectDir.resolve(id).resolve(ex.file())).as(id).isNotEmptyFile();
                }
            });
        });
    }

    /** the setup of example i and the example itself in its folder; the output of Maven */
    static String runExample(int i, boolean first) throws IOException, InterruptedException {
        Example ex = ThToolExamples.ALL.get(i);
        String id = "example" + (i + 1);
        Path dir = projectDir.resolve(id);
        if (!ex.setup().isEmpty()) {
            run(dir, List.of("bash", "-c", ex.setup()));
        }
        List<String> mvn = new ArrayList<>(List.of(ThToolMavenPluginTest.mvn, "-q", "--batch-mode",
            "-Dmaven.repo.local=" + System.getProperty("test-m2"),
            // Maven locks the shared local repository by files: several runs at a time
            "-Daether.syncContext.named.factory=file-lock", "-Daether.syncContext.named.nameMapper=file-gav"));
        if (first) {
            mvn.add("-U");   // the plugin of this build, not a SNAPSHOT of the same version kept by the CI cache
        }
        mvn.add("th-tool:run@" + id);
        return run(dir, mvn);
    }

    /** runs a command in a folder, its standard output and error together; it must succeed */
    static String run(Path dir, List<String> command) throws IOException, InterruptedException {
        ProcessBuilder builder = new ProcessBuilder(command).directory(dir.toFile()).redirectErrorStream(true);
        builder.environment().put("MAVEN_OPTS", ThToolMavenPluginTest.jacocoMavenOpts());
        Process process = builder.start();
        process.getOutputStream().close();   // no input: a command that reads it ends instead of waiting forever
        String out = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        assertThat(process.waitFor(5, TimeUnit.MINUTES)).isTrue();
        assertThat(process.exitValue()).as(command + "\n" + out).isZero();
        return out;
    }
}
