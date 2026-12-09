package org.krmdemo.thtool;

import org.krmdemo.core.dump.CuAnsi;
import org.krmdemo.core.dump.DumpTheme;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The parts of the documentation that repeat the command line word for word: the sections between
 * {@code <!-- generated:NAME -->} and {@code <!-- /generated:NAME -->} of {@code th-tool/README.md} and
 * {@code docs/jbang-installation.md}. {@link ThToolDocsTest} fails when they differ from the help and the examples;
 * {@code ./gradlew :th-tool:updateDocs} (the {@link #main} of this class) writes them.
 */
public final class ThToolDocs {

    /** the documents with generated sections, relative to the root of the repository */
    public static final List<Path> DOCS = List.of(Path.of("th-tool/README.md"), Path.of("docs/jbang-installation.md"),
        Path.of("docs/th-tool-everywhere.md"), AnsiDocs.PAGE);

    private static final Pattern SECTION = Pattern.compile(
        "(<!-- generated:(?<name>[\\w-]+) -->\\n)(?<body>.*?)(<!-- /generated:\\k<name> -->)", Pattern.DOTALL);

    /** the beginning of the help in colors, as a picture for the README (made by {@code th-tool ansi}) */
    public static final Path HELP_SVG = Path.of("th-tool/docs/th-tool-help.svg");

    private ThToolDocs() {
    }

    /**
     * @return the help of th-tool up to its variables (the description, the commands and the options) in colors,
     * as an SVG picture of a dark terminal window
     */
    static String helpSvg() {
        StringBuilder head = new StringBuilder();
        for (String line : ThToolHelp.coloredHelp().split("\n", -1)) {
            if (CuAnsi.strip(line).startsWith("Variables in expressions")) {
                break;
            }
            head.append(line).append('\n');
        }
        return CuAnsi.of(head.toString().stripTrailing()).theme(DumpTheme.DARK).fontSize(13)
            .terminal("$ th-tool --help").svg();
    }

    /**
     * @param name the name of a generated section
     * @return its content
     */
    static String section(String name) {
        return switch (name) {
            case "help" -> help();
            case "examples" -> examples();
            case "everywhere" -> everywhere();
            default -> {
                String ansi = AnsiDocs.section(name);
                if (ansi == null) {
                    throw new IllegalArgumentException("unknown generated section '" + name + "'");
                }
                yield ansi;
            }
        };
    }

    /** the commands with a help of their own, in the order of {@code th-tool --help} */
    static final List<String> COMMANDS = ThymeleafTool.SUBCOMMANDS.stream().filter(c -> !c.equals("help")).toList();

    /**
     * @return the help of th-tool and of every command, as {@code --help} prints it without colors, then
     * {@code th-tool --help-ex} (the examples of every command, with their output, are below in the README)
     */
    static String help() {
        StringBuilder sb = new StringBuilder();
        sb.append(block("th-tool --help", ThToolHelp.plainHelp(), true));
        for (String command : COMMANDS) {
            sb.append('\n').append(block("th-tool " + command + " --help", ThToolHelp.plainHelp(command), false));
        }
        sb.append('\n').append(block("th-tool --help-ex", ThToolHelp.plainHelpEx(), false));
        return sb.toString();
    }

    private static String block(String command, String text, boolean open) {
        return "<details" + (open ? " open" : "") + "><summary><code>" + command + "</code></summary>\n\n```text\n$ "
            + command + "\n"
            + text.stripTrailing() + "\n```\n\n</details>\n";
    }

    /**
     * @return every example with what it prints
     */
    static String examples() {
        StringBuilder sb = new StringBuilder();
        String sep = "";
        for (ThToolExamples.Example ex : ThToolExamples.ALL) {
            sb.append(sep);
            sep = "\n";
            String comment = Character.toUpperCase(ex.comment().charAt(0)) + ex.comment().substring(1);
            sb.append(comment).append(":\n\n```console\n$ ").append(ex.command()).append('\n');
            if (!ex.output().isEmpty()) {
                sb.append(ex.output()).append('\n');
            }
            if (ex.file() != null && ex.output().isEmpty()) {
                sb.append("wrote ").append(ex.file()).append('\n');
            }
            sb.append("```\n");
        }
        return sb.toString();
    }

    /**
     * @return every example in each of its forms: the command line, JBang, a GitHub workflow, Gradle and Maven;
     * the tests of the plugins run the Gradle and Maven forms ({@code exampleN})
     */
    static String everywhere() {
        StringBuilder sb = new StringBuilder();
        int n = 0;
        for (ThToolExamples.Example ex : ThToolExamples.ALL) {
            String id = "example" + (++n);
            String comment = Character.toUpperCase(ex.comment().charAt(0)) + ex.comment().substring(1);
            sb.append(n == 1 ? "" : "\n").append("### ").append(n).append(". ").append(comment).append("\n\n");
            sb.append("```console\n$ ").append(ex.command()).append('\n');
            if (!ex.output().isEmpty()) {
                sb.append(ex.output()).append('\n');
            } else if (ex.file() != null) {
                sb.append("wrote ").append(ex.file()).append('\n');
            }
            if (ex.piped()) {   // it reads a pipe: a shell only
                sb.append("```\n\n<details><summary>JBang</summary>\n\n```bash\n").append(ex.setup())
                    .append(" | jbang th-tool@krm-demo/core-utils ").append(ex.argsLine()).append("\n```\n\n</details>\n");
                continue;
            }
            sb.append("```\n\n<details><summary>JBang · GitHub workflow · Gradle · Maven</summary>\n\n");
            if (!ex.setup().isEmpty()) {
                sb.append("First the files it reads (in a shell, or check them in):\n\n```bash\n")
                    .append(ex.setup()).append("\n```\n\n");
            }
            sb.append("JBang:\n\n```bash\njbang th-tool@krm-demo/core-utils ").append(ex.argsLine()).append("\n```\n\n");
            sb.append("A GitHub workflow:\n\n```yaml\n- uses: krm-demo/core-utils/.github/actions/th-tool@main\n"
                + "  with:\n    args: >-\n      ").append(ex.argsLine()).append("\n```\n\n");
            sb.append("Gradle (`build.gradle.kts`), then `./gradlew -q ").append(id).append("`:\n\n```kotlin\n")
                .append("tasks.register<org.krmdemo.thtool.gradle.ThTool>(\"").append(id).append("\") {\n    args(")
                .append(ex.args().stream().map(ThToolDocs::kotlinString).collect(java.util.stream.Collectors.joining(", ")))
                .append(")\n}\n```\n\n");
            sb.append("Maven (an execution of the plugin in `pom.xml`), then `mvn -q th-tool:run@").append(id)
                .append("`:\n\n```xml\n<execution>\n  <id>").append(id).append("</id>\n  <goals><goal>run</goal></goals>\n"
                    + "  <configuration>\n    <args>\n");
            for (String arg : ex.args()) {
                sb.append("      <arg>").append(xmlText(arg)).append("</arg>\n");
            }
            sb.append("    </args>\n  </configuration>\n</execution>\n```\n\n</details>\n");
        }
        return sb.toString();
    }

    /**
     * @param text any text
     * @return a Kotlin string literal of it (no templates: {@code $} is escaped)
     */
    static String kotlinString(String text) {
        return "\"" + text.replace("\\", "\\\\").replace("\"", "\\\"").replace("$", "\\$") + "\"";
    }

    /**
     * @param text any text
     * @return it as the text of an XML element
     */
    static String xmlText(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /**
     * @param doc a document with generated sections
     * @return the document with its generated sections as they should be
     */
    static String generate(String doc) {
        Matcher m = SECTION.matcher(doc);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            m.appendReplacement(sb, Matcher.quoteReplacement(m.group(1) + section(m.group("name")) + m.group(4)));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    /**
     * @return each document and what it should be
     * @throws IOException when a document cannot be read
     */
    static Map<Path, String> expected() throws IOException {
        Map<Path, String> docs = new LinkedHashMap<>();
        for (Path doc : DOCS) {
            docs.put(doc, generate(Files.readString(doc)));
        }
        docs.put(HELP_SVG, helpSvg());
        docs.putAll(AnsiDocs.pictures());
        docs.putAll(SkinPictures.pictures());
        docs.putAll(SkillDocs.files());
        return docs;
    }

    /**
     * Writes the generated sections ({@code ./gradlew :th-tool:updateDocs}, from the root of the repository).
     *
     * @param args nothing
     * @throws IOException when a document cannot be read or written
     */
    public static void main(String... args) throws IOException {
        for (Map.Entry<Path, String> doc : expected().entrySet()) {
            if (!Files.exists(doc.getKey()) || !Files.readString(doc.getKey()).equals(doc.getValue())) {
                Files.createDirectories(doc.getKey().toAbsolutePath().getParent());
                Files.writeString(doc.getKey(), doc.getValue());
                System.out.println("updated " + doc.getKey());
            } else {
                System.out.println("up to date: " + doc.getKey());
            }
        }
    }
}
