package org.krmdemo.examples;

import org.junit.jupiter.api.Test;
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
}
