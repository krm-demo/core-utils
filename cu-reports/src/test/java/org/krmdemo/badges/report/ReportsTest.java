package org.krmdemo.badges.report;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.krmdemo.badges.Coverage.Counter;
import org.krmdemo.badges.report.TestRun.Status;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReportsTest {

    static final String OPEN_XML = """
        <?xml version='1.0' encoding='UTF-8'?>
        <e:events xmlns="https://schemas.opentest4j.org/reporting/core/0.2.0" xmlns:e="https://schemas.opentest4j.org/reporting/events/0.2.0" xmlns:git="https://schemas.opentest4j.org/reporting/git/0.2.0" xmlns:java="https://schemas.opentest4j.org/reporting/java/0.2.0" xmlns:junit="https://schemas.junit.org/open-test-reporting">
        <infrastructure><hostName>box</hostName><userName>someone</userName><operatingSystem>Linux</operatingSystem><java:javaVersion>25</java:javaVersion><git:branch>main</git:branch><git:commit>0123456789abcdef0123</git:commit></infrastructure>
        <e:started id="1" name="JUnit Jupiter" time="2026-12-09T10:00:00Z"><metadata><junit:type>CONTAINER</junit:type></metadata></e:started>
        <e:started id="2" name="CalcTest" parentId="1" time="2026-12-09T10:00:00.100Z"><metadata><junit:type>CONTAINER</junit:type></metadata><sources><java:classSource className="org.sample.CalcTest"/></sources><tags><tag>fast</tag></tags></e:started>
        <e:started id="3" name="adds()" parentId="2" time="2026-12-09T10:00:00.200Z"><metadata><junit:type>TEST</junit:type></metadata><sources><java:methodSource className="org.sample.CalcTest" methodName="adds"/></sources><tags><tag>fast</tag></tags></e:started>
        <e:reported id="3" time="2026-12-09T10:00:00.250Z"><attachments><file mediaType="image/svg+xml" path="files/2-picture--sum &amp; more.svg"/><file mediaType="text/plain; charset=UTF-8" path="files/1-java--Calc.java.txt"/></attachments></e:reported>
        <e:reported id="3" time="2026-12-09T10:00:00.260Z"><attachments><data><entry key="answer">42</entry></data></attachments></e:reported>
        <e:finished id="3" time="2026-12-09T10:00:00.300Z"><result status="SUCCESSFUL"/></e:finished>
        <e:started id="4" name="divides()" parentId="2" time="2026-12-09T10:00:00.300Z"><metadata><junit:type>TEST</junit:type></metadata><sources><java:methodSource className="org.sample.CalcTest" methodName="divides"/></sources></e:started>
        <e:finished id="4" time="2026-12-09T10:00:01.800Z"><result status="FAILED"><java:throwable type="org.opentest4j.AssertionFailedError"><![CDATA[expected: <2> but was: <3>
        \tat org.sample.CalcTest.divides(CalcTest.java:12)]]></java:throwable></result></e:finished>
        <e:started id="5" name="later()" parentId="2" time="2026-12-09T10:00:01.800Z"><metadata><junit:type>TEST</junit:type></metadata></e:started>
        <e:finished id="5" time="2026-12-09T10:00:01.800Z"><result status="SKIPPED"><reason>not yet</reason></result></e:finished>
        <e:finished id="2" time="2026-12-09T10:00:01.900Z"><result status="SUCCESSFUL"/></e:finished>
        <e:finished id="1" time="2026-12-09T10:00:02Z"><result status="SUCCESSFUL"/></e:finished>
        </e:events>
        """;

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

    Path openXml() throws IOException {
        Path xml = dir.resolve("results/test/open-test-report.xml");
        Files.createDirectories(xml.getParent().resolve("files"));
        Files.writeString(xml, OPEN_XML);
        Files.writeString(xml.getParent().resolve("files/2-picture--sum & more.svg"), "<svg/>");
        Files.writeString(xml.getParent().resolve("files/1-java--Calc.java.txt"), "int x = a < b;");
        return xml;
    }

    @Test
    void testRun_readsTheTreeTheResultsAndWhatTheTestsPublished() throws IOException {
        TestRun run = TestRun.read("test", openXml());
        assertThat(run.system()).containsEntry("system", "Linux").containsEntry("Java", "25")
            .containsEntry("branch", "main").doesNotContainValue("someone");
        assertThat(run.counts()).isEqualTo(new TestRun.Counts(1, 1, 1));
        assertThat(run.duration()).isEqualTo(Duration.ofSeconds(2));
        TestRun.Item cls = run.roots().getFirst().children().getFirst();
        assertThat(cls.className()).isEqualTo("org.sample.CalcTest");
        assertThat(cls.bad()).isTrue();
        assertThat(cls.children()).extracting(TestRun.Item::status)
            .containsExactly(Status.SUCCESSFUL, Status.FAILED, Status.SKIPPED);
        TestRun.Item adds = cls.children().getFirst();
        assertThat(adds.attachments()).hasSize(2);
        assertThat(adds.attachments().getFirst().image()).isTrue();
        assertThat(adds.entries()).containsEntry("answer", "42");
        assertThat(cls.children().get(1).reason()).startsWith("expected: <2> but was: <3>");
        assertThat(cls.children().get(1).duration()).isEqualTo(Duration.ofMillis(1500));
        assertThat(cls.children().get(2).reason()).isEqualTo("not yet");
    }

    @Test
    void testReportPage_noScriptFailuresOpen() throws IOException {
        Path xml = openXml();
        Path out = dir.resolve("report/index.html");
        Reports.main("tests", out.toString(), "calc tests", "test=" + xml, "missing=" + dir.resolve("none.xml"));
        String html = Files.readString(out, StandardCharsets.UTF_8);
        assertThat(html).startsWith("<!DOCTYPE html>").doesNotContain("<script").doesNotContain("someone")
            .contains("<title>calc tests</title>")
            .contains("✘ 3 tests: 1 passed, 1 failed, 1 skipped, in 2.0 s")
            .contains("<label for=\"cu-show-failed\">failed 1</label>")
            // the class with a failure is open, and is the target of {@cu.tested}
            .contains("<details class=\"cu-c bad has-skip\" open><summary>")
            .contains("<div class=\"cu-body\" id=\"c-org.sample.CalcTest\">")
            .contains("<span class=\"cu-tag\">fast</span>")
            .contains("<pre class=\"cu-trace bad\">expected: &lt;2&gt; but was: &lt;3&gt;")
            .contains("<pre class=\"cu-trace\">not yet</pre>")
            .contains("<b>answer</b> <pre>42</pre>")
            // the picture by a relative URL, the text inline
            .contains("<img src=\"../results/test/files/2-picture--sum%20%26%20more.svg\" alt=\"picture: sum &amp; more.svg\"")
            .contains("<summary>java: Calc.java</summary><pre>int x = a &lt; b;</pre>")
            .contains("commit <code>0123456789ab</code>");
        // the tag of the class is not repeated on its tests
        assertThat(html.split("<span class=\"cu-tag\">", -1)).hasSize(2);
        // one run: no table of runs
        assertThat(html).doesNotContain("class=\"cu-runs\"");
    }

    @Test
    void testReportPage_expandOpensEverything() throws IOException {
        TestRun run = TestRun.read("demoTest", openXml());
        String html = TestReportPage.html("demo", List.of(run, run), dir, true);
        assertThat(html).contains("<table class=\"cu-runs\">").contains("<a href=\"#run-demoTest\">demoTest</a>")
            .doesNotContain("<details class=\"cu-t ok\">");
        // one anchor per class, whatever the number of runs
        assertThat(html.split("id=\"c-org.sample.CalcTest\"", -1)).hasSize(2);
    }

    /**
     * Jenkins serves a page with {@code default-src 'none'; style-src 'self'}: no {@code <style>}, no
     * {@code style="…"}, no script; the styles are a file next to the page. One look: nothing follows the system's
     * dark setting.
     */
    @Test
    void bothPages_styledByAFileNextToThem_noInlineStyleNoScript() throws IOException {
        Path tests = dir.resolve("tests/index.html");
        Reports.main("tests", tests.toString(), "calc tests", "test=" + openXml());
        Path xml = Files.writeString(dir.resolve("jacoco.xml"), JACOCO_XML);
        Path src = Files.createDirectories(dir.resolve("src/org/sample"));
        Files.writeString(src.resolve("Calc.java"), CALC_JAVA);
        Path coverage = dir.resolve("coverage/index.html");
        Reports.main("coverage", coverage.toString(), "calc coverage", xml.toString(), dir.resolve("src").toString());
        for (Path page : List.of(tests, coverage)) {
            String html = Files.readString(page, StandardCharsets.UTF_8);
            assertThat(html).as(page.toString()).doesNotContainIgnoringCase("<style").doesNotContainIgnoringCase("<script")
                .doesNotContainPattern("(?i)<[^>]*\\sstyle\\s*=").doesNotContain("prefers-color-scheme")
                .contains("<svg class=\"cu-bar\"");
            String css = html.replaceFirst("(?s).*<link rel=\"stylesheet\" href=\"([^\"]+)\">.*", "$1");
            assertThat(css).isIn(TestReportPage.CSS_FILE, CoverageReportPage.CSS_FILE);
            assertThat(page.resolveSibling(css)).exists();
            assertThat(Files.readString(page.resolveSibling(css), StandardCharsets.UTF_8)).contains("color-scheme: only light")
                .doesNotContain("prefers-color-scheme").doesNotContain("dark");
        }
        assertThat(Files.readString(tests, StandardCharsets.UTF_8))
            .contains("<svg class=\"cu-bar\" width=\"100%\" height=\"8\" viewBox=\"0 0 3 1\" preserveAspectRatio=\"none\"")
            .contains("<rect class=\"ok\" x=\"0\" width=\"1\" height=\"1\" fill=\"#1a7f37\"/>"
                + "<rect class=\"bad\" x=\"1\" width=\"1\" height=\"1\" fill=\"#cf222e\"/>"
                + "<rect class=\"skip\" x=\"2\" width=\"1\" height=\"1\" fill=\"#8c959f\"/></svg>");
        assertThat(Files.readString(coverage, StandardCharsets.UTF_8))
            .contains("<title>9 of 13 covered</title><rect class=\"c\" x=\"0\" width=\"9\"");
        assertThat(TestReportPage.css()).isEqualTo(Files.readString(tests.resolveSibling(TestReportPage.CSS_FILE)));
        assertThat(CoverageReportPage.css()).isEqualTo(Files.readString(coverage.resolveSibling(CoverageReportPage.CSS_FILE)));
    }

    @Test
    void captionsAndDurations() {
        assertThat(TestReportPage.caption("3-picture-dark--parabola.svg")).isEqualTo("picture dark: parabola.svg");
        assertThat(TestReportPage.caption("1-template--src-parabola.svg.txt")).isEqualTo("template: src-parabola.svg");
        assertThat(TestReportPage.caption("1-java.txt")).isEqualTo("java.txt");
        assertThat(TestReportPage.duration(Duration.ofMillis(12))).isEqualTo("12 ms");
        assertThat(TestReportPage.duration(Duration.ofMillis(1250))).isEqualTo("1.3 s");
        assertThat(TestReportPage.duration(Duration.ofSeconds(125))).isEqualTo("2 min 5 s");
    }

    @Test
    void coverageReport_readsPackagesFilesMethodsAndLines() throws IOException {
        Path xml = Files.writeString(dir.resolve("jacoco.xml"), JACOCO_XML);
        CoverageReport report = CoverageReport.read(xml);
        assertThat(report.name()).isEqualTo("calc");
        assertThat(report.counters().count(Counter.BRANCH).orElseThrow().percent()).isEqualTo(75.0);
        CoverageReport.SourceFile calc = report.packages().getFirst().files().getFirst();
        assertThat(calc.path()).isEqualTo("org/sample/Calc.java");
        assertThat(calc.methods()).extracting(CoverageReport.Method::name).containsExactly("<init>", "div", "lambda$div$0");
        assertThat(calc.lines().get(3).state()).isEqualTo("fc");
        assertThat(calc.lines().get(5).state()).isEqualTo("pc");
        assertThat(calc.lines().get(5).branches()).isEqualTo("1 of 2 branches missed");
        assertThat(calc.lines().get(6).state()).isEqualTo("nc");
        assertThat(calc.lines().get(7).branches()).isEqualTo("all 2 branches covered");
    }

    @Test
    void coverageReportPage_everySourceInOnePage() throws IOException {
        Path xml = Files.writeString(dir.resolve("jacoco.xml"), JACOCO_XML);
        Path src = Files.createDirectories(dir.resolve("src/org/sample"));
        Files.writeString(src.resolve("Calc.java"), CALC_JAVA);
        Path out = dir.resolve("cov/index.html");
        Reports.main("coverage", out.toString(), "calc coverage", xml.toString(), dir.resolve("src").toString());
        String html = Files.readString(out, StandardCharsets.UTF_8);
        assertThat(html).startsWith("<!DOCTYPE html>").doesNotContain("<script")
            .contains("<div class=\"cu-pct\">75.0 %</div>")
            .contains("<a href=\"#p-org/sample\">org.sample</a>")
            .contains("<tr class=\"cu-complete\"><td><a href=\"#f-org/sample/Gone.java\">Gone.java</a>")
            .contains("<section class=\"cu-src\" id=\"f-org/sample/Calc.java\">")
            // what misses something, linked to its line; the constructor covered completely is not there
            .contains("Missing something: <a href=\"#f-org/sample/Calc.java-L5\">div</a>, "
                + "<a href=\"#f-org/sample/Calc.java-L9\">a lambda in div</a>")
            .contains("<span class=\"pc\" id=\"f-org/sample/Calc.java-L5\" data-br=\"1 of 2 branches missed\""
                + " title=\"1 of 2 branches missed\">    int div(int a, int b) {</span>")
            .contains("<span class=\"nc\" id=\"f-org/sample/Calc.java-L6\">        if (b == 0) {</span>")
            .contains("<span class=\"fc\" id=\"f-org/sample/Calc.java-L7\" data-br=\"\" title=\"all 2 branches covered\">")
            .contains("throw new ArithmeticException(&quot;a &lt; b &amp; more&quot;);")
            .contains("The source of this file was not found.");
    }

    /** what Maven Surefire writes, one file per class: the system properties, a failure, an error, a skip, output */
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

    /** what Gradle writes, also one file per class, without properties and with a time zone-less timestamp */
    static final String GRADLE_XML = """
        <?xml version="1.0" encoding="UTF-8"?>
        <testsuites><testsuite name="org.sample.WordsTest" tests="1" time="0.1" timestamp="2026-12-10T00:13:52.711Z">
          <testcase name="splits()" classname="org.sample.WordsTest" time="0.1"/>
          <system-out><![CDATA[]]></system-out>
        </testsuite><testsuite name="org.sample.WordsTest" timestamp="nonsense"><testcase name="joins()"/></testsuite></testsuites>
        """;

    @Test
    void testRun_readsJUnitXmlOfSurefireAndGradle() throws IOException {
        Path reports = Files.createDirectories(dir.resolve("target/surefire-reports"));
        Files.writeString(reports.resolve("TEST-org.sample.CalcTest.xml"), SUREFIRE_XML);
        Files.writeString(reports.resolve("TEST-org.sample.WordsTest.xml"), GRADLE_XML);
        Files.writeString(reports.resolve("org.sample.CalcTest.txt"), "not a TEST-*.xml file: left out");
        TestRun run = TestRun.read("test", reports);
        assertThat(run.dir()).isEqualTo(reports.toAbsolutePath());
        assertThat(run.system()).containsEntry("system", "Linux").containsEntry("Java", "25").doesNotContainValue("someone");
        assertThat(run.counts()).isEqualTo(new TestRun.Counts(3, 2, 1));
        TestRun.Item engine = run.roots().getFirst();
        assertThat(engine.name()).isEqualTo("JUnit");
        assertThat(engine.bad()).isTrue();
        assertThat(engine.children()).extracting(TestRun.Item::name).containsExactly("CalcTest", "WordsTest");
        TestRun.Item calc = engine.children().getFirst();
        assertThat(calc.className()).isEqualTo("org.sample.CalcTest");
        assertThat(calc.entries()).containsEntry("stderr", "a warning");
        assertThat(calc.children()).extracting(TestRun.Item::status)
            .containsExactly(Status.SUCCESSFUL, Status.FAILED, Status.FAILED, Status.SKIPPED);
        assertThat(calc.children().getFirst().entries()).containsEntry("stdout", "sum is 5");
        assertThat(calc.children().get(1).reason()).startsWith("org.opentest4j.AssertionFailedError: expected: <2>");
        assertThat(calc.children().get(1).duration()).isEqualTo(Duration.ofSeconds(1000));
        assertThat(calc.children().get(2).reason()).isEqualTo("boom");
        assertThat(calc.children().get(2).methodName()).isEqualTo("parses");
        assertThat(calc.children().get(3).reason()).isEqualTo("not yet");
        assertThat(calc.duration()).isEqualTo(Duration.ofMillis(2500));
        TestRun.Item words = engine.children().get(1);
        assertThat(words.status()).isEqualTo(Status.SUCCESSFUL);
        assertThat(words.children()).as("two suites of one class: one container").extracting(TestRun.Item::name)
            .containsExactly("splits()", "joins()");
        assertThat(words.entries()).as("empty output is left out").isEmpty();

        TestRun one = TestRun.read("one", reports.resolve("TEST-org.sample.CalcTest.xml"));
        assertThat(one.dir()).isEqualTo(reports.toAbsolutePath());
        assertThat(one.counts()).isEqualTo(new TestRun.Counts(1, 2, 1));
        assertThat(TestRun.read("none", Files.createDirectories(dir.resolve("empty"))).roots()).isEmpty();

        Path out = dir.resolve("report.html");
        Reports.main("tests", out.toString(), "calc", "test=" + reports);
        assertThat(Files.readString(out)).contains("✘ 6 tests: 3 passed, 2 failed, 1 skipped")
            .contains("<pre class=\"cu-trace bad\">boom</pre>").doesNotContain("someone");
    }

    @Test
    void wrongArguments() {
        assertThatThrownBy(() -> Reports.main("tests")).hasMessageStartingWith("usage: Reports");
        assertThatThrownBy(() -> Reports.main("pie", "x.html", "t")).hasMessage("unknown report: pie (tests or coverage)");
        assertThatThrownBy(() -> TestRun.read("x", Files.writeString(dir.resolve("bad.xml"), "not xml")))
            .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("not an XML file of test results");
    }
}
