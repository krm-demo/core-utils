package org.krmdemo.badges.maven;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The goals called as Maven calls them, with their parameters set: no Maven, no network. The test in a real Maven
 * build is {@link CuReportsMavenPluginTest}.
 */
class ReportsMojoTest {

    /** the JUnit XML of Surefire: a pass, a failure, an error, a skip */
    static final String SUREFIRE_XML = """
        <?xml version="1.0" encoding="UTF-8"?>
        <testsuite name="org.sample.CalcTest" time="2.5" tests="4" errors="1" skipped="1" failures="1" timestamp="2026-12-09T10:00:00">
          <properties><property name="os.name" value="Linux"/><property name="java.version" value="25"/><property name="user.name" value="someone"/></properties>
          <testcase name="adds" classname="org.sample.CalcTest" time="0.5"><system-out>sum is 5</system-out></testcase>
          <testcase name="divides" classname="org.sample.CalcTest" time="1,000.0"><failure message="expected: &lt;2&gt; but was: &lt;3&gt;" type="org.opentest4j.AssertionFailedError">org.opentest4j.AssertionFailedError: expected: &lt;2&gt; but was: &lt;3&gt;
            at org.sample.CalcTest.divides(CalcTest.java:12)</failure></testcase>
          <testcase name="parses(String)[1]" classname="org.sample.CalcTest" time="0.25"><error message="boom" type="java.lang.IllegalStateException"/></testcase>
          <testcase name="later" classname="org.sample.CalcTest" time="0"><skipped message="not yet"/></testcase>
          <system-err>a warning</system-err>
        </testsuite>
        """;

    /** JUnit's Open Test Reporting XML: a test that published a picture */
    static final String OPEN_XML = """
        <?xml version='1.0' encoding='UTF-8'?>
        <e:events xmlns="https://schemas.opentest4j.org/reporting/core/0.2.0" xmlns:e="https://schemas.opentest4j.org/reporting/events/0.2.0" xmlns:java="https://schemas.opentest4j.org/reporting/java/0.2.0" xmlns:junit="https://schemas.junit.org/open-test-reporting">
        <e:started id="1" name="JUnit Jupiter" time="2026-12-09T10:00:00Z"><metadata><junit:type>CONTAINER</junit:type></metadata></e:started>
        <e:started id="2" name="PlotTest" parentId="1" time="2026-12-09T10:00:00.100Z"><metadata><junit:type>CONTAINER</junit:type></metadata><sources><java:classSource className="org.sample.PlotTest"/></sources></e:started>
        <e:started id="3" name="draws()" parentId="2" time="2026-12-09T10:00:00.200Z"><metadata><junit:type>TEST</junit:type></metadata><sources><java:methodSource className="org.sample.PlotTest" methodName="draws"/></sources></e:started>
        <e:reported id="3" time="2026-12-09T10:00:00.250Z"><attachments><file mediaType="image/svg+xml" path="files/1-picture--plot.svg"/></attachments></e:reported>
        <e:finished id="3" time="2026-12-09T10:00:00.300Z"><result status="SUCCESSFUL"/></e:finished>
        <e:finished id="2" time="2026-12-09T10:00:00.400Z"><result status="SUCCESSFUL"/></e:finished>
        <e:finished id="1" time="2026-12-09T10:00:00.500Z"><result status="SUCCESSFUL"/></e:finished>
        </e:events>
        """;

    /** the XML report of JaCoCo for {@link #CALC_JAVA} */
    static final String JACOCO_XML = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?><!DOCTYPE report PUBLIC "-//JACOCO//DTD Report 1.1//EN" "report.dtd">
        <report name="calc">
          <package name="org/sample">
            <class name="org/sample/Calc" sourcefilename="Calc.java">
              <method name="&lt;init&gt;" desc="()V" line="3"><counter type="INSTRUCTION" missed="0" covered="3"/></method>
              <method name="div" desc="(II)I" line="5"><counter type="INSTRUCTION" missed="4" covered="6"/><counter type="BRANCH" missed="1" covered="1"/></method>
              <method name="lambda$div$0" desc="()V" line="9"><counter type="INSTRUCTION" missed="2" covered="0"/></method>
            </class>
            <class name="org/sample/Gone" sourcefilename="Gone.java">
              <method name="run" desc="()V" line="1"><counter type="INSTRUCTION" missed="0" covered="2"/></method>
            </class>
            <sourcefile name="Calc.java">
              <line nr="3" mi="0" ci="3" mb="0" cb="0"/>
              <line nr="5" mi="0" ci="4" mb="1" cb="1"/>
              <line nr="6" mi="4" ci="0" mb="0" cb="0"/>
              <line nr="7" mi="0" ci="2" mb="0" cb="2"/>
              <counter type="INSTRUCTION" missed="4" covered="9"/><counter type="BRANCH" missed="1" covered="3"/>
              <counter type="LINE" missed="1" covered="3"/>
            </sourcefile>
            <sourcefile name="Gone.java">
              <line nr="1" mi="0" ci="2" mb="0" cb="0"/>
              <counter type="INSTRUCTION" missed="0" covered="2"/><counter type="LINE" missed="0" covered="1"/>
            </sourcefile>
            <counter type="INSTRUCTION" missed="4" covered="11"/><counter type="LINE" missed="1" covered="4"/>
          </package>
          <counter type="INSTRUCTION" missed="4" covered="11"/><counter type="BRANCH" missed="1" covered="3"/>
          <counter type="LINE" missed="1" covered="4"/><counter type="METHOD" missed="1" covered="3"/>
          <counter type="CLASS" missed="0" covered="2"/>
        </report>
        """;

    /** the source of the report */
    static final String CALC_JAVA = """
        package org.sample;

        public class Calc {

            int div(int a, int b) {
                if (b == 0) {
                    throw new ArithmeticException("a < b & more");
                }
                return a / b;
            }
        }
        """;

    @TempDir
    Path dir;

    Path write(String path, String text) throws IOException {
        Path file = dir.resolve(path);
        Files.createDirectories(file.getParent());
        return Files.writeString(file, text, StandardCharsets.UTF_8);
    }

    TestsMojo tests() {
        TestsMojo mojo = new TestsMojo();
        mojo.surefireReports = dir.resolve("target/surefire-reports").toFile();
        mojo.failsafeReports = dir.resolve("target/failsafe-reports").toFile();
        mojo.openTestReports = dir.resolve("target/open-test-report").toFile();
        mojo.title = "calc tests";
        mojo.output = dir.resolve("target/reports/cu-tests/index.html").toFile();
        return mojo;
    }

    CoverageMojo coverage() {
        CoverageMojo mojo = new CoverageMojo();
        mojo.jacocoXml = dir.resolve("target/site/jacoco/jacoco.xml").toFile();
        mojo.sourceRoots = List.of(dir.resolve("src/main/java").toString());
        mojo.title = "calc coverage";
        mojo.output = dir.resolve("target/reports/cu-coverage/index.html").toFile();
        return mojo;
    }

    @Test
    void testsOfSurefireAndFailsafe() throws IOException {
        TestsMojo mojo = tests();
        mojo.execute();
        assertThat(mojo.output).as("no results: no page").doesNotExist();
        write("target/surefire-reports/TEST-org.sample.CalcTest.xml", SUREFIRE_XML);
        mojo.execute();
        assertThat(Files.readString(mojo.output.toPath())).startsWith("<!DOCTYPE html>").doesNotContain("<script")
            .contains("<title>calc tests</title>", "4 tests: 1 passed, 2 failed, 1 skipped").doesNotContain("integration-test");
        write("target/failsafe-reports/TEST-org.sample.CalcTest.xml", SUREFIRE_XML);
        mojo.expand = true;
        mojo.execute();
        assertThat(Files.readString(mojo.output.toPath())).contains("8 tests: 2 passed, 4 failed, 2 skipped")
            .contains("integration-test");
    }

    @Test
    void theOpenTestReportingXmlIsPreferred() throws IOException {
        write("target/surefire-reports/TEST-org.sample.CalcTest.xml", SUREFIRE_XML);
        write("target/open-test-report/test/open-test-report.xml", OPEN_XML);
        write("target/open-test-report/test/files/1-picture--plot.svg", "<svg/>");
        write("target/open-test-report/it/open-test-report.xml", OPEN_XML);
        TestsMojo mojo = tests();
        mojo.execute();
        String html = Files.readString(mojo.output.toPath());
        assertThat(html).contains("2 tests: 2 passed, 0 failed, 0 skipped")
            .contains("<img src=\"../../open-test-report/test/files/1-picture--plot.svg\"")
            .contains("<a href=\"#run-test\">test</a>", "<a href=\"#run-it\">it</a>").doesNotContain("CalcTest");
        assertThat(html.indexOf("#run-test")).isLessThan(html.indexOf("#run-it"));
        assertThat(mojo.output.toPath().resolveSibling("cu-tests.css")).exists();
        // a run with a page of its own, and the demo base
        mojo.runPages = java.util.Map.of("it", "../it/index.html");
        mojo.demoBase = "../../";
        mojo.execute();
        assertThat(Files.readString(mojo.output.toPath()))
            .contains("<a href=\"../it/index.html\">it</a> <span class=\"cu-meta\">its own page</span>")
            .contains("2 tests: 2 passed, 0 failed, 0 skipped");
        mojo.runPages = null;
        mojo.demoBase = null;
        // a file given directly
        mojo.openTestReports = dir.resolve("target/open-test-report/test/open-test-report.xml").toFile();
        mojo.execute();
        assertThat(Files.readString(mojo.output.toPath())).contains("1 test: 1 passed").doesNotContain("cu-runs");
    }

    @Test
    void theTagsAreButtons() throws IOException {
        // the class PlotTest tagged db and slow: every tag a button, or those that the build names, in its words
        write("target/open-test-report/test/open-test-report.xml", OPEN_XML.replace(
            "<java:classSource className=\"org.sample.PlotTest\"/></sources>",
            "<java:classSource className=\"org.sample.PlotTest\"/></sources><tags><tag>db</tag><tag>slow</tag></tags>"));
        TestsMojo mojo = tests();
        mojo.execute();
        assertThat(Files.readString(mojo.output.toPath()))
            .contains("title=\"the tests tagged db\">db 1</label>").contains("title=\"the tests tagged slow\">slow 1</label>");
        mojo.tagButtons = List.of("slow=Slow ones");
        mojo.execute();
        assertThat(Files.readString(mojo.output.toPath()))
            .contains("<label for=\"cu-show-t1\" class=\"cu-b-tag\" title=\"the tests tagged slow\">Slow ones 1</label>")
            .doesNotContain("the tests tagged db");
    }

    @Test
    void coverageWithTheSources() throws IOException {
        CoverageMojo mojo = coverage();
        mojo.execute();
        assertThat(mojo.output).as("no JaCoCo XML: no page").doesNotExist();
        write("target/site/jacoco/jacoco.xml", JACOCO_XML);
        write("src/main/java/org/sample/Calc.java", CALC_JAVA);
        mojo.execute();
        assertThat(Files.readString(mojo.output.toPath())).startsWith("<!DOCTYPE html>").doesNotContain("<script")
            .contains("<title>calc coverage</title>", "Calc.java");
    }

    /** the lines that a goal logs at the level info */
    static final class Captured extends org.apache.maven.plugin.logging.SystemStreamLog {
        final List<String> lines = new java.util.ArrayList<>();

        @Override
        public void info(CharSequence content) {
            lines.add(content.toString());
        }
    }

    @Test
    void theSummaryAboveTheLink() throws IOException {
        write("target/surefire-reports/TEST-org.sample.CalcTest.xml", SUREFIRE_XML);
        write("target/site/jacoco/jacoco.xml", JACOCO_XML);
        write("src/main/java/org/sample/Calc.java", CALC_JAVA);
        TestsMojo tests = tests();
        tests.interactive = false;                      // -B: plain text
        Captured log = new Captured();
        tests.setLog(log);
        tests.execute();
        assertThat(log.lines).hasSize(4);
        assertThat(log.lines.getFirst()).isEqualTo("Tests: 1 passed, 2 failed, 1 skipped (4 in 1 run)");
        assertThat(log.lines.get(1)).startsWith("  failed: test  CalcTest > ");
        assertThat(log.lines.getLast()).startsWith("The test report: file:");

        CoverageMojo coverage = coverage();
        coverage.styleColor = "always";                 // Maven's -Dstyle.color=always wins over -B
        coverage.interactive = false;
        log = new Captured();
        coverage.setLog(log);
        coverage.execute();
        assertThat(log.lines.getFirst()).startsWith("Coverage: \u001b[").contains(" of lines ");
        assertThat(log.lines.getLast()).startsWith("The coverage report: file:");

        tests.summary = false;
        coverage.summary = false;
        Captured quiet = new Captured();
        tests.setLog(quiet);
        coverage.setLog(quiet);
        tests.execute();
        coverage.execute();
        assertThat(quiet.lines).hasSize(2).allSatisfy(l -> assertThat(l).startsWith("The "));
    }

    @Test
    void theStyleInMaven() {
        java.util.Map<String, String> env = java.util.Map.of();
        assertThat(SummaryStyle.of("always", false, env, false)).isEqualTo(org.krmdemo.badges.report.ConsoleSummary.Style.COLOR);
        assertThat(SummaryStyle.of("never", true, env, true)).isEqualTo(org.krmdemo.badges.report.ConsoleSummary.Style.PLAIN);
        assertThat(SummaryStyle.of("auto", false, env, true)).as("-B").isEqualTo(org.krmdemo.badges.report.ConsoleSummary.Style.PLAIN);
        assertThat(SummaryStyle.of("auto", true, env, true)).isEqualTo(org.krmdemo.badges.report.ConsoleSummary.Style.COLOR);
        assertThat(SummaryStyle.of(null, true, java.util.Map.of("NO_COLOR", "1"), true))
            .isEqualTo(org.krmdemo.badges.report.ConsoleSummary.Style.PLAIN);
    }

    @Test
    void skip() throws IOException {
        write("target/surefire-reports/TEST-org.sample.CalcTest.xml", SUREFIRE_XML);
        write("target/site/jacoco/jacoco.xml", JACOCO_XML);
        TestsMojo tests = tests();
        tests.skip = true;
        tests.execute();
        CoverageMojo coverage = coverage();
        coverage.skip = true;
        coverage.execute();
        assertThat(new File[] {tests.output, coverage.output}).allSatisfy(f -> assertThat(f).doesNotExist());
    }
}
