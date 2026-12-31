---
name: core-utils
description: >-
  Write Java code with the library core-utils (Maven io.github.krm-demo:core-utils, Java 21+): math plots of
  y = f(x) and LaTeX formulas as SVG or PNG with no fonts, the Earth as a globe with named places (turning, or lit
  by the Sun on a date), a hanging chain (the catenary), a suspension or a cable-stayed bridge as SVG with its
  readings, 3-D surfaces, colored JSON and YAML dumps for a terminal, HTML or an
  SVG picture, diffs of two JSON or YAML documents with list items matched by a key, JSON and JSON Lines files,
  Reactor helpers that replay recorded events in time, and small collection and text utilities. Use it to pick the
  right class and its import, and for examples that compile as written.
license: Apache-2.0
metadata:
  author: krm-demo
  homepage: https://github.com/krm-demo/core-utils
---

# core-utils

A Java 21 library of utilities: pictures (plots, LaTeX), dumps and diffs of any object, JSON files, Reactor helpers.
Every class is in a package under `org.krmdemo.core` and most names start with `Cu`. Every example here and in
`references/` is a test of the library, written into these pages with its imports and what it prints, so it compiles
as written.

For the command line (templates, plots and formulas from the shell) use the skill **th-tool** instead.

## Add it

Look up the newest version on [Maven Central](https://central.sonatype.com/artifact/io.github.krm-demo/core-utils).
The group is `io.github.krm-demo`, with a hyphen.

```kotlin
dependencies {
    implementation("io.github.krm-demo:core-utils:<version>")   // Gradle (Kotlin DSL)
}
```

```xml
<dependency>
  <groupId>io.github.krm-demo</groupId>
  <artifactId>core-utils</artifactId>
  <version><!-- version --></version>
</dependency>
```

Jackson 3 (`tools.jackson.core:jackson-databind`, packages `tools.jackson.*`) and Reactor (`reactor-core`) come with
it: their types are in its API (since 21.100; older versions used Jackson 2, `com.fasterxml.jackson.*`). Nothing else is
needed, no AWT and no fonts (PNG pictures are drawn without them).

## Which class

| Task | Class | Package |
|---|---|---|
| a plot of y = f(x), data points, marked roots and extrema, SVG or PNG | `CuPlot` | `org.krmdemo.core.plot` |
| a LaTeX formula as SVG, PNG, HTML, Markdown or plain text | `LaTeX` | `org.krmdemo.core.plot` |
| a function written as text, like `x^2 - 2x - 3`, evaluated | `MathExpr` | `org.krmdemo.core.plot` |
| a 3D surface z = f(x, y), a globe, convex bodies | `CuSurface`, `CuGlobe`, `CuSpace` | `org.krmdemo.core.plot` |
| a hanging chain, a suspension or a cable-stayed bridge, with the readings of the catenary | `CuChain` | `org.krmdemo.core.plot` |
| any object as JSON or YAML: text, colored terminal, HTML, SVG | `CuDump`, `DumpTheme` | `org.krmdemo.core.dump` |
| what changed between two objects or JSON/YAML files | `CuReconcile` | `org.krmdemo.core.dump` |
| colored terminal output (ANSI) as text, HTML or SVG | `CuAnsi` | `org.krmdemo.core.dump` |
| JSON to objects and back, JSON Lines as a lazy stream | `CuJson` | `org.krmdemo.core.json` |
| files: read, write with parent folders, remove quietly | `CuFiles` | `org.krmdemo.core.io` |
| a JSON file as a `Flux`, a replay of recorded items in time | `CuFlux` | `org.krmdemo.core.reactive` |
| a `Mono` after a delay, at a time, flaky for tests | `CuMono` | `org.krmdemo.core.reactive` |
| collectors to linked or sorted sets and maps | `CuCollectors`, `CuStreams` | `org.krmdemo.core.collect` |
| words, multi-line joins, big letters (FIGlet) | `CuStrings`, `CuBanner` | `org.krmdemo.core.text` |

## Examples

Each example is the body of a method that may throw (`public static void main(String[] args) throws Exception`);
a `record` declared inside a method is fine in Java 21.

A plot with its roots and its vertex, saved as SVG and PNG:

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

A formula:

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

A map with dates as YAML, colored in a terminal, and as an SVG picture of a terminal for a README:

<!-- generated:example:yaml -->
```java
import org.krmdemo.core.dump.CuDump;
import org.krmdemo.core.dump.DumpTheme;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

Map<String, Object> order = new LinkedHashMap<>();
order.put("id", 42);
order.put("placed", LocalDate.of(2026, 12, 29));        // java.time values work: written as ISO text
order.put("items", List.of("pen", "paper"));
CuDump.yaml(order).print(System.out);                   // colored in a terminal, plain when redirected
Path svg = CuDump.yaml(order).theme(DumpTheme.LIGHT)
    .terminal("$ cat order.yaml")                       // a terminal window with a title
    .save(Files.createTempDirectory("dump").resolve("order.svg"));   // .svg, .html or text, by the extension
```

It prints:

```text
id: 42
placed: "2026-12-29"
items:
- pen
- paper
```
<!-- /generated:example:yaml -->

Two JSON files whose lists are matched by `id`:

<!-- generated:example:reconcile -->
```java
import tools.jackson.databind.JsonNode;
import org.krmdemo.core.dump.CuReconcile;
import org.krmdemo.core.json.CuJson;
import java.nio.file.Files;
import java.nio.file.Path;

Path dir = Files.createTempDirectory("diff");
Files.writeString(dir.resolve("before.json"), """
    {"users": [{"id": 7, "name": "Ann"}, {"id": 8, "name": "Bob"}]}""");
Files.writeString(dir.resolve("after.json"), """
    {"users": [{"id": 8, "name": "Bob"}, {"id": 7, "name": "Anna"}, {"id": 9, "name": "Eve"}]}""");
JsonNode before = CuJson.jsonTreeFromFile(dir.resolve("before.json").toFile());
JsonNode after = CuJson.jsonTreeFromFile(dir.resolve("after.json").toFile());
CuReconcile rec = CuReconcile.of(before, after)
    .matchBy("$.users", "id");                  // list items matched by their id, not by their position
rec.changes().forEach(System.out::println);     // one line per change, with its JsonPath
rec.yaml().print(System.out);                   // both as YAML, lines marked "-" and "+", colored in a terminal
```

It prints:

```text
~ $.users[?(@.id == 7)].name: "Ann" -> "Anna"
+ $.users[?(@.id == 9)]: {"id":9,"name":"Eve"}
  users:
  - id: 7
-   name: Ann
+   name: Anna
  - id: 8
    name: Bob
+ - id: 9
+   name: Eve
```
<!-- /generated:example:reconcile -->

A JSON Lines file of events replayed ten times faster than it was recorded:

<!-- generated:example:replay -->
```java
import org.krmdemo.core.reactive.CuFlux;
import reactor.core.publisher.Flux;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;

Path file = Files.createTempDirectory("replay").resolve("events.jsonl");   // a Path, not a File
Files.writeString(file, """
    {"ts": "2026-12-29T10:00:00Z", "type": "login"}
    {"ts": "2026-12-29T10:00:01Z", "type": "click"}
    {"ts": "2026-12-29T10:00:02Z", "type": "logout"}
    """);
record Event(Instant ts, String type) {}
Flux<Event> recorded = CuFlux.fluxOf(file, Event.class);              // JSON Lines or a JSON array, lazily
Flux<Event> replay = CuFlux.replayByTime(recorded, Event::ts, 10.0);  // 10 times faster than recorded
long start = System.nanoTime();
replay.doOnNext(e -> System.out.println(e.type()))                   // each one at its time
    .blockLast();                                                     // wait until the last one
long ms = (System.nanoTime() - start) / 1_000_000;                    // 2 s recorded: about 200 ms or more
System.out.println(ms >= 180 ? "replayed in about 0.2 s or more" : "too fast: " + ms + " ms");  // coarse clocks
```

It prints:

```text
login
click
logout
replayed in about 0.2 s or more
```
<!-- /generated:example:replay -->

Collectors:

<!-- generated:example:collectors -->
```java
import org.krmdemo.core.collect.CuCollectors;
import org.krmdemo.core.collect.CuStreams;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.SequencedSet;
import java.util.stream.Stream;

SequencedSet<String> firstSeen = Stream.of("b", "a", "b", "c").collect(CuCollectors.toLinkedSet());
NavigableMap<String, Integer> sorted = Map.of("b", 2, "a", 1).entrySet().stream()
    .collect(CuCollectors.toSortedMap());                       // a TreeMap from entries
List<Integer> reversed = CuStreams.reversedList(1, 2, 3);
System.out.println(firstSeen + " " + sorted + " " + reversed);
```

It prints:

```text
[b, a, c] {a=1, b=2} [3, 2, 1]
```
<!-- /generated:example:collectors -->

## Pitfalls

- **Imports**: the classes are in the packages of the table, never in `org.krmdemo.core` itself; `LaTeX` and
  `MathExpr` are in `org.krmdemo.core.plot`, `DumpTheme` next to `CuDump` in `org.krmdemo.core.dump`.
- **Backslashes**: a LaTeX backslash is written twice in a Java string, `"\\frac{1}{2}"`; in a text block too.
- **Colors**: `CuDump.print(System.out)` colors only on an interactive terminal and never with `NO_COLOR` set; use
  `.ansi()` for the escape sequences always, `.text()` for none.
- **YAML of dates**: `java.time` values are written as ISO text; YAML quotes them (`placed: "2026-12-29"`).
- **Paths, not files**: `CuFlux.fluxOf` and `CuJson.jsonStreamFromFile` take a `java.nio.file.Path`;
  `CuJson.jsonTreeFromFile` and `CuFiles` take a `java.io.File` (`path.toFile()`).
- **JSON Lines**: `CuJson.jsonStreamFromFile` holds the file open: close the stream (try-with-resources).
  `CuFlux.fluxOf` closes it by itself.
- **Replays**: `CuFlux.replayByTime` wants items sorted by time; for any order use `replayByTimeUnsorted`. `speed`
  `10.0` is ten times faster. In tests, `StepVerifier.withVirtualTime` replays hours in milliseconds.
- **List items in diffs** are compared by position unless `matchBy("$.users", "id")` (a JsonPath and the key) or
  `unordered("$.tags")` says otherwise; `ignore("$..updatedAt")` leaves a field out.
- **Pictures** have no fonts: every letter is an SVG `<path>`, so an SVG looks the same everywhere, also in `<img>`.
  `CuPlot` follows the light or dark mode of the viewer unless `.theme("light")` or `.theme("dark")`.

## More

One page per area, every example with its imports and output:

- [references/pictures.md](references/pictures.md): plots from code, from data and from a map; formulas; a hanging chain and bridges (`CuChain`)
- [references/dumps.md](references/dumps.md): JSON and YAML dumps, diffs, terminal output as pictures
- [references/json-files.md](references/json-files.md): JSON values, JSON Lines, files
- [references/collections-text.md](references/collections-text.md): collectors, words, banners
- [references/reactor.md](references/reactor.md): replays of recorded events, delayed and flaky `Mono`s

The JavaDoc of every class: https://krm-demo.github.io/core-utils/main/core-utils/index.html
