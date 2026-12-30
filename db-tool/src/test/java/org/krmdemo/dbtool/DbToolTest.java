package org.krmdemo.dbtool;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The first step of db-tool (#303): it starts, answers {@code --help} and {@code --version}, and refuses
 * an unknown option.
 */
class DbToolTest {

    record Run(int exitCode, String out, String err) {}

    static Run run(String... args) {
        PrintStream out = System.out, err = System.err;
        ByteArrayOutputStream outBytes = new ByteArrayOutputStream(), errBytes = new ByteArrayOutputStream();
        try {
            System.setOut(new PrintStream(outBytes, true, StandardCharsets.UTF_8));
            System.setErr(new PrintStream(errBytes, true, StandardCharsets.UTF_8));
            int code = DbTool.execute(args);
            return new Run(code, outBytes.toString(StandardCharsets.UTF_8), errBytes.toString(StandardCharsets.UTF_8));
        } finally {
            System.setOut(out);
            System.setErr(err);
        }
    }

    @Test
    void help() {
        Run run = run("--help");
        assertThat(run.exitCode()).isZero();
        assertThat(run.out()).contains("Usage: db-tool", "JDBC", "--version", "issues/301");
    }

    @Test
    void withoutArguments() {
        Run run = run();
        assertThat(run.exitCode()).isZero();
        assertThat(run.out()).contains("Usage: db-tool");
    }

    @Test
    void version() {
        Run run = run("--version");
        assertThat(run.exitCode()).isZero();
        assertThat(run.out()).startsWith("db-tool ").contains("built at ", "Java ").doesNotContain("unknown version");
    }

    @Test
    void unknownOption() {
        Run run = run("--no-such-option");
        assertThat(run.exitCode()).isEqualTo(2);
        assertThat(run.err()).contains("Unknown option: '--no-such-option'");
    }
}
