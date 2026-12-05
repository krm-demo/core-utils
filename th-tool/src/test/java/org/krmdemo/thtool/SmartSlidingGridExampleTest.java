package org.krmdemo.thtool;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.krmdemo.core.dump.StringBuilderOut;

import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Renders {@code examples/th-tool/smart-sliding-grid} (the demo pages of the JavaScript-free smart sliding grid) and checks the CSS
 * that the fragment writes for each grid: one container query per possible number of full rows, with the exact
 * threshold in em, the rule of the window, the cut of the rows beyond the limit, and the error when the limit says so.
 * The same pages are published on GitHub Pages: {@code /main/smart-sliding-grid/}.
 */
class SmartSlidingGridExampleTest {

    static final Path EXAMPLE = Path.of("examples/th-tool/smart-sliding-grid");
    static final Path RENDERED = Path.of("build/examples/smart-sliding-grid");

    @Test
    void demoPagesRender() throws Exception {
        int exitCode = ThymeleafTool.executeMain(
            "--vars-dir", EXAMPLE.resolve("vars").toString(),
            "process-dir", "--input-dir", EXAMPLE.resolve("src").toString(), "--output-dir", RENDERED.toString());
        assertThat(exitCode).as("stderr: %s", sbErr).isZero();

        String index = Files.readString(RENDERED.resolve("index.html"));
        assertThat(index).doesNotContain("[(").doesNotContain(" th:").doesNotContain("/*[#").doesNotContain("<script");
        assertThat(index).contains(".ssg-body {").contains("container: ssg / size");   // the shared style, once

        // 60 rows, a window of 20, no focus (the first row): 14 ranges for 7 .. 20 full rows, and "too small" below 7
        String tail60 = grid(index, "tail60");
        assertThat(containerQueries(tail60)).isEqualTo(15);
        assertThat(tail60)
            .contains("data-rows=\"60\"").contains("data-total=\"60\"").contains("data-focus=\"1\"")
            .contains("@container ssg (41.500em <= height) {")                      // 20 * 1.75 + 40 * 0.125 + 1.5
            .contains("@container ssg (39.875em <= height < 41.500em) {")
            .contains("@container ssg (height < 20.375em) {")                       // 7 * 1.75 + 53 * 0.125 + 1.5
            .contains("#tail60 > .ssg-toggle:not(:checked) ~ .ssg-body > .ssg-row:nth-child(n + 22) {")  // after row 20
            .doesNotContain("counter-increment: ssg-above")
            .contains("#tail60 .ssg-c1 { flex: 0 0 3.5em; text-align: right; }")
            .contains("#tail60 .ssg-c3 { flex: 0 0 6.5em;  }")
            .doesNotContain("#tail60 .ssg-c2 {")
            .contains("Too small to show 7 rows · 60 rows to display")
            .contains("for=\"tail60-all\"").contains("data-label=\"more\"").contains("data-less=\"show fewer\"")
            .doesNotContain("ssg-focus");
        assertThat(rows(tail60)).isEqualTo(60);

        // the focus in the middle, a window of 15: rows 23 .. 37 in full, bars above and below
        String around = grid(index, "around30");
        assertThat(around).contains("data-focus=\"30\"").contains("class=\"ssg-row ssg-focus\"")
            .contains("/* 15 full rows: 23 .. 37 */")
            .contains(".ssg-row:nth-child(-n + 22) {").contains(".ssg-row:nth-child(n + 39) {")   // the label shifts the rows after it
            .contains("@container ssg (34.875em <= height) {");                    // 15 * 1.75 + 45 * 0.125 + 2 * 1.5
        assertThat(around.indexOf("ssg-more ssg-above")).isLessThan(around.indexOf("class=\"ssg-row ssg-focus\""));
        assertThat(grid(index, "around57")).contains("/* 15 full rows: 46 .. 60 */").contains("/* 7 full rows: 54 .. 60 */");

        // the head collapses: the focus is the last row
        String head60 = grid(index, "head60");
        assertThat(head60).contains("class=\"ssg ssg-head-mode\"").contains("data-focus=\"60\"")
            .contains(".ssg-row:nth-child(-n + 40) {")                       // 20 full rows: 41 .. 60
            .contains("data-label=\"earlier\"").contains("data-less=\"only the latest\"");

        // 8 rows: 7 full rows and one bar, or all 8; below 7 "too small"
        String few = grid(index, "few");
        assertThat(containerQueries(few)).isEqualTo(2);
        assertThat(few).contains("@container ssg (13.875em <= height < 14.000em)").contains("@container ssg (height < 13.875em)");

        // 300 rows, cut to 120
        String cutTail = grid(index, "cutTail");
        assertThat(cutTail).contains("data-rows=\"120\"").contains("data-total=\"300\"")
            .contains("180 more rows not rendered: the limit is 120, the last ones are cut")
            .contains(">1</span>").doesNotContain(">121</span>");
        assertThat(rows(cutTail)).isEqualTo(120);
        String cutHead = grid(index, "cutHead");
        assertThat(cutHead).contains("the first ones are cut").contains(">300</span>").doesNotContain(">180</span>")
            .contains("data-focus=\"120\"");

        // other heights in em: 20 * 2.25 + 40 * 0.25 + 1.5 = 56.5
        assertThat(grid(index, "big")).contains("@container ssg (56.500em <= height)").contains("--ssg-row-h:2.25em");

        String viewport = Files.readString(RENDERED.resolve("viewport.html"));
        assertThat(rows(viewport)).isEqualTo(300);
        assertThat(containerQueries(viewport)).isEqualTo(35);   // 7 .. 40 full rows, and "too small"
        assertThat(viewport).contains("height:100dvh");
    }

    @Test
    void tooManyRowsFailWhenTheLimitSaysSo() throws Exception {
        Path template = Path.of("build/tmp/smart-sliding-grid-error.html");
        Files.createDirectories(template.getParent());
        Files.writeString(template, """
            <section th:replace="~{examples/th-tool/smart-sliding-grid/smart-sliding-grid.html :: smartSlidingGrid(ssgId='e',
                     ssgColumns=${ssgDemo.columns}, ssgRows=${ssgDemo.many}, ssgMaxRows=100, ssgOverflow='error')}"></section>
            """);
        int exitCode = ThymeleafTool.executeMain("--vars-dir", EXAMPLE.resolve("vars").toString(), "process", template.toString());
        assertThat(exitCode).isEqualTo(1);
        assertThat(sbErr.toString()).contains("total <= maxRows");
    }

    /** @return the markup of one grid, from its section to the next one */
    static String grid(String page, String id) {
        int start = page.indexOf("id=\"" + id + "\"");
        assertThat(start).as("grid " + id).isPositive();
        int end = page.indexOf("</section>", start);
        return page.substring(start, end);
    }

    static int containerQueries(String grid) {
        return count(grid, "@container ssg (");
    }

    static int rows(String grid) {
        return count(grid, "class=\"ssg-row\"");
    }

    static int count(String text, String what) {
        Matcher m = Pattern.compile(Pattern.quote(what)).matcher(text);
        int n = 0;
        while (m.find()) {
            n++;
        }
        return n;
    }

    // --------------------------------------------------------------------------------------------

    final static StringBuilderOut sbOut = StringBuilderOut.create();
    final static StringBuilderOut sbErr = StringBuilderOut.create();
    final static PrintStream stdOut = System.out;
    final static PrintStream stdErr = System.err;

    @BeforeEach
    void capture() {
        sbOut.clear();
        sbErr.clear();
        System.setOut(sbOut);
        System.setErr(sbErr);
    }

    @AfterEach
    void restore() {
        System.setOut(stdOut);
        System.setErr(stdErr);
    }
}
