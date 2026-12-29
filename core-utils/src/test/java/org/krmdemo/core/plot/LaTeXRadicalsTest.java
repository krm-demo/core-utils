package org.krmdemo.core.plot;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.krmdemo.core.dump.CuAnsi;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A root in the text forms of a formula: {@link LaTeX#plain()} (no bar, unchanged), {@link LaTeX#overline()} (U+0305),
 * {@link LaTeX#ansi()} (SGR 53) and {@link LaTeX#twoLine()} (a line of {@code _} above), all from one renderer.
 */
class LaTeXRadicalsTest {

    static final String ESC = "\u001B[";

    /** the text of {@link LaTeX#plain()} once the bars of every form are taken away (and the parentheses of plain) */
    static String symbols(String text) {
        return text.replace("̅", "").replaceAll("\u001B\\[[0-9;]*m", "").replaceAll("(?m)^[_ ]*\n", "");
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', quoteCharacter = '"', textBlock = """
        \\varphi = \\frac{1 + \\sqrt{5}}{2}    | φ = (1 + √5)/2            | φ = (1 + √5̅)/2              | φ = (1 + √ESC53m5ESC55m)/2
        t = \\sqrt{\\frac{2h}{g}}              | t = √2h/g                 | t = √2̅h̅/̅g̅                   | t = √ESC53m2h/gESC55m
        v = \\sqrt{2gh}                       | v = √2gh                  | v = √2̅g̅h̅                    | v = √ESC53m2ghESC55m
        T = 2\\pi\\sqrt{\\frac{l}{g}}           | T = 2π√l/g                | T = 2π√l̅/̅g̅                  | T = 2π√ESC53ml/gESC55m
        c = \\sqrt{a^2 + b^2}                 | c = √(a² + b²)            | c = √a̅²̅ ̅+̅ ̅b̅²̅              | c = √ESC53ma² + b²ESC55m
        x = \\frac{-b \\pm \\sqrt{b^2 - 4ac}}{2a} | x = (−b ± √(b² − 4ac))/2a | x = (−b ± √b̅²̅ ̅−̅ ̅4̅a̅c̅)/2a | x = (−b ± √ESC53mb² − 4acESC55m)/2a
        \\sqrt{1 + \\sqrt{x}}                 | √(1 + √x)                 | √1̅ ̅+̅ ̅√̅x̅                   | √ESC53m1 + √xESC55m
        \\sqrt[3]{x}                         | ∛x                        | ∛x̅                          | ∛ESC53mxESC55m
        \\sqrt[4]{x + 1}                     | ∜(x + 1)                  | ∜x̅ ̅+̅ ̅1̅                     | ∜ESC53mx + 1ESC55m
        \\sqrt[5]{x}                         | ⁵√x                       | ⁵√x̅                         | ⁵√ESC53mxESC55m
        \\sqrt[n]{x}                         | ⁿ√x                       | ⁿ√x̅                         | ⁿ√ESC53mxESC55m
        """)
    void everyTextForm(String latex, String plain, String overline, String ansi) {
        LaTeX f = LaTeX.of(latex);
        assertThat(f.plain()).isEqualTo(plain);
        assertThat(f.overline()).isEqualTo(overline);
        assertThat(f.ansi()).isEqualTo(ansi.replace("ESC", ESC));
        // the same symbols in every form, once the bars are taken away
        assertThat(symbols(f.overline())).isEqualTo(symbols(f.ansi())).isEqualTo(symbols(f.twoLine()));
        assertThat(symbols(f.overline()).replaceAll("[()]", ""))
            .isEqualTo(f.plain().replaceAll("[()]", ""));
    }

    @Test
    void twoLine_barOverTheRadicandOnly() {
        assertThat(LaTeX.of("x = \\frac{-b \\pm \\sqrt{b^2 - 4ac}}{2a}").twoLine()).isEqualTo("""
                       ________
            x = (−b ± √b² − 4ac)/2a""");
        assertThat(LaTeX.of("\\varphi = \\frac{1 + \\sqrt{5}}{2}").twoLine()).isEqualTo("""
                      _
            φ = (1 + √5)/2""");
        assertThat(LaTeX.of("t = \\sqrt{\\frac{2h}{g}}").twoLine()).isEqualTo("""
                 ____
            t = √2h/g""");
        // two roots side by side: two bars on one line
        assertThat(LaTeX.of("\\sqrt{a} + \\sqrt{bc}").twoLine()).isEqualTo("""
             _    __
            √a + √bc""");
        // nested: the outer bar only (it covers the inner root)
        assertThat(LaTeX.of("\\sqrt{1 + \\sqrt{x}}").twoLine()).isEqualTo("""
             ______
            √1 + √x""");
        // no root: one line, as the other forms
        assertThat(LaTeX.of("y = x^2").twoLine()).isEqualTo("y = x²");
    }

    @Test
    void twoLine_countsTerminalCells() {
        // a wide character takes two cells, a combining mark none
        assertThat(LaTeX.of("\\sqrt{中x} + y").twoLine()).isEqualTo("""
             ___
            √中x + y""");
        assertThat(LaTeX.of("\\text{e\u0301} \\sqrt{x}").twoLine()).isEqualTo("   _\ne\u0301 √x");
        assertThat(SvgText.cellWidth(0x0305)).as("COMBINING OVERLINE").isZero();
        assertThat(SvgText.cellWidth(0x203E)).as("OVERLINE").isEqualTo(1);
        assertThat(SvgText.cellWidth("√1̅ ̅+̅ ̅x̅²̅")).isEqualTo(7);
        assertThat(SvgText.cellWidth(LaTeX.of("\\sqrt{1 + x^2}").overline()))
            .isEqualTo(SvgText.cellWidth(LaTeX.of("\\sqrt{1 + x^2}").twoLine().lines().toList().getLast()));
    }

    @Test
    void ansi_oneBarForNestedRootsAndTheColorsOfTheSvg() {
        assertThat(LaTeX.of("\\sqrt{1 + \\sqrt{1 + \\sqrt{x}}}").ansi())
            .isEqualTo("√" + ESC + "53m1 + √1 + √x" + ESC + "55m");
        // C1 is #ff7f0e, C3 is #d62728: the colors of the SVG, as 24-bit SGR; the color ends, the bar goes on
        assertThat(LaTeX.of("r = \\sqrt{\\color{C1}{x^2} + y^{\\color{C3}{2}}}").ansi()).isEqualTo(
            "r = √" + ESC + "53m" + ESC + "38;2;255;127;14mx²" + ESC + "39m + y" + ESC + "38;2;214;39;40m²" + ESC + "39m"
                + ESC + "55m");
        // a color inside a color comes back to the outer one
        assertThat(LaTeX.of("\\color{#00f}{a \\color{red}{b} c}").ansi())
            .isEqualTo(ESC + "38;2;0;0;255ma " + ESC + "31mb" + ESC + "38;2;0;0;255m c" + ESC + "39m");
        // a CSS name a terminal does not have: the text keeps the terminal's color
        assertThat(LaTeX.of("\\color{orange}{a}").ansi()).isEqualTo("a");
        // colors are dropped in the other text forms, as in plain()
        LaTeX colored = LaTeX.of("\\sqrt{\\color{C1}{x}}");
        assertThat(colored.plain()).isEqualTo("√x");
        assertThat(colored.overline()).isEqualTo("√x̅");
        assertThat(colored.twoLine()).isEqualTo(" _\n√x");
    }

    @Test
    void ansi_throughCuAnsi_keepsTheBar() {
        String ansi = LaTeX.of("v = \\sqrt{2gh}").ansi();
        CuAnsi screen = CuAnsi.of(ansi);
        assertThat(screen.text()).isEqualTo("v = √2gh");
        assertThat(screen.lines().getFirst()).extracting(CuAnsi.Span::text).containsExactly("v = √", "2gh");
        assertThat(screen.lines().getFirst().getLast().style().overline()).isTrue();
        assertThat(screen.html()).contains("<span style=\"text-decoration:overline\">2gh</span>");
        String svg = screen.fontSize(10).svg();
        // the bar joins the √ before it: one path from the tip of the sign over the radicand (#280)
        assertThat(svg).containsPattern("<path d=\"M[0-9.]+ [0-9.]+( L[0-9.]+ [0-9.]+){5} Z\"/>");
    }

    @Test
    void svg_indexBeforeTheSign() {
        LaTeX square = LaTeX.of("\\sqrt{x}").size(20);
        LaTeX cube = LaTeX.of("\\sqrt[3]{x}").size(20);
        LaTeX fifth = LaTeX.of("\\sqrt[5]{x}").size(20);
        // the index is a small figure in the crook of the sign, not "[3]" under the bar: one digit fits in the kern
        assertThat(cube.width()).isEqualTo(square.width());
        assertThat(fifth.width()).isEqualTo(cube.width());
        assertThat(LaTeX.of("\\sqrt[123]{x}").size(20).width()).isGreaterThan(square.width());
        assertThat(cube.paths(0, 0)).isNotEqualTo(fifth.paths(0, 0));
        assertThat(cube.ascent()).isCloseTo(square.ascent(), org.assertj.core.data.Offset.offset(0.5));
        assertThat(LaTeX.of("\\sqrt[3]{x}").svg()).contains("aria-label=\"∛x\"");
    }

    @Test
    void textLabelsAreTheSameInEveryForm() {
        LaTeX label = LaTeX.text("\\sqrt{x} as written");
        assertThat(label.overline()).isEqualTo(label.source());
        assertThat(label.ansi()).isEqualTo(label.source());
        assertThat(label.twoLine()).isEqualTo(label.source());
        assertThat(label.plain()).isEqualTo(label.source());
    }
}
