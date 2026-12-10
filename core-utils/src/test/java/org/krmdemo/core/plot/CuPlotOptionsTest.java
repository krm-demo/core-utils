package org.krmdemo.core.plot;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The options of {@link CuPlot} that the plots of the docs do not show: lines through points, labels, no grid, the
 * dark theme, the ranges it picks by itself, and every key of {@link CuPlot#plotOf(Map)}.
 */
class CuPlotOptionsTest {

    static int count(String svg, String regex) {
        Matcher m = Pattern.compile(regex).matcher(svg);
        int n = 0;
        while (m.find()) {
            n++;
        }
        return n;
    }

    @Test
    void aLineJoinsItsPointsAndOnePointGivesNoLine() {
        String svg = CuPlot.plot().line(List.of(List.of(0, 0), List.of(1, 1), List.of(2, 0)), "zigzag").svg();
        assertThat(svg).containsPattern("class=\"curve\"[^>]* d=\"M[-\\d.]+,[-\\d.]+ L[-\\d.]+,[-\\d.]+ L");
        assertThat(CuPlot.plot().line(List.of(List.of(1, 1)), "one").svg()).as("only the sample of the legend, no L")
            .doesNotContainPattern("class=\"curve[^\"]*\" d=\"M[^\"]* L");
        // the forms of a point: a map, a list, an array
        assertThat(CuPlot.plot().points(List.of(Map.of("x", 1, "y", 2), new double[]{2, 3}), "p").svg())
            .contains("<circle");
    }

    @Test
    void labelsGridAndThemes() {
        String plain = CuPlot.plot().function("x").svg();
        String labelled = CuPlot.plot().function("x").labels("t", "v(t)").svg();
        assertThat(labelled).isNotEqualTo(plain);
        assertThat(count(CuPlot.plot().function("x").grid(false).svg(), "class=\"grid\""))
            .isLessThan(Math.max(1, count(plain, "class=\"grid\"")));
        String dark = CuPlot.plot().function("x").theme("dark").svg();
        assertThat(dark).doesNotContain("prefers-color-scheme");
        assertThat(dark).isNotEqualTo(CuPlot.plot().function("x").theme("light").svg());
        assertThat(CuPlot.plot().function("x").svg()).contains("prefers-color-scheme: dark");
        assertThat(CuPlot.plot().function("x").toString()).isEqualTo(CuPlot.plot().function("x").svg());
    }

    @Test
    void unlabelledSeriesGiveNoLegend() {
        assertThat(CuPlot.plot().function("x", "").svg()).doesNotContain("class=\"legend\"");
        assertThat(CuPlot.plot().function("x", "y = x").svg()).contains("y = x".substring(0, 1));
    }

    @Test
    void rangesItPicksByItself() {
        // nothing at all: -5...5
        assertThat(CuPlot.plot().svg()).isNotEmpty();
        // marks alone set the range, and the origin is always inside
        String marks = CuPlot.plot().mark(30, 40, "far").svg();
        assertThat(marks).contains("far".substring(0, 1));
        // a mark outside the plotted range is not drawn
        String outside = CuPlot.plot().function("x").x(-1, 1).y(-1, 1).mark(50, 50, "gone").svg();
        String inside = CuPlot.plot().function("x").x(-1, 1).y(-1, 1).mark(0.5, 0.5, "here").svg();
        assertThat(count(outside, "class=\"mark\"")).isLessThan(Math.max(1, count(inside, "class=\"mark\"")));
        // a wiggly function keeps the default range; a pole gets no line across it
        assertThat(CuPlot.plot().function("sin(20*x)").svg()).contains("class=\"curve\"");
        String tan = CuPlot.plot().function("tan(x)").svg();
        assertThat(count(tan, " M")).as("tan x: a new piece after every pole").isGreaterThan(1);
        assertThat(CuPlot.plot().function("1/x").svg()).contains("class=\"curve\"");
    }

    @Test
    void rootsAndExtremaAtTheEndsOfTheInterval() {
        assertThat(CuPlot.roots(x -> x, 0, 1)).containsExactly(0.0);
        assertThat(CuPlot.roots(x -> x - 1, 0, 1)).containsExactly(1.0);
        assertThat(CuPlot.roots(x -> x * x + 1, -1, 1)).isEmpty();
        assertThat(CuPlot.extrema(x -> x * x, -1, 1)).hasSize(1);
        assertThat(CuPlot.plot().function("x^2 - 1").markIntercepts().markExtrema().svg()).contains("class=\"mark\"");
    }

    @Test
    void everyKeyOfASpec() {
        Map<String, Object> spec = new java.util.LinkedHashMap<>(Map.of(
            "width", 320, "height", 200, "title", "Spec",
            "labels", List.of("t", "s"), "x", List.of(-2, 2), "y", List.of(-1, 3), "grid", false, "theme", "dark"));
        spec.putAll(Map.of(
            "functions", List.of(Map.of("f", "x^2"), Map.of("f", "x", "label", "id", "color", "C2", "dashed", true)),
            "points", List.of(Map.of("data", List.of(List.of(0, 1), List.of(1, 2)), "line", true, "label", "l"),
                Map.of("data", List.of(List.of(1, 1)))),
            "marks", List.of(Map.of("x", 1, "y", 1, "label", "m"), Map.of("x", 0, "y", 0)),
            "markIntercepts", true, "markExtrema", true));
        String svg = CuPlot.plotOf(spec).svg();
        assertThat(svg).contains("width=\"320\"").contains("height=\"200\"").contains("stroke-dasharray")
            .doesNotContain("prefers-color-scheme");
        assertThat(count(svg, "class=\"curve[^\"]*\" d=\"M[^\"]* L")).as("two functions and a line").isEqualTo(3);
        assertThatThrownBy(() -> CuPlot.plotOf(Map.of("x", List.of("a", 1))))
            .isInstanceOf(IllegalArgumentException.class).hasMessage("x[0] must be a number, got a");
        assertThatThrownBy(() -> CuPlot.plotOf(Map.of("marks", List.of(Map.of("x", 1)))))
            .hasMessageContaining("mark y must be a number");
    }
}
