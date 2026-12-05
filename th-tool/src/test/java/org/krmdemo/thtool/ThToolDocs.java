package org.krmdemo.thtool;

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
    public static final List<Path> DOCS = List.of(Path.of("th-tool/README.md"), Path.of("docs/jbang-installation.md"));

    private static final Pattern SECTION = Pattern.compile(
        "(<!-- generated:(?<name>[\\w-]+) -->\\n)(?<body>.*?)(<!-- /generated:\\k<name> -->)", Pattern.DOTALL);

    private ThToolDocs() {
    }

    /**
     * @param name the name of a generated section
     * @return its content
     */
    static String section(String name) {
        return switch (name) {
            case "help" -> help();
            case "examples" -> examples();
            default -> throw new IllegalArgumentException("unknown generated section '" + name + "'");
        };
    }

    /**
     * @return the help of th-tool and of every command, as {@code --help} prints it without colors
     */
    static String help() {
        StringBuilder sb = new StringBuilder();
        sb.append(block("th-tool --help", ThToolHelp.plainHelp(), true));
        for (String command : List.of("eval", "process", "process-dir", "example")) {
            sb.append('\n').append(block("th-tool " + command + " --help", ThToolHelp.plainHelp(command), false));
        }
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
            if (!Files.readString(doc.getKey()).equals(doc.getValue())) {
                Files.writeString(doc.getKey(), doc.getValue());
                System.out.println("updated " + doc.getKey());
            } else {
                System.out.println("up to date: " + doc.getKey());
            }
        }
    }
}
