package org.krmdemo.badges.maven;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * The plugin in a real Maven build: {@code mvn} (when it is on the {@code PATH}) with this plugin and
 * core-utils-badges from {@code build/test-repo}, and a local repository of its own in {@code build/test-m2}. The
 * results of the tests and of JaCoCo are already there, as a build leaves them: Maven needs nothing from Maven
 * Central but itself.
 */
class CuReportsMavenPluginTest {

    static final String VERSION = System.getProperty("plugin-version");

    @TempDir
    Path projectDir;

    static String mvn;

    /**
     * @return the JaCoCo agent of this test JVM for a Maven JVM: the plugin runs there, and its coverage goes into
     *         build/jacoco/mvn.exec (which jacocoTestReport of this module reads); empty without the agent
     */
    static String jacocoMavenOpts() {
        return java.lang.management.ManagementFactory.getRuntimeMXBean().getInputArguments().stream()
            .filter(arg -> arg.startsWith("-javaagent:") && arg.contains("jacoco"))
            .map(arg -> arg.replaceAll("destfile=[^,]*", "destfile=" + Path.of("build/jacoco/mvn.exec").toAbsolutePath())
                + (arg.contains("append=") ? "" : ",append=true"))
            .findFirst().orElse("");
    }

    @BeforeAll
    static void findMaven() {
        boolean windows = System.getProperty("os.name", "").toLowerCase().startsWith("windows");
        for (String dir : System.getenv().getOrDefault("PATH", "").split(File.pathSeparator)) {
            for (String name : windows ? List.of("mvn.cmd", "mvn.bat") : List.of("mvn")) {
                if (mvn == null && !dir.isBlank() && Files.isExecutable(Path.of(dir, name))) {
                    mvn = Path.of(dir, name).toString();
                }
            }
        }
    }

    void write(String path, String text) throws IOException {
        Path file = projectDir.resolve(path);
        Files.createDirectories(file.getParent());
        Files.writeString(file, text, StandardCharsets.UTF_8);
    }

    @Test
    void bothGoalsInTheVerifyPhase() throws Exception {
        assumeTrue(mvn != null, "no mvn on the PATH");
        String repo = Path.of(System.getProperty("test-repo")).toUri().toString();
        write("pom.xml", """
            <project xmlns="http://maven.apache.org/POM/4.0.0">
              <modelVersion>4.0.0</modelVersion>
              <groupId>demo</groupId>
              <artifactId>calc</artifactId>
              <version>1</version>
              <packaging>pom</packaging>
              <pluginRepositories>
                <pluginRepository>
                  <id>this-build</id>
                  <url>%s</url>
                  <snapshots><enabled>true</enabled></snapshots>
                </pluginRepository>
              </pluginRepositories>
              <build>
                <sourceDirectory>src/main/java</sourceDirectory>
                <plugins>
                  <plugin>
                    <groupId>io.github.krm-demo</groupId>
                    <artifactId>cu-reports-maven-plugin</artifactId>
                    <version>%s</version>
                    <executions><execution><goals><goal>tests</goal><goal>coverage</goal></goals></execution></executions>
                  </plugin>
                </plugins>
              </build>
            </project>
            """.formatted(repo, VERSION));
        write("target/surefire-reports/TEST-org.sample.CalcTest.xml", ReportsMojoTest.SUREFIRE_XML);
        write("target/site/jacoco/jacoco.xml", ReportsMojoTest.JACOCO_XML);
        write("src/main/java/org/sample/Calc.java", ReportsMojoTest.CALC_JAVA);
        // -U: the plugin of this build is a SNAPSHOT, which Maven would take from build/test-m2 for a day
        List<String> command = new ArrayList<>(List.of(mvn, "--batch-mode", "--no-transfer-progress", "-U",
            "-Dmaven.repo.local=" + System.getProperty("test-m2"), "verify"));
        Path log = projectDir.resolve("mvn.log");
        ProcessBuilder builder = new ProcessBuilder(command).directory(projectDir.toFile());
        builder.environment().put("MAVEN_OPTS", jacocoMavenOpts());
        Process process = builder
            .redirectErrorStream(true).redirectOutput(log.toFile()).start();
        assertThat(process.waitFor(5, TimeUnit.MINUTES)).as("mvn finishes").isTrue();
        String output = Files.readString(log, StandardCharsets.UTF_8);
        assertThat(process.exitValue()).as(output).isZero();
        assertThat(output).contains("The test report: file:", "The coverage report: file:");
        assertThat(Files.readString(projectDir.resolve("target/reports/cu-tests/index.html")))
            .contains("<title>calc tests</title>", "4 tests: 1 passed, 2 failed, 1 skipped");
        assertThat(Files.readString(projectDir.resolve("target/reports/cu-coverage/index.html")))
            .contains("<title>calc coverage</title>", "Calc.java");
    }
}
