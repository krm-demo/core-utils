package org.krmdemo.badges.report;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestReporter;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.krmdemo.badges.report.CoverageReportPageTest.PNG;
import static org.krmdemo.badges.report.CoverageReportPageTest.WIDTHS;

/**
 * The layout of the test report in Chrome (#252): the marks of pictures, demo pages and demo tests, the buttons (of
 * tags too, #288) and the legend, with long names and deep nesting, at the widths of the coverage report: closed, all
 * open, the pictures, and index.html#demo (the demo tests with their pictures, one page with every run of th-tool). Without Chrome it is
 * skipped and says so.
 */
class TestReportPageLayoutTest {

    static final String LONG_PKG = "org.example." + "longpackagename".repeat(4);
    static final String LONG_CLASS = "VeryLong".repeat(10) + "Test";
    static final String LONG_METHOD = "aMethodNameWithoutAnySpaceThatGoesOnAndOn".repeat(3) + "()";

    @TempDir
    Path dir;

    @Test
    @Tag("demo")
    @DisplayName("the test report fits any width: long names, deep nesting, every mark, the buttons and the legend")
    void layout_hardCases(TestReporter reporter) throws IOException {
        Path chrome = chromeOrSkip();
        Path xml = hardXml();
        Path page = dir.resolve("report/index.html");
        TestReportPage.write("hard cases of the test report", List.of(TestRun.read("test", xml)), page,
            new TestReportPage.Options(false, "../../", Map.of()));
        String html = Files.readString(page);
        assertThat(html).contains("cu-show-pics").contains("cu-show-pages").contains("cu-show-demo").contains("cu-legend")
            .contains("cu-show-regular").contains("a-long-tag-name-without-spaces 12</label>");
        assertThat(checkLayout(chrome, page, "tests-hard", reporter)).isEmpty();
    }

    /** The same check on the real test reports of core-utils and th-tool, when they were built. */
    @Test
    @Tag("demo")
    @DisplayName("the test reports of core-utils and th-tool fit any width")
    void layout_realPages(TestReporter reporter) {
        Path chrome = chromeOrSkip();
        Map<String, TestRun> runs = new LinkedHashMap<>();
        for (String run : List.of("core-utils/build/test-results/open-xml/test", "th-tool/build/test-results/open-xml/test",
            "th-tool/build/test-results/open-xml/demoTest")) {
            Path xml = Path.of("..", run, "open-test-report.xml");
            String name = run.replaceAll("^([^/]+)/.*/([^/]+)$", "$1-$2");
            try {
                if (Files.isRegularFile(xml)) {
                    runs.put(name, TestRun.read(name, xml));
                }
            } catch (IllegalArgumentException notYet) {
                // a parallel build is still writing it (CI builds the modules at the same time): not a page to check
                reporter.publishEntry("skipped", name + ": " + notYet.getMessage());
            }
        }
        Assumptions.assumeFalse(runs.isEmpty(), "the test results of core-utils and th-tool are not built (or not "
            + "complete yet): the check of the real pages is skipped (scripts/site-local.sh builds them)");
        List<String> problems = new ArrayList<>();
        runs.forEach((name, run) -> {
            Path page = dir.resolve(name + "/index.html");   // the pictures are linked from it by relative paths
            TestReportPage.write(name, List.of(run), page, new TestReportPage.Options(false, "../../", Map.of()));
            problems.addAll(checkLayout(chrome, page, name, reporter));
        });
        // th-tool as on the site (#288): its tests and its demo tests on one page
        List<TestRun> thTool = runs.entrySet().stream().filter(e -> e.getKey().startsWith("th-tool-")).map(Map.Entry::getValue).toList();
        if (thTool.size() > 1) {
            Path page = dir.resolve("th-tool/index.html");
            TestReportPage.write("th-tool tests", thTool, page, new TestReportPage.Options(false, "../../", Map.of()));
            problems.addAll(checkLayout(chrome, page, "th-tool-one-page", reporter));
        }
        assertThat(problems).isEmpty();
    }

    private static Path chromeOrSkip() {
        Optional<Path> chrome = Chrome.find();
        Assumptions.assumeTrue(chrome.isPresent(), "no Chrome on this machine (or CU_CHROME): the layout check is skipped");
        return chrome.get();
    }

    /** what the check measures: a list of problems, one per line, empty when the layout holds */
    static final String MEASURE = """
        (() => {
          const out = [];
          const W = window.innerWidth;
          const shown = e => { const r = e.getBoundingClientRect(); return r.width > 0 && r.height > 0; };
          const name = e => { const n = e.closest('.cu-t, .cu-c'); const t = n && n.querySelector('.cu-name');
            return (t ? t.textContent : e.className).slice(0, 60); };
          if (document.documentElement.scrollWidth > W + 1) {
            out.push('the page is ' + document.documentElement.scrollWidth + ' px wide in a window of ' + W);
          }
          const main = document.querySelector('main').getBoundingClientRect();
          for (const box of document.querySelectorAll('main, .cu-show, .cu-legend, summary, div.cu-t')) {
            if (shown(box) && box.scrollWidth > box.clientWidth + 1) {
              out.push((box.tagName === 'SUMMARY' || box.matches('div.cu-t') ? 'a row' : box.className)
                + ' is wider than its place: ' + box.scrollWidth + ' > ' + box.clientWidth + ' in ' + name(box));
            }
          }
          for (const m of document.querySelectorAll('.cu-pics, .cu-page, .cu-demo, .cu-clip, .cu-warn, .cu-show label')) {
            if (!shown(m)) continue;
            const r = m.getBoundingClientRect();
            if (r.left < main.left - 0.5 || r.right > main.right + 0.5) out.push('a mark is outside the page: "'
              + m.textContent.trim() + '" in ' + name(m));
            if (m.scrollWidth > m.clientWidth + 1) out.push('a mark is cut: "' + m.textContent.trim() + '" in ' + name(m));
            if (m.getClientRects().length > 1) out.push('a mark breaks in two lines: "' + m.textContent.trim() + '" in ' + name(m));
          }
          return out.join('\\n');
        })()
        """;

    /** @return the problems of the page at every width, closed, all open and filtered; the pictures go to the report */
    static List<String> checkLayout(Path chromePath, Path page, String label, TestReporter reporter) {
        List<String> problems = new ArrayList<>();
        String url = page.toUri().toString();
        try (Chrome chrome = Chrome.start(chromePath)) {
            for (int width : WIDTHS) {
                chrome.size(width, width < 900 ? 780 : 900);
                Map<String, Runnable> states = new LinkedHashMap<>();
                states.put("closed", () -> chrome.open(url));
                states.put("open", () -> {
                    chrome.open(url);
                    chrome.eval("document.querySelectorAll('details').forEach(d => d.open = true)");
                    chrome.settle();
                });
                states.put("pictures", () -> {
                    chrome.open(url);
                    chrome.eval("(document.getElementById('cu-show-pics') || {}).checked = true");
                    chrome.settle();
                });
                // index.html#demo (#288): the demo tests, their pictures shown without a click
                states.put("demo", () -> {
                    chrome.open("about:blank");   // a fresh page: only the fragment changing would keep the chosen button
                    chrome.open(url + "#demo");
                    chrome.settle();
                });
                states.forEach((state, show) -> {
                    show.run();
                    String found = chrome.eval(MEASURE);
                    if (!found.isEmpty()) {
                        for (String p : found.split("\n")) {
                            problems.add(label + " " + width + " px " + state + ": " + p);
                        }
                    }
                    byte[] png = chrome.screenshot();
                    reporter.publishFile(label + "-" + width + "-" + state + ".png", PNG, f -> Files.write(f, png));
                });
            }
        }
        return problems;
    }

    /** a made-up Open Test Reporting XML, harder than any real one */
    Path hardXml() throws IOException {
        Path xml = dir.resolve("results/test/open-test-report.xml");
        Path files = Files.createDirectories(xml.getParent().resolve("files"));
        Files.writeString(files.resolve("1-picture--wide.svg"),
            "<svg xmlns='http://www.w3.org/2000/svg' width='3000' height='40'><rect width='3000' height='40' fill='#ccc'/></svg>");
        Files.writeString(files.resolve("2-picture--tall.svg"),
            "<svg xmlns='http://www.w3.org/2000/svg' width='40' height='300'><rect width='40' height='300' fill='#aaa'/></svg>");
        Files.writeString(files.resolve("3-a-very-long-file-name-" + "x".repeat(120) + ".svg"),
            "<svg xmlns='http://www.w3.org/2000/svg' width='200' height='100'/>");
        Files.writeString(files.resolve("notes.txt"), "a line " + "without-spaces-".repeat(40));
        StringBuilder sb = new StringBuilder("""
            <?xml version='1.0' encoding='UTF-8'?>
            <e:events xmlns="https://schemas.opentest4j.org/reporting/core/0.2.0" xmlns:e="https://schemas.opentest4j.org/reporting/events/0.2.0" xmlns:java="https://schemas.opentest4j.org/reporting/java/0.2.0" xmlns:junit="https://schemas.junit.org/open-test-reporting">
            <e:started id="1" name="JUnit Jupiter" time="2026-12-09T10:00:00Z"><metadata><junit:type>CONTAINER</junit:type></metadata></e:started>
            """);
        int[] id = {1};
        String cls = LONG_PKG + "." + LONG_CLASS;
        // a class with every kind of test
        int c = container(sb, id, 1, LONG_CLASS, cls, false);
        test(sb, id, c, "demo" + LONG_METHOD, cls, true, 3, "gallery/index.html#" + "a-long-anchor-".repeat(8), true);
        test(sb, id, c, "pictures" + LONG_METHOD, cls, false, 2, null, false);
        test(sb, id, c, "page" + LONG_METHOD, cls, false, 0, "https://example.org/" + "a/".repeat(40) + "index.html", false);
        test(sb, id, c, "notTagged with spaces and a page that stays text", cls, false, 1, "javascript:alert(1)", true);
        test(sb, id, c, "nothing()", cls, true, 0, null, false);
        finish(sb, c);
        // six levels of nested classes, each with a long name, the deepest with every mark
        int parent = 1;
        List<Integer> open = new ArrayList<>();
        for (int level = 1; level <= 6; level++) {
            parent = container(sb, id, parent, "Nested" + level + "VeryLongNestedClassName".repeat(3), cls + "$N" + level, level == 3);
            open.add(parent);
        }
        for (int i = 0; i < 12; i++) {
            test(sb, id, parent, "deep" + i + LONG_METHOD, cls, i % 2 == 0, i % 4, i % 3 == 0 ? "gallery/index.html" : null, false);
        }
        for (int i = open.size() - 1; i >= 0; i--) {
            finish(sb, open.get(i));
        }
        sb.append("<e:finished id=\"1\" time=\"2026-12-09T10:00:01Z\"><result status=\"SUCCESSFUL\"/></e:finished>\n</e:events>\n");
        Files.writeString(xml, sb);
        return xml;
    }

    private static int container(StringBuilder sb, int[] id, int parent, String name, String cls, boolean demo) {
        int me = ++id[0];
        sb.append("<e:started id=\"").append(me).append("\" name=\"").append(name).append("\" parentId=\"").append(parent)
            .append("\" time=\"2026-12-09T10:00:00Z\"><metadata><junit:type>CONTAINER</junit:type></metadata>")
            .append("<sources><java:classSource className=\"").append(cls).append("\"/></sources>")
            .append(demo ? "<tags><tag>demo</tag><tag>a-long-tag-name-without-spaces</tag></tags>" : "").append("</e:started>\n");
        return me;
    }

    private static void finish(StringBuilder sb, int me) {
        sb.append("<e:finished id=\"").append(me).append("\" time=\"2026-12-09T10:00:01Z\"><result status=\"SUCCESSFUL\"/></e:finished>\n");
    }

    private static void test(StringBuilder sb, int[] id, int parent, String name, String cls, boolean demo, int pictures,
                             String page, boolean text) {
        int me = ++id[0];
        sb.append("<e:started id=\"").append(me).append("\" name=\"").append(name).append("\" parentId=\"").append(parent)
            .append("\" time=\"2026-12-09T10:00:00Z\"><metadata><junit:type>TEST</junit:type></metadata>")
            .append(demo ? "<tags><tag>demo</tag><tag>slow</tag></tags>" : "").append("</e:started>\n");
        List<String> pics = List.of("1-picture--wide.svg", "2-picture--tall.svg", "3-a-very-long-file-name-" + "x".repeat(120) + ".svg");
        for (int i = 0; i < pictures; i++) {
            sb.append("<e:reported id=\"").append(me).append("\" time=\"2026-12-09T10:00:00Z\"><attachments><file mediaType=\"image/svg+xml\" path=\"files/")
                .append(pics.get(i % pics.size())).append("\"/></attachments></e:reported>\n");
        }
        if (text) {
            sb.append("<e:reported id=\"").append(me).append("\" time=\"2026-12-09T10:00:00Z\"><attachments><file mediaType=\"text/plain\" path=\"files/notes.txt\"/></attachments></e:reported>\n");
        }
        if (page != null) {
            sb.append("<e:reported id=\"").append(me).append("\" time=\"2026-12-09T10:00:00Z\"><attachments><data><entry key=\"demo page\">")
                .append(page).append("</entry></data></attachments></e:reported>\n");
        }
        sb.append("<e:finished id=\"").append(me).append("\" time=\"2026-12-09T10:00:00.5Z\"><result status=\"SUCCESSFUL\"/></e:finished>\n");
    }
}
