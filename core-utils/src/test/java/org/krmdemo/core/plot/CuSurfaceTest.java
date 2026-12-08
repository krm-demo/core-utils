package org.krmdemo.core.plot;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import javax.xml.parsers.DocumentBuilderFactory;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.DoubleBinaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.within;

class CuSurfaceTest {

    static final String BELL = "e^(-(x^2 + y^2)/2)";

    @Test
    void functionsOfTwoVariables() {
        DoubleBinaryOperator f = MathExpr.parseXY(BELL);
        assertThat(f.applyAsDouble(0, 0)).isEqualTo(1);
        assertThat(f.applyAsDouble(1, 1)).isCloseTo(Math.exp(-1), within(1e-12));
        assertThat(MathExpr.parseXY("xy + 2y - x").applyAsDouble(3, 5)).isEqualTo(15 + 10 - 3);
        assertThat(MathExpr.parseXY("sin(x) cos(y)").applyAsDouble(Math.PI / 2, 0)).isEqualTo(1);
        assertThatIllegalArgumentException().isThrownBy(() -> MathExpr.parseXY("x + z"))
            .withMessage("\"x + z\": unknown name 'z' (the variables are x and y; constants: pi, e) at 4");
        // one variable stays one variable
        assertThatIllegalArgumentException().isThrownBy(() -> MathExpr.parse("x + y"))
            .withMessage("\"x + y\": unknown name 'y' (the variable is x; constants: pi, e) at 4");
        assertThat(MathExpr.parse("x^2 - 2x - 3").at(1)).isEqualTo(-4);
    }

    @Test
    void aPlaneIsTheBaseOnly() {
        String svg = CuSurface.surface("0").grid(10, 5).svg();
        assertThat(classes(svg)).as("one shade: a flat surface is lit the same everywhere").hasSize(1);
        // every grid line fully visible: 3 + 3 lines of 121 samples
        assertThat(count(lines(svg), "M")).isEqualTo(6);
        assertThat(count(lines(svg), "L")).isEqualTo(6 * 120);
    }

    @Test
    void aKnownPointLandsWhereExpected() {
        CuSurface bell = CuSurface.surface(BELL).view(0, 30).scale(50).size(600, 500);
        double[] peak = bell.pixel(0, 0);
        double[] right = bell.pixel(1, 0);
        double[] near = bell.pixel(0, 2);
        double h = 3.2 * Math.cos(Math.toRadians(30));
        assertThat(peak[0]).as("the peak is in the middle").isCloseTo(300, within(0.5));
        assertThat(right[0] - peak[0]).isCloseTo(50, within(1e-9));
        assertThat(right[1] - peak[1]).isCloseTo(50 * h * (1 - Math.exp(-0.5)), within(1e-9));
        assertThat(near[1] - peak[1]).isCloseTo(50 * (2 * 0.5 + h * (1 - Math.exp(-2))), within(1e-9));
        assertThat(near[2]).as("y > 0 is nearer the eye at azimuth 0").isGreaterThan(bell.pixel(0, -2)[2]);
    }

    @Test
    void aLineBehindThePeakIsCut() {
        // the lines x = -3, 0, 3 and y = -3, 0, 3; from low, the peak hides the far half of x = 0 and of y = -3
        String low = lines(CuSurface.surface(BELL).grid(2, 1).view(0, 12).svg());
        String high = lines(CuSurface.surface(BELL).grid(2, 1).view(0, 80).svg());
        assertThat(count(high, "L")).as("from above everything is seen").isEqualTo(6 * 120);
        assertThat(count(low, "L")).isLessThan(6 * 120 - 40);
    }

    @Test
    void shadesAreQuantized() {
        String svg = CuSurface.surface(BELL).svg();
        Set<Integer> levels = classes(svg);
        assertThat(levels).hasSizeGreaterThan(6).allMatch(k -> k >= 0 && k < CuSurface.LEVELS);
        String css = CuSurface.surfaceCss();
        for (int k = 0; k < CuSurface.LEVELS; k++) {
            assertThat(css).contains(".cu-s" + k + "{fill:#");
        }
        assertThat(css).contains("@media (prefers-color-scheme: dark){.cu-s0{fill:#");
    }

    @Test
    void sizeBudgets() {
        String square = CuSurface.surface(BELL).svg();
        String disc = CuSurface.surface(BELL).disc(3.385).svg();
        assertThat(square.length() + disc.length()).as("a still pair").isLessThan(250 * 1024);
        assertThat(CuSurface.surface(BELL).spin().length()).as("24 frames of the square").isLessThan(1536 * 1024);
        assertThat(CuSurface.surface(BELL).disc(3.385).spin().length()).as("the round bell: only its radii turn")
            .isLessThan(300 * 1024);
    }

    @Test
    void wellFormedWithNoText() throws Exception {
        for (String svg : List.of(CuSurface.surface(BELL).title("z = e^{-(x^2+y^2)/2}").svg(),
            CuSurface.surface(BELL).disc(2).spin(8, 4))) {
            DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(new ByteArrayInputStream(svg.getBytes(StandardCharsets.UTF_8)));
            assertThat(svg).doesNotContain("<text").doesNotContain("@font-face").doesNotContain("<script");
        }
    }

    @Test
    void svgRasterDrawsIt() throws Exception {
        CuSurface bell = CuSurface.surface(BELL).view(0, 30);
        BufferedImage png = ImageIO.read(new ByteArrayInputStream(bell.png()));
        assertThat(png.getWidth()).isEqualTo(2 * bell.width());
        double[] p = bell.pixel(0, 1);
        int rgb = png.getRGB((int) (2 * p[0]), (int) (2 * p[1])) & 0xffffff;
        assertThat(rgb).as("the bell is painted, in blue").isNotEqualTo(0xffffff);
        assertThat(rgb & 0xff).isGreaterThan(rgb >> 16 & 0xff);
        // a spinning surface: its first frame
        BufferedImage first = ImageIO.read(new ByteArrayInputStream(SvgRaster.png(bell.spin())));
        assertThat(first.getRGB((int) (2 * p[0]), (int) (2 * p[1])) & 0xffffff).isNotEqualTo(0xffffff);
    }

    @Test
    void spinHasFramesAndStandsStillOnRequest() {
        String svg = CuSurface.surface(BELL).spin(12, 6);
        assertThat(count(svg, "<g class=\"cu-f cu-f")).isEqualTo(12);
        assertThat(svg).contains(" .cu-f{opacity:0;animation:cu-")
            .contains("-cu-spin 6s step-end infinite}").contains(" .cu-f0{opacity:1}").contains(" .cu-f11{animation-delay:5.5s}")
            .containsPattern("@media \\(prefers-reduced-motion: reduce\\)\\{#cu-\\w+ \\.cu-f\\{animation:none\\}#cu-\\w+ \\.cu-f0\\{opacity:1\\}\\}");
        String round = CuSurface.surface(BELL).disc(3).spin(12, 6);
        assertThat(count(round, "<g class=\"cu-c\">")).as("the round bell is painted once").isEqualTo(1);
        String saddle = CuSurface.surface("(x^2 - y^2)/9").disc(3).spin(12, 6);
        assertThat(count(saddle, "<g class=\"cu-c\">")).as("a saddle is not round: every frame").isEqualTo(12);
    }

    @Test
    void fromJson() {
        CuSurface s = CuSurface.surfaceOf(Map.of("f", BELL, "radius", 2.5, "polar", List.of(5, 6),
            "view", List.of(20, 40), "size", List.of(300, 200), "scale", 40, "title", "z"));
        assertThat(s).hasToString("z = " + BELL);
        assertThat(s.width()).isEqualTo(300);
        assertThat(s.height()).isEqualTo(200);
        assertThat(s.svg()).isEqualTo(CuSurface.surface(BELL).disc(2.5).polar(5, 6).view(20, 40).size(300, 200)
            .scale(40).title("z").svg());
        assertThat(CuSurface.surfaceOf(Map.of("f", "x y", "x", List.of(-1, 1), "grid", List.of(10, 2))).svg())
            .isEqualTo(CuSurface.surface("x y").rect(-1, 1, -3, 3).grid(10, 2).svg());
        assertThatIllegalArgumentException().isThrownBy(() -> CuSurface.surfaceOf(Map.of("x", List.of(0, 1))))
            .withMessageContaining("a surface needs \"f\"");
        assertThatIllegalArgumentException().isThrownBy(() -> CuSurface.surfaceOf(Map.of("f", BELL, "zScale", "tall")))
            .withMessage("\"zScale\" must be a number, not 'tall'");
    }

    @Test
    void mistakesAreExplained() {
        CuSurface s = CuSurface.surface(BELL);
        assertThatIllegalArgumentException().isThrownBy(() -> s.view(0, 90)).withMessageContaining("elevation");
        assertThatIllegalArgumentException().isThrownBy(() -> s.rect(1, 1, 0, 1)).withMessageContaining("is empty");
        assertThatIllegalArgumentException().isThrownBy(() -> s.grid(10, 11)).withMessageContaining("grid(10, 11)");
        assertThatIllegalArgumentException().isThrownBy(() -> s.disc(0)).withMessageContaining("radius");
        assertThatIllegalArgumentException().isThrownBy(() -> s.polar(0, 4)).withMessageContaining("polar(0, 4)");
        assertThatIllegalArgumentException().isThrownBy(() -> s.size(10, 10)).withMessageContaining("size(10, 10)");
        assertThatIllegalArgumentException().isThrownBy(() -> s.spin(2, 1)).withMessageContaining("4 to 120 frames");
        assertThatIllegalArgumentException().isThrownBy(() -> CuSurface.surface("x +")).withMessageContaining("at 3");
        // a pole is drawn flat, not as a broken picture
        assertThat(CuSurface.surface("1/(x^2 + y^2)").svg()).doesNotContain("NaN").doesNotContain("Infinity");
    }

    @Test
    void embeddedPaths() {
        CuSurface s = CuSurface.surface(BELL).size(300, 200);
        assertThat(s.paths(10, 20)).startsWith("<g transform=\"translate(10,20)\">").doesNotContain("<style");
        assertThat(s.spinPaths(10, 20, 8)).contains("<g class=\"cu-f cu-f7\">");
        assertThat(CuSurface.surfaceSpinCss(8, 4)).contains(".cu-f7{animation-delay:3.5s}");
    }

    // --------------------------------------------------------------------------------------------

    private static Set<Integer> classes(String svg) {
        Set<Integer> levels = new TreeSet<>();
        Matcher m = Pattern.compile("<path class=\"cu-s(\\d+)\"").matcher(svg);
        while (m.find()) {
            levels.add(Integer.parseInt(m.group(1)));
        }
        return levels;
    }

    private static String lines(String svg) {
        Matcher m = Pattern.compile("<path class=\"cu-ln\" d=\"([^\"]*)\"").matcher(svg);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            sb.append(m.group(1));
        }
        return sb.toString();
    }

    private static int count(String text, String what) {
        int n = 0;
        for (int i = text.indexOf(what); i >= 0; i = text.indexOf(what, i + what.length())) {
            n++;
        }
        return n;
    }
}
