package org.krmdemo.core.dump;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.krmdemo.core.time.CoreDateTimeUtils;

import java.io.IOException;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;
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
     * The Jackson mapper that turns objects into trees: {@code java.time} values and
     * {@link org.krmdemo.core.time.DateTimeParts} as ISO strings, empty beans allowed.
     */
    public static final ObjectMapper MAPPER = JsonMapper.builder()
        .addModule(new JavaTimeModule())
        .addModule(CoreDateTimeUtils.jacksonModuleDateTimeParts())
        .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
        .disable(SerializationFeature.FAIL_ON_EMPTY_BEANS)
        .build();

    private static final String MONOSPACE = org.krmdemo.core.plot.SvgFonts.MONO;

    private final Syntax syntax;
    private final JsonNode root;
    private final DumpTheme theme;
    private final String terminalTitle;
    private final int fontSize;

    private CuDump(Syntax syntax, JsonNode root, DumpTheme theme, String terminalTitle, int fontSize) {
        this.syntax = syntax;
        this.root = root;
        this.theme = theme;
        this.terminalTitle = terminalTitle;
        this.fontSize = fontSize;
    }

    /**
     * @param value any object (or a {@link JsonNode})
     * @return a JSON dump of that object with the {@link DumpTheme#LIGHT} theme
     */
    public static CuDump json(Object value) {
        return new CuDump(Syntax.JSON, toTree(value), DumpTheme.LIGHT, null, 14);
    }

    /**
     * @param value any object (or a {@link JsonNode})
     * @return a YAML dump of that object with the {@link DumpTheme#LIGHT} theme
     */
    public static CuDump yaml(Object value) {
        return new CuDump(Syntax.YAML, toTree(value), DumpTheme.LIGHT, null, 14);
    }

    /**
     * @param syntax JSON or YAML
     * @param value  any object (or a {@link JsonNode})
     * @return a dump of that object in the given syntax
     */
    public static CuDump of(Syntax syntax, Object value) {
        return new CuDump(Objects.requireNonNull(syntax, "syntax"), toTree(value), DumpTheme.LIGHT, null, 14);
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
        return new CuDump(syntax, root, Objects.requireNonNull(theme, "theme"), terminalTitle, fontSize);
    }

    /**
     * @param title the title of the window (like the command that printed the dump), or {@code null}
     * @return the same dump, whose SVG is drawn inside a terminal window
     */
    public CuDump terminal(String title) {
        return new CuDump(syntax, root, theme, title == null ? "" : title, fontSize);
    }

    /**
     * @param fontSizePx font size of HTML and SVG output in pixels
     * @return the same dump with another font size
     */
    public CuDump fontSize(int fontSizePx) {
        if (fontSizePx <= 0) {
            throw new IllegalArgumentException("font size must be positive: " + fontSizePx);
        }
        return new CuDump(syntax, root, theme, terminalTitle, fontSizePx);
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
        return syntax == Syntax.JSON ? Layout.JSON.lines(root) : Layout.YAML.lines(root);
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
                String code = token.kind() == DumpToken.Kind.SPACE ? null : theme.ansi().get(token.kind());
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
        sb.append("<pre class=\"cu-dump ").append(syntaxClass).append(" cu-dump-theme-").append(theme.name()).append('"');
        if (theme.mode() != DumpTheme.Mode.CSS_CLASSES) {
            sb.append(" style=\"background:").append(theme.cssBackground())
                .append(";color:").append(theme.cssForeground())
                .append(";font-family:").append(MONOSPACE.replace("'", "&#39;"))
                .append(";font-size:").append(fontSize).append("px;padding:0.75em 1em;border-radius:6px\"");
        }
        sb.append('>');
        List<List<DumpToken>> lines = lines();
        for (int i = 0; i < lines.size(); i++) {
            for (DumpToken token : lines.get(i)) {
                String text = Markup.escape(token.text());
                if (!theme.colored(token.kind())) {
                    sb.append(text);
                } else if (theme.mode() == DumpTheme.Mode.CSS_CLASSES) {
                    sb.append("<span class=\"").append(DumpTheme.cssClass(token.kind())).append("\">")
                        .append(text).append("</span>");
                } else {
                    sb.append("<span style=\"color:").append(theme.cssColor(token.kind())).append("\">")
                        .append(text).append("</span>");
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
     * @return the dump as a standalone SVG picture (monospace text; a terminal window if {@link #terminal} was set)
     */
    public String svg() {
        List<List<DumpToken>> lines = lines();
        int maxLen = lines.stream()
            .mapToInt(line -> line.stream().mapToInt(t -> t.text().codePointCount(0, t.text().length())).sum())
            .max().orElse(0);
        double charWidth = fontSize * 0.6;
        double lineHeight = fontSize * 1.3;
        double pad = fontSize;
        double barHeight = terminalTitle == null ? 0 : fontSize * 2;
        long width = Math.round(Math.max(maxLen * charWidth, terminalTitle == null ? 0 : 160) + 2 * pad);
        long height = Math.round(barHeight + lines.size() * lineHeight + 2 * pad - (lineHeight - fontSize));

        StringBuilder sb = new StringBuilder();
        sb.append("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"").append(width)
            .append("\" height=\"").append(height).append("\" viewBox=\"0 0 ").append(width).append(' ').append(height)
            .append("\" role=\"img\" aria-label=\"").append(Markup.escape(
                terminalTitle == null || terminalTitle.isEmpty() ? syntax + " dump" : terminalTitle))
            .append("\">\n");
        // the font is in the SVG: a dump looks the same in every browser, on GitHub and in SVG viewers
        sb.append("<style>").append(org.krmdemo.core.plot.SvgFonts.monoFontFaces()).append("</style>\n");
        sb.append("<rect width=\"").append(width).append("\" height=\"").append(height)
            .append("\" rx=\"").append(terminalTitle == null ? 6 : 10)
            .append("\" style=\"fill:").append(theme.cssBackground()).append("\"/>\n");
        if (terminalTitle != null) {
            double r = fontSize * 0.42;
            double cy = barHeight / 2;
            sb.append("<g>");
            String[] dots = {"#ff5f56", "#ffbd2e", "#27c93f"};
            for (int i = 0; i < dots.length; i++) {
                sb.append(String.format(Locale.ROOT, "<circle cx=\"%.1f\" cy=\"%.1f\" r=\"%.1f\" fill=\"%s\"/>",
                    pad + i * r * 3.2, cy, r, dots[i]));
            }
            sb.append(String.format(Locale.ROOT,
                "<text x=\"%.1f\" y=\"%.1f\" font-family=\"%s\" font-size=\"%d\" text-anchor=\"middle\" " +
                "style=\"fill:%s\" opacity=\"0.7\">%s</text>",
                width / 2.0, cy + fontSize * 0.35, MONOSPACE, Math.round(fontSize * 0.85),
                theme.cssForeground(), Markup.escape(terminalTitle)));
            sb.append("</g>\n");
        }
        sb.append(String.format(Locale.ROOT,
            "<text font-family=\"%s\" font-size=\"%d\" xml:space=\"preserve\" style=\"fill:%s\">\n",
            MONOSPACE, fontSize, theme.cssForeground()));
        for (int i = 0; i < lines.size(); i++) {
            sb.append(String.format(Locale.ROOT, "<tspan x=\"%.1f\" y=\"%.1f\">",
                pad, barHeight + pad + fontSize * 0.8 + i * lineHeight));
            for (DumpToken token : lines.get(i)) {
                String text = Markup.escape(token.text());
                if (!theme.colored(token.kind())) {
                    sb.append(text);
                } else if (theme.mode() == DumpTheme.Mode.CSS_CLASSES) {
                    sb.append("<tspan class=\"").append(DumpTheme.cssClass(token.kind())).append("\">")
                        .append(text).append("</tspan>");
                } else {
                    sb.append("<tspan style=\"fill:").append(theme.cssColor(token.kind())).append("\">")
                        .append(text).append("</tspan>");
                }
            }
            sb.append("</tspan>\n");
        }
        return sb.append("</text>\n</svg>\n").toString();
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
