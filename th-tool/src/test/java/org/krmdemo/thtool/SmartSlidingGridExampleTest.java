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

        // 60 rows, a window of 20, the tail: 20 thresholds, the last one 20 * 1.75 + 40 * 0.125 + 1.5 = 41.5em
        String tail60 = grid(index, "tail60");
        assertThat(containerQueries(tail60)).isEqualTo(20);
        assertThat(tail60)
            .contains("data-rows=\"60\"").contains("data-total=\"60\"")
            .contains("@container ssg (height < 41.500em)")
            .contains("@container ssg (height < 10.625em)")                  // one full row: 1.75 + 59 * 0.125 + 1.5
            .contains("#tail60 > .ssg-toggle:not(:checked) ~ .ssg-body > .ssg-row:nth-child(20) ~ .ssg-row {")  // the window
            .contains(".ssg-row:nth-child(n + 1) {")
            .contains("#tail60 .ssg-c1 { flex: 0 0 3.5em; text-align: right; }")
            .contains("#tail60 .ssg-c3 { flex: 0 0 6.5em;  }")
            .doesNotContain("#tail60 .ssg-c2 {")
            .contains("for=\"tail60-all\"").contains("data-label=\"hidden\"").contains("data-less=\"show fewer\"");
        assertThat(rows(tail60)).isEqualTo(60);

        // the head collapses: the first rows become bars
        String head60 = grid(index, "head60");
        assertThat(head60).contains("class=\"ssg ssg-head-mode\"")
            .contains(".ssg-row:nth-child(-n + 40) {")                       // the window keeps the last 20
            .contains(".ssg-row:nth-child(-n + 60) {")                       // no full row at all
            .contains("data-label=\"earlier\"").contains("data-less=\"only the latest\"");

        // 8 rows: no window rule, no summary line in full height, the last threshold is 8 rows with no summary
        String few = grid(index, "few");
        assertThat(containerQueries(few)).isEqualTo(8);
        assertThat(few).contains("@container ssg (height < 14.000em)").doesNotContain("~ .ssg-row {");

        // 300 rows, cut to 120
        String cutTail = grid(index, "cutTail");
        assertThat(cutTail).contains("data-rows=\"120\"").contains("data-total=\"300\"")
            .contains("180 more rows not rendered: the limit is 120, the last ones are cut")
            .contains(">1</span>").doesNotContain(">121</span>");
        assertThat(rows(cutTail)).isEqualTo(120);
        String cutHead = grid(index, "cutHead");
        assertThat(cutHead).contains("the first ones are cut").contains(">300</span>").doesNotContain(">180</span>");

        // other heights in em: 20 * 2.25 + 40 * 0.25 + 1.5 = 56.5
        assertThat(grid(index, "big")).contains("@container ssg (height < 56.500em)").contains("--ssg-row-h:2.25em");

        String viewport = Files.readString(RENDERED.resolve("viewport.html"));
        assertThat(rows(viewport)).isEqualTo(300);
        assertThat(containerQueries(viewport)).isEqualTo(40);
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
