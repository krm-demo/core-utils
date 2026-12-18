package org.krmdemo.core.plot;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The commands of the LaTeX subset, laid out as paths ({@link LaTeXLayout}) and as plain text ({@link LaTeXSvg}):
 * every command does what its name says, and nothing in a sloppy source breaks the layout.
 */
class LaTeXCommandsTest {

    static double width(String latex) {
        return LaTeX.of(latex).size(20).width();
    }

    @Test
    void fractionsAreNarrowerThanTheirTextAndTallerThanOneLine() {
        for (String frac : List.of("frac", "tfrac", "dfrac")) {
            LaTeX f = LaTeX.of("\\" + frac + "{a+b}{c}").size(20);
            assertThat(f.width()).as(frac).isLessThan(width("a+b/c"));
            assertThat(f.ascent() + f.descent()).as(frac).isGreaterThan(LaTeX.of("a").size(20).ascent());
        }
        assertThat(LaTeX.of("\\dfrac{a}{b}").size(20).ascent()).as("display style is bigger")
            .isGreaterThan(LaTeX.of("\\tfrac{a}{b}").size(20).ascent());
    }

    @Test
    void spacesHaveTheirWidths() {
        double none = width("ab");
        assertThat(width("a\\!b")).isLessThan(none);
        assertThat(width("a\\,b")).isGreaterThan(none);
        assertThat(width("a\\:b")).isGreaterThan(width("a\\,b"));
        assertThat(width("a\\>b")).isEqualTo(width("a\\:b"));
        assertThat(width("a\\;b")).isGreaterThan(width("a\\:b"));
        assertThat(width("a\\ b")).isGreaterThan(none);
        assertThat(width("a\\qquad b")).isGreaterThan(width("a\\quad b")).isGreaterThan(width("a\\;b"));
    }

    @Test
    void fontsAndColors() {
        assertThat(LaTeX.of("\\color{red}{x}").paths(0, 0)).contains("red");
        assertThat(LaTeX.of("\\textcolor{C1}{x}").colors()).hasSize(1);
        assertThatThrownBy(() -> LaTeX.of("\\color{no such}{x}").paths(0, 0))
            .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("not a color");
        for (String font : List.of("mathbf", "textbf", "boldsymbol", "bm", "mathit", "textit", "mathrm", "operatorname",
            "text", "textrm", "mbox")) {
            assertThat(width("\\" + font + "{ab}")).as(font).isPositive();
        }
        assertThat(width("\\text{a b}")).as("a word space in text").isGreaterThan(width("\\text{ab}"));
        assertThat(width("\\operatorname{ab}x")).as("an operator keeps a thin space").isGreaterThan(width("\\mathrm{ab}x"));
        assertThat(LaTeX.of("\\textbf{ab}").paths(0, 0)).isNotEqualTo(LaTeX.of("\\text{ab}").paths(0, 0));
    }

    @Test
    void sizingCommandsChangeNothingAndUnknownOnesAreShownAsWritten() {
        assertThat(width("\\left. x \\right.")).isEqualTo(width("x"));
        assertThat(width("\\left( x \\right)")).isEqualTo(width("(x)"));
        for (String sizing : List.of("big", "Big", "bigg", "Bigg", "displaystyle", "textstyle", "limits", "nolimits")) {
            assertThat(width("\\" + sizing + " x")).as(sizing).isEqualTo(width("x"));
        }
        assertThat(width("\\nosuch")).isGreaterThan(width("nosuch"));
        assertThat(width("\\sin x")).as("an operator name, upright with a space").isGreaterThan(width("sinx"));
        assertThat(LaTeXSvg.toPlain("\\left. x \\right|").strip()).isEqualTo("x |");
        assertThat(LaTeXSvg.toPlain("\\big( y \\right.").strip()).isEqualTo("( y");
        assertThat(LaTeXSvg.toPlain("i\\sin\\theta")).isEqualTo("i\u2009sin\u2009θ");   // thin spaces, as LaTeX sets an operator
        assertThat(LaTeXSvg.toPlain("\\text{a<b}")).as("plain text, not HTML").isEqualTo("a<b");
        assertThat(LaTeXSvg.toPlain("\\mathrm{d}x")).isEqualTo("dx");
    }

    @Test
    void scriptsAndPrimes() {
        LaTeX both = LaTeX.of("x_1^2").size(20);
        assertThat(both.width()).isLessThan(width("x_1") + width("x^2") - width("x"));
        assertThat(both.ascent()).isGreaterThan(LaTeX.of("x").size(20).ascent());
        assertThat(both.descent()).isGreaterThan(LaTeX.of("x").size(20).descent());
        assertThat(width("x^{\\alpha}_{\\beta}")).isPositive();
        assertThat(width("^2")).as("a script without a base").isPositive();
        assertThat(width("x^")).as("a script at the end: an empty one").isBetween(width("x"), width("x^2"));
        assertThat(width("x^ 2")).isEqualTo(width("x^2"));
        assertThat(width("e^\\pi")).isPositive();
        assertThat(width("f'")).isGreaterThan(width("f"));
        assertThat(LaTeXSvg.toPlain("f'(x)")).isEqualTo("f′(x)");
        assertThat(LaTeXSvg.toPlain("Euler's")).isEqualTo("Euler’s");
        assertThat(LaTeXSvg.toPlain("a*b")).isEqualTo("a·b");
        assertThat(LaTeXSvg.toPlain("x^\\alpha")).isEqualTo("x^α");
    }

    @Test
    void sloppySourcesDoNotBreakTheLayout() {
        for (String sloppy : List.of("{", "}", "x}", "\\frac", "\\frac{1}", "\\sqrt", "\\color{red}", "\\text{unclosed",
            "x_{", "a + ", "- a", "a = - b", "a < b > c", "a, b; c", "中文 x", "\\", "x \\, ", "  ")) {
            LaTeX latex = LaTeX.of(sloppy);
            assertThat(latex.paths(0, 0)).as(sloppy).isNotNull();
            assertThat(latex.width()).as(sloppy).isGreaterThanOrEqualTo(0);
            assertThat(LaTeXSvg.toPlain(sloppy)).as(sloppy).isNotNull();
        }
        assertThatThrownBy(() -> LaTeX.of("\\color x").paths(0, 0)).as("a color is required")
            .isInstanceOf(IllegalArgumentException.class);
        assertThat(LaTeX.of("中").paths(0, 0)).as("no glyph: a text fallback").contains("<text").contains("中");
        assertThat(LaTeX.of("\\color{red}{中}").paths(0, 0)).contains("fill=\"red\"");
        assertThat(LaTeX.of("a <b").paths(0, 0)).doesNotContain("<b");
    }

    @Test
    void bigRadicalsTakeATallerSign() {
        LaTeX small = LaTeX.of("\\sqrt{x}").size(20);
        LaTeX tall = LaTeX.of("\\sqrt{\\dfrac{\\dfrac{a}{b}}{\\dfrac{c}{d}}}").size(20);
        assertThat(tall.ascent() + tall.descent()).isGreaterThan(2 * (small.ascent() + small.descent()));
        assertThat(LaTeXSvg.toPlain("\\sqrt x")).isEqualTo("√x");
    }

    @Test
    void plainTextOfLists() {
        assertThat(LaTeXSvg.toPlain(List.of("x^2", "\\alpha"), ", ")).isEqualTo("x², α");
        assertThat(LaTeXSvg.escape("<a href=\"x\">&</a>")).isEqualTo("&lt;a href=&quot;x&quot;&gt;&amp;&lt;/a&gt;");
    }

    @Test
    void barsDotsAndModAreDrawnWithoutAnyText() {
        for (String f : List.of("\\lvert x \\rvert", "|x|", "\\vert x", "a \\mid b", "\\lVert x \\rVert", "\\|x\\|",
            "0, 1, \\dots", "a \\bmod b", "\\cfrac{1}{1 + x}")) {
            String svg = LaTeX.of(f).svg();
            assertThat(svg).as(f).doesNotContain("<text").doesNotContain("\\");
        }
        assertThat(width("\\lVert x \\rVert")).as("two bars are wider than one").isGreaterThan(width("\\lvert x \\rvert"));
        assertThat(width("|x|")).isEqualTo(width("\\vert x\\vert"));
        assertThat(width("a \\bmod b")).as("mod with a space on each side").isGreaterThan(width("a\\text{mod}b"));
        assertThat(width("\\bigl( x \\bigr) \\Bigl( x \\Biggr)")).isEqualTo(width("( x ) ( x )"));
        assertThat(LaTeX.of("\\cfrac{1}{2}").size(20).ascent()).as("cfrac is a display fraction")
            .isEqualTo(LaTeX.of("\\dfrac{1}{2}").size(20).ascent());
    }

    @Test
    void barsDotsAndModInPlainText() {
        assertThat(LaTeX.of("\\bigl\\lvert A - n \\bigr\\rvert").plain()).isEqualTo("| A − n |");
        assertThat(LaTeX.of("\\lVert x \\rVert").plain()).isEqualTo("‖ x ‖");
        assertThat(LaTeX.of("0, \\tfrac12, \\dots").plain()).isEqualTo("0, 1/2, …");
        assertThat(LaTeX.of("\\cfrac{1}{1 + s}").plain()).isEqualTo("1/(1 + s)");
        assertThat(LaTeX.of("k \\bmod n").plain()).isEqualTo("k mod n");
    }

    @Test
    void inlineSvgStandsOnTheBaselineInTheColorOfTheText() {
        String svg = LaTeX.of("x_k^2").inline();
        assertThat(svg).startsWith("<svg").endsWith("</svg>").contains("em\"").contains("vertical-align: -")
            .contains("fill=\"currentColor\"").contains("aria-label=\"x_k²\"").doesNotContain("<style");
        assertThat(LaTeX.of("x").inline()).doesNotContain("vertical-align: -0.000em\" ");
    }
}
