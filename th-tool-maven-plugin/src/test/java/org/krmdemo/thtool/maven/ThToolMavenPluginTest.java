package org.krmdemo.thtool.maven;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * The plugin in a real Maven build: {@code mvn} (when it is on the {@code PATH}) with this plugin and th-tool from
 * {@code build/test-repo} (published there by the task {@code publishForTests}), and a local repository of its own
 * in {@code build/test-m2}.
 */
class ThToolMavenPluginTest {

    static final String VERSION = System.getProperty("plugin-version");
    static final String PLUGIN = "io.github.krm-demo:th-tool-maven-plugin:" + VERSION;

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
        if (mvn != null) {
            return;
        }
        boolean windows = System.getProperty("os.name", "").toLowerCase().startsWith("windows");
        for (String dir : System.getenv().getOrDefault("PATH", "").split(File.pathSeparator)) {
            for (String name : windows ? List.of("mvn.cmd", "mvn.bat") : List.of("mvn")) {
                if (!dir.isBlank() && Files.isExecutable(Path.of(dir, name))) {
                    mvn = Path.of(dir, name).toString();
                    return;
                }
            }
        }
    }

    /** a POM of packaging "pom" with the repository of this build for plugins */
    void pom(String plugins) throws IOException {
        String repo = Path.of(System.getProperty("test-repo")).toUri().toString();
        write("pom.xml", """
            <project xmlns="http://maven.apache.org/POM/4.0.0">
              <modelVersion>4.0.0</modelVersion>
              <groupId>demo</groupId>
              <artifactId>demo</artifactId>
              <version>1</version>
              <packaging>pom</packaging>
              <pluginRepositories>
                <pluginRepository>
                  <id>this-build</id>
                  <url>%s</url>
                  <snapshots><enabled>true</enabled></snapshots>
                </pluginRepository>
              </pluginRepositories>
              <build><plugins>%s</plugins></build>
            </project>
            """.formatted(repo, plugins));
    }

    void write(String path, String text) throws IOException {
        Path file = projectDir.resolve(path);
        Files.createDirectories(file.getParent());
        Files.writeString(file, text, StandardCharsets.UTF_8);
    }

    String read(String path) throws IOException {
        return Files.readString(projectDir.resolve(path), StandardCharsets.UTF_8);
    }

    record Result(int exitCode, String output) {
    }

    Result mvn(String... args) throws IOException, InterruptedException {
        assumeTrue(mvn != null, "no mvn on the PATH");
        // -U: the plugin of this build is a SNAPSHOT, which Maven would take from build/test-m2 for a day
        List<String> command = new ArrayList<>(List.of(mvn, "--batch-mode", "--no-transfer-progress", "-U",
            "-Dmaven.repo.local=" + System.getProperty("test-m2")));
        command.addAll(Arrays.asList(args));
        Path log = projectDir.resolve("mvn.log");
        ProcessBuilder builder = new ProcessBuilder(command).directory(projectDir.toFile());
        builder.environment().put("MAVEN_OPTS", jacocoMavenOpts());
        Process process = builder
            .redirectErrorStream(true).redirectOutput(log.toFile()).start();
        assertThat(process.waitFor(5, TimeUnit.MINUTES)).as("mvn finishes").isTrue();
        String output = Files.readString(log, StandardCharsets.UTF_8);
        System.out.println(output);
        return new Result(process.exitValue(), output);
    }

    // --------------------------------------------------------------------------------------------

    @Test
    void runFromTheCommandLine() throws Exception {
        pom("");
        Result result = mvn(PLUGIN + ":run", "-Dth-tool.args=eval '1 + 2 * 3'");
        assertThat(result.exitCode()).isZero();
        assertThat(result.output()).containsPattern("(?m)^7$");
    }

    @Test
    void runWithoutAPom() throws Exception {
        // the plugin repository of this build comes from a settings.xml here, as Maven Central serves a release
        String repo = Path.of(System.getProperty("test-repo")).toUri().toString();
        write("settings.xml", """
            <settings><profiles><profile><id>this-build</id>
              <pluginRepositories><pluginRepository><id>this-build</id><url>%s</url>
                <snapshots><enabled>true</enabled></snapshots></pluginRepository></pluginRepositories>
            </profile></profiles><activeProfiles><activeProfile>this-build</activeProfile></activeProfiles></settings>
            """.formatted(repo));
        write("hello.txt", "Hello, [(${1 + 1})]!\n");
        assertThat(projectDir.resolve("pom.xml")).doesNotExist();
        Result result = mvn("-s", "settings.xml", PLUGIN + ":run", "-Dth-tool.args=process hello.txt");
        assertThat(result.exitCode()).as(result.output()).isZero();
        assertThat(result.output()).contains("Hello, 2!");
    }

    @Test
    void runFromThePom() throws Exception {
        write("README.md.th", "# [(${cu.capitalize('demo')})]\n\n2 + 3 = [(${2 + 3})]\n");
        pom("""
            <plugin>
              <groupId>io.github.krm-demo</groupId>
              <artifactId>th-tool-maven-plugin</artifactId>
              <version>%s</version>
              <executions>
                <execution>
                  <id>readme</id>
                  <phase>validate</phase>
                  <goals><goal>run</goal></goals>
                  <configuration>
                    <args><arg>process</arg><arg>README.md.th</arg><arg>--output</arg><arg>README.md</arg></args>
                  </configuration>
                </execution>
              </executions>
            </plugin>
            """.formatted(VERSION));
        assertThat(mvn("validate").exitCode()).isZero();
        assertThat(read("README.md")).isEqualToNormalizingNewlines("# Demo\n\n2 + 3 = 5\n");
    }

    @Test
    void processAndProcessDir() throws Exception {
        write("card.html.th", "<p>[(${2 * 21})]</p>\n");
        write("src/site/index.html", "<h1>[(${1 + 1})]</h1>\n");
        pom("""
            <plugin>
              <groupId>io.github.krm-demo</groupId>
              <artifactId>th-tool-maven-plugin</artifactId>
              <version>%s</version>
              <executions>
                <execution>
                  <id>card</id>
                  <goals><goal>process</goal></goals>
                  <configuration>
                    <templates><template>card.html.th</template></templates>
                    <output>${project.build.directory}/card.html</output>
                  </configuration>
                </execution>
                <execution>
                  <id>site</id>
                  <goals><goal>process-dir</goal></goals>
                  <configuration>
                    <inputDir>src/site</inputDir>
                    <outputDir>${project.build.directory}/site</outputDir>
                  </configuration>
                </execution>
              </executions>
            </plugin>
            """.formatted(VERSION));
        assertThat(mvn("generate-resources").exitCode()).isZero();
        assertThat(read("target/card.html")).contains("<p>42</p>");
        assertThat(read("target/site/index.html")).contains("<h1>2</h1>");
    }

    @Test
    void anErrorFailsTheBuild() throws Exception {
        pom("");
        Result result = mvn(PLUGIN + ":run", "-Dth-tool.args=evl 1");
        assertThat(result.exitCode()).isNotZero();
        assertThat(result.output()).contains("did you mean", "failed with exit code 2");
    }
}
