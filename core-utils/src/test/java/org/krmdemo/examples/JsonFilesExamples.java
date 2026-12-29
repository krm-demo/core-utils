package org.krmdemo.examples;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.krmdemo.core.io.CuFiles;
import org.krmdemo.core.json.CuJson;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/** JSON and files: {@code skills/core-utils/references/json-files.md} */
class JsonFilesExamples extends SkillExample {

    @Test
    void jsonValues() {
        // region json-values
        record User(int id, String name, Instant created) {}
        User ann = CuJson.jsonValueFromString("""
            {"id": 7, "name": "Ann", "created": "2026-12-29T10:00:00Z", "unknown": true}""", User.class);
        Map<?, ?> map = CuJson.jsonValueFromString("{\"a\": [1, 2]}", Map.class);
        JsonNode tree = CuJson.jsonTreeFromString("{\"a\": [1, 2]}");
        System.out.println(ann);                        // unknown fields are ignored, java.time values work
        System.out.println(CuJson.jsonString(ann));     // back to JSON
        // endregion
        assertThat(map.get("a")).isEqualTo(List.of(1, 2));
        assertThat(tree.get("a").size()).isEqualTo(2);
        assertThat(out()).isEqualTo("""
            User[id=7, name=Ann, created=2026-12-29T10:00:00Z]
            {"id":7,"name":"Ann","created":"2026-12-29T10:00:00Z"}
            """);
    }

    @Test
    void jsonLines() throws Exception {
        // region json-lines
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
        // endregion
        assertThat(out()).isEqualTo("2026-12-29T10:00:00Z login\n2026-12-29T10:00:05Z click\n");
    }

    @Test
    void files() throws Exception {
        // region files
        Path dir = Files.createTempDirectory("files");
        Path file = dir.resolve("deep/note.txt");
        CuFiles.saveFileContent(file.toFile(), "hello");          // the parent folders are created
        String text = CuFiles.loadFileAsText(file.toFile());
        List<String> parts = CuFiles.pathPartsList(Path.of("a/b/c.txt"));
        System.out.println(text + " " + parts);
        CuFiles.removeSilent(dir.resolve("deep").toFile());       // a file or a whole folder, no exception
        // endregion
        assertThat(out()).isEqualTo("hello [a, b, c.txt]\n");
        assertThat(dir.resolve("deep")).doesNotExist();
    }
}
