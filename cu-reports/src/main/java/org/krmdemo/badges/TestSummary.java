package org.krmdemo.badges;

import org.krmdemo.badges.report.TestRun;
import org.krmdemo.badges.report.TestRun.Counts;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

/**
 * Totals of JUnit test results, read from the XML reports that Gradle, Maven Surefire/Failsafe and Ant write
 * ({@code TEST-*.xml} with {@code <testcase>} elements).
 *
 * @param passed  test cases that passed
 * @param failed  test cases that failed or ended with an error
 * @param skipped test cases that were skipped
 */
public record TestSummary(long passed, long failed, long skipped) {

    /**
     * @return all test cases
     */
    public long total() {
        return passed + failed + skipped;
    }

    /**
     * @param other another summary
     * @return the sum of both
     */
    public TestSummary plus(TestSummary other) {
        return new TestSummary(passed + other.passed, failed + other.failed, skipped + other.skipped);
    }

    /**
     * @param dirs directories with JUnit XML reports (searched recursively; missing ones are skipped)
     * @return the totals of all reports in them
     */
    public static TestSummary fromJunitXml(List<Path> dirs) {
        TestSummary sum = new TestSummary(0, 0, 0);
        for (Path dir : dirs) {
            sum = sum.plus(fromJunitXml(dir));
        }
        return sum;
    }

    /**
     * @param dir a directory with JUnit XML reports (searched recursively), or one report file; other files, XML or
     *            not, are left out
     * @return the totals of all reports there, counted by {@link TestRun} (the reader of the test report)
     */
    public static TestSummary fromJunitXml(Path dir) {
        if (!Files.exists(dir)) {
            return new TestSummary(0, 0, 0);
        }
        Counts counts = Counts.ZERO;
        try (Stream<Path> files = Files.walk(dir)) {
            for (Path file : files.filter(f -> f.getFileName().toString().endsWith(".xml") && Files.isRegularFile(f)).toList()) {
                counts = counts.plus(TestRun.junitXml("junit", file).map(TestRun::counts).orElse(Counts.ZERO));
            }
        } catch (IOException ioEx) {
            throw new UncheckedIOException("could not read test results in " + dir, ioEx);
        }
        return new TestSummary(counts.passed(), counts.failed(), counts.skipped());
    }
}
