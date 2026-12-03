package org.krmdemo.badges;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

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
}
