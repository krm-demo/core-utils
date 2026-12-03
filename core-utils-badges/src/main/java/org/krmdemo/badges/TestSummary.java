package org.krmdemo.badges;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilderFactory;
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
     * @param dir a directory with JUnit XML reports (searched recursively), or one report file
     * @return the totals of all reports there
     */
    public static TestSummary fromJunitXml(Path dir) {
        if (!Files.exists(dir)) {
            return new TestSummary(0, 0, 0);
        }
        long passed = 0;
        long failed = 0;
        long skipped = 0;
        try (Stream<Path> files = Files.walk(dir)) {
            for (Path file : files.filter(f -> f.getFileName().toString().endsWith(".xml")).toList()) {
                Document doc;
                try {
                    DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
                    factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
                    doc = factory.newDocumentBuilder().parse(file.toFile());
                } catch (Exception notJunit) {
                    continue;
                }
                NodeList cases = doc.getElementsByTagName("testcase");
                for (int i = 0; i < cases.getLength(); i++) {
                    Element tc = (Element) cases.item(i);
                    if (tc.getElementsByTagName("failure").getLength() > 0
                        || tc.getElementsByTagName("error").getLength() > 0) {
                        failed++;
                    } else if (tc.getElementsByTagName("skipped").getLength() > 0) {
                        skipped++;
                    } else {
                        passed++;
                    }
                }
            }
        } catch (IOException ioEx) {
            throw new UncheckedIOException("could not read test results in " + dir, ioEx);
        }
        return new TestSummary(passed, failed, skipped);
    }
}
