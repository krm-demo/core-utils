package org.krmdemo.core.dump;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.MissingNode;
import org.krmdemo.core.json.CuJson;
import org.krmdemo.core.plot.SvgText;

import java.io.IOException;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Objects;

/**
 * Dumps any object as JSON or YAML: plain text, text with ANSI colors, HTML or SVG.
 * <p>
 * {@cu.dot digraph { rankdir=LR; node [shape=box, fontname="sans-serif", fontsize=11];
 *   object -> "Jackson tree" -> Layout; Layout -> "JSON lines" ; Layout -> "YAML lines";
 *   "JSON lines" -> text; "JSON lines" -> ansi; "JSON lines" -> html; "JSON lines" -> svg;
 *   "YAML lines" -> text; "YAML lines" -> ansi; "YAML lines" -> html; "YAML lines" -> svg }}
 * <p>
 * The object is first turned into a tree by Jackson ({@link #MAPPER}), so whatever Jackson can serialize
 * can be dumped, including records, maps, collections and {@code java.time} values. The output is always
 * a valid document of its syntax: strings are escaped (JSON) or quoted where needed (YAML), numbers, booleans
 * and {@code null} keep their types, and HTML/SVG output escapes every character that markup would misread.
 *
 * {@snippet :
 * record Point(int x, int y, String label) {}
 *
 * CuDump.json(new Point(1, 2, "A")).text();
 * // {
 * //   "x": 1,
 * //   "y": 2,
 * //   "label": "A"
 * // }
 *
 * CuDump.yaml(Map.of("tags", List.of("a", "b"))).html();             // <pre class="cu-dump ..."> with colored spans
 * CuDump.json(data).theme(DumpTheme.DARK).terminal("$ cat data.json").svg(); // a picture of a terminal window
 * }
 * <p>Source: {@cu.src} &middot; tests: {@cu.tested}</p>
 */
public final class CuDump {

    /**
     * The syntax of a dump.
     */
    public enum Syntax {
        /** JSON */
        JSON,
        /** YAML */
        YAML
    }

    /**
     * The Jackson mapper that turns objects into trees: {@link CuJson#MAPPER}, the one that also reads them back
     * ({@code java.time} values and {@link org.krmdemo.core.time.DateTimeParts} as ISO strings, empty beans allowed).
     */
    public static final ObjectMapper MAPPER = CuJson.MAPPER;

    /**
     * How the read-only properties of a dump look: properties that Jackson writes but cannot read back, like a
     * derived {@code getDurationText()} or {@code isHasEvents()} (see {@link org.krmdemo.core.json.JsonReadOnly}).
     * The colors are in {@link DumpTheme.MarkStyle}.
     */
    public enum ReadOnly {
        /** like every other property */
        PLAIN,
        /** the name of the property is marked (the default) */
        KEY,
        /** the name and the value are marked */
        KEY_AND_VALUE
    }

    /**
     * What a highlight by a JsonPath marks.
     */
    public enum Part {
        /** the name of a selected property */
        KEY,
        /** the selected value, everything in it */
        VALUE,
        /** both */
        KEY_AND_VALUE
    }

    private record Highlight(String jsonPath, Part part) {
    }

    private record Options(DumpTheme theme, String terminalTitle, int fontSize, ReadOnly readOnly,
                           List<String> only, List<String> except, List<Highlight> highlights) {
        static final Options DEFAULT = new Options(DumpTheme.LIGHT, null, 14, ReadOnly.KEY,
            List.of(), List.of(), List.of());
    }

    private final Syntax syntax;
    private final JsonNode root;
    private final Set<String> readOnlyAt;
    private final Options options;

    private CuDump(Syntax syntax, DumpTree.Marked tree, Options options) {
        this.syntax = syntax;
        this.root = tree.root();
        this.readOnlyAt = tree.readOnly();
        this.options = options;
    }

    private CuDump with(Options options) {
        return new CuDump(syntax, new DumpTree.Marked(root, readOnlyAt), options);
    }

    /**
     * @param value any object (or a {@link JsonNode})
     * @return a JSON dump of that object with the {@link DumpTheme#LIGHT} theme
     */
    public static CuDump json(Object value) {
        return of(Syntax.JSON, value);
    }

    /**
     * @param value any object (or a {@link JsonNode})
     * @return a YAML dump of that object with the {@link DumpTheme#LIGHT} theme
     */
    public static CuDump yaml(Object value) {
        return of(Syntax.YAML, value);
    }

    /**
     * @param syntax JSON or YAML
     * @param value  any object (or a {@link JsonNode})
     * @return a dump of that object in the given syntax
     */
    public static CuDump of(Syntax syntax, Object value) {
        return new CuDump(Objects.requireNonNull(syntax, "syntax"), DumpTree.of(value), Options.DEFAULT);
    }

    /**
     * @param value any object
     * @return the Jackson tree of that object
     */
    public static JsonNode toTree(Object value) {
        return value instanceof JsonNode node ? node : MAPPER.valueToTree(value);
    }

    /**
     * @param theme colors to use
     * @return the same dump with other colors
     */
    public CuDump theme(DumpTheme theme) {
        Objects.requireNonNull(theme, "theme");
        return with(new Options(theme, options.terminalTitle(), options.fontSize(), options.readOnly(),
            options.only(), options.except(), options.highlights()));
    }

    /**
     * @param title the title of the window (like the command that printed the dump), or {@code null}
     * @return the same dump, whose SVG is drawn inside a terminal window
     */
    public CuDump terminal(String title) {
        return with(new Options(options.theme(), title == null ? "" : title, options.fontSize(), options.readOnly(),
            options.only(), options.except(), options.highlights()));
    }

    /**
     * @param fontSizePx font size of HTML and SVG output in pixels
     * @return the same dump with another font size
     */
    public CuDump fontSize(int fontSizePx) {
        if (fontSizePx <= 0) {
            throw new IllegalArgumentException("font size must be positive: " + fontSizePx);
        }
        return with(new Options(options.theme(), options.terminalTitle(), fontSizePx, options.readOnly(),
            options.only(), options.except(), options.highlights()));
    }

    /**
     * @param readOnly how the read-only properties look ({@link ReadOnly#KEY} by default)
     * @return the same dump with read-only properties shown so
     */
    public CuDump readOnly(ReadOnly readOnly) {
        Objects.requireNonNull(readOnly, "readOnly");
        return with(new Options(options.theme(), options.terminalTitle(), options.fontSize(), readOnly,
            options.only(), options.except(), options.highlights()));
    }

    /**
     * Only what these JsonPaths select is dumped, with everything in it and the way to it from the root.
     *
     * @param jsonPaths JsonPaths, like {@code $.name} or {@code $.tasks[?(@.done == false)]}
     * @return the same dump of less
     */
    public CuDump only(String... jsonPaths) {
        return with(new Options(options.theme(), options.terminalTitle(), options.fontSize(), options.readOnly(),
            concat(options.only(), List.of(checked(jsonPaths))), options.except(), options.highlights()));
    }

    /**
     * What these JsonPaths select is left out.
     *
     * @param jsonPaths JsonPaths, like {@code $..password} or {@code $.tasks[*].log}
     * @return the same dump of less
     */
    public CuDump except(String... jsonPaths) {
        return with(new Options(options.theme(), options.terminalTitle(), options.fontSize(), options.readOnly(),
            options.only(), concat(options.except(), List.of(checked(jsonPaths))), options.highlights()));
    }

    /**
     * Highlights the names and the values that a JsonPath selects.
     *
     * @param jsonPath a JsonPath, like {@code $..[?(@.balance < 0)].balance}
     * @return the same dump with a highlight
     */
    public CuDump highlight(String jsonPath) {
        return highlight(jsonPath, Part.KEY_AND_VALUE);
    }

    /**
     * @param jsonPath a JsonPath
     * @param part     what to highlight: the name of a selected property, the value, both
     * @return the same dump with a highlight
     */
    public CuDump highlight(String jsonPath, Part part) {
        Objects.requireNonNull(part, "part");
        Highlight highlight = new Highlight(checked(jsonPath)[0], part);
        return with(new Options(options.theme(), options.terminalTitle(), options.fontSize(), options.readOnly(),
            options.only(), options.except(), concat(options.highlights(), List.of(highlight))));
    }

    private static <T> List<T> concat(List<T> list, List<T> more) {
        List<T> all = new ArrayList<>(list);
        all.addAll(more);
        return List.copyOf(all);
    }

    private static String[] checked(String... jsonPaths) {
        for (String jsonPath : jsonPaths) {
            DumpTree.select(MissingNode.getInstance(), Objects.requireNonNull(jsonPath, "jsonPath"));
        }
        return jsonPaths;
    }

    /**
     * @return the syntax of this dump
     */
    public Syntax syntax() {
        return syntax;
    }

    /**
     * @return the lines of the dump as tokens (for custom renderers)
     */
    public List<List<DumpToken>> lines() {
        JsonNode tree = root;
        Set<String> readOnly = readOnlyAt;
        Set<String> keys = new LinkedHashSet<>();
        Set<String> values = new LinkedHashSet<>();
        for (Highlight highlight : options.highlights()) {
            Set<String> selected = DumpTree.select(root, highlight.jsonPath());
            if (highlight.part() != Part.VALUE) {
                keys.addAll(selected);
            }
            if (highlight.part() != Part.KEY) {
                values.addAll(selected);
            }
        }
        if (!options.only().isEmpty() || !options.except().isEmpty()) {
            DumpTree.Filtered filtered = DumpTree.filter(root, options.only(), options.except());
            tree = filtered.root();
            readOnly = DumpTree.moved(filtered.moved(), readOnly);
            keys = DumpTree.moved(filtered.moved(), keys);
            values = DumpTree.moved(filtered.moved(), values);
        }
        Layout.Marks marks = new Layout.Marks(
            options.readOnly() == ReadOnly.PLAIN ? Set.of() : readOnly,
            options.readOnly() == ReadOnly.KEY_AND_VALUE ? readOnly : Set.of(),
            keys, values);
        return syntax == Syntax.JSON ? Layout.JSON.lines(tree, marks) : Layout.YAML.lines(tree, marks);
    }

    // -------------------------------------------- text ---------------------------------------------

    /**
     * @return the dump as plain text, lines separated by {@code '\n'}, without a line break at the end
     */
    public String text() {
        StringBuilder sb = new StringBuilder();
        for (List<DumpToken> line : lines()) {
            if (!sb.isEmpty()) {
                sb.append('\n');
            }
            line.forEach(token -> sb.append(token.text()));
        }
        return sb.toString();
    }

    /**
     * @return the dump as text with ANSI color sequences (for a terminal), without a line break at the end
     */
    public String ansi() {
        StringBuilder sb = new StringBuilder();
        for (List<DumpToken> line : lines()) {
            if (!sb.isEmpty()) {
                sb.append('\n');
            }
            for (DumpToken token : line) {
                String code = options.theme().ansiCodes(token);
                if (code == null) {
                    sb.append(token.text());
                } else {
                    sb.append("\u001B[").append(code).append('m').append(token.text()).append("\u001B[0m");
                }
            }
        }
        return sb.toString();
    }

    /**
     * Prints the dump: with ANSI colors when the stream is the console of an interactive terminal,
     * as plain text otherwise.
     *
     * @param out where to print
     */
    public void print(PrintStream out) {
        print(out, colored(out, Objects.nonNull(System.console()), System.getenv("NO_COLOR")));
    }

    void print(PrintStream out, boolean colored) {
        out.println(colored ? ansi() : text());
        out.flush();
    }

    /**
     * Colors only for {@link System#out} of a console, and not when the
     * <a href="https://no-color.org">{@code NO_COLOR}</a> environment variable is set.
     */
    static boolean colored(PrintStream out, boolean console, String noColorEnv) {
        return out == System.out && console && noColorEnv == null;
    }

    // -------------------------------------------- HTML ---------------------------------------------

    /**
     * @return the dump as an HTML fragment: a {@code <pre class="cu-dump cu-dump-json">} element
     */
    public String html() {
        StringBuilder sb = new StringBuilder();
        String syntaxClass = "cu-dump-" + syntax.name().toLowerCase(Locale.ROOT);
        sb.append("<pre class=\"cu-dump ").append(syntaxClass).append(" cu-dump-theme-").append(options.theme().name()).append('"');
        if (options.theme().mode() != DumpTheme.Mode.CSS_CLASSES) {
            sb.append(" style=\"background:").append(options.theme().cssBackground())
                .append(";color:").append(options.theme().cssForeground())
                .append(";font-family:ui-monospace,SFMono-Regular,Menlo,Consolas,&quot;Liberation Mono&quot;,monospace")
                .append(";font-size:").append(options.fontSize()).append("px;padding:0.75em 1em;border-radius:6px\"");
        }
        sb.append('>');
        List<List<DumpToken>> lines = lines();
        for (int i = 0; i < lines.size(); i++) {
            for (DumpToken token : lines.get(i)) {
                String text = Markup.escape(token.text());
                DumpTheme theme = options.theme();
                if (theme.mode() == DumpTheme.Mode.CSS_CLASSES) {
                    String classes = theme.cssClasses(token);
                    sb.append(classes.isEmpty() ? text : "<span class=\"" + classes + "\">" + text + "</span>");
                } else {
                    String style = theme.cssStyle(token);
                    String background = theme.cssHighlight(token);
                    if (background != null) {
                        style += (style.isEmpty() ? "" : ";") + "background:" + background;
                    }
                    sb.append(style.isEmpty() ? text : "<span style=\"" + style + "\">" + text + "</span>");
                }
            }
            if (i < lines.size() - 1) {
                sb.append('\n');
            }
        }
        return sb.append("</pre>").toString();
    }

    /**
     * @param title the title of the page
     * @return a complete HTML page that shows the dump
     */
    public String htmlPage(String title) {
        return """
            <!DOCTYPE html>
            <html lang="en">
            <head>
              <meta charset="utf-8">
              <meta name="viewport" content="width=device-width, initial-scale=1">
              <title>%s</title>
            </head>
            <body>
            %s
            </body>
            </html>
            """.formatted(Markup.escape(title), html());
    }

    // --------------------------------------------- SVG ---------------------------------------------

    /**
     * @return the dump as a standalone SVG picture (a terminal window if {@link #terminal} was set): the letters are
     * paths (LM Mono 10), so it needs no font and looks the same in every browser and viewer
     */
    public String svg() {
        List<List<DumpToken>> lines = lines();
        int maxLen = lines.stream()
            .mapToInt(line -> line.stream().mapToInt(t -> t.text().codePointCount(0, t.text().length())).sum())
            .max().orElse(0);
        double charWidth = options.fontSize() * SvgText.MONO_ADVANCE;
        double lineHeight = options.fontSize() * 1.3;
        double pad = options.fontSize();
        double barHeight = options.terminalTitle() == null ? 0 : options.fontSize() * 2;
        long width = Math.round(Math.max(maxLen * charWidth, options.terminalTitle() == null ? 0 : 160) + 2 * pad);
        long height = Math.round(barHeight + lines.size() * lineHeight + 2 * pad - (lineHeight - options.fontSize()));

        StringBuilder sb = new StringBuilder();
        sb.append("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"").append(width)
            .append("\" height=\"").append(height).append("\" viewBox=\"0 0 ").append(width).append(' ').append(height)
            .append("\" font-size=\"").append(options.fontSize()).append("\" role=\"img\" aria-label=\"").append(Markup.escape(
                options.terminalTitle() == null || options.terminalTitle().isEmpty() ? syntax + " dump" : options.terminalTitle()))
            .append("\">\n");
        sb.append("<desc>").append(Markup.escape(text())).append("</desc>\n");
        sb.append("<rect width=\"").append(width).append("\" height=\"").append(height)
            .append("\" rx=\"").append(options.terminalTitle() == null ? 6 : 10)
            .append("\" style=\"fill:").append(options.theme().cssBackground()).append("\"/>\n");
        if (options.terminalTitle() != null) {
            double r = options.fontSize() * 0.42;
            double cy = barHeight / 2;
            sb.append("<g>");
            String[] dots = {"#ff5f56", "#ffbd2e", "#27c93f"};
            for (int i = 0; i < dots.length; i++) {
                sb.append(String.format(Locale.ROOT, "<circle cx=\"%.1f\" cy=\"%.1f\" r=\"%.1f\" fill=\"%s\"/>",
                    pad + i * r * 3.2, cy, r, dots[i]));
            }
            double titleSize = options.fontSize() * 0.85;
            double titleW = options.terminalTitle().codePointCount(0, options.terminalTitle().length()) * titleSize * SvgText.MONO_ADVANCE;
            sb.append(SvgText.mono(options.terminalTitle(), (width - titleW) / 2, cy + options.fontSize() * 0.35, titleSize,
                "style=\"fill:" + options.theme().cssForeground() + "\" opacity=\"0.7\""));
            sb.append("</g>\n");
        }
        sb.append("<g style=\"fill:").append(options.theme().cssForeground()).append("\">\n");
        for (int i = 0; i < lines.size(); i++) {
            double y = barHeight + pad + options.fontSize() * 0.8 + i * lineHeight;
            int column = 0;
            for (DumpToken token : lines.get(i)) {
                DumpTheme theme = options.theme();
                int length = token.text().codePointCount(0, token.text().length());
                String background = theme.cssHighlight(token);
                if (background != null) {
                    sb.append(String.format(Locale.ROOT,
                        "<rect x=\"%.1f\" y=\"%.1f\" width=\"%.1f\" height=\"%.1f\" style=\"fill:%s\"/>",
                        pad + column * charWidth, y - options.fontSize() * 0.95, length * charWidth, lineHeight,
                        background));
                }
                String attrs;
                if (theme.mode() == DumpTheme.Mode.CSS_CLASSES) {
                    String classes = theme.cssClasses(token);
                    attrs = classes.isEmpty() ? "" : "class=\"" + classes + "\"";
                } else {
                    String style = theme.cssStyle(token).replace("color:", "fill:");
                    attrs = style.isEmpty() ? "" : "style=\"" + style + "\"";
                }
                sb.append(SvgText.mono(token.text(), pad + column * charWidth, y, options.fontSize(), attrs));
                column += length;
            }
            sb.append('\n');
        }
        return sb.append("</g>\n</svg>\n").toString();
    }

    /**
     * @return the {@link #svg()} as a {@code data:} URI, for {@code <img src="...">}
     */
    public String svgDataUri() {
        return "data:image/svg+xml;base64," +
            Base64.getEncoder().encodeToString(svg().getBytes(StandardCharsets.UTF_8));
    }

    // -------------------------------------------- files --------------------------------------------

    /**
     * Saves the dump in the format that the file extension asks for:
     * {@code .svg} - {@link #svg()}, {@code .html}/{@code .htm} - {@link #htmlPage(String)},
     * {@code .ansi} - {@link #ansi()}, anything else - {@link #text()}.
     * Missing parent directories are created.
     *
     * @param file the file to write
     * @return the same file
     */
    public Path save(Path file) {
        String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        String content;
        if (name.endsWith(".svg")) {
            content = svg();
        } else if (name.endsWith(".html") || name.endsWith(".htm")) {
            content = htmlPage(file.getFileName().toString());
        } else if (name.endsWith(".ansi")) {
            content = ansi() + "\n";
        } else {
            content = text() + "\n";
        }
        try {
            // a file name was read above, so the absolute path always has a parent (at least the root)
            Files.createDirectories(file.toAbsolutePath().getParent());
            return Files.writeString(file, content, StandardCharsets.UTF_8);
        } catch (IOException ioEx) {
            throw new UncheckedIOException("could not save the dump into '" + file + "'", ioEx);
        }
    }

    @Override
    public String toString() {
        return text();
    }

    /**
     * Escaping for HTML and XML text and attribute values.
     */
    static final class Markup {
        private Markup() {
        }

        static String escape(String str) {
            StringBuilder sb = null;
            for (int i = 0; i < str.length(); i++) {
                String rep = switch (str.charAt(i)) {
                    case '&' -> "&amp;";
                    case '<' -> "&lt;";
                    case '>' -> "&gt;";
                    case '"' -> "&quot;";
                    case '\'' -> "&#39;";
                    default -> null;
                };
                if (rep != null && sb == null) {
                    sb = new StringBuilder(str.length() + 16).append(str, 0, i);
                }
                if (sb != null) {
                    if (rep != null) {
                        sb.append(rep);
                    } else {
                        sb.append(str.charAt(i));
                    }
                }
            }
            return sb == null ? str : sb.toString();
        }
    }
}
