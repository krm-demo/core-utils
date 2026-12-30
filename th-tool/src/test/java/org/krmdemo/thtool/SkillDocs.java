package org.krmdemo.thtool;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * The generated references of the Agent Skill {@code skills/th-tool} (<a href="https://agentskills.io">agentskills.io</a>):
 * the help of every command, every example of the help with what it prints, and the gallery (each template next to the
 * data it reads). {@link ThToolDocs#expected()} includes them, so {@link ThToolDocsTest} fails when they are stale and
 * {@code ./gradlew :th-tool:updateDocs} writes them. {@code SKILL.md} itself is written by hand.
 */
final class SkillDocs {

    /** the directory of the skill, relative to the root of the repository */
    static final Path SKILL = Path.of("skills/th-tool");

    /** the gallery of th-tool, the source of {@code references/gallery.md} */
    static final Path GALLERY = Path.of("examples/th-tool/gallery");

    private static final String GENERATED = "<!-- generated: by ./gradlew :th-tool:updateDocs (SkillDocs), do not edit -->\n\n";

    private SkillDocs() {
    }

    /**
     * @return each generated file of the skill and its content
     */
    static Map<Path, String> files() {
        Map<Path, String> files = new LinkedHashMap<>();
        files.put(SKILL.resolve("references/commands.md"), commands());
        files.put(SKILL.resolve("references/examples.md"), examples());
        files.put(SKILL.resolve("references/gallery.md"), gallery());
        return files;
    }

    static String commands() {
        return "# th-tool: the help of every command\n\n" + GENERATED
            + "Word for word what `th-tool --help` and `th-tool COMMAND --help` print. From Python the same command lines\n"
            + "go through the package th-tool (`import th_tool as th`): `th.run(\"eval\", \"1 + 2\")`, `th.eval(expr, vars=...)`,\n"
            + "`th.process(template, output=...)`; from Node.js the npm package th-tool: `runSync([\"eval\", \"1 + 2\"])`,\n"
            + "`await evaluate(expr, { vars })`, `await processTemplate(template, { output })`.\n\n" + ThToolDocs.help();
    }

    static String examples() {
        return "# th-tool: every example of the help\n\n" + GENERATED
            + "Each runs as written in bash or zsh, in an empty directory; below it, what it prints. The integration\n"
            + "tests of th-tool run every one of them on Linux, macOS and Windows.\n\n" + ThToolDocs.examples();
    }

    static String gallery() {
        StringBuilder sb = new StringBuilder("# th-tool: the gallery, a directory of templates\n\n").append(GENERATED);
        sb.append("""
            Plots, formulas, Euler's identity (in English and Russian), the Gaussian bell in 3D, still and turning, and
            a plot in five steps up to a responsive SVG with a coordinate cross, drawn from JSON files, with an HTML page
            of collapsible sections and a README that show them. Rendered with one command:

            ```bash
            th-tool --vars-dir vars process-dir --input-dir src --output-dir rendered --clean-output
            ```

            `vars/var-gallery.json` is the variable `gallery`, `vars/var-globe.json` is `globe`, `vars/var-tunnels.json` is `tunnels`,
            `vars/var-chain.json` is `chain`, `vars/var-steps.json` is `steps` (the templates of the globes, the tunnels, the chains
            and the five steps are one line each, in `src/globe/`, `src/tunnels/`, `src/chain/` and `src/steps/`). The result:
            https://krm-demo.github.io/core-utils/main/gallery/ (the sources:
            https://github.com/krm-demo/core-utils/tree/main/examples/th-tool/gallery).
            """);
        for (Path file : list(GALLERY.resolve("src"))) {
            sb.append("\n## src/").append(file.getFileName()).append("\n\n").append(fenced(file));
        }
        for (Path file : list(GALLERY.resolve("vars"))) {
            sb.append("\n## vars/").append(file.getFileName()).append("\n\n").append(fenced(file));
        }
        return sb.toString();
    }

    private static List<Path> list(Path dir) {
        try (Stream<Path> files = Files.list(dir)) {
            // by the name as a string: Path compares without case on Windows, and the order must be the same everywhere
            return files.filter(Files::isRegularFile)
                .sorted(java.util.Comparator.comparing(file -> file.getFileName().toString())).toList();
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    private static String fenced(Path file) {
        String name = file.getFileName().toString();
        String lang = name.substring(name.lastIndexOf('.') + 1);
        lang = switch (lang) {
            case "svg" -> "xml";
            case "md" -> "markdown";
            default -> lang;
        };
        try {
            String text = Files.readString(file).replace("\r\n", "\n");
            String fence = text.contains("```") ? "````" : "```";
            return fence + lang + "\n" + text + (text.endsWith("\n") ? "" : "\n") + fence + "\n";
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }
}
