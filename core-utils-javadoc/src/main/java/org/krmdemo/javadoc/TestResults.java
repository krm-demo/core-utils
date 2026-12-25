package org.krmdemo.javadoc;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

/**
 * Results of JUnit tests read from the XML reports that Gradle, Maven Surefire and Ant write
 * ({@code TEST-<class>.xml} with {@code <testsuite>} and {@code <testcase>} elements).
 * <p>
 * A reader of its own, not {@code org.krmdemo.badges.report.TestRun} of cu-reports: the taglets run on the
 * {@code -tagletpath} of javadoc, which lists every jar by hand, and this one needs only the names and results of the
 * test cases (for {@code {@cu.tested}}), not the tree, the times or the attachments. A second jar on that path for 100 lines
 * is not worth it.
 */
final class TestResults {

    /** one test case */
    record Case(String className, String name, boolean failed, boolean skipped) {
    }

    /** the cases of one test class */
    record Suite(String className, List<Case> cases) {

        long passed() {
            return cases.stream().filter(c -> !c.failed() && !c.skipped()).count();
        }

        long failed() {
            return cases.stream().filter(Case::failed).count();
        }

        long skipped() {
            return cases.stream().filter(Case::skipped).count();
        }

        /**
         * @param word part of a test name (like the name of the method under test)
         * @return the cases whose names contain that word, ignoring case
         */
        Suite matching(String word) {
            String lower = word.toLowerCase(Locale.ROOT);
            return new Suite(className, cases.stream()
                .filter(c -> c.name().toLowerCase(Locale.ROOT).contains(lower))
                .toList());
        }
    }

    private static final Map<Path, Map<String, Suite>> CACHE = new ConcurrentHashMap<>();

    private TestResults() {
    }

    /**
     * @param dir a directory with XML reports (searched recursively)
     * @return the suites by the fully qualified name of their test class
     */
    static Map<String, Suite> load(Path dir) {
        return CACHE.computeIfAbsent(dir.toAbsolutePath().normalize(), TestResults::read);
    }

    private static Map<String, Suite> read(Path dir) {
        Map<String, List<Case>> byClass = new ConcurrentHashMap<>();
        if (!Files.isDirectory(dir)) {
            return Map.of();
        }
        try (Stream<Path> files = Files.walk(dir)) {
            files.filter(f -> f.getFileName().toString().endsWith(".xml")).forEach(file -> {
                try {
                    DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
                    factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
                    Document doc = factory.newDocumentBuilder().parse(file.toFile());
                    NodeList cases = doc.getElementsByTagName("testcase");
                    for (int i = 0; i < cases.getLength(); i++) {
                        Element tc = (Element) cases.item(i);
                        String className = tc.getAttribute("classname");
                        boolean failed = tc.getElementsByTagName("failure").getLength() > 0
                            || tc.getElementsByTagName("error").getLength() > 0;
                        boolean skipped = tc.getElementsByTagName("skipped").getLength() > 0;
                        byClass.computeIfAbsent(className, k -> new ArrayList<>())
                            .add(new Case(className, tc.getAttribute("name"), failed, skipped));
                    }
                } catch (Exception ex) {
                    // not a JUnit report - ignore it
                }
            });
        } catch (IOException ioEx) {
            return Map.of();
        }
        Map<String, Suite> suites = new ConcurrentHashMap<>();
        byClass.forEach((name, cases) -> suites.put(name, new Suite(name, List.copyOf(cases))));
        return suites;
    }
}
