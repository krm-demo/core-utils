package org.krmdemo.core.dump;

import org.junit.jupiter.api.Test;
import org.krmdemo.core.json.CuJson;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Read-only properties, highlights by JsonPath and filters of {@link CuDump}.
 */
class CuDumpMarksTest {

    record Task(String name, long seconds, boolean done) {
        public String getDurationText() {
            return seconds / 60 + " min " + seconds % 60 + " sec";
        }
    }

    record Plan(String title, List<Task> tasks) {
        public boolean isHasTasks() {
            return !tasks.isEmpty();
        }
    }

    static final Plan PLAN = new Plan("release", List.of(
        new Task("build", 83, true),
        new Task("deploy", 20, false)));

    /** the tokens of the dump as text, with [r ...] around read-only and [h ...] around highlighted ones */
    static String marked(CuDump dump) {
        return dump.lines().stream().map(line -> line.stream().map(token -> {
            String text = token.text();
            if (token.highlighted()) {
                text = "[h " + text + "]";
            }
            if (token.readOnly()) {
                text = "[r " + text + "]";
            }
            return text;
        }).collect(Collectors.joining())).collect(Collectors.joining("\n"));
    }

    @Test
    void readOnlyKeysByDefault() {
        String json = marked(CuDump.json(PLAN));
        assertThat(json).contains(
            "[r \"][r durationText][r \":] \"1 min 23 sec\"",
            "[r \"][r hasTasks][r \":] true",
            "\"name\": \"build\"");
        assertThat(json).doesNotContain("[r \"][r name]", "[h ");
        // the text without marks is the same as always
        assertThat(CuDump.json(PLAN).text()).isEqualTo(CuDump.json(PLAN).readOnly(CuDump.ReadOnly.PLAIN).text());
    }

    @Test
    void readOnlyKeysAndValues() {
        String json = marked(CuDump.json(PLAN).readOnly(CuDump.ReadOnly.KEY_AND_VALUE));
        assertThat(json).contains("[r durationText][r \":] [r \"][r 1 min 23 sec][r \"]", "[r hasTasks][r \":] [r true]");
    }

    @Test
    void readOnlyPlain() {
        assertThat(marked(CuDump.json(PLAN).readOnly(CuDump.ReadOnly.PLAIN))).doesNotContain("[r ");
    }

    @Test
    void readOnlyInYaml() {
        String yaml = marked(CuDump.yaml(PLAN));
        assertThat(yaml).contains("[r durationText]: 1 min 23 sec", "[r hasTasks]: true", "title: release");
    }

    @Test
    void aTreeHasNoReadOnlyProperties() {
        assertThat(marked(CuDump.json(CuJson.MAPPER.valueToTree(PLAN)))).doesNotContain("[r ");
    }

    @Test
    void highlightByJsonPath() {
        String json = marked(CuDump.json(PLAN).highlight("$.tasks[?(@.done == false)].name"));
        assertThat(json).contains("[h \"][h name][h \":] [h \"][h deploy][h \"]", "\"name\": \"build\"");

        String keys = marked(CuDump.json(PLAN).highlight("$.title", CuDump.Part.KEY));
        assertThat(keys).contains("[h \"][h title][h \":] \"release\"");

        String values = marked(CuDump.json(PLAN).highlight("$.tasks[1]", CuDump.Part.VALUE));
        assertThat(values).contains("[h {]", "[h \"][h seconds][h \":] [h 20]", "[h }]");
    }

    @Test
    void onlyAndExcept() {
        assertThat(CuDump.json(PLAN).only("$.tasks[*].name").text()).isEqualTo("""
            {
              "tasks": [
                {
                  "name": "build"
                },
                {
                  "name": "deploy"
                }
              ]
            }""");
        assertThat(CuDump.json(PLAN).except("$.tasks", "$..hasTasks").text()).isEqualTo("""
            {
              "title": "release"
            }""");
    }

    @Test
    void marksFollowTheFilter() {
        // the first task is left out: the second becomes tasks[0], its read-only key and highlight move with it
        String json = marked(CuDump.json(PLAN).except("$.tasks[0]").highlight("$.tasks[1].seconds"));
        assertThat(json).contains("[h \"][h seconds][h \":] [h 20]", "[r durationText][r \":] \"0 min 20 sec\"")
            .doesNotContain("build");
    }

    @Test
    void renderedMarks() {
        CuDump dump = CuDump.json(PLAN).highlight("$.title");
        assertThat(dump.ansi()).contains("\u001B[3;33mdurationText\u001B[0m", "\u001B[32;43mrelease\u001B[0m");
        assertThat(dump.html()).contains(
            "<span style=\"color:#9a6700;font-style:italic\">durationText</span>",
            "<span style=\"color:#008000;background:#fff3a3\">release</span>");
        assertThat(dump.theme(DumpTheme.LIGHT.withMode(DumpTheme.Mode.CSS_CLASSES)).html()).contains(
            "<span class=\"cu-dump-key cu-dump-read-only\">durationText</span>",
            "<span class=\"cu-dump-string cu-dump-highlight\">release</span>");
        assertThat(dump.svg()).contains("font-style:italic", "style=\"fill:#fff3a3\"");
        // PLAIN shows no marks
        assertThat(dump.theme(DumpTheme.PLAIN).html()).doesNotContain("italic", "#fff3a3", "<span");
    }

    @Test
    void badJsonPathFailsAtOnce() {
        assertThatThrownBy(() -> CuDump.json(Map.of()).highlight("$.[unclosed"))
            .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("not a JsonPath: $.[unclosed");
        // the parser of JsonPath fails inside on "$[": its exception is not a message for people
        assertThatThrownBy(() -> CuDump.json(Map.of("a", 1)).highlight("$["))
            .isInstanceOf(IllegalArgumentException.class).hasMessage("not a JsonPath: $[");
    }
}
