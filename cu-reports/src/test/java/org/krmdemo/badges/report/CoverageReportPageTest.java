package org.krmdemo.badges.report;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MediaType;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestReporter;
import org.junit.jupiter.api.io.TempDir;
import org.krmdemo.badges.Coverage.Count;
import org.krmdemo.badges.Coverage.Counter;
import org.krmdemo.badges.report.CoverageReport.Method;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.krmdemo.badges.report.ReportsTest.CALC_JAVA;
import static org.krmdemo.badges.report.ReportsTest.JACOCO_XML;

/**
 * The coverage report: what it reads, the tree and the sources of its page, the hard cases (long names, deep
 * folders, numbers that must not read wrong, files that are empty, huge or missing), and the layout in headless
 * Chrome at six widths, with pictures in the test report.
 */
class CoverageReportPageTest {

    static final MediaType PNG = MediaType.parse("image/png");

    /** the widths of the layout check: two phones, the border of the two panels, two desktops, a wide monitor */
    static final List<Integer> WIDTHS = List.of(360, 412, 900, 1280, 1920, 2560);

    @TempDir
    Path dir;

    @Test
    void coverageReport_readsPackagesFilesClassesMethodsAndLines() throws IOException {
        Path xml = Files.writeString(dir.resolve("jacoco.xml"), JACOCO_XML);
        CoverageReport report = CoverageReport.read(xml);
        assertThat(report.name()).isEqualTo("calc");
        assertThat(report.counters().count(Counter.BRANCH).orElseThrow().percent()).isEqualTo(75.0);
        CoverageReport.SourceFile calc = report.packages().getFirst().files().getFirst();
        assertThat(calc.path()).isEqualTo("org/sample/Calc.java");
        assertThat(calc.methods()).extracting(Method::name).containsExactly("<init>", "div", "lambda$div$0");
        assertThat(calc.classes()).extracting(CoverageReport.Cls::simpleName).containsExactly("Calc");
        assertThat(calc.lines().get(3).state()).isEqualTo("fc");
        assertThat(calc.lines().get(5).state()).isEqualTo("pc");
        assertThat(calc.lines().get(5).branches()).isEqualTo("1 of 2 branches missed");
        assertThat(calc.lines().get(6).state()).isEqualTo("nc");
        assertThat(calc.lines().get(7).branches()).isEqualTo("all 2 branches covered");
    }

    @Test
    void coverageReport_readsTheCountersOfEveryClass() throws IOException {
        CoverageReport report = CoverageReport.read(HardReport.write(dir));
        CoverageReport.SourceFile file = report.packages().stream().flatMap(p -> p.files().stream())
            .filter(f -> f.name().startsWith("VeryLong")).findFirst().orElseThrow();
        assertThat(file.classes()).extracting(CoverageReport.Cls::simpleName)
            .containsExactly(HardReport.LONG_CLASS, HardReport.LONG_CLASS + ".Inner.Deeper");
        // the lines of a class come from its own counter, not from its methods
        assertThat(file.classes().getFirst().counters().count(Counter.LINE)).contains(new Count(1, 40));
    }

    @Test
    void coverageReportPage_aTreeOnTheLeftTheSourceOnTheRight() throws IOException {
        Path xml = Files.writeString(dir.resolve("jacoco.xml"), JACOCO_XML);
        Path src = Files.createDirectories(dir.resolve("src/org/sample"));
        Files.writeString(src.resolve("Calc.java"), CALC_JAVA);
        Path out = dir.resolve("cov/index.html");
        Reports.main("coverage", out.toString(), "calc coverage", xml.toString(), dir.resolve("src").toString());
        String html = Files.readString(out, StandardCharsets.UTF_8);
        assertThat(html).startsWith("<!DOCTYPE html>").doesNotContain("<script").doesNotContain("<style")
            .doesNotContainPattern("(?i)<[^>]*\\sstyle\\s*=")
            .contains("<div class=\"cu-pct\">75.0 %</div>")
            // the top row is the module with the totals of the report, open
            .contains("<details class=\"cu-node cu-dir cu-root\" id=\"cu-all\" open><summary class=\"cu-row\">")
            // the folder keeps the address of its package; a file opens its source by its name
            .contains("<details class=\"cu-node cu-dir\" id=\"p-org/sample\">")
            .contains("<details class=\"cu-node cu-file\" id=\"t-org/sample/Calc.java\"><summary class=\"cu-row\">"
                + "<a href=\"#f-org/sample/Calc.java\" class=\"cu-name\" title=\"org/sample/Calc.java\">")
            .contains("<details class=\"cu-node cu-file cu-complete\" id=\"t-org/sample/Gone.java\">")
            // methods link to their first line, with the types of their parameters
            .contains("<a href=\"#f-org/sample/Calc.java-L5\" class=\"cu-name\" title=\"Calc · div(int, int) · line 5\">")
            .contains("<span class=\"cu-label-t\">a lambda in div</span>")
            .contains("<span class=\"cu-n cu-pc r-low\" title=\"6 of 10 covered\">60 %</span>")
            .contains("<span class=\"cu-n cu-pc r-medium\" title=\"3 of 4 covered\">75 %</span>")
            // the source, its header with the way back, its methods that miss something
            .contains("<section class=\"cu-src\" id=\"f-org/sample/Calc.java\">")
            .contains("<a class=\"cu-back\" href=\"#t-org/sample/Calc.java\">← tree</a>")
            .contains("Missing something: <a href=\"#f-org/sample/Calc.java-L5\">div</a>, "
                + "<a href=\"#f-org/sample/Calc.java-L9\">a lambda in div</a>")
            .contains("<span class=\"pc\" id=\"f-org/sample/Calc.java-L5\" data-br=\"1 of 2 branches missed\""
                + " title=\"1 of 2 branches missed\">    int div(int a, int b) {</span>")
            .contains("<span class=\"nc\" id=\"f-org/sample/Calc.java-L6\">        if (b == 0) {</span>")
            .contains("<span class=\"fc\" id=\"f-org/sample/Calc.java-L7\" data-br=\"\" title=\"all 2 branches covered\">")
            .contains("throw new ArithmeticException(&quot;a &lt; b &amp; more&quot;);")
            .contains("<svg class=\"cu-strip\" viewBox=\"0 0 1 11\"")
            .contains("The source of this file was not found.")
            // before the first click: the files that miss the most lines
            .contains("<h2>The file with the most missed lines</h2>")
            .contains("<li><a href=\"#f-org/sample/Calc.java\" title=\"org/sample/Calc.java\">Calc.java</a>");
        assertThat(Files.readString(out.resolveSibling(CoverageReportPage.CSS_FILE)))
            .startsWith(CoverageReportPage.css())
            .contains("main:has([id=\"f-org/sample/Calc.java\"]:target, [id=\"f-org/sample/Calc.java\"] :target) "
                + "[id=\"t-org/sample/Calc.java\"] > summary { background: var(--sel); }");
    }

    @Test
    void coverageReportPage_hardCases() throws IOException {
        Path xml = HardReport.write(dir);
        CoverageReport report = CoverageReport.read(xml);
        String html = CoverageReportPage.html("hard cases", report, List.of(dir.resolve("src")));
        String css = CoverageReportPage.css(report);
        String pkg = "org/example/" + HardReport.LONG_PKG;
        String file = pkg + "/" + HardReport.LONG_CLASS + ".java";
        // the totals of the page (a package of its own that misses nothing may say 100.0 % on the right)
        assertThat(html.substring(0, html.indexOf("</header>"))).doesNotContain("<div class=\"cu-pct\">100.0 %</div>");
        assertThat(html).doesNotContain("<script").doesNotContain("<style").doesNotContainPattern("(?i)<[^>]*\\sstyle\\s*=")
            // 99.96 % is never 100: the totals and the rows round down
            .contains("<div class=\"cu-pct\">99.9 %</div>")
            .contains("title=\"2499 of 2500 covered\">99 %</span>")
            .contains("title=\"1234567 of 1234567 covered\">100 %</span>")
            .contains("title=\"0 of 40 covered\">0 %</span>")
            .contains("<span class=\"cu-n cu-none\" title=\"no branches\">–</span>")
            // the constructor of 20 parameters, whole in its title
            .contains("<span class=\"cu-label-t\">" + HardReport.LONG_CLASS + "(String, int, long[], Map, "
                + "Map.Entry, boolean, double, char, byte, short, float, String[][], List, Optional, Path, "
                + "Duration, Instant, Locale, Object, " + HardReport.LONG_CLASS + ".Inner.Deeper)</span>")
            .contains("<span class=\"cu-label-t\">static {}</span>")
            .contains("<span class=\"cu-label-t\">a$b&amp;c()</span>")
            .contains("<span class=\"cu-label-t\">isDayOfMonthAndWeekTheSameAsPrev(int, int)</span>")
            // classes inside a file of several, nested types after a dot
            .contains("<span class=\"cu-label-t\">" + HardReport.LONG_CLASS + ".Inner.Deeper</span>")
            // a chain of folders without files in one row; the default package; a package without files
            .contains("<span class=\"cu-label-t\">org.example</span>")
            .contains("<span class=\"cu-label-t\">(the default package)</span>")
            .contains("id=\"p-org/example/nofiles\"")
            // the deepest folder: ten levels
            .contains("id=\"p-org/example/l3/l4/l5/l6/l7/l8/l9/l10\"")
            // tabs, letters outside ASCII, a line of 500 characters, an empty file, a missing one
            .contains("    tab()") .contains("Привет, 世界, café")
            .containsPattern("x{500}")
            .contains("<section class=\"cu-src\" id=\"f-" + pkg + "/Empty.java\">")
            .contains("<pre class=\"cu-code\"></pre>")
            .contains("The source of this file was not found.")
            // the missed blocks of the huge file link to the next one, the strip shows them all
            .contains("<a class=\"cu-next\" href=\"#f-" + pkg + "/Huge.java-L1200\" title=\"the next missed block, line 1200\">")
            .contains("<svg class=\"cu-strip\" viewBox=\"0 0 1 5000\"");
        assertThat(css).contains("[id=\"t-" + file + "\"] > summary").contains("[id=\"t-Main.java\"] > summary");
        assertThat(CoverageReportPage.params("(I[[Ljava/lang/String;Ljava/util/Map$Entry;)V"))
            .containsExactly("int", "String[][]", "Map.Entry");
    }

    /**
     * The layout of the hard cases: closed, every folder and file open, a source open, and "every source" with "all
     * folders", at 360, 412, 900, 1280, 1920 and 2560 pixels. The page is never wider than the window, no two cells
     * of a row overlap, only names are cut, never numbers; from 900 pixels the tree is no wider than its names need
     * (at most half the window) and the source takes the rest; the header lines up with the report. Without Chrome
     * it is skipped and says so.
     */
    @Test
    @Tag("demo")
    @DisplayName("the coverage report fits any width: long names, deep folders, wide numbers and lines")
    void layout_hardCases(TestReporter reporter) throws IOException {
        Path chrome = chromeOrSkip();
        Path page = dir.resolve("hard/index.html");
        CoverageReportPage.write("hard cases of the coverage report", CoverageReport.read(HardReport.write(dir)),
            List.of(dir.resolve("src")), page);
        String source = "#f-org/example/" + HardReport.LONG_PKG + "/" + HardReport.LONG_CLASS + ".java-L20";
        assertThat(checkLayout(chrome, page, source, "hard", reporter)).isEmpty();
    }

    /** The same check on the real pages of core-utils and th-tool, when their JaCoCo reports were built. */
    @Test
    @Tag("demo")
    @DisplayName("the coverage reports of core-utils and th-tool fit any width")
    void layout_realPages(TestReporter reporter) {
        Path chrome = chromeOrSkip();
        Map<String, Path> modules = new LinkedHashMap<>();
        for (String module : List.of("core-utils", "th-tool")) {
            Path xml = Path.of("..", module, "build/reports/jacoco/test/jacocoTestReport.xml");
            if (Files.isRegularFile(xml)) {
                modules.put(module, xml);
            }
        }
        Assumptions.assumeFalse(modules.isEmpty(), "the JaCoCo reports of core-utils and th-tool are not built: "
            + "the check of the real pages is skipped (scripts/site-local.sh builds them)");
        List<String> problems = new ArrayList<>();
        modules.forEach((module, xml) -> {
            CoverageReport report = CoverageReport.read(xml);
            Path page = dir.resolve(module + "/index.html");
            CoverageReportPage.write(module + " coverage", report, List.of(Path.of("..", module, "src/main/java")), page);
            // the source with the most lines, at its longest line
            String longest = report.packages().stream().flatMap(p -> p.files().stream())
                .max(java.util.Comparator.comparingInt(f -> f.lines().isEmpty() ? 0 : f.lines().lastKey()))
                .map(f -> "#f-" + f.path()).orElse("");
            problems.addAll(checkLayout(chrome, page, longest, module, reporter));
        });
        assertThat(problems).isEmpty();
    }

    private static Path chromeOrSkip() {
        Optional<Path> chrome = Chrome.find();
        Assumptions.assumeTrue(chrome.isPresent(), "no Chrome on this machine (or CU_CHROME): the layout check is skipped");
        return chrome.get();
    }

    /** what the check measures, in the page: a list of problems, one per line, empty when the layout holds */
    static final String MEASURE = """
        (() => {
          const out = [];
          const W = window.innerWidth;
          // inside a closed <details> Chrome still lays the rows out (content-visibility: hidden): checkVisibility tells
          const shown = e => { const r = e.getBoundingClientRect();
            return r.width > 0 && r.height > 0 && (!e.checkVisibility || e.checkVisibility()); };
          const name = e => (e.closest('[id]') || e).id || e.className;
          if (document.documentElement.scrollWidth > W + 1) {
            out.push('the page is ' + document.documentElement.scrollWidth + ' px wide in a window of ' + W);
          }
          for (const box of document.querySelectorAll('.cu-tree, .cu-panel, .cu-head, .cu-src-head')) {
            if (shown(box) && box.scrollWidth > box.clientWidth + 1) {
              out.push(box.className + ' scrolls sideways: ' + box.scrollWidth + ' > ' + box.clientWidth);
            }
          }
          for (const row of document.querySelectorAll('.cu-row')) {
            if (!shown(row)) continue;
            if (row.scrollWidth > row.clientWidth + 1) out.push('a row is wider than its place: ' + name(row));
            const cells = [...row.children].filter(shown).map(c => [c, c.getBoundingClientRect()]);
            for (let i = 1; i < cells.length; i++) {
              if (cells[i - 1][1].right > cells[i][1].left + 0.5) {
                out.push('cells overlap in ' + name(row) + ': ' + cells[i - 1][0].className + ' / ' + cells[i][0].className);
              }
            }
          }
          // a heading of the columns stays on one line, and its text keeps clear of the next one
          for (const th of document.querySelectorAll('.cu-th')) {
            if (!shown(th)) continue;
            const texts = [...th.children].filter(shown).map(c => {
              const r = document.createRange(); r.selectNodeContents(c); return [c.textContent, r.getClientRects()]; });
            for (let i = 0; i < texts.length; i++) {
              if (texts[i][1].length > 1) out.push('a heading takes two lines: ' + texts[i][0]);
              if (i > 0 && texts[i][1].length && texts[i - 1][1].length
                  && texts[i][1][0].left - texts[i - 1][1][0].right < 4) {
                out.push('two headings touch: ' + texts[i - 1][0] + ' / ' + texts[i][0] + ' ('
                  + Math.round(texts[i][1][0].left - texts[i - 1][1][0].right) + ' px apart; texts ' + Math.round(texts[i - 1][1][0].width)
                  + ' and ' + Math.round(texts[i][1][0].width) + ' px in cells of ' + th.children[i - 1].clientWidth + ' and ' + th.children[i].clientWidth + ')');
              }
            }
          }
          for (const n of document.querySelectorAll('.cu-c, .cu-n, .cu-pct, .cu-of')) {
            if (shown(n) && n.scrollWidth > n.clientWidth + 1) out.push('a number is cut: "' + n.textContent + '" in ' + name(n));
          }
          // from 900 px: the tree is no wider than its widest row needs (no gap between names and numbers),
          // at most half the window, and the source gets all the rest
          const tree = document.querySelector('.cu-tree'), panel = document.querySelector('.cu-panel');
          if (W >= 900 && tree && panel) {
            const t = tree.getBoundingClientRect(), p = panel.getBoundingClientRect();
            if (t.width > W / 2 + 1) out.push('the tree takes more than half the window: ' + Math.round(t.width));
            let spare = Infinity, widest = '';
            for (const row of tree.querySelectorAll('.cu-dir > .cu-row, .cu-file > .cu-row')) {   // these set the width
              if (!shown(row)) continue;
              const label = row.querySelector('.cu-label-t'), n = row.querySelector('.cu-c');
              if (!label || !n) continue;
              const gap = n.getBoundingClientRect().left - label.getBoundingClientRect().left - label.scrollWidth;
              if (gap < spare) {
                spare = gap;
                widest = label.textContent + ' (' + label.textContent.length + ' letters, '
                  + (label.scrollWidth / label.textContent.length).toFixed(2) + ' px each)';
              }
            }
            // the width is estimated from the letters, and fonts differ from system to system: 6 % or 48 px is fine
            // with "all folders" on, every row that sets the width is shown (closed folders leave room for theirs)
            const allOpen = document.getElementById('cu-all-open').checked;
            if (allOpen && t.width > 300 + 1 && spare > Math.max(48, t.width * 0.06)) {
              out.push('a gap of ' + Math.round(spare) + ' px between the widest name and its numbers: ' + widest + ', the tree ' + Math.round(t.width) + ' px, --cu-names ' + getComputedStyle(tree).getPropertyValue('--cu-names'));
            }
            const rep = document.querySelector('.cu-report');
            const end = rep.getBoundingClientRect().right - parseFloat(getComputedStyle(rep).paddingRight);
            if (end - p.right > 1 || p.left - t.right > 1) {
              out.push('the source does not take the rest of the width: it ends at ' + Math.round(p.right) + ' of ' + Math.round(end));
            }
          }
          // the right pane has its own compact header: one bar, not the boxes of the page
          for (const head of document.querySelectorAll('.cu-pane-head')) {
            if (!shown(head)) continue;
            if (head.querySelector('.cu-total')) out.push('the header of the right pane has the boxes of the page');
            const limit = W >= 900 ? 120 : 220;
            if (head.closest('.cu-pkgv') && head.getBoundingClientRect().height > limit) {
              out.push('the header of the package is not compact: ' + Math.round(head.getBoundingClientRect().height) + ' px high');
            }
          }
          // the krm-demo.org header (on GitHub Pages) has the side edges of the report
          const head = document.querySelector('.krm-head-row'), main = document.querySelector('.cu-report');
          if (head && main) {
            const edges = e => { const r = e.getBoundingClientRect(), s = getComputedStyle(e);
              return [r.left + parseFloat(s.paddingLeft), r.right - parseFloat(s.paddingRight)]; };
            const [hl, hr] = edges(head), [ml, mr] = edges(main);
            if (Math.abs(hl - ml) > 1 || Math.abs(hr - mr) > 1) {
              out.push('the header is not in line with the report: ' + [hl, hr, ml, mr].map(Math.round).join(' / '));
            }
          }
          return out.join('\\n');
        })()
        """;

    /** clicks a link of the page (a selector), as a person does, and remembers where the header was */
    static final String CLICK = """
        ((sel) => {
          const a = [...document.querySelectorAll(sel)].filter(e => e.checkVisibility()).pop();
          if (!a) return 'nothing to click: ' + sel;
          window.cuHeadTop = document.querySelector('.cu-head').getBoundingClientRect().top;
          a.dispatchEvent(new MouseEvent('click', {bubbles: true, cancelable: true, view: window}));
          return '';
        })('%s')
        """;

    /** after a click: the header stays where it was, the page did not scroll, and the target of the address is visible */
    static final String LANDED = """
        (() => {
          const out = [];
          const head = document.querySelector('.cu-head').getBoundingClientRect().top;
          const scrolled = document.scrollingElement.scrollTop;
          if (Math.abs(head - window.cuHeadTop) > 1 || scrolled > 0) {
            out.push('the page jumped: the header moved from ' + Math.round(window.cuHeadTop) + ' to ' + Math.round(head)
              + ' px, the page scrolled ' + Math.round(scrolled) + ' px');
          }
          const id = decodeURIComponent(location.hash.slice(1));
          let t = document.getElementById(id);
          if (!t) return out.concat('no element ' + id).join('\\n');
          if (t.classList.contains('cu-anchor')) t = t.parentElement;
          if (t.tagName === 'DETAILS') t = t.querySelector(':scope > summary');
          if (t.tagName === 'SECTION') t = t.querySelector(':scope > header') || t;
          const r = t.getBoundingClientRect();
          const x = r.left + Math.min(40, r.width / 2), y = r.top + Math.min(8, r.height / 2);
          const e = document.elementFromPoint(x, y);
          if (!e || !(t.contains(e) || e.contains(t))) {
            out.push(id + ' is not visible: at ' + Math.round(x) + ', ' + Math.round(y) + ' there is '
              + (e ? e.tagName + '.' + e.className : 'nothing'));
          }
          if (id.startsWith('p-')) {
            const view = document.getElementById('v-' + id.slice(2));
            if (!view || !view.checkVisibility()) out.push('the files of the package ' + id + ' are not on the right');
          }
          return out.join('\\n');
        })()
        """;

    /** the clicks of the layout check, one after another: what to click, and what it is */
    static final List<String[]> CLICKS = List.of(
        new String[] {"a file in the list of the ten", ".cu-worst a"},
        new String[] {"a missed method", ".cu-src:is(:target, :has(:target)) .cu-methods a"},
        new String[] {"a mark on the right edge", ".cu-src:is(:target, :has(:target)) .cu-strip a"},
        new String[] {"the package", ".cu-src:is(:target, :has(:target)) .cu-path a"},
        new String[] {"a file of the package on the right", ".cu-pkgv a.cu-name"},
        new String[] {"a file in the tree", ".cu-tree .cu-file > summary a.cu-name"},
        new String[] {"a package in the tree", ".cu-tree .cu-dir > summary a.cu-name"});

    /**
     * @return the problems of the page at every width and state; the pictures go to the test report
     */
    static List<String> checkLayout(Path chromePath, Path page, String sourceHash, String label, TestReporter reporter) {
        List<String> problems = new ArrayList<>();
        withKrmHead(page);
        String url = page.toUri().toString();
        try (Chrome chrome = Chrome.start(chromePath)) {
            for (int width : WIDTHS) {
                int height = width < 900 ? 780 : 900;
                chrome.size(width, height);
                Map<String, Runnable> states = new LinkedHashMap<>();
                states.put("closed", () -> chrome.open(url));
                states.put("open", () -> {
                    chrome.open(url);
                    chrome.eval("document.querySelectorAll('details').forEach(d => d.open = true)");
                    chrome.settle();
                });
                states.put("source", () -> chrome.open(url + sourceHash));
                // the package of that source, on the right
                states.put("package", () -> chrome.open(url + "#p-" + sourceHash.substring(3, sourceHash.lastIndexOf('/'))));
                states.put("every", () -> {     // "every source" and "all folders" on
                    chrome.open(url);
                    chrome.eval("(document.getElementById('cu-every-source').checked = true,"
                        + " document.getElementById('cu-all-open').checked = true, '')");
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
                if (width >= 1920) {
                    chrome.open(url);
                    for (String[] click : CLICKS) {
                        if (click[0].startsWith("a file in the tree")) {
                            chrome.eval("(document.querySelectorAll('.cu-tree details').forEach(d => d.open = true), '')");
                            chrome.settle();
                        }
                        String found = chrome.eval(CLICK.formatted(click[1]));
                        chrome.settle();
                        if (found.isEmpty()) {
                            found = chrome.eval(LANDED);
                        }
                        if (!found.isEmpty()) {
                            for (String p : found.split("\n")) {
                                problems.add(label + " " + width + " px, a click on " + click[0] + ": " + p);
                            }
                        }
                        byte[] png = chrome.screenshot();
                        String name = label + "-" + width + "-click-" + click[0].replace(' ', '-') + ".png";
                        reporter.publishFile(name, PNG, f -> Files.write(f, png));
                    }
                }
            }
        }
        return problems;
    }

    /** the header of krm-demo.org as GitHub Pages adds it (AddKrmHead): the kit's stylesheet and its row */
    private static void withKrmHead(Path page) {
        Path css = Path.of("..", "site", "kit", "v1", "head.css").toAbsolutePath().normalize();
        if (!Files.isRegularFile(css)) {
            return;
        }
        try {
            String html = Files.readString(page);
            Files.writeString(page, html.replaceFirst("<body>\n", "<body>\n<link rel=\"stylesheet\" href=\""
                + css.toUri() + "\">\n<header class=\"krm-head\"><div class=\"krm-head-row\"><span class=\"krm-brand\">"
                + "core-utils</span><span class=\"krm-aside\">29 Dec 2026</span></div></header>\n"));
        } catch (IOException ex) {
            throw new java.io.UncheckedIOException(ex);
        }
    }

    /** a small made-up JaCoCo report with sources, harder than any real one */
    static final class HardReport {

        static final String LONG_PKG = "longpackagename".repeat(4);
        static final String LONG_CLASS = "VeryLong".repeat(10);

        private final StringBuilder xml = new StringBuilder();
        private final Map<Counter, long[]> reportSums = new LinkedHashMap<>();
        private Map<Counter, long[]> pkgSums;
        private final Path src;

        private HardReport(Path src) {
            this.src = src;
        }

        static Path write(Path dir) throws IOException {
            HardReport r = new HardReport(dir.resolve("src"));
            r.build();
            return Files.writeString(dir.resolve("hard-jacoco.xml"), r.xml.toString(), StandardCharsets.UTF_8);
        }

        private void build() throws IOException {
            xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<report name=\"hard cases\">\n");
            String pkg = "org/example/" + LONG_PKG;
            String deeper = "Lorg/example/" + LONG_PKG + "/" + LONG_CLASS + "$Inner$Deeper;";
            String cls = pkg + "/" + LONG_CLASS;
            String ctor = "(Ljava/lang/String;I[JLjava/util/Map;Ljava/util/Map$Entry;ZDCBSF[[Ljava/lang/String;"
                + "Ljava/util/List;Ljava/util/Optional;Ljava/nio/file/Path;Ljava/time/Duration;Ljava/time/Instant;"
                + "Ljava/util/Locale;Ljava/lang/Object;" + deeper + ")V";
            StringBuilder longSrc = new StringBuilder("package org.example." + LONG_PKG + ";\n\n");
            longSrc.append("public class ").append(LONG_CLASS).append(" {\n");
            for (int i = 4; i <= 60; i++) {
                longSrc.append(switch (i) {
                    case 10 -> "\ttab();\n";
                    case 12 -> "    String s = \"Привет, 世界, café\";\n";
                    case 14 -> "    String wide = \"" + "x".repeat(500) + "\";\n";
                    default -> "    line" + i + "();\n";
                });
            }
            longSrc.append("}\n");
            pkg(pkg);
            klass(cls, LONG_CLASS + ".java", new long[][] {{1, 2000}, {1, 9}, {1, 40}, {0, 4}, {0, 1}},
                method("<init>", ctor, 5, 0, 1000),
                method("<clinit>", "()V", 4, 0, 10),
                method("lambda$run$0", "()V", 20, 1, 9),
                method("a$b&c", "()V", 25, 0, 30),
                method("isDayOfMonthAndWeekTheSameAsPrev", "(II)I", 30, 0, 50));
            klass(cls + "$Inner$Deeper", LONG_CLASS + ".java", new long[][] {{0, 499}, {0, 0}, {0, 9}, {0, 1}, {0, 1}},
                method("<init>", "()V", 50, 0, 499));
            sourceFile(pkg, LONG_CLASS + ".java", longSrc.toString(), new long[][] {{1, 2499}, {1, 9}, {1, 49}, {0, 5}, {0, 2}},
                lines(4, 60, 20));
            klass(pkg + "/Zero", "Zero.java", new long[][] {{40, 0}, {0, 0}, {4, 0}, {1, 0}, {1, 0}}, method("zero", "()V", 3, 40, 0));
            sourceFile(pkg, "Zero.java", "class Zero {\n  void zero() {\n    a();\n    b();\n  }\n}\n",
                new long[][] {{40, 0}, {0, 0}, {4, 0}, {1, 0}, {1, 0}}, lines(2, 5, 2, 3, 4, 5));
            klass(pkg + "/Full", "Full.java", new long[][] {{0, 1234567}, {0, 9999}, {0, 999999}, {0, 1}, {0, 1}},
                method("full", "()V", 2, 0, 1234567));
            sourceFile(pkg, "Full.java", "class Full {\n  void full() {}\n}\n",
                new long[][] {{0, 1234567}, {0, 9999}, {0, 999999}, {0, 1}, {0, 1}}, lines(2, 2));
            xml.append("<class name=\"").append(pkg).append("/NoCounters\" sourcefilename=\"NoCounters.java\">")
                .append("<method name=\"none\" desc=\"()V\" line=\"1\"/></class>\n")
                .append("<sourcefile name=\"NoCounters.java\"></sourcefile>\n");
            Files.writeString(Files.createDirectories(src.resolve(pkg)).resolve("NoCounters.java"), "class NoCounters {}\n");
            sourceFile(pkg, "Empty.java", "", new long[][] {{0, 0}, {0, 0}, {0, 0}, {0, 0}, {0, 0}}, lines(0, 0));
            sourceFile(pkg, "Missing.java", null, new long[][] {{3, 3}, {0, 0}, {1, 1}, {1, 1}, {0, 1}}, lines(0, 0));
            StringBuilder huge = new StringBuilder();
            for (int i = 1; i <= 5000; i++) {
                huge.append("    call").append(i).append("();\n");
            }
            klass(pkg + "/Huge", "Huge.java", new long[][] {{30, 4970}, {0, 0}, {30, 4970}, {3, 97}, {0, 1}},
                method("huge", "()V", 1, 30, 4970));
            sourceFile(pkg, "Huge.java", huge.toString(), new long[][] {{30, 4970}, {0, 0}, {30, 4970}, {3, 97}, {0, 1}},
                lines(1, 5000, 100, 101, 102, 1200, 1201, 4999, 5000));
            endPkg(pkg);

            // ten levels deep, a file on every level from the third
            String path = "org/example";
            for (int level = 3; level <= 10; level++) {
                path += "/l" + level;
                pkg(path);
                String name = "Level" + level;
                klass(path + "/" + name, name + ".java", new long[][] {{1, 9}, {1, 1}, {1, 3}, {0, 1}, {0, 1}},
                    method("isDayOfMonthAndWeekTheSameAsPrev", "(II)I", 2, 1, 9));
                sourceFile(path, name + ".java", "class " + name + " {\n  int isDayOfMonthAndWeekTheSameAsPrev(int a, int b) {"
                    + " return a; }\n}\n", new long[][] {{1, 9}, {1, 1}, {1, 3}, {0, 1}, {0, 1}}, lines(2, 2, 2));
                endPkg(path);
            }
            // a package without files, and the default package
            pkg("org/example/nofiles");
            klass("org/example/nofiles/Generated", "", new long[][] {{2, 2}, {0, 0}, {1, 1}, {1, 1}, {0, 1}},
                method("run", "()V", 0, 2, 2));
            endPkg("org/example/nofiles");
            pkg("");
            klass("Main", "Main.java", new long[][] {{0, 5}, {0, 0}, {0, 2}, {0, 1}, {0, 1}}, method("main", "([Ljava/lang/String;)V", 2, 0, 5));
            sourceFile("", "Main.java", "class Main {\n  public static void main(String[] args) {}\n}\n",
                new long[][] {{0, 5}, {0, 0}, {0, 2}, {0, 1}, {0, 1}}, lines(2, 2));
            endPkg("");
            counters(reportSums);
            xml.append("</report>\n");
        }

        private static final List<Counter> ORDER = List.of(Counter.INSTRUCTION, Counter.BRANCH, Counter.LINE,
            Counter.METHOD, Counter.CLASS);

        private void pkg(String name) {
            pkgSums = new LinkedHashMap<>();
            xml.append("<package name=\"").append(name).append("\">\n");
        }

        private void endPkg(String name) {
            counters(pkgSums);
            pkgSums.forEach((c, v) -> {
                long[] sum = reportSums.computeIfAbsent(c, k -> new long[2]);
                sum[0] += v[0];
                sum[1] += v[1];
            });
            xml.append("</package>\n");
        }

        private void counters(Map<Counter, long[]> sums) {
            for (Counter c : ORDER) {
                long[] v = sums.get(c);
                if (v != null && v[0] + v[1] > 0) {
                    xml.append("<counter type=\"").append(c).append("\" missed=\"").append(v[0])
                        .append("\" covered=\"").append(v[1]).append("\"/>");
                }
            }
            xml.append('\n');
        }

        private static String method(String name, String desc, int line, long missed, long covered) {
            return "<method name=\"" + TestReportPage.esc(name) + "\" desc=\"" + desc + "\" line=\"" + line + "\">"
                + "<counter type=\"INSTRUCTION\" missed=\"" + missed + "\" covered=\"" + covered + "\"/>"
                + "<counter type=\"LINE\" missed=\"" + (missed > 0 ? 1 : 0) + "\" covered=\"" + (covered > 0 ? 1 : 0) + "\"/>"
                + "<counter type=\"METHOD\" missed=\"" + (covered == 0 ? 1 : 0) + "\" covered=\"" + (covered > 0 ? 1 : 0) + "\"/></method>";
        }

        private void klass(String name, String file, long[][] counters, String... methods) {
            xml.append("<class name=\"").append(name).append("\" sourcefilename=\"").append(file).append("\">");
            for (String m : methods) {
                xml.append(m);
            }
            Map<Counter, long[]> own = new LinkedHashMap<>();
            for (int i = 0; i < ORDER.size(); i++) {
                own.put(ORDER.get(i), counters[i]);
            }
            StringBuilder saved = new StringBuilder();
            for (Counter c : ORDER) {
                long[] v = own.get(c);
                if (v[0] + v[1] > 0) {
                    saved.append("<counter type=\"").append(c).append("\" missed=\"").append(v[0]).append("\" covered=\"")
                        .append(v[1]).append("\"/>");
                }
            }
            xml.append(saved).append("</class>\n");
            if (file.isEmpty()) {
                add(counters);
            }
        }

        private void sourceFile(String pkg, String name, String text, long[][] counters, String lines) throws IOException {
            xml.append("<sourcefile name=\"").append(name).append("\">").append(lines);
            for (int i = 0; i < ORDER.size(); i++) {
                if (counters[i][0] + counters[i][1] > 0) {
                    xml.append("<counter type=\"").append(ORDER.get(i)).append("\" missed=\"").append(counters[i][0])
                        .append("\" covered=\"").append(counters[i][1]).append("\"/>");
                }
            }
            xml.append("</sourcefile>\n");
            add(counters);
            if (text != null) {
                Files.writeString(Files.createDirectories(src.resolve(pkg)).resolve(name), text, StandardCharsets.UTF_8);
            }
        }

        private void add(long[][] counters) {
            for (int i = 0; i < ORDER.size(); i++) {
                long[] sum = pkgSums.computeIfAbsent(ORDER.get(i), k -> new long[2]);
                sum[0] += counters[i][0];
                sum[1] += counters[i][1];
            }
        }

        /** lines {@code from..to} with code, those named after them missed (or partly, when also covered) */
        private static String lines(int from, int to, int... missed) {
            StringBuilder sb = new StringBuilder();
            java.util.Set<Integer> miss = new java.util.HashSet<>();
            for (int m : missed) {
                miss.add(m);
            }
            for (int nr = from; nr >= 1 && nr <= to; nr++) {
                boolean m = miss.contains(nr);
                sb.append("<line nr=\"").append(nr).append("\" mi=\"").append(m ? 2 : 0).append("\" ci=\"")
                    .append(m && nr % 2 == 0 ? 0 : 3).append("\" mb=\"").append(m && nr % 2 == 1 ? 1 : 0)
                    .append("\" cb=\"").append(m && nr % 2 == 1 ? 1 : 0).append("\"/>");
            }
            return sb.toString();
        }
    }
}
