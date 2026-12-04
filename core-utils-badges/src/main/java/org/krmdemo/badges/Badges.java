package org.krmdemo.badges;

import java.util.Locale;

/**
 * Ready-made badges for a project: version, Maven Central, tests, coverage, license.
 * {@snippet :
 * Coverage coverage = Coverage.fromJacocoXml(Path.of("build/reports/jacoco/test/jacocoTestReport.xml"));
 * TestSummary tests = TestSummary.fromJunitXml(Path.of("build/test-results/test"));
 *
 * Badges.coverage(coverage).svg();                          // 96.4% in green
 * Badges.tests(tests).markdown();                           // ![tests: 128 passed](https://img.shields.io/...)
 * Badges.mavenCentral("io.github.krm-demo", "core-utils", "21.30.2").html();
 * }
 */
public final class Badges {

    private Badges() {
    }

    /**
     * @param label   the text on the left, like the name of the artifact
     * @param version a version; {@code -SNAPSHOT} versions are orange, others blue
     * @return a version badge
     */
    public static Badge version(String label, String version) {
        return new Badge(label, version, version.endsWith("-SNAPSHOT") ? "orange" : "blue");
    }

    /**
     * @param groupId    Maven group
     * @param artifactId Maven artifact
     * @param version    the version
     * @return a badge that leads to that version on Maven Central
     */
    public static Badge mavenCentral(String groupId, String artifactId, String version) {
        return new Badge("Maven Central", version, "blue", "apachemaven",
            "https://central.sonatype.com/artifact/" + groupId + "/" + artifactId + "/" + version);
    }

    /**
     * @param tests the totals of a test run
     * @return "128 passed" in green, "2 failed, 126 passed" in red, "no tests" in grey
     */
    public static Badge tests(TestSummary tests) {
        if (tests.total() == 0) {
            return new Badge("tests", "no tests", "lightgrey");
        }
        String skipped = tests.skipped() > 0 ? ", " + tests.skipped() + " skipped" : "";
        if (tests.failed() > 0) {
            return new Badge("tests", tests.failed() + " failed, " + tests.passed() + " passed" + skipped, "red");
        }
        return new Badge("tests", tests.passed() + " passed" + skipped, "brightgreen");
    }

    /**
     * @param coverage the coverage of a project
     * @return line coverage in percent, colored by its {@link Coverage.Range}
     */
    public static Badge coverage(Coverage coverage) {
        double percent = coverage.linePercent();
        Coverage.Range range = Coverage.Range.of(percent);
        String message = range == Coverage.Range.UNKNOWN ? "unknown" : String.format(Locale.ROOT, "%.1f%%", percent);
        return new Badge("coverage", message, range.color());
    }

    /**
     * @param spdxId a license identifier, like {@code Apache-2.0} or {@code MIT}
     * @return a license badge
     */
    public static Badge license(String spdxId) {
        return new Badge("license", spdxId, "blue");
    }
}
