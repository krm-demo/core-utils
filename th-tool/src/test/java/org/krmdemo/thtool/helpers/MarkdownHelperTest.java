package org.krmdemo.thtool.helpers;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.krmdemo.thtool.ThymeleafToolCtx;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * A unit-test for <b>{@code th-tool}</b>-helper {@link MarkdownHelper}, on the Markdown that the articles of
 * krm-demo.org use (they were rendered by Python-Markdown before).
 */
public class MarkdownHelperTest {

    private final MarkdownHelper md = new MarkdownHelper();

    @Test
    void testTablesAndFencedCode() {
        String html = md.html("""
            | A | B |
            |---|---|
            | 1 | 2 |

            ```bash
            echo "a < b"
            ```
            """);
        assertThat(html).contains("<table>", "<th>A</th>", "<td>2</td>");
        assertThat(html).contains("<pre><code class=\"language-bash\">echo &quot;a &lt; b&quot;");
    }

    @Test
    void testAttributesInBothForms() {
        assertThat(md.html("Uses [jq](https://jqlang.org/){: .cmd} and [Jackson](https://x.org/){.tech}."))
            .contains("<a href=\"https://jqlang.org/\" class=\"cmd\">jq</a>")
            .contains("<a href=\"https://x.org/\" class=\"tech\">Jackson</a>");
    }

    @Test
    void testNumberedSectionIds() {
        String html = md.html("""
            # Title

            ## 3. Third section

            ### 1.4 Sub-section

            ## References
            """);
        assertThat(html).contains("<h2 id=\"s3\">3. Third section</h2>");
        assertThat(html).contains("<h3 id=\"s1-4\">1.4 Sub-section</h3>");
        assertThat(html).contains("<h2 id=\"references\">References</h2>");
    }

    @Test
    void testMathIsLeftForKatex() {
        String html = md.html("""
            Inline $a_i + b_i < c^{*}$ and *emphasis*.

            $$
            \\sum_{k=0}^{N-1} x_k \\\\ y_*
            $$

            Code `$not math$` stays code.
            """);
        assertThat(html).contains("<span class=\"math inline\">a_i + b_i &lt; c^{*}</span>");
        assertThat(html).contains("<em>emphasis</em>");
        assertThat(html).contains("<div class=\"math display\">\\sum_{k=0}^{N-1} x_k \\\\ y_*</div>");
        assertThat(html).contains("<code>$not math$</code>");
        assertThat(html).doesNotContain("MDMATH");
    }

    @Test
    void testMathDrawnBySvg() {
        String text = """
            Inline $a_i + b_i < c^{*}$ and *emphasis*.

            $$
            \\frac{1}{2} \\le \\lvert x \\rvert
            $$

            Code `$not math$` stays code.
            """;
        String html = md.svg().html(text);
        assertThat(html).contains("<span class=\"math inline\"><svg ").contains("<div class=\"math display\"><svg ")
            .contains("fill=\"currentColor\"").contains("<em>emphasis</em>").contains("<code>$not math$</code>")
            .doesNotContain("MDMATH").doesNotContain("\\frac");
        MarkdownHelper drawing = md.svg();
        assertThat(drawing.svg()).as("one helper is enough").isSameAs(drawing);
        assertThat(md.html(text)).as("md itself still leaves the formulas for KaTeX").contains("\\frac{1}{2}");
    }

    @Test
    void testDetailsWithMarkdownInside() {
        String html = md.html("""
            <details markdown="1"><summary>Proof</summary>

            It is **obvious**.

            </details>
            """);
        assertThat(html).contains("<summary>Proof</summary>").contains("<strong>obvious</strong>");
    }

    @Test
    void testLinksToMarkdownBecomeLinksToPages() {
        assertThat(md.html("See [§1.4](chebyshev.en.md#s1-4) and [FFT](fft.md)."))
            .contains("href=\"chebyshev.en.html#s1-4\"")
            .contains("href=\"fft.html\"");
        assertThat(md.html("[remote](https://github.com/a/b/blob/main/README.md)"))
            .contains("href=\"https://github.com/a/b/blob/main/README.md\"");
        assertThat(md.html("[up](../docs/x.md#s1) [here](./y.md)"))
            .contains("href=\"../docs/x.html#s1\"", "href=\"./y.html\"");
        assertThat(md.html("[summary](projects/x/summary.md) [too](./projects/y.md)"))
            .as("a file in a subfolder, not a page")
            .contains("href=\"projects/x/summary.md\"", "href=\"./projects/y.md\"");
    }

    @Test
    void testAlignedColumnsGetAStyle() {
        String html = md.html("""
            | Left | Center | Right | None |
            |:-----|:------:|------:|------|
            | a    | b      | 1     | x    |
            """);
        assertThat(html).contains("<th style=\"text-align: left;\">Left</th>",
                "<th style=\"text-align: center;\">Center</th>", "<td style=\"text-align: right;\">1</td>",
                "<th>None</th>", "<td>x</td>")
            .doesNotContain("align=");
    }

    @Test
    void testInlineFormulaAloneInAParagraph() {
        assertThat(md.html("$x^2$")).isEqualTo("<p><span class=\"math inline\">x^2</span></p>\n");
        assertThat(md.html("$$x^2$$")).isEqualTo("<div class=\"math display\">x^2</div>\n");
    }

    @Test
    void testNullFileAndRegistration(@TempDir Path dir) throws IOException {
        assertThat(md.html(null)).isEmpty();
        Path file = Files.writeString(dir.resolve("a.md"), "**b**");
        assertThat(md.file(file.toString())).isEqualTo("<p><strong>b</strong></p>\n");
        assertThatThrownBy(() -> md.file(dir.resolve("missing.md").toString()))
            .isInstanceOf(UncheckedIOException.class).hasMessageContaining("missing.md");

        ThymeleafToolCtx ctx = new ThymeleafToolCtx();
        MarkdownHelper.register(ctx);
        assertThat(ctx.getVariable(MarkdownHelper.VAR_NAME__HELPER)).isInstanceOf(MarkdownHelper.class);
    }
}
