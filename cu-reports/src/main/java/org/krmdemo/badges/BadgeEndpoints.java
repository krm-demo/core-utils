package org.krmdemo.badges;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

/**
 * Writes the two badges of a build as <a href="https://shields.io/badges/endpoint-badge">shields.io endpoints</a>
 * (see {@link Badge#endpointJson()}): {@code tests.json} from the JUnit XML reports and {@code coverage.json}
 * from the JaCoCo XML report. Published next to the reports (on GitHub Pages, for instance), they let a README
 * show the numbers of the latest build:
 * <pre>
 * [![JUnit tests](https://img.shields.io/endpoint?url=https://.../badges/tests.json)](https://.../tests/index.html)
 * </pre>
 * Command line: {@code java org.krmdemo.badges.BadgeEndpoints <output dir> <JUnit XML dir> <JaCoCo XML file>}.
 */
public final class BadgeEndpoints {

    /** The label of the tests badge */
    public static final String TESTS_LABEL = "JUnit tests";

    /** The label of the coverage badge */
    public static final String COVERAGE_LABEL = "JaCoCo coverage";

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
     * @param args {@code <output dir> <JUnit XML dir> <JaCoCo XML file>}
     */
    public static void main(String... args) {
        if (args.length != 3) {
            throw new IllegalArgumentException("usage: BadgeEndpoints <output dir> <JUnit XML dir> <JaCoCo XML file>");
        }
        write(Path.of(args[0]), Path.of(args[1]), Path.of(args[2]));
    }

    private BadgeEndpoints() {
        throw new UnsupportedOperationException("Cannot instantiate utility-class " + getClass().getName());
    }
}
