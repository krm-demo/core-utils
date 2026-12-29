# JSON and files

`CuJson` in `org.krmdemo.core.json` (one shared Jackson `ObjectMapper`, `CuJson.MAPPER`, with `java.time` support;
unknown fields are ignored) and `CuFiles` in `org.krmdemo.core.io`.

## JSON to objects and back

<!-- generated:example:json-values -->
```java
import com.fasterxml.jackson.databind.JsonNode;
import org.krmdemo.core.json.CuJson;
import java.time.Instant;
import java.util.Map;

record User(int id, String name, Instant created) {}
User ann = CuJson.jsonValueFromString("""
    {"id": 7, "name": "Ann", "created": "2026-12-29T10:00:00Z", "unknown": true}""", User.class);
Map<?, ?> map = CuJson.jsonValueFromString("{\"a\": [1, 2]}", Map.class);
JsonNode tree = CuJson.jsonTreeFromString("{\"a\": [1, 2]}");
System.out.println(ann);                        // unknown fields are ignored, java.time values work
System.out.println(CuJson.jsonString(ann));     // back to JSON
```

It prints:

```text
User[id=7, name=Ann, created=2026-12-29T10:00:00Z]
{"id":7,"name":"Ann","created":"2026-12-29T10:00:00Z"}
```
<!-- /generated:example:json-values -->

Also `jsonValueFromString(text, new TypeReference<List<User>>() {})`, `jsonTreeFromFile(file)`,
`jsonObjFromFile(file)` (a `Map`), `jsonArrFromFile(file)` (a `List`), and the same `...FromResource("/path")` for
the classpath.

## JSON Lines, lazily

<!-- generated:example:json-lines -->
```java
import org.krmdemo.core.json.CuJson;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.stream.Stream;

Path file = Files.createTempDirectory("jsonl").resolve("events.jsonl");    // a Path, not a File
Files.writeString(file, """
    {"ts": "2026-12-29T10:00:00Z", "type": "login"}
    {"ts": "2026-12-29T10:00:05Z", "type": "click"}
    """);
record Event(Instant ts, String type) {}
// a JSON array or JSON Lines, read lazily; close the stream: it holds the file open
try (Stream<Event> events = CuJson.jsonStreamFromFile(file, Event.class)) {
    events.forEach(e -> System.out.println(e.ts() + " " + e.type()));
}
```

It prints:

```text
2026-12-29T10:00:00Z login
2026-12-29T10:00:05Z click
```
<!-- /generated:example:json-lines -->

## Files

<!-- generated:example:files -->
```java
import org.krmdemo.core.io.CuFiles;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

Path dir = Files.createTempDirectory("files");
Path file = dir.resolve("deep/note.txt");
CuFiles.saveFileContent(file.toFile(), "hello");          // the parent folders are created
String text = CuFiles.loadFileAsText(file.toFile());
List<String> parts = CuFiles.pathPartsList(Path.of("a/b/c.txt"));
System.out.println(text + " " + parts);
CuFiles.removeSilent(dir.resolve("deep").toFile());       // a file or a whole folder, no exception
```

It prints:

```text
hello [a, b, c.txt]
```
<!-- /generated:example:files -->
