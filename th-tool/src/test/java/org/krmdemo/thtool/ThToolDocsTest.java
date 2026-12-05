package org.krmdemo.thtool;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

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
    void sectionsAreReplacedAndTheRestIsKept() {
        String doc = "before\n<!-- generated:examples -->\nold\n<!-- /generated:examples -->\nafter\n";
        String generated = ThToolDocs.generate(doc);
        assertThat(generated).startsWith("before\n<!-- generated:examples -->\n")
            .endsWith("<!-- /generated:examples -->\nafter\n").doesNotContain("old")
            .contains("$ th-tool eval '1 + 2 * 3'\n7\n");
        assertThat(ThToolDocs.generate(generated)).isEqualTo(generated);
    }
}
