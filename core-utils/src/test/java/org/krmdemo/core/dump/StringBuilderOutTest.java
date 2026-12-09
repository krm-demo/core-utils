package org.krmdemo.core.dump;

import org.apache.commons.io.output.StringBuilderWriter;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A unit-test to verify the abilities of {@link StringBuilderOut}
 * and components of <a href="https://commons.apache.org/proper/commons-io/">Apache Commons IO</a>,
 * which are used in its implementation.
 */
public class StringBuilderOutTest {

    @Test
    void testStringWriter() throws IOException {
        StringWriter sw = new StringWriter();
        sw.append("1. the first line.").append(System.lineSeparator());
        sw.append("2. the second line.").append(System.lineSeparator());
        assertThat(sw.toString()).isEqualToNormalizingNewlines("""
            1. the first line.
            2. the second line.
            """);
        sw.flush();
        sw.close();
        sw.append("la-la-la");
        assertThat(sw.toString()).isEqualToNormalizingNewlines("""
            1. the first line.
            2. the second line.
            la-la-la""");
    }

    @Test
    void testStringBuilderWriter() throws IOException {
        @SuppressWarnings("resource") StringBuilderWriter sbw = new StringBuilderWriter();
        sbw.append("1. the first line.").append(System.lineSeparator());
        sbw.append("2. the second line.").append(System.lineSeparator());
        assertThat(sbw.toString()).isEqualToNormalizingNewlines("""
            1. the first line.
            2. the second line.
            """);
        sbw.getBuilder().setLength(0);
        sbw.append("3. the third line.").append(System.lineSeparator());
        sbw.append("4. the fourth line.").append(System.lineSeparator());
        assertThat(sbw.toString()).isEqualToNormalizingNewlines("""
            3. the third line.
            4. the fourth line.
            """);
    }

    @Test
    void testPrintWriter() {
        StringBuilderWriter sbw = new StringBuilderWriter();
        PrintWriter pw = new PrintWriter(sbw);
        int count = 0;
        pw.printf("%d. the first line.%n", ++count);
        pw.printf("%d. the second line.%n", ++count);
        assertThat(sbw.toString()).isEqualToNormalizingNewlines("""
            1. the first line.
            2. the second line.
            """);

        sbw.getBuilder().setLength(0);
        pw.println("la-la-la");
        assertThat(sbw.toString()).isEqualToNormalizingNewlines("""
            la-la-la
            """);

        sbw.getBuilder().setLength(0);
        pw.printf("%d. the third line.%n", ++count);
        pw.printf("%d. the fourth line.%n", ++count);
        assertThat(sbw.toString())
            .startsWith("3.")
            .contains("the third");

        System.out.println();
    }

}
