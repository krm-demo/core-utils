package org.krmdemo.badges.report;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Any JUnit tag can be a button (#288): the report shows the tags that the tests have, each with its number, next to
 * all, demo and regular; a build can choose the tags, their order and their words. No script: radio buttons and CSS,
 * checked here in the HTML and in headless Chrome (what each button shows, {@code index.html#demo}, and the pictures
 * of the demo tests shown without a click while they are shown).
 */
class TestReportTagsTest {

    /** a run with layers: two db tests (one slow as well), a web test, a demo test that is web too, a regular one */
    static final String TAGGED_XML = """
        <?xml version='1.0' encoding='UTF-8'?>
        <e:events xmlns="https://schemas.opentest4j.org/reporting/core/0.2.0" xmlns:e="https://schemas.opentest4j.org/reporting/events/0.2.0" xmlns:java="https://schemas.opentest4j.org/reporting/java/0.2.0" xmlns:junit="https://schemas.junit.org/open-test-reporting">
        <e:started id="1" name="JUnit Jupiter" time="2026-12-30T10:00:00Z"><metadata><junit:type>CONTAINER</junit:type></metadata></e:started>
        <e:started id="2" name="StoreTest" parentId="1" time="2026-12-30T10:00:00Z"><metadata><junit:type>CONTAINER</junit:type></metadata><sources><java:classSource className="org.sample.StoreTest"/></sources><tags><tag>db</tag></tags></e:started>
        <e:started id="3" name="saves()" parentId="2" time="2026-12-30T10:00:00Z"><metadata><junit:type>TEST</junit:type></metadata><sources><java:methodSource className="org.sample.StoreTest" methodName="saves"/></sources><tags><tag>db</tag></tags></e:started>
        <e:finished id="3" time="2026-12-30T10:00:00.1Z"><result status="SUCCESSFUL"/></e:finished>
        <e:started id="4" name="migratesAll()" parentId="2" time="2026-12-30T10:00:00.1Z"><metadata><junit:type>TEST</junit:type></metadata><sources><java:methodSource className="org.sample.StoreTest" methodName="migratesAll"/></sources><tags><tag>db</tag><tag>slow</tag></tags></e:started>
        <e:finished id="4" time="2026-12-30T10:00:02Z"><result status="SUCCESSFUL"/></e:finished>
        <e:finished id="2" time="2026-12-30T10:00:02Z"><result status="SUCCESSFUL"/></e:finished>
        <e:started id="5" name="PageTest" parentId="1" time="2026-12-30T10:00:02Z"><metadata><junit:type>CONTAINER</junit:type></metadata><sources><java:classSource className="org.sample.PageTest"/></sources><tags><tag>web</tag></tags></e:started>
        <e:started id="6" name="rendersMenu()" parentId="5" time="2026-12-30T10:00:02Z"><metadata><junit:type>TEST</junit:type></metadata><sources><java:methodSource className="org.sample.PageTest" methodName="rendersMenu"/></sources><tags><tag>web</tag></tags></e:started>
        <e:finished id="6" time="2026-12-30T10:00:02.1Z"><result status="SUCCESSFUL"/></e:finished>
        <e:started id="7" name="drawsLogo()" parentId="5" time="2026-12-30T10:00:02.1Z"><metadata><junit:type>TEST</junit:type></metadata><sources><java:methodSource className="org.sample.PageTest" methodName="drawsLogo"/></sources><tags><tag>web</tag><tag>demo</tag></tags></e:started>
        <e:reported id="7" time="2026-12-30T10:00:02.2Z"><attachments><file mediaType="image/svg+xml" path="files/1-picture--logo.svg"/></attachments></e:reported>
        <e:finished id="7" time="2026-12-30T10:00:02.3Z"><result status="SUCCESSFUL"/></e:finished>
        <e:finished id="5" time="2026-12-30T10:00:02.3Z"><result status="SUCCESSFUL"/></e:finished>
        <e:started id="8" name="MathTest" parentId="1" time="2026-12-30T10:00:02.3Z"><metadata><junit:type>CONTAINER</junit:type></metadata><sources><java:classSource className="org.sample.MathTest"/></sources></e:started>
        <e:started id="9" name="adds()" parentId="8" time="2026-12-30T10:00:02.3Z"><metadata><junit:type>TEST</junit:type></metadata><sources><java:methodSource className="org.sample.MathTest" methodName="adds"/></sources></e:started>
        <e:finished id="9" time="2026-12-30T10:00:02.4Z"><result status="SUCCESSFUL"/></e:finished>
        <e:finished id="8" time="2026-12-30T10:00:02.4Z"><result status="SUCCESSFUL"/></e:finished>
        <e:finished id="1" time="2026-12-30T10:00:02.5Z"><result status="SUCCESSFUL"/></e:finished>
        </e:events>
        """;

    static final String LOGO_SVG = "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"120\" height=\"60\" viewBox=\"0 0 120 60\">"
        + "<rect width=\"120\" height=\"60\" fill=\"#8250df\"/></svg>";

    /** what each button shows: the number of tests that can be seen, and of pictures that are drawn */
    private static final String VISIBLE = """
        (() => {
          // a test the filters leave: neither it nor a class around it is display: none (a closed class still holds it)
          const kept = e => { for (; e && e.tagName !== 'MAIN'; e = e.parentElement) if (getComputedStyle(e).display === 'none') return false; return true; };
          const tests = [...document.querySelectorAll('.cu-t')].filter(kept).length;
          // a picture that is drawn: checkVisibility() is false inside a closed <details> (unlike its cached boxes)
          const pics = [...document.querySelectorAll('.cu-files img')].filter(img => img.checkVisibility() && img.getBoundingClientRect().height > 0).length;
          return tests + ' tests, ' + pics + ' pictures';
        })()""";

    @TempDir
    Path dir;

    Path taggedXml() throws IOException {
        Path xml = dir.resolve("results/test/open-test-report.xml");
        Files.createDirectories(xml.getParent().resolve("files"));
        Files.writeString(xml, TAGGED_XML);
        Files.writeString(xml.getParent().resolve("files/1-picture--logo.svg"), LOGO_SVG);
        return xml;
    }

    @Test
    void everyTagIsAButton_theMostUsedFirst() throws IOException {
        Path out = dir.resolve("report/index.html");
        Reports.main("tests", out.toString(), "store tests", "test=" + taggedXml());
        String html = Files.readString(out, StandardCharsets.UTF_8);
        assertThat(html).doesNotContain("<script")
            .contains("<label for=\"cu-show-all\">all 5</label>")
            .contains("<label for=\"cu-show-demo\">demo 1</label><label for=\"cu-show-regular\">regular 4</label>"
                + "<label for=\"cu-show-t1\" class=\"cu-b-tag\" title=\"the tests tagged db\">db 2</label>"
                + "<label for=\"cu-show-t2\" class=\"cu-b-tag\" title=\"the tests tagged web\">web 2</label>"
                + "<label for=\"cu-show-t3\" class=\"cu-b-tag\" title=\"the tests tagged slow\">slow 1</label>")
            // a test with several tags is under each of them; "regular" is "not demo", whatever other tags it has
            .contains("<div class=\"cu-t ok regular t1 t3\">")
            .contains("<details class=\"cu-t ok demo pic t2\"><summary>")
            .contains("<div class=\"cu-t ok regular t2\">")
            .contains("<div class=\"cu-t ok regular\">")
            // a class has the classes of the tests in it
            .contains("<details class=\"cu-c ok has-regular has-t1 has-t3\"><summary>")
            .contains("<details class=\"cu-c ok has-demo has-pic has-regular has-t2\"><summary>")
            // index.html#demo shows the demo tests (no script: :target)
            .contains("<span id=\"demo\" class=\"cu-target\"></span>")
            // a layer tag is a plain small label; demo keeps its own mark
            .contains("<span class=\"cu-tag\">slow</span>")
            .doesNotContain("<span class=\"cu-tag\">demo</span>");
        assertThat(TestReportPage.css()).contains("#cu-show-t8:checked ~ main .cu-t:not(.t8)")
            .contains("::details-content").contains("#demo:target ~ #cu-show-all:checked ~ main .cu-t:not(.demo)");
    }

    @Test
    void theBuildChoosesTheTagsTheirOrderAndWords() throws IOException {
        Path out = dir.resolve("report/index.html");
        Reports.main("tests", out.toString(), "store tests", "--tag-buttons", "slow=Slow ones,db,demo=Showcase,nobody",
            "test=" + taggedXml());
        String html = Files.readString(out, StandardCharsets.UTF_8);
        assertThat(html)
            .contains("<label for=\"cu-show-demo\">Showcase 1</label><label for=\"cu-show-regular\">regular 4</label>"
                + "<label for=\"cu-show-t1\" class=\"cu-b-tag\" title=\"the tests tagged slow\">Slow ones 1</label>"
                + "<label for=\"cu-show-t2\" class=\"cu-b-tag\" title=\"the tests tagged db\">db 2</label><label for=\"cu-show-pics\">")
            .doesNotContain("cu-show-t3").doesNotContain(">nobody")
            .contains("<div class=\"cu-t ok regular t1 t2\">");
    }

    @Test
    void theButtonsShowWhatTheySay_inChrome() throws Exception {
        Optional<Path> chromePath = Chrome.find();
        Assumptions.assumeTrue(chromePath.isPresent(), "no Chrome on this machine (or CU_CHROME): the check is skipped");
        Path out = dir.resolve("report/index.html");
        Reports.main("tests", out.toString(), "store tests", "test=" + taggedXml());
        try (Chrome chrome = Chrome.start(chromePath.get())) {
            chrome.size(1280, 900);
            chrome.open(out.toUri().toString());
            chrome.settle();
            // closed: the list; the picture of the demo test is not drawn until its test is opened
            assertThat(chrome.eval(VISIBLE)).isEqualTo("5 tests, 0 pictures");
            for (String[] button : new String[][] {
                {"demo", "1 tests, 1 pictures"}, {"regular", "4 tests, 0 pictures"}, {"t1", "2 tests, 0 pictures"},
                {"t2", "2 tests, 0 pictures"}, {"t3", "1 tests, 0 pictures"}, {"all", "5 tests, 0 pictures"}}) {
                chrome.eval("document.querySelector('label[for=\"cu-show-" + button[0] + "\"]').click(), ''");
                chrome.settle();
                assertThat(chrome.eval(VISIBLE)).as("the button %s", button[0]).isEqualTo(button[1]);
            }
            // index.html#demo: the demo tests with their pictures, the button demo marked; another button wins
            chrome.open(out.toUri() + "#demo");
            chrome.settle();
            assertThat(chrome.eval(VISIBLE)).as("index.html#demo").isEqualTo("1 tests, 1 pictures");
            assertThat(chrome.eval("getComputedStyle(document.querySelector('label[for=\"cu-show-demo\"]')).backgroundColor"))
                .isEqualTo("rgb(31, 35, 40)");
            chrome.eval("document.querySelector('label[for=\"cu-show-t1\"]').click(), ''");
            chrome.settle();
            assertThat(chrome.eval(VISIBLE)).as("#demo, then the button db").isEqualTo("2 tests, 0 pictures");
        }
    }
}
