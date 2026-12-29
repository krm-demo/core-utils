package org.krmdemo.examples;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.krmdemo.core.dump.CuAnsi;
import org.krmdemo.core.dump.CuDump;
import org.krmdemo.core.dump.CuReconcile;
import org.krmdemo.core.dump.DumpTheme;
import org.krmdemo.core.json.CuJson;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Dumps and diffs: {@code skills/core-utils/references/dumps.md} */
class DumpsExamples extends SkillExample {

    @Test
    void yaml() throws Exception {
        // region yaml
        Map<String, Object> order = new LinkedHashMap<>();
        order.put("id", 42);
        order.put("placed", LocalDate.of(2026, 12, 29));        // java.time values work: written as ISO text
        order.put("items", List.of("pen", "paper"));
        CuDump.yaml(order).print(System.out);                   // colored in a terminal, plain when redirected
        Path svg = CuDump.yaml(order).theme(DumpTheme.LIGHT)
            .terminal("$ cat order.yaml")                       // a terminal window with a title
            .save(Files.createTempDirectory("dump").resolve("order.svg"));   // .svg, .html or text, by the extension
        // endregion
        assertThat(out()).isEqualTo("""
            id: 42
            placed: "2026-12-29"
            items:
            - pen
            - paper
            """);
        assertThat(Files.readString(svg)).startsWith("<svg");
    }

    @Test
    void json() {
        // region json
        record Point(int x, int y, String label) {}
        String json = CuDump.json(new Point(1, 2, "A")).text();   // pretty JSON, types kept
        String html = CuDump.json(new Point(1, 2, "A")).html();   // <pre> with colored, escaped spans
        System.out.println(json);
        // endregion
        assertThat(html).startsWith("<pre");
        assertThat(out()).isEqualTo("""
            {
              "x": 1,
              "y": 2,
              "label": "A"
            }
            """);
    }

    @Test
    void reconcile() throws Exception {
        // region reconcile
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
        // endregion
        assertThat(rec.isEqual()).isFalse();
        assertThat(out()).startsWith("""
            ~ $.users[?(@.id == 7)].name: "Ann" -> "Anna"
            + $.users[?(@.id == 9)]: {"id":9,"name":"Eve"}
            """);
    }

    @Test
    void ansi() throws Exception {
        // region ansi
        String colored = "This is a \u001B[31mred fragment\u001B[39m of text";   // what a program printed
        System.out.println(CuAnsi.of(colored).text());                           // the text without the colors
        String html = CuAnsi.of(colored).html();                                 // <pre> with a red span
        Path svg = CuAnsi.of(colored).theme(DumpTheme.DARK).terminal("$ ./demo.sh")
            .save(Files.createTempDirectory("ansi").resolve("demo.svg"));        // a picture of the terminal
        // endregion
        assertThat(out()).isEqualTo("This is a red fragment of text\n");
        assertThat(html).contains("red fragment");
        assertThat(Files.readString(svg)).startsWith("<svg");
    }
}
