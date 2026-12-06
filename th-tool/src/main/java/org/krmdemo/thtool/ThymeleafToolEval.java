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
        "text, numbers and other values as they are, the items of arrays and lists one per line,",
        "or the whole value as JSON or YAML (--format).",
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

    @Option(names = {"-f", "--format"}, paramLabel = "FORMAT", defaultValue = "text",
        converter = Format.Converter.class, completionCandidates = Format.Names.class,
        description = {
            "@|yellow text|@ (default), @|yellow json|@, @|yellow yaml|@ (colored on a terminal),",
            "@|yellow json-html|@, @|yellow yaml-html|@ (an HTML page),",
            "@|yellow json-svg|@, @|yellow yaml-svg|@ (an SVG picture)"
        })
    Format format;

    @Option(names = {"-o", "--output"}, paramLabel = "FILE",
        description = {"write the value into this file (directories are created)", "instead of the standard output"})
    Path output;

    @Option(names = "--clip",
        description = {"put the value on the clipboard instead of the standard output,",
            "ready to paste (Ctrl+V, Cmd+V) into an email, a messenger or an editor"})
    boolean clip;

    @Option(names = "--clip-as", paramLabel = "AS",
        converter = ThToolClipboard.As.Converter.class, completionCandidates = ThToolClipboard.As.Names.class,
        description = {
            "what the value goes on the clipboard as (implies @|yellow --clip|@):",
            "@|yellow auto|@ (default: by the format and the value), @|yellow text|@,",
            "@|yellow html|@ (pastes as formatted content into an email), @|yellow svg|@"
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
        tt.initVars();
        String expression = String.join(" ", expressionArgs);
        log.info("- expression is <<{}>>", expression);
        Object value = tt.evaluate(expression);
        if (value == null) {
            unknownVariable(expression);
        }
        if (toClipboard() && output != null) {
            throw ThToolException.usage("--clip and --output cannot be used together",
                "the value goes either to the clipboard or into a file");
        } else if (toClipboard()) {
            String text = render(value, format, Ansi.OFF, expression);
            System.err.println(ThToolHelp.note(tt.ansi, ThToolClipboard.copy(text, clipAs, format.id)));
            return 0;
        }
        if (output != null) {
            ThymeleafTool.writeFile(output, render(value, format, Ansi.OFF, expression));
            System.err.println(ThToolHelp.note(tt.ansi, "wrote " + output));
            return 0;
        }
        String text = render(value, format, tt.ansi, expression);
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
        return switch (format) {
            case TEXT -> text(value);
            case JSON -> ansi.enabled() ? CuDump.json(value).ansi() : CuDump.json(value).text();
            case YAML -> ansi.enabled() ? CuDump.yaml(value).ansi() : CuDump.yaml(value).text();
            case JSON_HTML -> CuDump.json(value).htmlPage("th-tool eval " + expression);
            case YAML_HTML -> CuDump.yaml(value).htmlPage("th-tool eval " + expression);
            case JSON_SVG -> CuDump.json(value).terminal("$ th-tool eval " + expression).svg();
            case YAML_SVG -> CuDump.yaml(value).terminal("$ th-tool eval " + expression).svg();
        };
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
}
