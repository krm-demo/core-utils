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

## The Earth with your cities

<!-- generated:example:globe -->
```java
import org.krmdemo.core.plot.CuGlobe;
import java.nio.file.Files;
import java.nio.file.Path;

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
```
<!-- /generated:example:globe -->

`CuGlobe.globeOf(map)` takes the same keys as the JSON of th-tool: `places`, `center`, `fromSun`, `transparent`,
`style` (`atlas`, `paper`, `ink`), `grid`, `tropics`, `size`.

## A hanging chain or a bridge

<!-- generated:example:chain -->
```java
import org.krmdemo.core.plot.CuChain;
import java.nio.file.Files;
import java.nio.file.Path;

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
```

It prints:

```text
a = 36.91, sag = 39.85, lowest x = 44.49, tension at the left end = 67.13
```
<!-- /generated:example:chain -->

The ends are (0, 0) and (`span`, `rise`), the tops of the posts or towers. Give one of `.length(L)`, `.sag(s)` (the most
below the line between the ends) or `.parameter(a)`; without them the sag is a quarter of the span. A length not longer
than the distance between the ends throws `IllegalArgumentException`. The readings: `a()`, `length()`, `sag()`,
`lowest()` (`{x, y}`, it may lie outside the span), `angles()` (at the ends, degrees), `tension(x)`, `horizontalTension()`,
`y(x)`; `.weight(w)` scales the tensions. `.links(8)` draws 8 straight links (`joints()`), `.sway()` a gentle sway,
`.size(width, height)` the pixels (640 x 360 by default). Cabins and planks weigh nothing.

<!-- generated:example:bridges -->
```java
import org.krmdemo.core.plot.CuChain;
import java.util.Map;

String suspension = CuChain.suspension().span(100).sag(11).svg();        // a parabola: H = w·d²/(8·sag)
String stayed = CuChain.cableStayed().stays("harp", 7).svg();           // straight stays: "fan" or "harp"
String fromMap = CuChain.chainOf(Map.of(                                 // the same keys as in JSON for th-tool
    "kind", "chain", "span", 100, "length", 130, "scene", "valley", "cabins", 2)).svg();   // a cable car
```
<!-- /generated:example:bridges -->

`CuChain.suspension()` is a parabola (the weight along the deck), `CuChain.cableStayed()` has no curve, so its readings
throw `IllegalStateException`. The keys of `chainOf`: `kind` (`chain`, `suspension`, `stayed`), `span`, `rise`,
`length`, `sag`, `a`, `weight`, `links`, `cabins`, `look`, `scene`, `stays`, `stayCount`, `marks`, `parabola`, `sway`,
`size` (`[width, height]`).

