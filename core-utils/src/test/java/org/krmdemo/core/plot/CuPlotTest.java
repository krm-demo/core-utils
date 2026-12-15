package org.krmdemo.core.plot;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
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
    void texPlainText() {
        assertThat(LaTeXSvg.toPlain("4ac + ab of x")).isEqualTo("4ac + ab of x");
        assertThat(LaTeXSvg.toPlain("\\alpha_1 \\le \\frac{\\pi}{2}")).startsWith("\u03B1\u2081").endsWith(" \u2264 \u03C0/2");
        assertThat(LaTeXSvg.toPlain("\\frac{1}{1 + e^{-x}}")).isEqualTo("1/(1 + e^(\u2212x))");
        assertThat(LaTeXSvg.toPlain("\\sqrt{1 + x^2}")).startsWith("√(1 + ");
        assertThat(LaTeXSvg.toPlain("Log-normal")).isEqualTo("Log-normal");
        assertThat(LaTeXSvg.toPlain("\\unknown x")).isEqualTo("\\unknown x");
        assertThat(LaTeXSvg.mathJax("\\color{C0}{e} + \\textcolor{red}{1}")).isEqualTo("\\color{#1f77b4}{e} + \\textcolor{red}{1}");
        assertThat(LaTeXSvg.colored("C2", "\\pi")).isEqualTo("\\color{#2ca02c}{\\pi}");
        assertThatThrownBy(() -> LaTeXSvg.cssColor("red;}")).hasMessageContaining("is not a color");
    }

    @Test
    void latexIsLaidOutLikeLatex() {
        // a variable is math italic, a digit upright: the same letter in another face has another outline
        assertThat(LaTeXSvg.toPaths("x", 0, 0, 10, "start")).isNotEqualTo(LaTeXSvg.toPaths("\\text{x}", 0, 0, 10, "start"));
        // spaces in the source do not matter for math (LaTeX's spacing decides), they do between words
        assertThat(LaTeXSvg.width("y=x^2-1", 10)).isEqualTo(LaTeXSvg.width("y = x^2 - 1", 10));
        assertThat(LaTeXSvg.width("the base", 10)).isGreaterThan(LaTeXSvg.width("thebase", 10));
        // LaTeX's thick space around a relation, medium around a binary operator, none for a sign
        assertThat(LaTeXSvg.width("a=b", 10)).isGreaterThan(LaTeXSvg.width("a+b", 10));
        assertThat(LaTeXSvg.width("-1", 10)).isLessThan(LaTeXSvg.width("0-1", 10) - LaTeXSvg.width("0", 10));
        // scripts are smaller; a stacked fraction is as wide as its wider part, not as both
        assertThat(LaTeXSvg.width("x^{22}", 10)).isLessThan(LaTeXSvg.width("x22", 10));
        assertThat(LaTeXSvg.width("\\frac{1}{1+x}", 10)).isLessThan(LaTeXSvg.width("1/(1+x)", 10));
        assertThat(LaTeX.of("\\frac{1}{2}").ascent()).isGreaterThan(LaTeX.of("1").ascent());
        // two-letter words of other languages stay upright, like the English ones
        assertThat(LaTeXSvg.toPaths("de", 0, 0, 10, "start")).isEqualTo(LaTeXSvg.toPaths("\\text{de}", 0, 0, 10, "start"));
        assertThat(LaTeXSvg.toPaths("ac", 0, 0, 10, "start")).isNotEqualTo(LaTeXSvg.toPaths("\\text{ac}", 0, 0, 10, "start"));
        // every letter is a path: no text, no font
        String paths = LaTeXSvg.toPaths("Формула Эйлера: e^{i\\pi} = -1, fórmula, Größe, l’élément", 0, 20, 16, "middle");
        assertThat(paths).startsWith("<path d=\"M").doesNotContain("<text").doesNotContain("font");
        assertThat(LaTeXSvg.toPaths("\\color{C3}{i}", 0, 0, 10, "start")).startsWith("<path fill=\"#d62728\"");
        assertThat(LaTeXSvg.toPaths("a < b & c", 0, 0, 10, "start")).startsWith("<path d=\"M").endsWith("\"/>")
            .doesNotContain("&");
        assertThat(LaTeX.text("Eulersche Zahl").bold().size(14).fit(50).width()).isCloseTo(50, within(0.01));
    }

    @Test
    void oneFormulaEveryOutput() throws Exception {
        LaTeX euler = LaTeX.of("\\color{C0}{e}^{\\color{C3}{i}\\color{C2}{\\pi}} + \\color{C1}{1} = \\color{C4}{0}");
        assertThat(euler.toString()).isEqualTo("e^(i\u03C0) + 1 = 0");
        assertThat(euler.mdBlock()).isEqualTo("$$\\color{#1f77b4}{e}^{\\color{#d62728}{i}\\color{#2ca02c}{\\pi}} + "
            + "\\color{#ff7f0e}{1} = \\color{#9467bd}{0}$$");
        assertThat(euler.colors()).containsExactly("#1f77b4", "#d62728", "#2ca02c", "#ff7f0e", "#9467bd");
        for (String color : euler.colors()) {                       // the same colors in the SVG and in Markdown
            assertThat(euler.svg()).contains("style=\"fill:" + color + "\"");
            assertThat(euler.md()).contains(color);
        }
        parse(euler.svg());
        assertThat(euler.svg()).doesNotContain("<text").doesNotContain("font").contains("aria-label=\"e^(iπ) + 1 = 0\"");
        assertThat(euler.html()).isEqualTo(euler.svg().strip());
        assertThat(LaTeXSvg.latex("x^2").size(40).svg()).contains("height=\"");
        assertThat(LaTeX.text("Тождество Эйлера").plain()).isEqualTo("Тождество Эйлера");
        assertThat(LaTeX.text("a_b {c}").katex()).isEqualTo("\\text{a\\_b \\{c\\}}");
        assertThat(LaTeX.all(List.of("a", "b"))).extracting(LaTeX::source).containsExactly("a", "b");
    }

    @Test
    void noFontAnywhere() {
        assertThat(CuPlot.plot().title("y = x^2").function("x^2").markExtrema().svg())
            .doesNotContain("<text").doesNotContain("font").doesNotContain("@font-face");
        assertThat(org.krmdemo.core.dump.CuDump.json(Map.of("ключ", "valeur")).svg())
            .doesNotContain("<text").doesNotContain("@font-face").contains("<desc>");
        assertThat(SvgText.mono("ab", 0, 10, 10, "")).startsWith("<path d=\"M").doesNotContain("<text");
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
        assertThat(svg).contains("aria-label=\"(−1, 0)\"").contains("aria-label=\"(3, 0)\"")
            .contains("aria-label=\"(0, −3)\"").contains("aria-label=\"(1, −4)\"");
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
        assertThat(svg).contains("stroke:#d62728").contains("dashed").contains("aria-label=\"measured\"").contains("aria-label=\"here\"");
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

    @Test
    void responsiveHidesDetailsBySizeAndKeepsThePngFull() throws Exception {
        String plain = CuPlot.plot().function("x^2 - 2x - 3").markIntercepts().svg();
        String svg = CuPlot.plot().function("x^2 - 2x - 3").markIntercepts().responsive().svg();
        parse(svg);
        assertThat(plain).doesNotContain("max-width").doesNotContain("vector-effect").doesNotContain("fine");
        String id = svg.substring(svg.indexOf("id=\"cu-") + 4, svg.indexOf('"', svg.indexOf("id=\"cu-") + 4));
        assertThat(svg)
            .contains("@media (max-width:479px){#" + id + " .tl,#" + id + " .ml,#" + id + " .al,#" + id + " .legend{display:none}")
            .contains("@media (max-width:319px){#" + id + " .grid,")
            .contains("@media (max-width:119px){#" + id + " .mark,")
            .contains("@media (min-width:800px){#" + id + " .fine{display:inline}}")
            .contains("<path class=\"grid fine\"").contains("<path class=\"tick fine\"")
            .contains("vector-effect:non-scaling-stroke")
            .doesNotContain("<script");
        // the raster skips @media: the PNG is the full picture, the same as without responsive()
        assertThat(CuPlot.plot().function("x^2 - 2x - 3").markIntercepts().responsive().png())
            .isEqualTo(CuPlot.plot().function("x^2 - 2x - 3").markIntercepts().png());
    }

    @Test
    void responsiveLevelsFollowTheScaleOfThePicture() {
        // the text shrinks with the picture: a plot half as wide switches at half the widths
        assertThat(CuPlot.plot(320, 240).function("x").responsive().svg()).contains("@media (min-width:400px)")
            .contains("@media (max-width:239px)").contains("@media (max-width:159px)").contains("@media (max-width:59px)");
        assertThat(CuPlot.plot(1280, 960).function("x").responsive().svg())
            .contains("@media (max-width:959px)").contains("@media (max-width:639px)").contains("@media (max-width:239px)");
        // the cross follows the levels: no cross on an icon, and none of its rules without crosshair()
        assertThat(CuPlot.plot().function("x").responsive().crosshair().svg()).contains(" .cu-xh{display:none}}");
        assertThat(CuPlot.plot().function("x").responsive().svg()).doesNotContain(".xh-text{font-size");
    }

    @Test
    void crosshairCarriesItsDataAndScript() throws Exception {
        String svg = CuPlot.plot().x(-2, 4).y(-5, 6).function("x^2 - 2x - 3").function("1/x").dashed()
            .function("sqrt(x)").crosshair().svg();
        Document doc = parse(svg);
        assertThat(svg).contains("<g class=\"cu-xh\" display=\"none\" data-frame=\"")
            .contains("data-parts=\"axes edges curves crossings\"")
            .contains(".xh-line{").contains("<script><![CDATA[").contains("]]></script>")
            .doesNotContain("<text");                              // the labels are made by the script, not before
        assertThat(doc.getElementsByTagName("script").getLength()).isOne();
        // the PNG is the picture before the script runs: the plain plot
        assertThat(CuPlot.plot().function("x^2 - 2x - 3").responsive().crosshair().png())
            .isEqualTo(CuPlot.plot().function("x^2 - 2x - 3").png());
        String fs = svg.replaceAll("(?s).*data-fs=\"([^\"]*)\".*", "$1");
        String[] functions = fs.split(";");
        assertThat(functions).hasSize(2);                          // the dashed one takes no part
        assertThat(functions[0]).startsWith("#1f77b4|5,");         // f(-2) = 5
        assertThat(functions[0].split("\\|")[1].split(",", -1)).hasSize(401);
        assertThat(functions[1]).contains("|,,");                  // sqrt of negative x: no value
        assertThat(List.of(CuPlot.g6(5), CuPlot.g6(1 / 3.0), CuPlot.g6(1234567), CuPlot.g6(-0.0001), CuPlot.g6(100)))
            .containsExactly("5", "0.333333", "1.23457e+06", "-0.0001", "100");
        assertThat(CuPlot.CROSSHAIR_JS).doesNotContainPattern("<[a-zA-Z]");   // SvgScope reads "<letter" as a tag
    }

    @Test
    void crosshairPartsFromJavaAndFromJson() {
        Map<String, Object> spec = new LinkedHashMap<>(Map.of("functions", List.of(Map.of("f", "x^2"))));
        assertThat(CuPlot.plot().function("x").crosshair("Axes", " curves").svg()).contains("data-parts=\"axes curves\"");
        assertThat(CuPlot.plot().function("x").crosshair(new String[0]).svg()).contains("data-parts=\"\"");
        spec.put("crosshair", true);
        assertThat(CuPlot.plotOf(spec).svg()).contains("data-parts=\"axes edges curves crossings\"");
        spec.put("crosshair", false);
        assertThat(CuPlot.plotOf(spec).svg()).doesNotContain("cu-xh");
        spec.put("crosshair", "edges, crossings");
        assertThat(CuPlot.plotOf(spec).svg()).contains("data-parts=\"edges crossings\"");
        spec.put("crosshair", " ");
        assertThat(CuPlot.plotOf(spec).svg()).contains("data-parts=\"\"");
        spec.put("crosshair", List.of("curves"));
        spec.put("responsive", true);
        assertThat(CuPlot.plotOf(spec).svg()).contains("data-parts=\"curves\"").contains("max-width:119px");
        spec.put("crosshair", 1);
        assertThatThrownBy(() -> CuPlot.plotOf(spec)).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("crosshair: true, false");
        assertThatThrownBy(() -> CuPlot.plot().crosshair("axes", "ticks"))
            .hasMessage("crosshair: unknown part 'ticks', expected some of [axes, edges, curves, crossings]");
    }

    private static Document parse(String svg) throws Exception {
        return DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(new ByteArrayInputStream(svg.getBytes(StandardCharsets.UTF_8)));
    }
}
