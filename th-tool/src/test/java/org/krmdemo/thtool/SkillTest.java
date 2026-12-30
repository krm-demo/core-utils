package org.krmdemo.thtool;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The Agent Skill {@code skills/th-tool}: {@code SKILL.md} follows the specification of
 * <a href="https://agentskills.io/specification">agentskills.io</a>, its links lead to files of the skill, and its
 * examples work as written. The generated references are checked by {@link ThToolDocsTest}, the gallery they show by
 * {@code GalleryExampleTest}, the examples of the help by {@code ThToolExamplesIT}.
 */
class SkillTest {

    private static final Path SKILL_MD = SkillDocs.SKILL.resolve("SKILL.md");

    @Test
    void frontmatter() throws IOException {
        String md = Files.readString(SKILL_MD);
        assertThat(md).startsWith("---\n");
        String front = md.substring(4, md.indexOf("\n---\n", 4));
        assertThat(front).contains("name: th-tool\n");
        assertThat(SkillDocs.SKILL.getFileName()).as("the name is the name of the directory").hasToString("th-tool");
        Matcher description = Pattern.compile("description: >-\\n((?:  .*\\n?)+)").matcher(front);
        assertThat(description.find()).isTrue();
        String text = description.group(1).replaceAll("\\s+", " ").strip();
        assertThat(text).hasSizeBetween(100, 1024).contains("th-tool", "LaTeX", "plot", "template", "SVG");
        long bodyLines = md.substring(md.indexOf("\n---\n", 4) + 5).lines().count();
        assertThat(bodyLines).as("the body of SKILL.md stays short").isLessThan(300);
    }

    @Test
    void linksLeadToFilesOfTheSkill() throws IOException {
        Matcher link = Pattern.compile("\\]\\(((?:references|scripts)/[^)#]+)\\)").matcher(Files.readString(SKILL_MD));
        List<String> links = new ArrayList<>();
        while (link.find()) {
            links.add(link.group(1));
        }
        assertThat(links).contains("references/commands.md", "references/examples.md", "references/gallery.md",
            "scripts/check.sh");
        for (String path : links) {
            assertThat(SkillDocs.SKILL.resolve(path)).as(path).isRegularFile();
        }
        assertThat(Files.isExecutable(SkillDocs.SKILL.resolve("scripts/check.sh"))).isTrue();
    }

    @Test
    void theTemplateExampleWorks(@TempDir Path dir) throws IOException {
        Files.writeString(dir.resolve("person.json"), "{\"name\": \"Ann\"}");
        Files.writeString(dir.resolve("card.html.th"), "<p>[(${person.name})]</p>");
        assertThat(ThymeleafTool.executeMain("--var-file", "person=" + dir.resolve("person.json"), "process",
            "--output", dir.resolve("public") + "/", dir.resolve("card.html.th").toString())).isZero();
        assertThat(Files.readString(dir.resolve("public/card.html")).strip()).isEqualTo("<p>Ann</p>");
    }

    @Test
    void thePlotExampleWorks(@TempDir Path dir) throws IOException {
        String md = Files.readString(SKILL_MD);
        Matcher json = Pattern.compile("## Plots\\n.*?```json\\n(.*?)```", Pattern.DOTALL).matcher(md);
        assertThat(json.find()).isTrue();
        JsonNode spec = new JsonMapper().readTree(json.group(1));
        assertThat(spec.get("functions")).hasSize(2);
        Files.writeString(dir.resolve("plot.json"), json.group(1));

        assertThat(ThymeleafTool.executeMain("--var-file", "plot=" + dir.resolve("plot.json"), "eval",
            "--output", dir.resolve("parabola.svg").toString(), "cu.plotOf(plot).svg()")).isZero();
        Files.writeString(dir.resolve("parabola.svg"), "[(${cu.plotOf(plot).svg()})]");
        assertThat(ThymeleafTool.executeMain("--var-file", "plot=" + dir.resolve("plot.json"), "process",
            dir.resolve("parabola.svg").toString(), "--output", dir.resolve("out/parabola.svg").toString())).isZero();
        String svg = Files.readString(dir.resolve("out/parabola.svg"));
        assertThat(svg).startsWith("<svg").contains("<path").doesNotContain("<text", "font-family");
        assertThat(svg).contains("vertex", "x² − 2x − 3");
    }

    /** the second skill, {@code skills/core-utils}: the Java library; its examples are checked by {@code SkillDocsTest} */
    @Test
    void theSkillOfTheLibrary() throws IOException {
        Path skill = SkillDocs.SKILL.resolveSibling("core-utils");
        String md = Files.readString(skill.resolve("SKILL.md"));
        assertThat(md).startsWith("---\n");
        String front = md.substring(4, md.indexOf("\n---\n", 4));
        assertThat(front).contains("name: core-utils\n", "license: Apache-2.0\n");
        Matcher description = Pattern.compile("description: >-\\n((?:  .*\\n?)+)").matcher(front);
        assertThat(description.find()).isTrue();
        assertThat(description.group(1).replaceAll("\\s+", " ").strip()).hasSizeBetween(100, 1024)
            .contains("Java", "io.github.krm-demo:core-utils", "plot", "LaTeX", "YAML", "Reactor");
        assertThat(md.substring(md.indexOf("\n---\n", 4) + 5).lines().count()).isLessThan(300);
        Matcher link = Pattern.compile("\\]\\((references/[^)#]+)\\)").matcher(md);
        List<String> links = new ArrayList<>();
        while (link.find()) {
            links.add(link.group(1));
        }
        assertThat(links).contains("references/pictures.md", "references/dumps.md", "references/json-files.md",
            "references/collections-text.md", "references/reactor.md");
        for (String path : links) {
            assertThat(skill.resolve(path)).as(path).isRegularFile();
        }
        // both skills are in the marketplace of Claude Code
        JsonNode plugins = new JsonMapper().readTree(Path.of(".claude-plugin/marketplace.json").toFile()).get("plugins");
        assertThat(plugins.findValuesAsString("name")).contains("th-tool", "core-utils");
    }

    @Test
    void evals() throws IOException {
        JsonNode evals = new JsonMapper().readTree(SkillDocs.SKILL.resolve("evals/evals.json").toFile());
        assertThat(evals.get("skill_name").asString()).isEqualTo("th-tool");
        assertThat(evals.get("evals").size()).isBetween(5, 10);
        for (JsonNode eval : evals.get("evals")) {
            assertThat(eval.get("prompt").asString()).isNotBlank();
            assertThat(eval.get("expected_output").asString()).isNotBlank();
            for (JsonNode file : eval.path("files")) {
                assertThat(Path.of(file.asString())).as("a file of eval %s", eval.get("id")).isRegularFile();
            }
        }
    }
}
