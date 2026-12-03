package org.krmdemo.badges;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

class BadgesTest {

    @Test
    void shieldsUrl_escapesDashesUnderscoresAndSpaces() {
        assertThat(new Badge("a-b_c d", "<&>", "#123456").shieldsUrl())
            .isEqualTo("https://img.shields.io/badge/a--b__c_d-%3C%26%3E-123456");
        assertThat(Badges.version("core-utils", "21.30.2-SNAPSHOT").shieldsUrl())
            .isEqualTo("https://img.shields.io/badge/core--utils-21.30.2--SNAPSHOT-fe7d37");
    }

    @Test
    void markdownAndHtml_linkWhenThereIsALink() {
        Badge central = Badges.mavenCentral("io.github.krm-demo", "core-utils", "21.30.2");
        assertThat(central.markdown()).isEqualTo(
            "[![Maven Central: 21.30.2](https://img.shields.io/badge/Maven_Central-21.30.2-007ec6"
                + "?logo=apachemaven&logoColor=white)](https://central.sonatype.com/artifact/io.github.krm-demo/core-utils/21.30.2)");
        assertThat(new Badge("x", "y", "red").html())
            .isEqualTo("<img src=\"https://img.shields.io/badge/x-y-e05d44\" alt=\"x: y\">");
    }

    @Test
    void svg_isWellFormedAndEscaped() throws Exception {
        String svg = new Badge("a&b", "<c>", "blue").withLink("https://example.com/?a=1&b=2").svg();
        var doc = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(new ByteArrayInputStream(svg.getBytes(StandardCharsets.UTF_8)));
        assertThat(doc.getDocumentElement().getTagName()).isEqualTo("svg");
        assertThat(doc.getDocumentElement().getTextContent()).contains("a&b", "<c>");
        assertThat(svg).contains("fill=\"#007ec6\"", "href=\"https://example.com/?a=1&amp;b=2\"");
        assertThat(new Badge("", "only", "red").svg()).doesNotContain("only</text><text x=\"0");
    }

    @ParameterizedTest
    @CsvSource({"100,GOOD", "95,GOOD", "94.99,ACCEPTABLE", "90,ACCEPTABLE", "75,MEDIUM", "74.9,LOW", "0,LOW",
        "-1,UNKNOWN", "101,UNKNOWN", "NaN,UNKNOWN"})
    void coverageRanges(double percent, Coverage.Range range) {
        assertThat(Coverage.Range.of(percent)).isEqualTo(range);
    }

    @Test
    void coverage_fromJacocoXml(@TempDir Path dir) throws Exception {
        Path xml = Files.writeString(dir.resolve("jacoco.xml"), """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <!DOCTYPE report PUBLIC "-//JACOCO//DTD Report 1.1//EN" "report.dtd">
            <report name="core-utils">
              <package name="p"><counter type="LINE" missed="1" covered="1"/></package>
              <counter type="LINE" missed="36" covered="964"/>
              <counter type="BRANCH" missed="10" covered="90"/>
            </report>""");
        Coverage coverage = Coverage.fromJacocoXml(xml);
        assertThat(coverage.linePercent()).isEqualTo(96.4);
        assertThat(coverage.count(Coverage.Counter.BRANCH)).contains(new Coverage.Count(10, 90));
        assertThat(Badges.coverage(coverage).message()).isEqualTo("96.4%");
        assertThat(Badges.coverage(coverage).hexColor()).isEqualTo("#4c1");
    }

    @Test
    void tests_fromJunitXml(@TempDir Path dir) throws Exception {
        Files.writeString(dir.resolve("TEST-a.xml"), """
            <testsuite name="a">
              <testcase name="ok1"/><testcase name="ok2"/>
              <testcase name="bad"><failure message="x"/></testcase>
              <testcase name="skip"><skipped/></testcase>
            </testsuite>""");
        Files.writeString(dir.resolve("not-junit.xml"), "<other/>");
        TestSummary summary = TestSummary.fromJunitXml(dir);
        assertThat(summary).isEqualTo(new TestSummary(2, 1, 1));
        assertThat(Badges.tests(summary).message()).isEqualTo("1 failed, 2 passed, 1 skipped");
        assertThat(Badges.tests(new TestSummary(5, 0, 0)).color()).isEqualTo("brightgreen");
        assertThat(Badges.tests(TestSummary.fromJunitXml(dir.resolve("missing"))).message()).isEqualTo("no tests");
    }

    @Test
    void version_licenseAndLogo() {
        assertThat(Badges.version("core-utils", "21.30.2").color()).isEqualTo("blue");
        assertThat(Badges.version("core-utils", "21.30-SNAPSHOT").color()).isEqualTo("orange");
        assertThat(Badges.license("Apache-2.0").markdown())
            .isEqualTo("![license: Apache-2.0](https://img.shields.io/badge/license-Apache--2.0-007ec6)");
        assertThat(new Badge("java", "21", "blue").withLogo("openjdk").shieldsUrl()).endsWith("?logo=openjdk&logoColor=white");
    }

    @Test
    void withoutLabelOrLink() {
        Badge badge = new Badge(null, "only a message", "green");
        assertThat(badge.label()).isEmpty();
        assertThat(badge.markdown()).startsWith("![").doesNotStartWith("[![");
        assertThat(badge.html()).startsWith("<img ");
        assertThat(badge).hasToString(badge.markdown());
        assertThat(new Badge("x", "y", "red").withLink("https://example.com").html())
            .isEqualTo("<a href=\"https://example.com\"><img src=\"https://img.shields.io/badge/x-y-e05d44\" alt=\"x: y\"></a>");
    }

    @Test
    void svgDataUriAndTextWidths() {
        Badge badge = new Badge("ft()", "mwMW", "blue");
        assertThat(badge.svgDataUri()).startsWith("data:image/svg+xml;base64,");
        String svg = new String(java.util.Base64.getDecoder().decode(badge.svgDataUri().substring("data:image/svg+xml;base64,".length())),
            StandardCharsets.UTF_8);
        assertThat(svg).isEqualTo(badge.svg());
        // narrow, wide and medium letters take different widths: the same count of letters, different badges
        assertThat(new Badge("ffff", "x", "blue").svg()).isNotEqualTo(new Badge("mmmm", "x", "blue").svg());
        // digits and symbols like '#' have the width of capitals
        assertThat(new Badge("A#9", "x", "blue").svg()).isNotEqualTo(new Badge("aaa", "x", "blue").svg());
    }

    @Test
    void coverage_unknownAndBadReports(@TempDir Path dir) throws Exception {
        assertThat(Badges.coverage(new Coverage(java.util.Map.of())).message()).isEqualTo("unknown");
        assertThat(new Coverage.Count(0, 0).percent()).isNaN();
        assertThat(Coverage.Range.GOOD.from()).isEqualTo(95);
        assertThat(Coverage.Range.LOW.from()).isZero();
        assertThatExceptionOfType(java.io.UncheckedIOException.class)
            .isThrownBy(() -> Coverage.fromJacocoXml(dir.resolve("missing.xml")))
            .withMessageStartingWith("could not read the JaCoCo report");
        Path notXml = Files.writeString(dir.resolve("broken.xml"), "<report><counter");
        assertThatIllegalArgumentException().isThrownBy(() -> Coverage.fromJacocoXml(notXml))
            .withMessageStartingWith("not a JaCoCo XML report");
    }

    @Test
    void tests_errorsMalformedFilesAndSeveralDirs(@TempDir Path dir) throws Exception {
        Path a = Files.createDirectories(dir.resolve("a"));
        Path b = Files.createDirectories(dir.resolve("b"));
        Files.writeString(a.resolve("TEST-a.xml"), "<testsuite><testcase name=\"e\"><error/></testcase></testsuite>");
        Files.writeString(a.resolve("broken.xml"), "<testsuite><testcase");
        Files.writeString(b.resolve("TEST-b.xml"), "<testsuite><testcase name=\"ok\"/></testsuite>");
        assertThat(TestSummary.fromJunitXml(a)).isEqualTo(new TestSummary(0, 1, 0));
        assertThat(TestSummary.fromJunitXml(java.util.List.of(a, b))).isEqualTo(new TestSummary(1, 1, 0));
        assertThat(new TestSummary(1, 2, 3).plus(new TestSummary(10, 20, 30))).isEqualTo(new TestSummary(11, 22, 33));
    }

    @Test
    @DisabledOnOs(OS.WINDOWS)  // POSIX permissions
    void tests_unreadableDirectory(@TempDir Path dir) throws Exception {
        Path locked = Files.createDirectories(dir.resolve("locked"));
        Files.setPosixFilePermissions(locked, PosixFilePermissions.fromString("---------"));
        try {
            assumeFalse(Files.isReadable(locked), "running as a user who can read anything (root)");
            assertThatExceptionOfType(java.io.UncheckedIOException.class)
                .isThrownBy(() -> TestSummary.fromJunitXml(locked))
                .withMessageStartingWith("could not read test results in");
        } finally {
            Files.setPosixFilePermissions(locked, PosixFilePermissions.fromString("rwx------"));
        }
    }

    @Test
    void endpointJson_isShieldsEndpointFormat() {
        assertThat(new Badge("JUnit tests", "128 passed", "brightgreen").endpointJson())
            .isEqualTo("{\"schemaVersion\":1,\"label\":\"JUnit tests\",\"message\":\"128 passed\",\"color\":\"4c1\"}");
        assertThat(new Badge("a\"b\\c", "tab\there", "red").withLogo("openjdk").endpointJson())
            .isEqualTo("{\"schemaVersion\":1,\"label\":\"a\\\"b\\\\c\",\"message\":\"tab\\u0009here\",\"color\":\"e05d44\","
                + "\"namedLogo\":\"openjdk\"}");
    }

    @Test
    void badgeEndpoints_writeTestsAndCoverage(@TempDir Path dir) throws Exception {
        Path junit = Files.createDirectories(dir.resolve("test-results"));
        Files.writeString(junit.resolve("TEST-a.xml"), "<testsuite><testcase name=\"a\"/><testcase name=\"b\"/></testsuite>");
        Path jacoco = Files.writeString(dir.resolve("jacoco.xml"),
            "<report name=\"r\"><counter type=\"LINE\" missed=\"0\" covered=\"10\"/></report>");
        BadgeEndpoints.main(dir.resolve("badges").toString(), junit.toString(), jacoco.toString());
        assertThat(dir.resolve("badges/tests.json")).hasContent(
            "{\"schemaVersion\":1,\"label\":\"JUnit tests\",\"message\":\"2 passed\",\"color\":\"4c1\"}");
        assertThat(dir.resolve("badges/coverage.json")).hasContent(
            "{\"schemaVersion\":1,\"label\":\"JaCoCo coverage\",\"message\":\"100.0%\",\"color\":\"4c1\"}");

        BadgeEndpoints.write(dir.resolve("none"), dir.resolve("no-tests"), dir.resolve("no-jacoco.xml"));
        assertThat(dir.resolve("none/tests.json")).content().contains("\"message\":\"no tests\"");
        assertThat(dir.resolve("none/coverage.json")).content().contains("\"message\":\"unknown\"");
    }

    @Test
    void badgeEndpoints_errors(@TempDir Path dir) throws Exception {
        assertThatIllegalArgumentException().isThrownBy(() -> BadgeEndpoints.main("only-one"))
            .withMessageStartingWith("usage: BadgeEndpoints");
        Path aFile = Files.writeString(dir.resolve("a-file"), "not a directory");
        assertThatExceptionOfType(java.io.UncheckedIOException.class)
            .isThrownBy(() -> BadgeEndpoints.write(aFile.resolve("badges"), dir, dir.resolve("none.xml")))
            .withMessageStartingWith("could not write the badges into");
        var ctor = BadgeEndpoints.class.getDeclaredConstructor();
        ctor.setAccessible(true);
        assertThatExceptionOfType(java.lang.reflect.InvocationTargetException.class).isThrownBy(ctor::newInstance)
            .withCauseInstanceOf(UnsupportedOperationException.class);
    }
}
