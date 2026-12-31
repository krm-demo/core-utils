package org.krmdemo.core.text;

import org.krmdemo.core.dump.CuAnsi;
import org.krmdemo.cu.CU;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.SequencedMap;

/**
 * Big letters for a plain terminal: a wordmark, the title of a script, the banner of a command-line tool.
 * The letters come from a {@link FigFont FIGlet font}; the colors are one color or a gradient from left to right.
 * <pre>
 *  _   _           _              _
 * | |_| |__       | |_ ___   ___ | |
 * | __| '_ \ _____| __/ _ \ / _ \| |
 * | |_| | | |_____| || (_) | (_) | |
 *  \__|_| |_|      \__\___/ \___/|_|
 * </pre>
 * {@snippet :
 * CuBanner.banner("th-tool").text();                                   // the letters above, plain text
 * CuBanner.banner("core-utils").font("slant").gradient("#2b6cb0", "#38b2ac").ansi();   // colored, for a terminal
 * CuBanner.banner("th-tool").gradient("rainbow").svg();                // a picture of it (CuAnsi)
 * CuBanner.banner("th-tool").style("wordmark").ansi();                 // a ready style: classic, wordmark, neon, compact
 * }
 * In a template of th-tool: {@code [(${cu.banner('th-tool')})]} and
 * {@code [(${cu.banner('th-tool', 'small').gradient('sunset').ansi()})]}.
 * <p>
 * This is for short words. Pictures as letters (images in blocks or braille) are out of its scope on purpose.
 * <p>Source: {@cu.src} &middot; tests: {@cu.tested}</p>
 */
@CU
public final class CuBanner {

    /** how many colors the terminal shows */
    public enum Depth {
        /** 24-bit colors: {@code ESC[38;2;r;g;bm} */
        TRUECOLOR,
        /** the 256 colors of xterm: {@code ESC[38;5;nm}, the nearest one */
        COLORS_256;

        /**
         * @param env the environment variables
         * @return {@link #TRUECOLOR} when {@code COLORTERM} says so or in Windows Terminal, else {@link #COLORS_256}
         */
        public static Depth of(Map<String, String> env) {
            String colorTerm = env.getOrDefault("COLORTERM", "").toLowerCase(Locale.ROOT);
            boolean truecolor = colorTerm.contains("truecolor") || colorTerm.contains("24bit") || env.containsKey("WT_SESSION");
            return truecolor ? TRUECOLOR : COLORS_256;
        }
    }

    /** the named gradients: {@code gradient("rainbow")} */
    public static final Map<String, List<String>> GRADIENTS = Map.of(
        "rainbow", List.of("#e6261f", "#eb7532", "#f7d038", "#a3e048", "#49da9a", "#34bbe6", "#4355db", "#d23be7"),
        "sunset", List.of("#ff5f6d", "#ffc371"),
        "ocean", List.of("#2b6cb0", "#38b2ac"),
        "forest", List.of("#134e5e", "#71b280"),
        "fire", List.of("#f12711", "#f5af19"),
        "krm", List.of("#123a73", "#8250df"));

    /** the named colors: {@code gradient("orange")} */
    public static final Map<String, String> COLORS = Map.ofEntries(
        Map.entry("red", "#e6261f"), Map.entry("orange", "#eb7532"), Map.entry("yellow", "#f7d038"),
        Map.entry("green", "#2ca02c"), Map.entry("teal", "#38b2ac"), Map.entry("cyan", "#34bbe6"),
        Map.entry("blue", "#2b6cb0"), Map.entry("purple", "#8250df"), Map.entry("magenta", "#d23be7"),
        Map.entry("pink", "#ff5f9e"), Map.entry("white", "#ffffff"), Map.entry("grey", "#8c959f"),
        Map.entry("gray", "#8c959f"), Map.entry("black", "#000000"));

    /**
     * A ready look: a font and its colors that go well together, for {@link #style(String)}.
     *
     * @param font     one of {@link #bannerFonts()}
     * @param gradient a gradient or a color for {@link CuBanner#gradient(String...)}, or {@code null}: no colors
     */
    public record Style(String font, String gradient) {
    }

    /** the styles, from the plainest one: {@code banner("th-tool").style("wordmark")} */
    public static final SequencedMap<String, Style> STYLES = styles();

    private static SequencedMap<String, Style> styles() {
        SequencedMap<String, Style> styles = new LinkedHashMap<>();
        styles.put("classic", new Style("standard", null));     // figlet as it is: no colors
        styles.put("wordmark", new Style("slant", "krm"));       // a logo: slanted letters, navy to purple
        styles.put("neon", new Style("big", "rainbow"));         // big and bright, for a title
        styles.put("compact", new Style("small", "ocean"));      // small letters for a narrow terminal
        return Collections.unmodifiableSequencedMap(styles);
    }

    private final String text;
    private final FigFont font;
    private final int width;
    private final List<Integer> colors;

    private CuBanner(String text, FigFont font, int width, List<Integer> colors) {
        this.text = Objects.requireNonNull(text, "text");
        this.font = font;
        this.width = width;
        this.colors = colors;
    }

    /**
     * @param text the text, short: a word or two ({@code \n} starts a new line of big letters)
     * @return the text in the font {@code standard}, no colors, no width limit
     */
    public static CuBanner banner(String text) {
        return new CuBanner(text, FigFont.of(FigFont.BUNDLED.getFirst()), 0, List.of());
    }

    /**
     * @param text the text
     * @param font one of {@link #bannerFonts()}
     * @return the text in that font
     */
    public static CuBanner banner(String text, String font) {
        return banner(text).font(font);
    }

    /**
     * @return the names of the fonts that come with core-utils
     */
    public static List<String> bannerFonts() {
        return FigFont.BUNDLED;
    }

    /**
     * @return the names of the {@link #STYLES}, the plainest first
     */
    public static List<String> bannerStyles() {
        return List.copyOf(STYLES.keySet());
    }

    /**
     * @param name one of {@link #bannerStyles()}: {@code classic}, {@code wordmark}, {@code neon}, {@code compact}
     * @return the same text in the font and the colors of that style
     */
    public CuBanner style(String name) {
        Style style = STYLES.get(Objects.requireNonNull(name, "style").toLowerCase(Locale.ROOT));
        if (style == null) {
            throw new IllegalArgumentException("no such style: '" + name + "'; the styles are: "
                + String.join(", ", STYLES.keySet()));
        }
        CuBanner plain = new CuBanner(text, FigFont.of(style.font()), width, List.of());
        return style.gradient() == null ? plain : plain.gradient(style.gradient());
    }

    /**
     * @param name one of {@link #bannerFonts()}
     * @return the same text in that font
     */
    public CuBanner font(String name) {
        return new CuBanner(text, FigFont.of(name), width, colors);
    }

    /**
     * @param figFont any FIGlet font, like {@code FigFont.parse("my", Files.readString(path, ISO_8859_1))}
     * @return the same text in that font
     */
    public CuBanner font(FigFont figFont) {
        return new CuBanner(text, Objects.requireNonNull(figFont, "font"), width, colors);
    }

    /**
     * @param columns the widest a line may be, like the width of a terminal; words that do not fit go on the next
     *                line, and a word wider than that is cut; {@code 0}: no limit
     * @return the same text, wrapped
     */
    public CuBanner width(int columns) {
        if (columns < 0) {
            throw new IllegalArgumentException("the width must be 0 (no limit) or positive: " + columns);
        }
        return new CuBanner(text, font, columns, colors);
    }

    /**
     * @param colorSpecs one color for all letters, or two and more for a gradient from left to right:
     *                   {@code #rrggbb}, {@code #rgb}, a name of {@link #COLORS}, a gradient of {@link #GRADIENTS},
     *                   also several in one string separated by commas: {@code "#2b6cb0,#38b2ac"}
     * @return the same text in these colors
     */
    public CuBanner gradient(String... colorSpecs) {
        List<Integer> rgb = new ArrayList<>();
        for (String spec : colorSpecs) {
            for (String part : spec.split(",")) {
                String one = part.strip().toLowerCase(Locale.ROOT);
                if (one.isEmpty()) {
                    continue;
                }
                if (GRADIENTS.containsKey(one)) {
                    GRADIENTS.get(one).forEach(hex -> rgb.add(parseColor(hex)));
                } else {
                    rgb.add(parseColor(COLORS.getOrDefault(one, one)));
                }
            }
        }
        return new CuBanner(text, font, width, List.copyOf(rgb));
    }

    /**
     * @param color one color for all letters (see {@link #gradient(String...)})
     * @return the same text in this color
     */
    public CuBanner color(String color) {
        return gradient(color);
    }

    private static int parseColor(String spec) {
        String hex = spec.startsWith("#") ? spec.substring(1) : spec;
        if (hex.matches("[0-9a-f]{3}")) {
            hex = "" + hex.charAt(0) + hex.charAt(0) + hex.charAt(1) + hex.charAt(1) + hex.charAt(2) + hex.charAt(2);
        }
        if (!hex.matches("[0-9a-f]{6}")) {
            throw new IllegalArgumentException("'" + spec + "' is not a color: #rrggbb, #rgb, one of "
                + String.join(", ", new java.util.TreeSet<>(COLORS.keySet())) + ", or a gradient: "
                + String.join(", ", new java.util.TreeSet<>(GRADIENTS.keySet())));
        }
        return Integer.parseInt(hex, 16);
    }

    // --------------------------------------------------------------------------------------------

    /**
     * @return the lines of big letters, without spaces at their ends, and without empty lines above and below
     */
    public List<String> lines() {
        List<String> all = new ArrayList<>();
        for (String paragraph : text.split("\\R", -1)) {
            for (String line : wrap(paragraph)) {
                font.render(line).forEach(row -> all.add(row.stripTrailing()));
            }
        }
        int from = 0;
        int to = all.size();
        while (from < to && all.get(from).isEmpty()) {
            from++;
        }
        while (to > from && all.get(to - 1).isEmpty()) {
            to--;
        }
        return List.copyOf(all.subList(from, to));
    }

    /** the text of one line of big letters per item: words that fit the width together */
    private List<String> wrap(String paragraph) {
        if (width == 0 || fits(paragraph)) {
            return List.of(paragraph);
        }
        List<String> out = new ArrayList<>();
        String current = "";
        for (String word : paragraph.strip().split(" +")) {
            String candidate = current.isEmpty() ? word : current + " " + word;
            if (fits(candidate)) {
                current = candidate;
                continue;
            }
            if (!current.isEmpty()) {
                out.add(current);
                current = "";
            }
            int[] codes = word.codePoints().toArray();   // a word wider than the line: cut it
            StringBuilder piece = new StringBuilder();
            for (int code : codes) {
                String next = piece + Character.toString(code);
                if (!piece.isEmpty() && !fits(next)) {
                    out.add(piece.toString());
                    piece.setLength(0);
                }
                piece.appendCodePoint(code);
            }
            current = piece.toString();
        }
        if (!current.isEmpty()) {
            out.add(current);
        }
        return out;
    }

    private boolean fits(String line) {
        return font.render(line).stream().mapToInt(r -> r.stripTrailing().length()).max().orElse(0) <= width;
    }

    /**
     * @return the big letters as plain text, lines separated by {@code \n}
     */
    public String text() {
        return String.join("\n", lines());
    }

    /**
     * @return the big letters with 24-bit ANSI colors (plain text when no color is set)
     */
    public String ansi() {
        return ansi(Depth.TRUECOLOR);
    }

    /**
     * @param depth how many colors the terminal shows ({@link Depth#of(Map)} guesses it)
     * @return the big letters with ANSI colors (plain text when no color is set)
     */
    public String ansi(Depth depth) {
        List<String> lines = lines();
        if (colors.isEmpty()) {
            return String.join("\n", lines);
        }
        int columns = lines.stream().mapToInt(String::length).max().orElse(1);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) {
                sb.append('\n');
            }
            String line = lines.get(i);
            String last = null;
            for (int c = 0; c < line.length(); c++) {
                char ch = line.charAt(c);
                if (ch != ' ') {
                    String sgr = sgr(colorAt(columns <= 1 ? 0 : (double) c / (columns - 1)), depth);
                    if (!sgr.equals(last)) {
                        sb.append(sgr);
                        last = sgr;
                    }
                }
                sb.append(ch);
            }
            if (last != null) {
                sb.append("\u001B[0m");
            }
        }
        return sb.toString();
    }

    /**
     * @return the colored letters, for an SVG picture or HTML: {@code .svg()}, {@code .theme(DumpTheme.DARK).svg()}
     */
    public CuAnsi cuAnsi() {
        return CuAnsi.of(ansi(Depth.TRUECOLOR));
    }

    /**
     * @return a picture of the colored letters, as a terminal shows them (see {@link CuAnsi#svg()})
     */
    public String svg() {
        return cuAnsi().svg();
    }

    /** the color of the gradient at a place from 0 (left) to 1 (right) */
    int colorAt(double t) {
        if (colors.size() == 1) {
            return colors.getFirst();
        }
        double scaled = Math.max(0, Math.min(1, t)) * (colors.size() - 1);
        int i = Math.min((int) scaled, colors.size() - 2);
        double f = scaled - i;
        int a = colors.get(i);
        int b = colors.get(i + 1);
        return mix(a >> 16 & 0xFF, b >> 16 & 0xFF, f) << 16 | mix(a >> 8 & 0xFF, b >> 8 & 0xFF, f) << 8 | mix(a & 0xFF, b & 0xFF, f);
    }

    private static int mix(int a, int b, double f) {
        return (int) Math.round(a + (b - a) * f);
    }

    private static String sgr(int rgb, Depth depth) {
        int r = rgb >> 16 & 0xFF;
        int g = rgb >> 8 & 0xFF;
        int b = rgb & 0xFF;
        return depth == Depth.TRUECOLOR
            ? "\u001B[38;2;" + r + ";" + g + ";" + b + "m"
            : "\u001B[38;5;" + xterm256(r, g, b) + "m";
    }

    /** the nearest of the 6x6x6 cube and the 24 greys of xterm */
    static int xterm256(int r, int g, int b) {
        int[] levels = {0, 95, 135, 175, 215, 255};
        int ri = nearest(levels, r);
        int gi = nearest(levels, g);
        int bi = nearest(levels, b);
        int cube = 16 + 36 * ri + 6 * gi + bi;
        int cubeDist = dist(r, g, b, levels[ri], levels[gi], levels[bi]);
        int avg = (r + g + b) / 3;
        int greyIndex = Math.max(0, Math.min(23, Math.round((avg - 8) / 10f)));
        int grey = 8 + 10 * greyIndex;
        return dist(r, g, b, grey, grey, grey) < cubeDist ? 232 + greyIndex : cube;
    }

    private static int nearest(int[] levels, int v) {
        int best = 0;
        for (int i = 1; i < levels.length; i++) {
            if (Math.abs(levels[i] - v) < Math.abs(levels[best] - v)) {
                best = i;
            }
        }
        return best;
    }

    private static int dist(int r1, int g1, int b1, int r2, int g2, int b2) {
        return (r1 - r2) * (r1 - r2) + (g1 - g2) * (g1 - g2) + (b1 - b2) * (b1 - b2);
    }

    /**
     * @return the big letters as plain text: what a template gets from {@code [(${cu.banner('hi')})]}
     */
    @Override
    public String toString() {
        return text();
    }

    /**
     * @return the colors of the gradient as {@code #rrggbb}, empty without colors
     */
    public List<String> colors() {
        return colors.stream().map(c -> String.format(Locale.ROOT, "#%06x", c)).toList();
    }

    /**
     * @return the name of the font
     */
    public String fontName() {
        return font.name();
    }
}
