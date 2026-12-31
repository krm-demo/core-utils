package org.krmdemo.thtool;

import lombok.extern.slf4j.Slf4j;
import org.krmdemo.core.dump.CuDump;
import org.krmdemo.thtool.cu.CuRegistry;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Help.Ansi;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;
import picocli.CommandLine.ParentCommand;

import java.lang.reflect.Array;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.function.UnaryOperator;
import java.util.concurrent.Callable;
import java.util.stream.Collectors;

/**
 * Sub-command {@code eval} of <b>{@code th-tool}</b>: evaluates an expression and prints its value
 * as text, JSON or YAML (colored on a terminal), or writes it as an HTML page or an SVG picture.
 */
@Command(name = "eval",
    header = "Evaluate an expression and print it as text, JSON, YAML, HTML or SVG",
    sortOptions = false,
    usageHelpWidth = ThToolHelp.WIDTH,
    synopsisHeading = "%nUsage: ",
    descriptionHeading = "%n",
    description = {
        "Evaluates an expression, the inside of $${...} in a template, and prints its value:",
        "text, numbers and other values as they are, the items of arrays and lists one per line;",
        "maps and objects with fields (like @|bold cu.env|@, @|bold cu.sys|@) as JSON. --format picks another way.",
        "In a shell, put the expression in single quotes and strings inside it in double quotes.",
        "An expression that starts with '-' goes after '--': @|bold th-tool eval -- -1 + 2|@"
    },
    parameterListHeading = "%n@|bold Parameters:|@%n",
    optionListHeading = "%n@|bold Options:|@%n"
)
@Slf4j
public class ThymeleafToolEval implements Callable<Integer> {

    @ParentCommand
    ThymeleafTool tt;

    @Parameters(arity = "1..*", paramLabel = "EXPRESSION",
        description = {"the expression; several arguments are joined with spaces:", "@|bold th-tool eval 1 + 2|@"})
    List<String> expressionArgs;

    @Option(names = {"-f", "--format"}, paramLabel = "FORMAT",
        converter = Format.Converter.class, completionCandidates = Format.Names.class,
        description = {
            "@|yellow text|@, @|yellow json|@, @|yellow yaml|@ (colored on a terminal); by default text for simple",
            "values, their lists and objects that print themselves; json for maps,",
            "@|yellow json-html|@, @|yellow yaml-html|@ (an HTML page),",
            "@|yellow json-svg|@, @|yellow yaml-svg|@ (an SVG picture)"
        })
    Format format;

    @Option(names = "--split-paths", negatable = true, defaultValue = "true", fallbackValue = "true",
        description = {"in @|bold th-tool eval cu.env|@ and @|bold th-tool eval cu.sys|@, path lists (PATH, CLASSPATH,",
            "java.class.path ...) are arrays of their items (default); @|yellow --no-split-paths|@ keeps them",
            "as they are; @|bold th-tool eval cu.env.PATH|@ is always the string"})
    boolean splitPaths = true;

    @Option(names = "--read-only", paramLabel = "HOW", defaultValue = "key",
        converter = ReadOnlyConverter.class, completionCandidates = ReadOnlyNames.class,
        description = {
            "how the read-only properties of objects look in @|yellow json|@ and @|yellow yaml|@ (what Jackson writes",
            "but cannot read back, like a derived getDurationText()): @|yellow key|@ (default, the name in",
            "another color and italic), @|yellow key-and-value|@, @|yellow plain|@"
        })
    CuDump.ReadOnly readOnly;

    @Option(names = "--only", paramLabel = "JSONPATH",
        description = {"show only what this JsonPath selects (with the way to it), like @|bold $.tasks[*].name|@;",
            "can be repeated"})
    List<String> only = new ArrayList<>();

    @Option(names = "--except", paramLabel = "JSONPATH",
        description = {"leave out what this JsonPath selects, like @|bold $..password|@; can be repeated"})
    List<String> except = new ArrayList<>();

    @Option(names = "--highlight", paramLabel = "JSONPATH",
        description = {"highlight the names and values this JsonPath selects,",
            "like @|bold $.tasks[?(@.done == false)]|@; can be repeated"})
    List<String> highlight = new ArrayList<>();

    @Option(names = {"-o", "--output"}, paramLabel = "FILE",
        description = {"write the value into this file (directories are created)",
            "instead of the standard output; a @|yellow .png|@ file gets an SVG value",
            "drawn as a picture, a @|yellow .ico|@ file an icon (16, 32, 48 px)"})
    Path output;

    @Option(names = "--clip",
        description = {"put the value on the clipboard instead of the standard output,",
            "ready to paste (Ctrl+V, Cmd+V) into an email, a messenger or an editor"})
    boolean clip;

    @Option(names = "--clip-as", paramLabel = "AS",
        converter = ThToolClipboard.As.Converter.class, completionCandidates = ThToolClipboard.As.Names.class,
        description = {
            "what the value goes on the clipboard as (implies @|yellow --clip|@):",
            "@|yellow auto|@ (default: by the format and the value; SVG goes as PNG too),",
            "@|yellow text|@, @|yellow html|@ (pastes as formatted content into an email),",
            "@|yellow svg|@, @|yellow png|@ (an SVG value drawn as a picture)"
        })
    ThToolClipboard.As clipAs;

    /** @return whether the value goes to the clipboard */
    private boolean toClipboard() {
        return clip || clipAs != null;
    }

    @Option(names = {"-h", "--help"}, usageHelp = true, description = "Show this help message and exit.")
    boolean usageHelpRequested;

    /** what the value is printed as */
    public enum Format {
        TEXT("text"), JSON("json"), YAML("yaml"),
        JSON_HTML("json-html"), YAML_HTML("yaml-html"), JSON_SVG("json-svg"), YAML_SVG("yaml-svg");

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
                return Arrays.stream(values()).filter(f -> f.id.equalsIgnoreCase(value)).findFirst()
                    .orElseThrow(() -> new CommandLine.TypeConversionException("'" + value + "' is not a format"
                        + suggestion(value) + "; the formats are: "
                        + Arrays.stream(values()).map(f -> f.id).collect(Collectors.joining(", "))));
            }

            private static String suggestion(String value) {
                List<String> similar = CuRegistry.suggest(value, Arrays.stream(values()).map(f -> f.id).toList());
                return similar.isEmpty() ? "" : " (did you mean '" + String.join("' or '", similar) + "'?)";
            }
        }
    }

    /**
     * Entry-point of Pico-Cli Command {@code eval}
     *
     * @return zero if everything is processed successfully and non-zero otherwise
     */
    @Override
    public Integer call() {
        UnaryOperator<CuDump> view = view();
        tt.initVars();
        String expression = String.join(" ", expressionArgs);
        log.info("- expression is <<{}>>", expression);
        Object value = tt.evaluate(expression);
        if (value == null) {
            unknownVariable(expression);
        }
        Format format = this.format != null ? this.format
            : !only.isEmpty() || !except.isEmpty() || !highlight.isEmpty() ? Format.JSON : auto(value);
        if (splitPaths && format != Format.TEXT && SPLIT.contains(expression.strip())) {
            value = splitPaths(value);
        }
        if (toClipboard() && output != null) {
            throw ThToolException.usage("--clip and --output cannot be used together",
                "the value goes either to the clipboard or into a file");
        } else if (toClipboard()) {
            String text = render(value, format, Ansi.OFF, expression, view);
            System.err.println(ThToolHelp.note(tt.ansi, ThToolClipboard.copy(text, clipAs, format.id)));
            return 0;
        }
        if (output != null) {
            ThymeleafTool.writeFile(output, render(value, format, Ansi.OFF, expression, view), tt.pngBackground);
            System.err.println(ThToolHelp.note(tt.ansi, "wrote " + output + sizeNote(output, expression)));
            return 0;
        }
        String text = render(value, format, tt.ansi, expression, view);
        System.out.print(text);
        if (!text.isEmpty() && !text.endsWith("\n")) {
            System.out.println();
        }
        System.out.flush();
        String note = note(value);
        if (note != null) {
            System.err.println(ThToolHelp.note(tt.ansi, note));
        }
        return 0;
    }

    /**
     * A single name that is not a variable is a typo, not a null.
     *
     * @param expression the expression whose value is {@code null}
     */
    private void unknownVariable(String expression) {
        String name = expression.strip();
        if (name.matches("[A-Za-z_$][\\w$]*") && !List.of("null", "true", "false").contains(name)
                && !tt.variableNames().contains(name)) {
            List<String> similar = CuRegistry.suggest(name, tt.variableNames());
            throw new ThToolException("unknown variable '" + name + "'"
                + (similar.isEmpty() ? "" : " - did you mean '" + String.join("' or '", similar) + "'?"),
                "the variables: " + String.join(", ", tt.variableNames().stream().sorted().toList()));
        }
    }

    /**
     * @param value the value of an expression
     * @return the format without {@code --format}: {@link Format#JSON} for maps, objects without their own
     *         {@code toString()} and lists or arrays with any of them inside; {@link Format#TEXT} for the rest (text,
     *         numbers, dates, lists of them one per line, objects that print themselves, like {@code cu.help})
     */
    static Format auto(Object value) {
        return structured(value) ? Format.JSON : Format.TEXT;
    }

    private static boolean structured(Object value) {
        if (value == null) {
            return false;
        } else if (value instanceof java.util.Map<?, ?>) {
            return true;
        } else if (value.getClass().isArray()) {
            for (int i = 0; i < Array.getLength(value); i++) {
                if (structured(Array.get(value, i))) {
                    return true;
                }
            }
            return false;
        } else if (value instanceof Iterable<?> iterable) {
            for (Object item : iterable) {
                if (structured(item)) {
                    return true;
                }
            }
            return false;
        } else if (value instanceof CharSequence || value instanceof Number || value instanceof Boolean
            || value instanceof Character || value instanceof Enum<?> || value.getClass().isPrimitive()) {
            return false;
        }
        try {   // an object that prints itself is shown as it prints itself
            return value.getClass().getMethod("toString").getDeclaringClass() == Object.class;
        } catch (NoSuchMethodException impossible) {
            return false;
        }
    }

    /** the expressions whose path lists are split by default: the environment and the system properties */
    static final List<String> SPLIT = List.of("cu.env", "cu.sys");

    /**
     * @param name the name of an environment variable or a system property
     * @return whether its value is a list of paths: PATH, a name that ends with PATH ({@code CLASSPATH},
     *         {@code LD_LIBRARY_PATH}, {@code MANPATH}) or with {@code .path} ({@code java.class.path})
     */
    static boolean pathList(String name) {
        return name.toUpperCase(java.util.Locale.ROOT).endsWith("PATH");
    }

    /**
     * @param value the value of an expression
     * @return the same, where the string values of the {@link #pathList path lists} in maps (at any depth) are lists
     *         of their items, split by the path separator of this system; empty items are left out
     */
    static Object splitPaths(Object value) {
        if (value instanceof java.util.Map<?, ?> map) {
            java.util.Map<Object, Object> result = new java.util.LinkedHashMap<>();
            map.forEach((key, item) -> result.put(key, key instanceof String name && item instanceof String text
                && pathList(name) ? Arrays.stream(text.split(java.util.regex.Pattern.quote(java.io.File.pathSeparator)))
                .filter(part -> !part.isEmpty()).toList() : splitPaths(item)));
            return result;
        } else if (value instanceof List<?> list) {
            return list.stream().map(ThymeleafToolEval::splitPaths).toList();
        }
        return value;
    }

    /**
     * @param value a value that was printed
     * @return a note for the standard error when the value is easy to miss: {@code null}, empty or blank
     */
    static String note(Object value) {
        if (value == null) {
            return "(the value is null)";
        }
        String text = value instanceof CharSequence || value instanceof Character ? String.valueOf(value) : null;
        if (text != null && text.isEmpty()) {
            return "(the value is an empty string)";
        } else if (text != null && text.isBlank()) {
            return "(the value is blank: " + text.length() + " whitespace character" + (text.length() > 1 ? "s)" : ")");
        }
        return null;
    }

    /**
     * @param value      the value of an expression
     * @param format     what to print it as
     * @param ansi       colors for {@code json} and {@code yaml}
     * @param expression the expression (the title of a page or a picture)
     * @return the value as text, JSON, YAML, an HTML page or an SVG picture
     */
    public static String render(Object value, Format format, Ansi ansi, String expression) {
        return render(value, format, ansi, expression, UnaryOperator.identity());
    }

    /**
     * @param value      the value of an expression
     * @param format     what to print it as
     * @param ansi       colors for {@code json} and {@code yaml}
     * @param expression the expression (the title of a page or a picture)
     * @param view       what to do with a JSON or YAML dump before it is printed (filters, highlights)
     * @return the value as text, JSON, YAML, an HTML page or an SVG picture
     */
    public static String render(Object value, Format format, Ansi ansi, String expression,
                                UnaryOperator<CuDump> view) {
        return switch (format) {
            case TEXT -> text(value);
            case JSON -> ansi.enabled() ? view.apply(CuDump.json(value)).ansi() : view.apply(CuDump.json(value)).text();
            case YAML -> ansi.enabled() ? view.apply(CuDump.yaml(value)).ansi() : view.apply(CuDump.yaml(value)).text();
            case JSON_HTML -> view.apply(CuDump.json(value)).htmlPage("th-tool eval " + expression);
            case YAML_HTML -> view.apply(CuDump.yaml(value)).htmlPage("th-tool eval " + expression);
            case JSON_SVG -> view.apply(CuDump.json(value)).terminal("$ th-tool eval " + expression).svg();
            case YAML_SVG -> view.apply(CuDump.yaml(value)).terminal("$ th-tool eval " + expression).svg();
        };
    }

    /**
     * @return the options --read-only, --only, --except and --highlight as one step, checked before the
     *         expression runs (a bad JsonPath is an error of the command line)
     */
    private UnaryOperator<CuDump> view() {
        boolean given = !only.isEmpty() || !except.isEmpty() || !highlight.isEmpty();
        if (given && format == Format.TEXT) {   // without --format, they mean json
            throw ThToolException.usage("--only, --except and --highlight need --format json or yaml (or their html, svg)",
                "for example: th-tool eval --format json --only '$.name' '#{\"name\": \"Ann\", \"age\": 7}'");
        }
        UnaryOperator<CuDump> view = dump -> {
            CuDump result = dump.readOnly(readOnly).only(only.toArray(String[]::new))
                .except(except.toArray(String[]::new));
            for (String jsonPath : highlight) {
                result = result.highlight(jsonPath);
            }
            return result;
        };
        try {
            view.apply(CuDump.json(java.util.Map.of()));
        } catch (IllegalArgumentException badPath) {
            throw ThToolException.usage(badPath.getMessage(),
                "a JsonPath starts with $: $.name, $.items[0], $.items[*].id, $..price, $.items[?(@.done)]");
        }
        return view;
    }

    /** the names of --read-only */
    static class ReadOnlyNames implements Iterable<String> {
        @Override
        public Iterator<String> iterator() {
            return Arrays.stream(CuDump.ReadOnly.values()).map(ThymeleafToolEval::readOnlyId).iterator();
        }
    }

    static String readOnlyId(CuDump.ReadOnly readOnly) {
        return readOnly.name().toLowerCase(java.util.Locale.ROOT).replace('_', '-');
    }

    /** reads a value of --read-only */
    static class ReadOnlyConverter implements CommandLine.ITypeConverter<CuDump.ReadOnly> {
        @Override
        public CuDump.ReadOnly convert(String value) {
            List<String> ids = Arrays.stream(CuDump.ReadOnly.values()).map(ThymeleafToolEval::readOnlyId).toList();
            return Arrays.stream(CuDump.ReadOnly.values()).filter(r -> readOnlyId(r).equalsIgnoreCase(value))
                .findFirst().orElseThrow(() -> {
                    List<String> similar = CuRegistry.suggest(value, ids);
                    return new CommandLine.TypeConversionException("'" + value + "' is not a way to show read-only"
                        + " properties" + (similar.isEmpty() ? "" : " (did you mean '" + String.join("' or '", similar)
                        + "'?)") + "; they are: " + String.join(", ", ids));
                });
        }
    }

    /**
     * @param value the value of an expression
     * @return text as it is, the items of an array, a list or a set one per line, anything else as its
     * {@code toString()}, and nothing for {@code null}
     */
    public static String text(Object value) {
        if (value == null) {
            return "";
        } else if (value.getClass().isArray()) {
            List<Object> items = new ArrayList<>();
            for (int i = 0; i < Array.getLength(value); i++) {
                items.add(Array.get(value, i));
            }
            return lines(items);
        } else if (value instanceof Iterable<?> iterable) {
            List<Object> items = new ArrayList<>();
            iterable.forEach(items::add);
            return lines(items);
        }
        return String.valueOf(value);
    }

    private static String lines(List<Object> items) {
        return items.stream().map(String::valueOf).collect(Collectors.joining("\n"));
    }

    /** a file this big gets its size said, and a turning picture a hint how to change it (#327) */
    static final long BIG_FILE = 1_000_000;

    /**
     * @param file       the file just written
     * @param expression the expression that made it
     * @return "" for a small file; else its size, and for {@code .spin(...)} how fewer or more frames change it
     */
    static String sizeNote(Path file, String expression) {
        long size;
        try {
            size = java.nio.file.Files.size(file);
        } catch (java.io.IOException ex) {
            return "";
        }
        if (size < BIG_FILE) {
            return "";
        }
        String mb = String.format(java.util.Locale.ROOT, "%.1f MB", size / 1e6);
        if (!expression.contains(".spin(")) {
            return " (" + mb + ")";
        }
        return " (" + mb + "; the size grows with the frames: .spin(72, 14.4) is about half of 144 frames, "
            + "for a phone; .spin(360, 14.4) turns smoothly on a large screen at 2.5 times the size)";
    }
}
