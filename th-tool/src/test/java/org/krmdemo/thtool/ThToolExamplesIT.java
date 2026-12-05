package org.krmdemo.thtool;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Every example of the help ({@link ThToolExamples}) is run as written, in a real shell (bash, and zsh when it is
 * there; on Windows the bash of Git for Windows), each in a new empty directory, and its output is checked: the
 * examples of the help, of the README and of {@code docs/jbang-installation.md} work on Linux, macOS and Windows.
 * <p>
 * {@code th-tool} is the launcher of {@code ./gradlew :th-tool:installDist}, or through JBang (see {@link Shells}):
 * <pre>
 * ./gradlew :th-tool:cliExamplesTest -Pth-tool.cmd="jbang io.github.krm-demo:th-tool:21.32.1"
 * </pre>
 */
@Tag("cli-examples")
class ThToolExamplesIT {

    @TempDir
    Path root;

    @TestFactory
    Stream<DynamicTest> everyExampleWorksAsWritten() {
        return Shells.posix().stream().flatMap(shell -> ThToolExamples.ALL.stream().map(ex ->
            DynamicTest.dynamicTest(shell.name() + ": " + ex.command(), () -> run(shell, ex))));
    }

    private void run(Shells.Shell shell, ThToolExamples.Example ex) throws IOException, InterruptedException {
        Path dir = Files.createTempDirectory(root, "example-");
        Shells.Result result = Shells.run(shell, ex.command(), dir);
        String report = result.report();
        assertThat(result.exitCode()).as("exit code of%n%s", report).isZero();
        assertThat(result.errLines().stream().filter(line -> !line.startsWith("wrote ")).toList())
            .as("stderr of%n%s", report).isEmpty();
        if (ex.file() != null && ex.output().isEmpty()) {
            // th-tool names the file the way this system writes paths: public\card.html on Windows
            String file = ex.file().replace('/', File.separatorChar);
            assertThat(result.err()).as("what it says it wrote:%n%s", report).contains("wrote " + file + "\n");
        }
        String out = result.out();
        assertThat(out).as("no color codes when the output is not a terminal:%n%s", report).doesNotContain("\u001B[");
        String actual = out.endsWith("\n") ? out.substring(0, out.length() - 1) : out;
        assertThat(ex.matches(actual)).as("the output of%n%s%nshould be like:%n%s", report, ex.output()).isTrue();
        if (ex.file() != null) {
            assertThat(dir.resolve(ex.file())).as("the file of%n%s", report).isNotEmptyFile();
        }
    }
}
