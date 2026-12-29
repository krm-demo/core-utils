# Dumps and diffs

`CuDump`, `CuReconcile`, `CuAnsi` and `DumpTheme` in `org.krmdemo.core.dump`. Whatever Jackson can serialize can be
dumped: records, maps, collections, `java.time` values.

## YAML, in a terminal and as a picture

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

`.text()` is plain, `.ansi()` always has the escape sequences, `.html()` is a `<pre>` with colored spans, `.svg()`
a picture; `.terminal("title")` draws a terminal window around it, `.theme(DumpTheme.DARK)` dark colors. `.save(path)`
picks the format by the extension: `.svg`, `.html`, `.ansi`, anything else text.

## JSON

<!-- generated:example:json -->
```java
import org.krmdemo.core.dump.CuDump;

record Point(int x, int y, String label) {}
String json = CuDump.json(new Point(1, 2, "A")).text();   // pretty JSON, types kept
String html = CuDump.json(new Point(1, 2, "A")).html();   // <pre> with colored, escaped spans
System.out.println(json);
```

It prints:

```text
{
  "x": 1,
  "y": 2,
  "label": "A"
}
```
<!-- /generated:example:json -->

## What changed between two JSON files

<!-- generated:example:reconcile -->
```java
import com.fasterxml.jackson.databind.JsonNode;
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

`CuReconcile.of(before, after)` takes objects, maps, lists or Jackson trees. `matchBy("$.users", "id")` matches the
items of a list by a key (several keys too), `unordered("$.tags")` ignores the order, `ignore("$..updatedAt")` leaves
fields out. `changes()` is a list of `Change(kind, path, before, after)`, `isEqual()` says whether there is any,
`yaml()` and `json()` give a diff of the dumps (`.text()`, `.ansi()`, `.html()`, `.print(out)`, `.context(3)`).

## Terminal output as a picture

<!-- generated:example:ansi -->
```java
import org.krmdemo.core.dump.CuAnsi;
import org.krmdemo.core.dump.DumpTheme;
import java.nio.file.Files;
import java.nio.file.Path;

String colored = "This is a \u001B[31mred fragment\u001B[39m of text";   // what a program printed
System.out.println(CuAnsi.of(colored).text());                           // the text without the colors
String html = CuAnsi.of(colored).html();                                 // <pre> with a red span
Path svg = CuAnsi.of(colored).theme(DumpTheme.DARK).terminal("$ ./demo.sh")
    .save(Files.createTempDirectory("ansi").resolve("demo.svg"));        // a picture of the terminal
```

It prints:

```text
This is a red fragment of text
```
<!-- /generated:example:ansi -->
