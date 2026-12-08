package org.krmdemo.thtool;

import org.krmdemo.core.dump.CuDump;
import org.krmdemo.core.dump.CuReconcile;
import org.krmdemo.thtool.cu.CuRegistry;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Help.Ansi;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;
import picocli.CommandLine.ParentCommand;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.stream.Collectors;

/**
 * Sub-command {@code diff} (or {@code reconcile}) of <b>{@code th-tool}</b>: what was added, removed and changed
 * between two data files (JSON, YAML, XML, {@code .properties}, in any mix), compared as data, not as text.
 */
@Command(name = "diff",
    aliases = "reconcile",
    header = "Reconcile two data files: what was added, removed and changed",
    sortOptions = false,
    usageHelpWidth = ThToolHelp.WIDTH,
    synopsisHeading = "%nUsage: ",
    descriptionHeading = "%n",
    description = {
        "Compares two data files as data, not as text: the order of the properties, the way of",
        "writing (JSON or YAML, 1 or 1.0) and the format (a .yaml with a .json) do not matter.",
        "Prints both as YAML or JSON, lines only in BEFORE with '-', only in AFTER with '+'",
        "(and on a terminal a summary: 1 added, 0 removed, 2 changed);",
        "or the list of changes with the JsonPath of each: @|bold ~ $.users[?(@.id == 7)].name: \"Ann\" -> \"Anna\"|@.",
        "The items of a list are matched by their positions, or by a key (--match-by),",
        "or by their values (--unordered)."
    },
    parameterListHeading = "%n@|bold Parameters:|@%n",
    optionListHeading = "%n@|bold Options:|@%n",
    exitCodeListHeading = "%n@|bold Exit codes:|@%n",
    exitCodeList = {
        "0:done (the files may differ, unless --exit-code)",
        "1:an error while reading: a file, data",
        "2:a wrong command line",
        "3:the files differ (only with --exit-code)"
    }
)
public class ThymeleafToolDiff implements Callable<Integer> {

    /** the exit code of {@code --exit-code} when the files differ */
    public static final int EXIT_DIFFERENT = 3;

    @ParentCommand
    ThymeleafTool tt;

    @Parameters(index = "0", paramLabel = "BEFORE",
        description = {"the first file: .json, .yaml, .yml, .xml or .properties;", "@|yellow -|@ is the standard input"})
    String before;

    @Parameters(index = "1", paramLabel = "AFTER",
        description = {"the second file, of the same format or another one"})
    String after;

    @Option(names = {"-f", "--format"}, paramLabel = "FORMAT", defaultValue = "yaml",
        converter = Format.Converter.class, completionCandidates = Format.Names.class,
        description = {
            "@|yellow yaml|@ (default), @|yellow json|@: both, lines marked with - and + (colored on a terminal);",
            "@|yellow changes|@: one change per line; @|yellow changes-json|@: the changes as JSON;",
            "@|yellow yaml-html|@, @|yellow json-html|@: an HTML page"
        })
    Format format;

    @Option(names = "--ignore", paramLabel = "JSONPATH",
        description = {"do not compare (and do not show) what this JsonPath selects in either file,",
            "like @|bold $..updatedAt|@; can be repeated"})
    List<String> ignore = new ArrayList<>();

    @Option(names = "--match-by", paramLabel = "JSONPATH=KEY",
        description = {"match the items of these lists by a key, not by their positions:",
            "@|bold $.users=id|@, @|bold $..items=group,name|@ (several keys); can be repeated"})
    List<String> matchBy = new ArrayList<>();

    @Option(names = "--unordered", paramLabel = "JSONPATH",
        description = {"the order of the items of these lists does not matter, like @|bold $.tags|@;", "can be repeated"})
    List<String> unordered = new ArrayList<>();

    @Option(names = {"-C", "--context"}, paramLabel = "LINES", defaultValue = "-1",
        description = {"show only so many unchanged lines around each change (default: all)"})
    int context;

    @Option(names = "--exit-code",
        description = {"exit with " + EXIT_DIFFERENT + " when the files differ (like @|bold git diff --exit-code|@), for scripts"})
    boolean exitCode;

    @Option(names = {"-o", "--output"}, paramLabel = "FILE",
        description = {"write the result into this file (directories are created)", "instead of the standard output"})
    Path output;

    /** whether the output goes to a terminal, where the summary is shown too; a test sets it */
    boolean terminal = System.console() != null;

    @Option(names = {"-h", "--help"}, usageHelp = true, description = "Show this help message and exit.")
    boolean usageHelpRequested;

    /** what the result is printed as */
    public enum Format {
        YAML("yaml"), JSON("json"), CHANGES("changes"), CHANGES_JSON("changes-json"),
        YAML_HTML("yaml-html"), JSON_HTML("json-html");

        /** the name on the command line */
        public final String id;

        Format(String id) {
            this.id = id;
        }

        @Override
        public String toString() {
            return id;
        }

        /** the names, for the help and the completion */
        static class Names implements Iterable<String> {
            @Override
            public Iterator<String> iterator() {
                return Arrays.stream(values()).map(f -> f.id).iterator();
            }
        }

        /** reads a format by its name */
        static class Converter implements CommandLine.ITypeConverter<Format> {
            @Override
            public Format convert(String value) {
                List<String> ids = Arrays.stream(values()).map(f -> f.id).toList();
                return Arrays.stream(values()).filter(f -> f.id.equalsIgnoreCase(value)).findFirst()
                    .orElseThrow(() -> {
                        List<String> similar = CuRegistry.suggest(value, ids);
                        return new CommandLine.TypeConversionException("'" + value + "' is not a format of diff"
                            + (similar.isEmpty() ? "" : " (did you mean '" + String.join("' or '", similar) + "'?)")
                            + "; they are: " + String.join(", ", ids));
                    });
            }
        }
    }

    @Override
    public Integer call() {
        if ("-".equals(before) && "-".equals(after)) {
            throw ThToolException.usage("diff - -: the standard input is read only once",
                "one of the two is a file: th-tool diff - after.yaml");
        }
        CuReconcile rec = reconciliation(read(before, "BEFORE"), read(after, "AFTER"));
        String title = "th-tool diff " + before + " " + after;
        if (output != null) {
            ThymeleafTool.writeFile(output, render(rec, format, Ansi.OFF, context, title), tt.pngBackground);
            System.err.println(ThToolHelp.note(tt.ansi, "wrote " + output + ": " + summary(rec)));
        } else {
            String text = render(rec, format, tt.ansi, context, title);
            System.out.print(text);
            if (!text.isEmpty() && !text.endsWith("\n")) {
                System.out.println();
            }
            System.out.flush();
            if (terminal) {         // not in pipes and scripts: their standard error stays clean
                System.err.println(ThToolHelp.note(tt.ansi, summary(rec)));
            }
        }
        return exitCode && !rec.isEqual() ? EXIT_DIFFERENT : 0;
    }

    private static String summary(CuReconcile rec) {
        return rec.isEqual() ? "(the same)" : "(" + rec.summary() + ")";
    }

    /**
     * @return the reconciliation with the options --ignore, --match-by and --unordered; a bad JsonPath or
     *         --match-by is an error of the command line
     */
    private CuReconcile reconciliation(Object left, Object right) {
        CuReconcile rec = CuReconcile.of(left, right);
        try {
            rec = rec.ignore(ignore.toArray(String[]::new)).unordered(unordered.toArray(String[]::new));
            for (String spec : matchBy) {
                int eq = spec.lastIndexOf('=');
                String[] keys = eq < 0 ? new String[0] : Arrays.stream(spec.substring(eq + 1).split(","))
                    .map(String::strip).filter(key -> !key.isEmpty()).toArray(String[]::new);
                if (keys.length == 0) {
                    throw ThToolException.usage("--match-by " + spec + ": no key after '='",
                        "for example: --match-by '$.users=id' or --match-by '$..items=group,name'");
                }
                rec = rec.matchBy(spec.substring(0, eq), keys);
            }
        } catch (IllegalArgumentException badPath) {
            throw ThToolException.usage(badPath.getMessage(),
                "a JsonPath starts with $: $.name, $.items, $.items[*].tags, $..price");
        }
        return rec;
    }

    /**
     * @param path  a file, or {@code -} for the standard input
     * @param label BEFORE or AFTER, for messages
     * @return its data as maps and lists
     */
    private static Object read(String path, String label) {
        if ("-".equals(path)) {
            String content;
            try {
                content = new String(System.in.readAllBytes(), StandardCharsets.UTF_8);
            } catch (IOException ex) {
                throw new ThToolException("diff: cannot read the standard input: " + ex.getMessage(), null);
            }
            return ThToolData.read(ThToolData.detect(content), content, "diff " + label + " (the standard input)");
        }
        ThToolData.Format format = ThToolData.Format.ofPath(path);
        if (format == null) {
            throw ThToolException.usage(String.format("diff %s: '%s' is not a %s file", label, path,
                ThToolData.Format.allExtensions()), "for example: th-tool diff before.yaml after.json");
        }
        Path file = Path.of(path);
        if (!Files.isRegularFile(file)) {
            throw ThToolException.usage(String.format("diff %s: no file '%s'", label, path),
                "check the path (relative to " + Path.of("").toAbsolutePath() + ")");
        }
        try (InputStream in = Files.newInputStream(file)) {
            return ThToolData.read(format, in, "diff " + path);
        } catch (IOException ex) {
            throw new ThToolException("diff " + path + ": cannot read: " + ex.getMessage(), null);
        }
    }

    /**
     * @param rec     the reconciliation
     * @param format  what to print it as
     * @param ansi    colors for {@code yaml}, {@code json} and {@code changes}
     * @param context how many unchanged lines to show around a change ({@code -1}: all)
     * @param title   the title of an HTML page
     * @return the result as text or an HTML page
     */
    public static String render(CuReconcile rec, Format format, Ansi ansi, int context, String title) {
        return switch (format) {
            case YAML -> ansi.enabled() ? rec.yaml().context(context).ansi() : rec.yaml().context(context).text();
            case JSON -> ansi.enabled() ? rec.json().context(context).ansi() : rec.json().context(context).text();
            case CHANGES -> rec.changes().stream().map(change -> colored(change, ansi)).collect(Collectors.joining("\n"));
            case CHANGES_JSON -> ansi.enabled() ? CuDump.json(rec.changesTree()).ansi()
                : CuDump.json(rec.changesTree()).text();
            case YAML_HTML -> rec.yaml().context(context).htmlPage(title);
            case JSON_HTML -> rec.json().context(context).htmlPage(title);
        };
    }

    private static final Map<CuReconcile.Kind, String> COLORS = Map.of(
        CuReconcile.Kind.ADDED, "32", CuReconcile.Kind.REMOVED, "31", CuReconcile.Kind.CHANGED, "33");

    private static String colored(CuReconcile.Change change, Ansi ansi) {
        return ansi.enabled() ? "\u001B[" + COLORS.get(change.kind()) + "m" + change + "\u001B[0m" : change.toString();
    }
}
