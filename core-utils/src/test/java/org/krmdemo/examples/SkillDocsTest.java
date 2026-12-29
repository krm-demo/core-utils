package org.krmdemo.examples;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The pages of the Agent Skill {@code skills/core-utils} show every example of {@code org.krmdemo.examples} as it is,
 * with its imports and what it prints. When this test fails: {@code ./gradlew :core-utils:updateDocs}.
 */
class SkillDocsTest {

    @Test
    void pagesAreUpToDate() throws IOException {
        for (Map.Entry<Path, String> page : SkillDocs.expected().entrySet()) {
            assertThat(Files.readString(page.getKey()))
                .as("%s is behind its examples: run ./gradlew :core-utils:updateDocs", SkillDocs.ROOT.relativize(page.getKey()))
                .isEqualTo(page.getValue());
        }
    }

    @Test
    void everyExampleIsShownAndHasItsImports() throws IOException {
        String all = SkillDocs.pages().stream().map(p -> {
            try {
                return Files.readString(p);
            } catch (IOException ioEx) {
                throw new java.io.UncheckedIOException(ioEx);
            }
        }).collect(Collectors.joining("\n"));
        for (SkillDocs.Example ex : SkillDocs.examples().values()) {
            assertThat(all).as("the example %s is on a page", ex.id()).contains("<!-- generated:example:" + ex.id() + " -->");
            assertThat(ex.imports()).as("the example %s imports a class of core-utils", ex.id())
                .anyMatch(i -> i.startsWith("import org.krmdemo.core."));
        }
        assertThat(SkillDocs.examples().get("yaml").imports()).containsExactly(
            "import org.krmdemo.core.dump.CuDump;", "import org.krmdemo.core.dump.DumpTheme;",
            "import java.nio.file.Files;", "import java.nio.file.Path;", "import java.time.LocalDate;",
            "import java.util.LinkedHashMap;", "import java.util.List;", "import java.util.Map;");
    }

    @Test
    void theSkillIsShort() throws IOException {
        String md = Files.readString(SkillDocs.SKILL.resolve("SKILL.md"));
        long body = md.substring(md.indexOf("\n---\n", 4) + 5).lines().count();
        assertThat(body).as("the body of SKILL.md stays under 300 lines, like the skill of th-tool").isLessThan(300);
    }
}
