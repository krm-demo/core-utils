package org.krmdemo.examples;

import org.junit.jupiter.api.Test;
import org.krmdemo.core.plot.CuChain;
import org.krmdemo.core.plot.CuGlobe;
import org.krmdemo.core.plot.CuPlot;
import org.krmdemo.core.plot.LaTeX;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Pictures and formulas: {@code skills/core-utils/references/pictures.md} */
class PicturesExamples extends SkillExample {

    @Test
    void plot() throws Exception {
        // region plot
        CuPlot plot = CuPlot.plot()
            .title("y = x^2 - 2x - 3")
            .function("x^2 - 2x - 3")       // written the way people write it
            .markIntercepts()               // the roots (-1, 0), (3, 0) and (0, -3), found and labelled
            .markExtrema();                 // the vertex (1, -4)
        Path dir = Files.createTempDirectory("plot");
        Files.writeString(dir.resolve("parabola.svg"), plot.svg());   // no fonts: every letter is a path
        Files.write(dir.resolve("parabola.png"), plot.png());         // PNG bytes, no AWT needed
        System.out.println(Files.size(dir.resolve("parabola.png")) > 0 ? "saved parabola.svg and parabola.png" : "?");
        // endregion
        assertThat(out()).isEqualTo("saved parabola.svg and parabola.png\n");
        assertThat(Files.readString(dir.resolve("parabola.svg"))).startsWith("<svg").contains("<path").doesNotContain("<text");
    }

    @Test
    void plotOfData() {
        // region plot-data
        String svg = CuPlot.plot(640, 400)
            .labels("t, s", "v, m/s")
            .points(List.of(List.of(0, 0), List.of(1, 9.8), List.of(2, 19.6)), "measured")   // [[x, y], ...]
            .function("9.8 * x")                                                            // a curve on top
            .svg();
        // endregion
        assertThat(svg).startsWith("<svg").contains("measured");
    }

    @Test
    void plotFromSpec() {
        // region plot-spec
        // the same plot from a map (or a JSON file read into a map), as th-tool takes it
        String svg = CuPlot.plotOf(Map.of(
            "title", "y = \\sin x",
            "functions", List.of(Map.of("f", "sin(x)", "label", "y = \\sin x")),
            "x", List.of(-6.3, 6.3))).svg();
        // endregion
        assertThat(svg).startsWith("<svg");
    }

    @Test
    void latex() throws Exception {
        // region latex
        LaTeX euler = LaTeX.of("e^{i\\pi} + 1 = 0");
        String svg = euler.svg();          // a picture: every letter a path, laid out like LaTeX
        byte[] png = euler.png();          // the same picture as PNG bytes
        String md = euler.md();            // $…$ for GitHub Markdown
        System.out.println(euler.plain()); // the formula as plain text
        // endregion
        assertThat(svg).startsWith("<svg");
        assertThat(png).isNotEmpty();
        assertThat(md).startsWith("$");
        assertThat(out()).isEqualTo("e^(iπ) + 1 = 0\n");
    }

    @Test
    void chain() throws Exception {
        // region chain
        // a chain over a gorge: the ends 100 apart, the right one 20 higher, 135 long
        CuChain chain = CuChain.chain().span(100).rise(20).length(135)
            .look("chain")          // rope (the default), chain, footbridge, bridge
            .scene("gorge")         // gorge (the default), river, valley (a cable car), none
            .marks()                // h (the sag), a, s and the point where the tangent is at 45°
            .parabola();            // the parabola of the same sag, dashed
        Path file = Files.createTempDirectory("chain").resolve("chain.svg");
        Files.writeString(file, chain.svg());                      // light and dark, no JavaScript
        System.out.printf(java.util.Locale.ROOT, "a = %.2f, sag = %.2f, lowest x = %.2f, tension at the left end = %.2f%n",
            chain.a(), chain.sag(), chain.lowest()[0], chain.tension(0));
        // endregion
        assertThat(out()).isEqualTo("a = 36.91, sag = 39.85, lowest x = 44.49, tension at the left end = 67.13\n");
        assertThat(Files.readString(file)).startsWith("<svg").contains("aria-label=\"45°\"");
    }

    @Test
    void bridges() {
        // region bridges
        String suspension = CuChain.suspension().span(100).sag(11).svg();        // a parabola: H = w·d²/(8·sag)
        String stayed = CuChain.cableStayed().stays("harp", 7).svg();           // straight stays: "fan" or "harp"
        String fromMap = CuChain.chainOf(Map.of(                                 // the same keys as in JSON for th-tool
            "kind", "chain", "span", 100, "length", 130, "scene", "valley", "cabins", 2)).svg();   // a cable car
        // endregion
        assertThat(List.of(suspension, stayed, fromMap)).allMatch(svg -> svg.startsWith("<svg"));
    }

    @Test
    void globe() throws Exception {
        // region globe
        // four cities, seen from the Sun today: the day side in front, the night side seen through the globe
        CuGlobe globe = CuGlobe.globe()
            .fromSun(java.time.LocalDate.now().toString())   // "2026-12-30", or "2026-12-30T18:00" for that hour (UTC)
            .transparent(0.4)
            .place("Paris", 48.86, 2.35)
            .place("Tokyo", 35.68, 139.69)
            .place("New York", 40.71, -74.01)
            .place("Sydney", -33.87, 151.21);
        Path file = Files.createTempDirectory("globe").resolve("cities.svg");
        Files.writeString(file, globe.svg());     // .center(lat, lon) instead of .fromSun: turned to a point
        String turning = globe.spin();            // turns in a loop, CSS only (one day in 14.4 s with .fromSun)
        byte[] png = globe.png();
        // endregion
        assertThat(Files.readString(file)).startsWith("<svg");
        assertThat(turning).contains("@keyframes");
        assertThat(png).isNotEmpty();
    }
}
