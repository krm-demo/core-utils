package org.krmdemo.thtool;

import org.junit.jupiter.api.Test;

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
            assertThat(doc.getValue()).as("%s has generated sections", doc.getKey()).contains("<!-- generated:");
        }
    }

    @Test
    void theReadmeHasTheWholeHelpAndEveryExample() throws IOException {
        String readme = ThToolDocs.expected().get(Path.of("th-tool/README.md"));
        assertThat(readme).contains(ThToolHelp.plainHelp().stripTrailing());
        for (String command : new String[] {"eval", "process", "process-dir", "example"}) {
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
    void sectionsAreReplacedAndTheRestIsKept() {
        String doc = "before\n<!-- generated:examples -->\nold\n<!-- /generated:examples -->\nafter\n";
        String generated = ThToolDocs.generate(doc);
        assertThat(generated).startsWith("before\n<!-- generated:examples -->\n")
            .endsWith("<!-- /generated:examples -->\nafter\n").doesNotContain("old")
            .contains("$ th-tool eval '1 + 2 * 3'\n7\n");
        assertThat(ThToolDocs.generate(generated)).isEqualTo(generated);
    }
}
