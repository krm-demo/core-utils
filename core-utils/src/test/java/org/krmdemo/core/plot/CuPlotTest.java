package org.krmdemo.core.plot;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

class CuPlotTest {

    @Test
    void mathExprReadsWhatPeopleWrite() {
        assertThat(MathExpr.parse("x^2 - 2x - 3").at(3)).isEqualTo(0);
        assertThat(MathExpr.parse("(x-1)(x+3)").at(2)).isEqualTo(5);
        assertThat(MathExpr.parse("-x^2").at(2)).isEqualTo(-4);
        assertThat(MathExpr.parse("2^3^2").at(0)).isEqualTo(512);
        assertThat(MathExpr.parse("e^(-x^2/2)").at(0)).isEqualTo(1);
        assertThat(MathExpr.parse("2 sin(x) + cos x").at(0)).isEqualTo(1);
        assertThat(MathExpr.parse("sqrt(2pi)").at(0)).isCloseTo(Math.sqrt(2 * Math.PI), within(1e-12));
        assertThat(MathExpr.parse("x² − 1").at(3)).isEqualTo(8);
        assertThat(MathExpr.parse("1.5E-3 x").at(2)).isEqualTo(0.003);
        assertThat(MathExpr.parse("abs(x)").toString()).isEqualTo("abs(x)");
    }

    @Test
    void mathExprErrorsSayWhereAndWhat() {
        assertThatThrownBy(() -> MathExpr.parse("x^2 - 2y"))
            .hasMessage("\"x^2 - 2y\": unknown name 'y' (the variable is x; constants: pi, e) at 7");
        assertThatThrownBy(() -> MathExpr.parse("(x+1")).hasMessageContaining("missing ')' for the '(' at 0");
        assertThatThrownBy(() -> MathExpr.parse("x +")).hasMessageContaining("the expression ends too early");
        assertThatThrownBy(() -> MathExpr.parse("x # 2")).hasMessageContaining("unexpected '#' at 2");
    }

    @Test
    void texSvgLabels() {
        assertThat(LaTexSvg.toTspans("y = x^2 - 1")).isEqualTo(
            "<tspan font-style=\"italic\">y</tspan> = <tspan font-style=\"italic\">x</tspan>"
                + "<tspan dy=\"-0.45em\" font-size=\"75%\">2</tspan> <tspan dy=\"0.338em\">\u2212</tspan> 1");
        // nested scripts come back to the baseline exactly: 0.75 * 0.45 + 0.75 * (0.75 * 0.45)
        assertThat(LaTexSvg.toTspans("x^{a^b} c")).endsWith("<tspan dy=\"0.591em\"><tspan font-style=\"italic\">c</tspan></tspan>");
        assertThat(LaTexSvg.toTspans("x^2")).doesNotContain("\u200B");          // no invisible characters
        assertThat(LaTexSvg.toPlain("4ac + ab of x")).isEqualTo("4ac + ab of x");
        assertThat(LaTexSvg.toTspans("4ac")).isEqualTo("4<tspan font-style=\"italic\">ac</tspan>");
        assertThat(LaTexSvg.toPlain("\\alpha_1 \\le \\frac{\\pi}{2}")).startsWith("\u03B1\u2081").endsWith(" \u2264 \u03C0/2");
        assertThat(LaTexSvg.toPlain("\\frac{1}{1 + e^{-x}}")).isEqualTo("1/(1 + e^(\u2212x))");
        assertThat(LaTexSvg.toPlain("\\sqrt{1 + x^2}")).startsWith("√(1 + ");
        assertThat(LaTexSvg.toPlain("Log-normal")).isEqualTo("Log-normal");
        assertThat(LaTexSvg.toPlain("\\unknown x")).isEqualTo("\\unknown x");
        assertThat(LaTexSvg.toTspans("a < b & c")).contains("&lt;").contains("&amp;");
        assertThat(LaTexSvg.toTspans("\\color{C3}{i}")).isEqualTo("<tspan fill=\"#d62728\"><tspan font-style=\"italic\">i</tspan></tspan>");
        assertThat(LaTexSvg.mathJax("\\color{C0}{e} + \\textcolor{red}{1}")).isEqualTo("\\color{#1f77b4}{e} + \\textcolor{red}{1}");
        assertThat(LaTexSvg.colored("C2", "\\pi")).isEqualTo("\\color{#2ca02c}{\\pi}");
        assertThatThrownBy(() -> LaTexSvg.cssColor("red;}")).hasMessageContaining("is not a color");
    }

    @Test
    void oneFormulaEveryOutput() throws Exception {
        LaTex euler = LaTex.of("\\color{C0}{e}^{\\color{C3}{i}\\color{C2}{\\pi}} + \\color{C1}{1} = \\color{C4}{0}");
        assertThat(euler.toString()).isEqualTo("e^(i\u03C0) + 1 = 0");
        assertThat(euler.mdBlock()).isEqualTo("$$\\color{#1f77b4}{e}^{\\color{#d62728}{i}\\color{#2ca02c}{\\pi}} + "
            + "\\color{#ff7f0e}{1} = \\color{#9467bd}{0}$$");
        assertThat(euler.colors()).containsExactly("#1f77b4", "#d62728", "#2ca02c", "#ff7f0e", "#9467bd");
        for (String color : euler.colors()) {                       // the same colors in the SVG and in Markdown
            assertThat(euler.svg()).contains("fill=\"" + color + "\"");
            assertThat(euler.md()).contains(color);
        }
        parse(euler.svg());
        assertThat(euler.svg()).contains("@font-face{font-family:'cu-sans'");
        assertThat(euler.html()).doesNotContain("@font-face").contains(euler.tspans());
        assertThat(LaTexSvg.tex("x^2").size(40).svg()).contains("font-size=\"40\"");
        assertThat(LaTex.all(List.of("a", "b"))).extracting(LaTex::source).containsExactly("a", "b");
    }

    @Test
    void fontsAreEmbedded() {
        assertThat(SvgFonts.fontFaces()).contains("font-style:italic").doesNotContain("font-weight:bold");
        assertThat(SvgFonts.boldFontFace()).contains("font-weight:bold");
        assertThat(SvgFonts.monoFontFaces()).contains("'cu-mono'");
        assertThat(CuPlot.plot().function("x").svg()).contains("@font-face{font-family:'cu-sans'");
        assertThat(CuPlot.plot().function("x").embedFonts(false).svg()).doesNotContain("@font-face");
        assertThat(org.krmdemo.core.dump.CuDump.json(1).svg()).contains("@font-face{font-family:'cu-mono'");
    }

    @Test
    void rootsAndExtremaOfTheMostBeautifulParabola() {
        MathExpr f = MathExpr.parse("x^2 - 2x - 3");
        assertThat(CuPlot.roots(f, -10, 10)).containsExactly(-1.0, 3.0);
        assertThat(CuPlot.extrema(f, -10, 10)).containsExactly(1.0);
        assertThat(CuPlot.roots(MathExpr.parse("(x-2)^2"), -5, 5)).containsExactly(2.0);   // touches zero only
        assertThat(CuPlot.coordinates(-1, 0)).isEqualTo("(-1, 0)");
        assertThat(CuPlot.number(0.77880078)).isEqualTo("0.779");
    }

    @Test
    void parabolaSvg() throws Exception {
        String svg = CuPlot.plot().title("y = x^2 - 2x - 3").function("x^2 - 2x - 3").markIntercepts().markExtrema().svg();
        Document doc = parse(svg);
        assertThat(doc.getDocumentElement().getTagName()).isEqualTo("svg");
        String plain = svg.replaceAll("<[^>]+>", "");
        assertThat(plain).contains("(−1, 0)").contains("(3, 0)").contains("(0, −3)").contains("(1, −4)");
        assertThat(svg).contains("prefers-color-scheme: dark").contains("#1f77b4");
        assertThat(CuPlot.plot().function("x").theme("light").svg()).doesNotContain("prefers-color-scheme");
    }

    @Test
    void plotFromJsonSpec() throws Exception {
        Map<String, Object> spec = Map.of(
            "title", "data vs fit", "x", List.of(-1, 5), "y", List.of(-1, 30),
            "functions", List.of(Map.of("f", "x^2", "label", "y = x^2", "color", "C3", "dashed", true)),
            "points", List.of(Map.of("data", List.of(List.of(1, 1.2), Map.of("x", 2, "y", 3.9)), "label", "measured")),
            "marks", List.of(Map.of("x", 4, "y", 16, "label", "here")));
        String svg = CuPlot.plotOf(spec).svg();
        parse(svg);
        assertThat(svg).contains("stroke=\"#d62728\"").contains("dashed").contains("measured").contains(">here<");
        assertThatThrownBy(() -> CuPlot.plotOf(Map.of("points", List.of(Map.of("data", List.of("oops"))))))
            .hasMessageContaining("point #0 is oops");
        assertThatThrownBy(() -> CuPlot.plot().theme("neon")).hasMessageContaining("use 'auto', 'light' or 'dark'");
        assertThatThrownBy(() -> CuPlot.plot().dashed()).hasMessageContaining("apply to the last function");
    }

    @Test
    void wigglyFunctionsKeepAReadableRange() throws Exception {
        String svg = CuPlot.plot().function("sin(x) + 0.5x").markExtrema().svg();
        parse(svg);
        assertThat(svg).contains("viewBox=\"0 0 640 480\"");
        // at most 8 marks per function, and labels never on top of each other
        assertThat(svg.split("class=\"mark\"").length - 1).isLessThanOrEqualTo(8);
    }

    private static Document parse(String svg) throws Exception {
        return DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(new ByteArrayInputStream(svg.getBytes(StandardCharsets.UTF_8)));
    }
}
