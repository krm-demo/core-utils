package org.krmdemo.examples;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

/**
 * The base of the examples of the Agent Skill {@code skills/core-utils}: what an example prints goes into a buffer
 * (the test checks it, {@link SkillDocs} writes it under the example), so the tests print nothing.
 * <p>
 * An example is the text between {@code // region <id>} and {@code // endregion} in a test method; it lives in the
 * package {@code org.krmdemo.examples}, outside {@code org.krmdemo.core}, so that every class it uses needs an import,
 * and the page shows exactly those imports.
 */
abstract class SkillExample {

    private final ByteArrayOutputStream buffer = new ByteArrayOutputStream();
    private PrintStream systemOut;

    @BeforeEach
    void captureOut() {
        systemOut = System.out;
        System.setOut(new PrintStream(buffer, true, StandardCharsets.UTF_8));
    }

    @AfterEach
    void restoreOut() {
        System.setOut(systemOut);
    }

    /** @return what the example printed so far, without the lines of a logger (the DEBUG logs of the tests) */
    String out() {
        return buffer.toString(StandardCharsets.UTF_8).lines()
            .filter(line -> !line.matches("\\d\\d:\\d\\d:\\d\\d\\.\\d{3} \\[.*"))
            .map(line -> line + "\n").collect(java.util.stream.Collectors.joining());
    }
}
