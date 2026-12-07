package org.krmdemo.thtool;

import org.junit.jupiter.api.Test;
import org.krmdemo.core.dump.CuAnsi;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The README of th-tool and {@code docs/jbang-installation.md} repeat the help and the examples word for word.
 * When this test fails: {@code ./gradlew :th-tool:updateDocs}.
 */
class ThToolDocsTest {

    @Test
    void generatedSectionsAreUpToDate() throws IOException {
        for (Map.Entry<Path, String> doc : ThToolDocs.expected().entrySet()) {
            assertThat(Files.readString(doc.getKey()))
                .as("%s is behind the help: run ./gradlew :th-tool:updateDocs", doc.getKey())
                .isEqualTo(doc.getValue());
            if (doc.getKey().toString().endsWith(".md")) {
                assertThat(doc.getValue()).as("%s has generated sections", doc.getKey()).contains("<!-- generated:");
            }
        }
    }

    @Test
    void theReadmeHasTheWholeHelpAndEveryExample() throws IOException {
        String readme = ThToolDocs.expected().get(Path.of("th-tool/README.md"));
        assertThat(readme).contains(ThToolHelp.plainHelp().stripTrailing());
        for (String command : new String[] {"eval", "process", "process-dir", "diff", "ansi", "example"}) {
            assertThat(readme).contains(ThToolHelp.plainHelp(command).stripTrailing());
        }
        String guide = ThToolDocs.expected().get(Path.of("docs/jbang-installation.md"));
        for (ThToolExamples.Example ex : ThToolExamples.ALL) {
            assertThat(readme).contains("$ " + ex.command() + "\n");
            assertThat(guide).contains("$ " + ex.command() + "\n");
        }
    }

    @Test
    void theReadmesShowOnlyTestedExamples() throws IOException {
        Set<String> tested = ThToolExamples.ALL.stream().map(ThToolExamples.Example::command).collect(Collectors.toCollection(HashSet::new));
        tested.add("th-tool --help");
        for (String readme : List.of("README.md", "examples/README.md")) {
            List<String> lines = Files.readAllLines(Path.of(readme)).stream()
                .filter(line -> line.contains("jbang th-tool@krm-demo/core-utils "))
                .map(line -> line.replace("jbang th-tool@krm-demo/core-utils ", "th-tool ").replaceFirst("\\s{2,}# .*$", ""))
                .toList();
            assertThat(lines).as("the th-tool lines of %s", readme).isNotEmpty();
            assertThat(tested).as("%s: every th-tool line is an example that ThToolExamplesIT runs", readme)
                .containsAll(lines);
        }
    }

    @Test
    void theHelpPictureShowsTheCommandsInColors() {
        String svg = ThToolDocs.helpSvg();
        assertThat(svg).startsWith("<svg ").contains("aria-label=\"$ th-tool --help\"", "<desc>th-tool - ", "ansi ")
            .doesNotContain("Variables in expressions", "\u001B");
        assertThat(ThToolHelp.coloredHelp()).contains("\u001B[");
        assertThat(CuAnsi.strip(ThToolHelp.coloredHelp())).isEqualTo(ThToolHelp.plainHelp().stripTrailing());
    }

    @Test
    void theAnsiPageHasTheHexdumpOfItsExample() {
        assertThat(AnsiDocs.hexdump(AnsiDocs.RED_FRAGMENT.getBytes(java.nio.charset.StandardCharsets.UTF_8)))
            .isEqualTo("""
                00000000  54 68 69 73 20 69 73 20  61 20 1b 5b 33 31 6d 72  |This is a .[31mr|
                00000010  65 64 20 66 72 61 67 6d  65 6e 74 1b 5b 33 39 6d  |ed fragment.[39m|
                00000020  20 6f 66 20 74 65 78 74  0a                       | of text.|
                00000029
                """);
        assertThat(AnsiDocs.section("ansi-html")).contains("<span style=\"color:#cd3131\">red fragment</span>");
        assertThat(AnsiDocs.section("no-such")).isNull();
        assertThat(AnsiDocs.pictures()).hasSize(11).allSatisfy((path, content) -> assertThat(content)
            .startsWith(path.toString().endsWith(".cast") ? "{\"version\": 2" : "<svg "));
        assertThat(AnsiDocs.pictures().get(AnsiDocs.IMAGES.resolve("test-run.svg"))).contains("@keyframes");
    }

    @Test
    void sectionsAreReplacedAndTheRestIsKept() {
        String doc = "before\n<!-- generated:examples -->\nold\n<!-- /generated:examples -->\nafter\n";
        String generated = ThToolDocs.generate(doc);
        assertThat(generated).startsWith("before\n<!-- generated:examples -->\n")
            .endsWith("<!-- /generated:examples -->\nafter\n").doesNotContain("old")
            .contains("$ th-tool eval '1 + 2 * 3'\n7\n");
        assertThat(ThToolDocs.generate(generated)).isEqualTo(generated);
    }
}
