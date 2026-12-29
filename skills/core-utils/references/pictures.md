# Pictures and formulas

`CuPlot` and `LaTeX` in `org.krmdemo.core.plot`. Every picture is SVG with no fonts (letters are paths), and PNG
bytes drawn without AWT.

## A plot of a function

<!-- generated:example:plot -->
```java
import org.krmdemo.core.plot.CuPlot;
import java.nio.file.Files;
import java.nio.file.Path;

CuPlot plot = CuPlot.plot()
    .title("y = x^2 - 2x - 3")
    .function("x^2 - 2x - 3")       // written the way people write it
    .markIntercepts()               // the roots (-1, 0), (3, 0) and (0, -3), found and labelled
    .markExtrema();                 // the vertex (1, -4)
Path dir = Files.createTempDirectory("plot");
Files.writeString(dir.resolve("parabola.svg"), plot.svg());   // no fonts: every letter is a path
Files.write(dir.resolve("parabola.png"), plot.png());         // PNG bytes, no AWT needed
System.out.println(Files.size(dir.resolve("parabola.png")) > 0 ? "saved parabola.svg and parabola.png" : "?");
```

It prints:

```text
saved parabola.svg and parabola.png
```
<!-- /generated:example:plot -->

Functions are written as people write them: `x^2 - 2x - 3`, `sin(x)/x`, `e^(-x^2/2)`, `abs(x)`. Titles and labels
take LaTeX math. `.x(min, max)` and `.y(min, max)` set the ranges, `.mark(x, y, "label")` adds a point,
`.responsive()` gives one file with five levels of detail, `.theme("light")` fixes the colors.

## Data points with a curve

<!-- generated:example:plot-data -->
```java
import org.krmdemo.core.plot.CuPlot;
import java.util.List;

String svg = CuPlot.plot(640, 400)
    .labels("t, s", "v, m/s")
    .points(List.of(List.of(0, 0), List.of(1, 9.8), List.of(2, 19.6)), "measured")   // [[x, y], ...]
    .function("9.8 * x")                                                            // a curve on top
    .svg();
```
<!-- /generated:example:plot-data -->

Points are `[[x, y], ...]` or maps with `x` and `y`; `.line(points, label)` joins them, `.dashed()` dashes the last
series.

## A plot from a map

<!-- generated:example:plot-spec -->
```java
import org.krmdemo.core.plot.CuPlot;
import java.util.List;
import java.util.Map;

// the same plot from a map (or a JSON file read into a map), as th-tool takes it
String svg = CuPlot.plotOf(Map.of(
    "title", "y = \\sin x",
    "functions", List.of(Map.of("f", "sin(x)", "label", "y = \\sin x")),
    "x", List.of(-6.3, 6.3))).svg();
```
<!-- /generated:example:plot-spec -->

The keys of the map, all optional: `title`, `x`, `y`, `labels`, `theme`, `width`, `height`, `grid`,
`markIntercepts`, `markExtrema`, `functions` (`f`, `label`, `color`, `dashed`), `points` (`data`, `label`, `line`),
`marks` (`x`, `y`, `label`), `responsive`, `crosshair`. Read a JSON file into a `Map` with `CuJson` to keep the
plot in a file.

## A formula

<!-- generated:example:latex -->
```java
import org.krmdemo.core.plot.LaTeX;

LaTeX euler = LaTeX.of("e^{i\\pi} + 1 = 0");
String svg = euler.svg();          // a picture: every letter a path, laid out like LaTeX
byte[] png = euler.png();          // the same picture as PNG bytes
String md = euler.md();            // $…$ for GitHub Markdown
System.out.println(euler.plain()); // the formula as plain text
```

It prints:

```text
e^(iπ) + 1 = 0
```
<!-- /generated:example:latex -->

`LaTeX.of(...)` takes math mode; `.size(28)` the font size, `.paths(x, y, "middle")` the `<path>`s for an SVG of
your own, `.html()` an inline SVG, `.katex()` the source for KaTeX. `LaTeX.text("any words")` draws plain text.
