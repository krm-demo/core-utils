package org.krmdemo.badges;

import org.krmdemo.badges.report.TestRun;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Writes the two badges of a build as <a href="https://shields.io/badges/endpoint-badge">shields.io endpoints</a>
 * (see {@link Badge#endpointJson()}): {@code tests.json} from the JUnit XML reports and {@code coverage.json}
 * from the JaCoCo XML report. Published next to the reports (on GitHub Pages, for instance), they let a README
 * show the numbers of the latest build:
 * <pre>
 * [![JUnit tests](https://img.shields.io/endpoint?url=https://.../badges/tests.json)](https://.../tests/index.html)
 * </pre>
 * With the Open Test Reporting XML of the runs, which has the tags, it writes {@code demo.json} too: the number of demo
 * tests ({@link TestRun#DEMO_TAG}), for a landing page or a badge.
 * <p>
 * Command line: {@code java org.krmdemo.badges.BadgeEndpoints <output dir> <JUnit XML dir> <JaCoCo XML file> [<Open
 * Test Reporting XML> ...]}; an Open Test Reporting XML is a file, or a directory searched for
 * {@code open-test-report*.xml} (the newest one of each directory).
 */
public final class BadgeEndpoints {

    /** The label of the tests badge */
    public static final String TESTS_LABEL = "JUnit tests";

    /** The label of the coverage badge */
    public static final String COVERAGE_LABEL = "JaCoCo coverage";

    /** The label of the badge of the demo tests */
    public static final String DEMO_LABEL = "demo tests";

    /**
     * @param outputDir where to write {@code tests.json} and {@code coverage.json} (created if missing)
     * @param junitXml a directory with JUnit XML reports (see {@link TestSummary#fromJunitXml(Path)})
     * @param jacocoXml a JaCoCo XML report; a missing report gives the "unknown" coverage badge
     */
    public static void write(Path outputDir, Path junitXml, Path jacocoXml) {
        Badge tests = Badges.tests(TestSummary.fromJunitXml(junitXml));
        Badge coverage = Badges.coverage(Files.exists(jacocoXml) ? Coverage.fromJacocoXml(jacocoXml) : new Coverage(Map.of()));
        try {
            Files.createDirectories(outputDir);
            Files.writeString(outputDir.resolve("tests.json"),
                new Badge(TESTS_LABEL, tests.message(), tests.color()).endpointJson() + "\n");
            Files.writeString(outputDir.resolve("coverage.json"),
                new Badge(COVERAGE_LABEL, coverage.message(), coverage.color()).endpointJson() + "\n");
        } catch (IOException ioEx) {
            throw new UncheckedIOException("could not write the badges into " + outputDir, ioEx);
        }
    }

    /**
     * Writes {@code demo.json}: the number of demo tests in these runs.
     *
     * @param outputDir where to write it (created if missing)
     * @param openXml   Open Test Reporting XML files, or directories searched for them (the newest
     *                  {@code open-test-report*.xml} of each directory); missing ones are left out
     * @return the number of demo tests
     */
    public static long writeDemo(Path outputDir, List<Path> openXml) {
        long demo = 0;
        for (Path xml : openXmlFiles(openXml)) {
            demo += TestRun.read(xml.getParent().getFileName().toString(), xml).demoTests();
        }
        try {
            Files.createDirectories(outputDir);
            Files.writeString(outputDir.resolve("demo.json"),
                new Badge(DEMO_LABEL, String.valueOf(demo), demo > 0 ? "#8250df" : "lightgrey").endpointJson() + "\n");
        } catch (IOException ioEx) {
            throw new UncheckedIOException("could not write the badge of the demo tests into " + outputDir, ioEx);
        }
        return demo;
    }

    private static List<Path> openXmlFiles(List<Path> paths) {
        List<Path> files = new ArrayList<>();
        for (Path path : paths) {
            if (Files.isRegularFile(path)) {
                files.add(path);
            } else if (Files.isDirectory(path)) {
                try (Stream<Path> dirs = Files.walk(path)) {
                    for (Path dir : dirs.filter(Files::isDirectory).sorted().toList()) {
                        TestRun.openXml(dir).ifPresent(files::add);
                    }
                } catch (IOException ioEx) {
                    throw new UncheckedIOException("could not read " + path, ioEx);
                }
            }
        }
        return files;
    }

    /**
     * @param args {@code <output dir> <JUnit XML dir> <JaCoCo XML file> [<Open Test Reporting XML> ...]}
     */
    public static void main(String... args) {
        if (args.length < 3) {
            throw new IllegalArgumentException(
                "usage: BadgeEndpoints <output dir> <JUnit XML dir> <JaCoCo XML file> [<Open Test Reporting XML> ...]");
        }
        write(Path.of(args[0]), Path.of(args[1]), Path.of(args[2]));
        if (args.length > 3) {
            writeDemo(Path.of(args[0]), java.util.Arrays.stream(args, 3, args.length).map(Path::of).toList());
        }
    }

    private BadgeEndpoints() {
        throw new UnsupportedOperationException("Cannot instantiate utility-class " + getClass().getName());
    }
}
