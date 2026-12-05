package org.krmdemo.thtool;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Every example of the help ({@link ThToolExamples}) is run as written, in a real shell (bash, and zsh when it is
 * there), each in a new empty directory, and its output is checked: the examples of the help, of the README and of
 * {@code docs/jbang-installation.md} work.
 * <p>
 * {@code th-tool} is the launcher of {@code ./gradlew :th-tool:installDist} (system property {@code th-tool.bin},
 * given by the task {@code cliExamplesTest}). To check a released version through JBang instead:
 * <pre>
 * ./gradlew :th-tool:cliExamplesTest -Pth-tool.cmd="jbang io.github.krm-demo:th-tool:21.31.0"
 * </pre>
 */
@Tag("cli-examples")
@DisabledOnOs(OS.WINDOWS)  // the examples are for bash and zsh
class ThToolExamplesIT {

    @TempDir
    Path root;

    @TestFactory
    Stream<DynamicTest> everyExampleWorksAsWritten() {
        List<String> shells = new ArrayList<>(List.of("bash"));
        if (new File("/bin/zsh").canExecute()) {
            shells.add("/bin/zsh");
        }
        return shells.stream().flatMap(shell -> ThToolExamples.ALL.stream().map(ex ->
            DynamicTest.dynamicTest(shell.replaceAll(".*/", "") + ": " + ex.command(), () -> run(shell, ex))));
    }

    private void run(String shell, ThToolExamples.Example ex) throws IOException, InterruptedException {
        Path dir = Files.createTempDirectory(root, "example-");
        Path bin = Files.createDirectories(dir.resolve(".bin"));
        Path thTool = bin.resolve("th-tool");
        // "th-tool" in the example is the installed launcher, or the command of -Pth-tool.cmd
        String cmd = System.getProperty("th-tool.cmd", "").isBlank()
            ? "'" + Path.of(System.getProperty("th-tool.bin", "th-tool/build/install/th-tool/bin")).toAbsolutePath()
                .resolve("th-tool") + "'"
            : System.getProperty("th-tool.cmd");
        Files.writeString(thTool, "#!/bin/sh\nexec " + cmd + " \"$@\"\n");
        assertThat(thTool.toFile().setExecutable(true)).isTrue();

        ProcessBuilder pb = new ProcessBuilder(shell, "-c", ex.command()).directory(dir.toFile());
        Map<String, String> env = pb.environment();
        env.put("PATH", bin + File.pathSeparator + env.getOrDefault("PATH", ""));
        env.put("TH_TOOL_LOG_DIR", dir.resolve(".logs").toString());
        env.put("JBANG_NO_VERSION_CHECK", "1");
        env.remove("NO_COLOR");
        Process process = pb.start();
        process.getOutputStream().close();
        String out = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        String err = new String(process.getErrorStream().readAllBytes(), StandardCharsets.UTF_8);
        assertThat(process.waitFor(2, TimeUnit.MINUTES)).isTrue();

        String report = String.format("%s -c %s%n--- stdout ---%n%s--- stderr ---%n%s", shell, ex.command(), out, err);
        assertThat(process.exitValue()).as("exit code of%n%s", report).isZero();
        assertThat(err.lines().filter(line -> !line.startsWith("[jbang]") && !line.startsWith("wrote ")).toList())
            .as("stderr of%n%s", report).isEmpty();
        if (ex.file() != null && ex.output().isEmpty()) {
            assertThat(err).as("what it says it wrote:%n%s", report).contains("wrote " + ex.file() + "\n");
        }
        assertThat(out).as("no color codes when the output is not a terminal:%n%s", report).doesNotContain("\u001B[");
        String actual = out.endsWith("\n") ? out.substring(0, out.length() - 1) : out;
        assertThat(ex.matches(actual)).as("the output of%n%s%nshould be like:%n%s", report, ex.output()).isTrue();
        if (ex.file() != null) {
            assertThat(dir.resolve(ex.file())).as("the file of%n%s", report).isNotEmptyFile();
        }
    }
}
