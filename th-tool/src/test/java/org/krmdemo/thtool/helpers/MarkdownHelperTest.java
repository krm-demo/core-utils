package org.krmdemo.thtool.helpers;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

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
    }
}
