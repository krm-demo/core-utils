package org.krmdemo.badges.report;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The recordings of real builds in examples/th-tool/record (summary-gradle, summary-maven, summary-failed, made by
 * scripts/record-summary.sh) still show the summary as {@link ConsoleSummary} prints it today: its lines for the XML
 * of the recorded build (examples/cu-reports/recorded) are in the recording, colors and all, one after the other.
 * When the summary changes, this fails: run scripts/record-summary.sh again.
 */
class ConsoleSummaryRecordingTest {

    private static final Path ROOT = Path.of("..").toAbsolutePath().normalize();
    private static final Path RECORD = ROOT.resolve("examples/th-tool/record");
    private static final Path XML = ROOT.resolve("examples/cu-reports/recorded");

    /** Maven's prefix of a line, with or without its colors */
    private static final String MAVEN_INFO = "^\\[(\u001b\\[[0-9;]*m)?INFO(\u001b\\[[0-9;]*m)?\\] ";

    @ParameterizedTest
    @CsvSource({"summary-gradle, passed", "summary-maven, passed", "summary-failed, failed"})
    void theRecordingShowsTheSummaryOfToday(String name, String tests) throws IOException {
        Path cast = RECORD.resolve(name + ".cast");
        Assumptions.assumeTrue(Files.isRegularFile(cast), "no " + cast + " next to this module");
        List<String> lines = output(cast).lines().map(line -> line.replaceFirst(MAVEN_INFO, "")).toList();

        List<String> testLines = ConsoleSummary.tests(List.of(TestRun.read("test", XML.resolve(tests))),
            ConsoleSummary.Style.COLOR);
        List<String> coverageLines = ConsoleSummary.coverage(CoverageReport.read(XML.resolve("jacoco.xml")),
            ConsoleSummary.DEFAULT_FILES, ConsoleSummary.Style.COLOR);
        assertThat(testLines.getFirst()).startsWith("Tests: ");
        assertThat(coverageLines).hasSizeGreaterThan(2);
        assertThat(Collections.indexOfSubList(lines, testLines))
            .as("%s shows the tests as ConsoleSummary prints them today:%n%s", name, String.join("\n", testLines))
            .isNotNegative();
        assertThat(Collections.indexOfSubList(lines, coverageLines))
            .as("%s shows the coverage as ConsoleSummary prints it today:%n%s", name, String.join("\n", coverageLines))
            .isNotNegative();
    }

    /** @return what the recording printed: its "o" events, one after the other, \r\n as \n */
    static String output(Path cast) throws IOException {
        StringBuilder out = new StringBuilder();
        List<String> events = Files.readAllLines(cast, StandardCharsets.UTF_8);
        for (String event : events.subList(1, events.size())) {   // the first line is the header
            int kind = event.indexOf(", \"o\", \"");
            if (kind > 0) {
                out.append(unjson(event.substring(kind + 7, event.lastIndexOf('"') + 1)));
            }
        }
        return out.toString().replace("\r\n", "\n");
    }

    /** @return the string of a JSON string literal (with its quotes) */
    static String unjson(String literal) {
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i < literal.length() - 1; i++) {
            char c = literal.charAt(i);
            if (c != '\\') {
                sb.append(c);
                continue;
            }
            char e = literal.charAt(++i);
            switch (e) {
                case 'n' -> sb.append('\n');
                case 'r' -> sb.append('\r');
                case 't' -> sb.append('\t');
                case 'b' -> sb.append('\b');
                case 'f' -> sb.append('\f');
                case 'u' -> {
                    sb.append((char) Integer.parseInt(literal.substring(i + 1, i + 5), 16));
                    i += 4;
                }
                default -> sb.append(e);   // \" \\ \/
            }
        }
        return sb.toString();
    }
}
