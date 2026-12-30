package org.krmdemo.thtool;

import tools.jackson.databind.json.JsonMapper;
import org.krmdemo.core.dump.CuAnsi;
import org.krmdemo.core.dump.DumpTheme;
import tools.jackson.core.JacksonException;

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
     * @return every example in each of its forms: the command line, JBang, a GitHub workflow, Gradle, Maven, Python and
     * JavaScript; the tests of the plugins run the Gradle and Maven forms ({@code exampleN}), the tests of th-tool-python
     * and th-tool-node the Python and JavaScript forms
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
            sb.append("```\n\n<details><summary>JBang · GitHub workflow · Gradle · Maven · Python · JavaScript</summary>\n\n");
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
            sb.append("    </args>\n  </configuration>\n</execution>\n```\n\n");
            sb.append("Python ([th-tool-python](../th-tool-python/README.md)):\n\n```python\n").append(python(ex))
                .append("```\n\n");
            sb.append("JavaScript ([th-tool-node](../th-tool-node/README.md)):\n\n```js\n").append(javascript(ex))
                .append("```\n\n</details>\n");
        }
        return sb.toString();
    }

    /**
     * @param ex an example that does not read a pipe
     * @return it as Python code with the package th-tool (th-tool-python), which its tests run
     * ({@code th-tool-python/tests/examples.json})
     */
    static String python(ThToolExamples.Example ex) {
        String call = "th.run(" + ex.args().stream().map(ThToolDocs::pythonString)
            .collect(java.util.stream.Collectors.joining(", ")) + ")";
        String line = ex.output().isEmpty() && ex.file() != null
            ? call + "  # writes " + ex.file()
            : "print(" + call + ".stdout, end=\"\")";
        return "import th_tool as th\n" + line + "\n";
    }

    /**
     * @param ex an example that does not read a pipe
     * @return it as JavaScript (an ES module) with the npm package th-tool (th-tool-node), which its tests run
     * ({@code th-tool-node/test/examples.json})
     */
    static String javascript(ThToolExamples.Example ex) {
        String call = "runSync([" + ex.args().stream().map(ThToolDocs::pythonString)
            .collect(java.util.stream.Collectors.joining(", ")) + "])";
        String line = ex.output().isEmpty() && ex.file() != null
            ? call + ";  // writes " + ex.file()
            : "process.stdout.write(" + call + ".stdout);";
        return "import { runSync } from \"th-tool\";\n" + line + "\n";
    }

    /**
     * @param text any text
     * @return a Python string literal of it: in double quotes, or in single quotes when it has double quotes only;
     * the same text is a string literal of JavaScript too
     */
    static String pythonString(String text) {
        char quote = text.indexOf('"') >= 0 && text.indexOf('\'') < 0 ? '\'' : '"';
        StringBuilder sb = new StringBuilder().append(quote);
        for (char c : text.toCharArray()) {
            if (c == '\\' || c == quote) {
                sb.append('\\').append(c);
            } else if (c == '\n') {
                sb.append("\\n");
            } else if (c < 0x20) {
                sb.append(String.format("\\x%02x", (int) c));
            } else {
                sb.append(c);
            }
        }
        return sb.append(quote).toString();
    }

    /** the examples for the tests of th-tool-python, which run the Python form of each one */
    public static final Path PYTHON_EXAMPLES = Path.of("th-tool-python/tests/examples.json");

    /** the examples for the tests of th-tool-node, which run the JavaScript form of each one */
    public static final Path NODE_EXAMPLES = Path.of("th-tool-node/test/examples.json");

    /**
     * @return every example as JSON for the tests of th-tool-python, with its Python form
     */
    static String pythonExamples() {
        return examplesJson("python", ThToolDocs::python);
    }

    /**
     * @return every example as JSON for the tests of th-tool-node, with its JavaScript form
     */
    static String nodeExamples() {
        return examplesJson("javascript", ThToolDocs::javascript);
    }

    /**
     * @param field the name of the field with the code
     * @param code the example in that language
     * @return every example as JSON: the command, the files it needs (setup), the arguments of th-tool, the code, what
     * it prints ({@code output}, or the regular expression {@code check}) and the file it writes
     */
    static String examplesJson(String field, java.util.function.Function<ThToolExamples.Example, String> code) {
        List<Map<String, Object>> all = new java.util.ArrayList<>();
        int n = 0;
        for (ThToolExamples.Example ex : ThToolExamples.ALL) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("n", ++n);
            item.put("command", ex.command());
            item.put("piped", ex.piped());
            item.put("setup", ex.setup());
            item.put("args", ex.args());
            item.put(field, code.apply(ex));
            item.put("output", ex.output());
            item.put("check", ex.check());
            item.put("file", ex.file());
            all.add(item);
        }
        try {
            return new JsonMapper().writerWithDefaultPrettyPrinter()
                .writeValueAsString(all).replace("\r\n", "\n") + "\n";
        } catch (JacksonException ex) {
            throw new IllegalStateException(ex);
        }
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
        docs.put(PYTHON_EXAMPLES, pythonExamples());
        docs.put(NODE_EXAMPLES, nodeExamples());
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
