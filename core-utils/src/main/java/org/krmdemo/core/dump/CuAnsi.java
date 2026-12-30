package org.krmdemo.core.dump;

import org.krmdemo.core.plot.SvgScope;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.core.JacksonException;
import org.krmdemo.core.plot.SvgText;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * Colored output of a command (text with ANSI escape sequences) as plain text, HTML or SVG, for documentation.
 * <p>
 * {@cu.dot digraph { rankdir=LR; node [shape=box, fontname="sans-serif", fontsize=11];
 *   "text with ESC[...m" -> "lines of spans"; "lines of spans" -> text; "lines of spans" -> html;
 *   "lines of spans" -> svg }}
 * <p>
 * The text is read the way a terminal shows it: SGR sequences ({@code ESC[...m}) give the style of the text that
 * follows (bold, dim, italic, underline, strike-through, overline, inverse, 16 colors and their bright variants, 256 colors and
 * 24-bit colors, for the text and its background); cursor moves ({@code ESC[nA}, {@code B}, {@code C}, {@code D},
 * {@code G}, {@code H}) and erasing ({@code ESC[K}, {@code ESC[J}) redraw lines the way progress bars need; every other
 * escape sequence (titles and links of OSC, modes) is skipped safely. {@code \r\n} and {@code \n} end a line, a lone {@code \r} returns to the start of
 * the line (what progress bars do), {@code \b} steps back, a tab goes to the next multiple of 8.
 *
 * {@snippet :
 * String out = "This is a \u001B[31mred fragment\u001B[39m of text";
 * CuAnsi.of(out).text();                                         // This is a red fragment of text
 * CuAnsi.of(out).html();                                         // <pre class="cu-ansi ..."> with a red span
 * CuAnsi.of(out).theme(DumpTheme.DARK).terminal("$ ./run.sh").svg(); // a picture with a caption
 * }
 * <p>
 * The 16 standard colors come from a {@link Palette}: {@link Palette#LIGHT} on a light theme, {@link Palette#DARK}
 * on a dark one, unless {@link #palette(Palette)} chooses another. The {@link DumpTheme.Mode} of the theme decides
 * how they get into HTML and SVG, as in {@link CuDump}: hex colors, CSS variables {@code --cu-ansi-0} ...
 * {@code --cu-ansi-15} with the hex colors as fallbacks, or CSS classes ({@link #styleSheet()}). Colors out of the
 * 16 (256 colors and 24-bit) are always written as hex colors.
 * <p>Source: {@cu.src} &middot; tests: {@cu.tested}</p>
 */
public final class CuAnsi {

    /**
     * A color of ANSI text: one of the 256 colors of the palette (0-15 standard and bright, 16-231 the 6x6x6 cube,
     * 232-255 greys), or a 24-bit color.
     *
     * @param index the index in the 256 colors, or {@code -1} for a 24-bit color
     * @param rgb   the 24-bit color {@code 0xRRGGBB} (only when {@code index == -1})
     */
    public record Color(int index, int rgb) {
        /**
         * @param index the index in the 256 colors, or {@code -1} for a 24-bit color
         * @param rgb   the 24-bit color {@code 0xRRGGBB} (only when {@code index == -1})
         */
        public Color {
            if (index < -1 || index > 255) {
                throw new IllegalArgumentException("color index must be in 0..255: " + index);
            }
            rgb = index == -1 ? rgb & 0xFFFFFF : 0;
        }

        /**
         * @param index the index in the 256 colors: 0-7 standard, 8-15 bright, 16-231 the cube, 232-255 greys
         * @return that color of the palette
         */
        public static Color indexed(int index) {
            return new Color(index, 0);
        }

        /**
         * @param r red, 0-255
         * @param g green, 0-255
         * @param b blue, 0-255
         * @return a 24-bit color
         */
        public static Color rgb(int r, int g, int b) {
            return new Color(-1, (clamp(r) << 16) | (clamp(g) << 8) | clamp(b));
        }

        /**
         * @return {@code true} for one of the 16 colors of a {@link Palette}
         */
        public boolean standard() {
            return index >= 0 && index < 16;
        }

        /**
         * @param palette the 16 standard colors
         * @return the color as {@code #rrggbb}
         */
        public String hex(Palette palette) {
            if (index == -1) {
                return String.format(Locale.ROOT, "#%06x", rgb);
            }
            if (index < 16) {
                return palette.colors().get(index);
            }
            if (index < 232) {
                int[] levels = {0, 95, 135, 175, 215, 255};
                int i = index - 16;
                return String.format(Locale.ROOT, "#%02x%02x%02x", levels[i / 36], levels[i / 6 % 6], levels[i % 6]);
            }
            int grey = 8 + 10 * (index - 232);
            return String.format(Locale.ROOT, "#%02x%02x%02x", grey, grey, grey);
        }

        private static int clamp(int value) {
            return Math.max(0, Math.min(255, value));
        }
    }

    /**
     * The style of a piece of ANSI text, as SGR sequences set it.
     *
     * @param foreground the color of the text, {@code null} for the default one
     * @param background the color of the background, {@code null} for the default one
     * @param bold       bold (SGR 1)
     * @param dim        dim, faint (SGR 2)
     * @param italic     italic (SGR 3)
     * @param underline  underlined (SGR 4, 21)
     * @param strike     struck through (SGR 9)
     * @param inverse    the colors of the text and the background swapped (SGR 7)
     * @param overline   a line over the text (SGR 53, off with 55): the bar of a radical in {@code LaTeX.ansi()}
     */
    public record Style(Color foreground, Color background, boolean bold, boolean dim, boolean italic,
                        boolean underline, boolean strike, boolean inverse, boolean overline) {

        /** no colors, no attributes: what {@code ESC[0m} gives */
        public static final Style PLAIN = new Style(null, null, false, false, false, false, false, false, false);

        /**
         * The style without an overline (the constructor of the versions before {@link #overline()}).
         *
         * @param foreground the color of the text, {@code null} for the default one
         * @param background the color of the background, {@code null} for the default one
         * @param bold       bold (SGR 1)
         * @param dim        dim, faint (SGR 2)
         * @param italic     italic (SGR 3)
         * @param underline  underlined (SGR 4, 21)
         * @param strike     struck through (SGR 9)
         * @param inverse    the colors of the text and the background swapped (SGR 7)
         */
        public Style(Color foreground, Color background, boolean bold, boolean dim, boolean italic,
                     boolean underline, boolean strike, boolean inverse) {
            this(foreground, background, bold, dim, italic, underline, strike, inverse, false);
        }

        /**
         * @return {@code true} if this style shows nothing special
         */
        public boolean plain() {
            return equals(PLAIN);
        }

        Style fg(Color color) {
            return new Style(color, background, bold, dim, italic, underline, strike, inverse, overline);
        }

        Style bg(Color color) {
            return new Style(foreground, color, bold, dim, italic, underline, strike, inverse, overline);
        }

        Style intensity(boolean bold, boolean dim) {
            return new Style(foreground, background, bold, dim, italic, underline, strike, inverse, overline);
        }

        Style italic(boolean italic) {
            return new Style(foreground, background, bold, dim, italic, underline, strike, inverse, overline);
        }

        Style underline(boolean underline) {
            return new Style(foreground, background, bold, dim, italic, underline, strike, inverse, overline);
        }

        Style strike(boolean strike) {
            return new Style(foreground, background, bold, dim, italic, underline, strike, inverse, overline);
        }

        Style inverse(boolean inverse) {
            return new Style(foreground, background, bold, dim, italic, underline, strike, inverse, overline);
        }

        Style overline(boolean overline) {
            return new Style(foreground, background, bold, dim, italic, underline, strike, inverse, overline);
        }
    }

    /**
     * A piece of a line with one style.
     *
     * @param text  the text, without escape sequences
     * @param style its style
     */
    public record Span(String text, Style style) {
        /**
         * @param text  the text, without escape sequences
         * @param style its style
         */
        public Span {
            Objects.requireNonNull(text, "text");
            Objects.requireNonNull(style, "style");
        }

        /**
         * @return the width of the text in the cells of a terminal: a wide character (CJK, emoji) takes two, a
         *         combining mark none ({@link SvgText#cellWidth(int)})
         */
        public int length() {
            return SvgText.cellWidth(text);
        }
    }

    /**
     * The 16 standard colors of a terminal: black, red, green, yellow, blue, magenta, cyan, white, then the bright
     * ones in the same order.
     *
     * @param name   a short name
     * @param colors 16 colors {@code #rrggbb}
     */
    public record Palette(String name, List<String> colors) {
        /** the light terminal of VS Code */
        public static final Palette LIGHT = new Palette("light", List.of(
            "#000000", "#cd3131", "#00bc00", "#949800", "#0451a5", "#bc05bc", "#0598bc", "#555555",
            "#666666", "#cd3131", "#14ce14", "#b5ba00", "#0451a5", "#bc05bc", "#0598bc", "#a5a5a5"));
        /** the dark terminal of VS Code */
        public static final Palette DARK = new Palette("dark", List.of(
            "#000000", "#cd3131", "#0dbc79", "#e5e510", "#2472c8", "#bc3fbc", "#11a8cd", "#e5e5e5",
            "#666666", "#f14c4c", "#23d18b", "#f5f543", "#3b8eea", "#d670d6", "#29b8db", "#e5e5e5"));

        /**
         * @param name   a short name
         * @param colors 16 colors {@code #rrggbb}
         */
        public Palette {
            Objects.requireNonNull(name, "name");
            colors = List.copyOf(colors);
            if (colors.size() != 16) {
                throw new IllegalArgumentException("a palette has 16 colors, not " + colors.size());
            }
        }
    }

    private record Options(DumpTheme theme, Palette palette, String terminalTitle, int fontSize, TerminalSkin skin,
                           List<Mark> marks, boolean loop) {
        static final Options DEFAULT = new Options(DumpTheme.LIGHT, null, null, 14, null, List.of(), false);

        Options withTheme(DumpTheme t) { return new Options(t, palette, terminalTitle, fontSize, skin, marks, loop); }
        Options withPalette(Palette p) { return new Options(theme, p, terminalTitle, fontSize, skin, marks, loop); }
        Options withTitle(String t) { return new Options(theme, palette, t, fontSize, skin, marks, loop); }
        Options withFontSize(int f) { return new Options(theme, palette, terminalTitle, f, skin, marks, loop); }
        Options withSkin(TerminalSkin s) { return new Options(theme, palette, terminalTitle, fontSize, s, marks, loop); }
        Options withMarks(List<Mark> m) { return new Options(theme, palette, terminalTitle, fontSize, skin, m, loop); }
        Options withLoop(boolean l) { return new Options(theme, palette, terminalTitle, fontSize, skin, marks, l); }
    }

    /**
     * A marker of a recording ({@code "m"} event of asciicast: {@code th-tool record --mark REGEX}), a chapter of the
     * player.
     *
     * @param time  seconds from the start (after the idle limit and the speed)
     * @param label what it stands for, like the line that matched
     */
    public record Mark(double time, String label) {
    }

    /**
     * @return the markers of a recording, in time order (empty for a text)
     */
    public List<Mark> marks() {
        return options.marks();
    }

    private final List<List<Span>> lines;
    private final List<Step> steps;
    private final Options options;

    private CuAnsi(List<List<Span>> lines, List<Step> steps, Options options) {
        this.lines = lines;
        this.steps = steps;
        this.options = options;
    }

    /**
     * One moment of a recording: what the screen shows from this time on.
     *
     * @param time  seconds from the start
     * @param lines the lines of the screen at that time
     */
    private record Step(double time, List<List<Span>> lines) {
    }

    /**
     * @param ansiText text with ANSI escape sequences, like the output of a command
     * @return that text, ready to render, with the {@link DumpTheme#LIGHT} theme
     */
    public static CuAnsi of(String ansiText) {
        return new CuAnsi(parse(Objects.requireNonNull(ansiText, "ansiText")), null, Options.DEFAULT);
    }

    /**
     * @param ansiText text with ANSI escape sequences
     * @return the text without them, as a terminal shows it
     */
    public static String strip(String ansiText) {
        return of(ansiText).text();
    }

    /**
     * @param theme the background, the default text color and the {@link DumpTheme.Mode}; its marks do not matter
     * @return the same text with other colors
     */
    public CuAnsi theme(DumpTheme theme) {
        Objects.requireNonNull(theme, "theme");
        return new CuAnsi(lines, steps, options.withTheme(theme));
    }

    /**
     * @param palette the 16 standard colors, or {@code null} to choose by the background of the theme
     * @return the same text with other standard colors
     */
    public CuAnsi palette(Palette palette) {
        return new CuAnsi(lines, steps, options.withPalette(palette));
    }

    /**
     * @param title the caption (like the command that printed the text, or where the text comes from), or {@code null}
     * @return the same text, whose SVG gets a caption (no window of any system; {@link #skin} draws one)
     */
    public CuAnsi terminal(String title) {
        return new CuAnsi(lines, steps, options.withTitle(title == null ? "" : title));
    }

    /**
     * @param fontSizePx font size of HTML and SVG output in pixels
     * @return the same text with another font size
     */
    public CuAnsi fontSize(int fontSizePx) {
        if (fontSizePx <= 0) {
            throw new IllegalArgumentException("font size must be positive: " + fontSizePx);
        }
        return new CuAnsi(lines, steps, options.withFontSize(fontSizePx));
    }

    /**
     * @param skin the window around the SVG and, for the skin of a real terminal, its background, text color and 16
     *             colors (a {@link #palette(Palette)} chosen explicitly still wins); {@code null} for none
     * @return the same text in that window
     */
    public CuAnsi skin(TerminalSkin skin) {
        return new CuAnsi(lines, steps, options.withSkin(skin));
    }

    /**
     * @return the window chosen by {@link #skin(TerminalSkin)} (or by the recording), or {@code null}
     */
    public TerminalSkin skin() {
        return options.skin();
    }

    /** the theme with the colors of the skin */
    private DumpTheme shownTheme() {
        return options.skin() == null ? options.theme() : options.skin().theme(options.theme());
    }

    /**
     * @return the 16 standard colors in use: the chosen ones, or those that fit the background of the theme
     */
    public Palette palette() {
        if (options.palette() != null) {
            return options.palette();
        }
        if (options.skin() != null && options.skin().palette() != null) {
            return options.skin().palette();
        }
        return luminance(shownTheme().background()) < 0.5 ? Palette.DARK : Palette.LIGHT;
    }

    /**
     * @return the lines of the text as spans of one style (for custom renderers)
     */
    public List<List<Span>> lines() {
        return lines;
    }

    // ------------------------------------------- parsing -------------------------------------------

    private static final char ESC = '\u001B';

    private static List<List<Span>> parse(String text) {
        return parse(text, 0, 0);
    }

    /**
     * @param cols   the width of the terminal: longer lines wrap (0 - no wrapping)
     * @param height the height of the terminal: cursor positions count from the top of its window (0 - from the
     *               first line)
     */
    private static List<List<Span>> parse(String text, int cols, int height) {
        Screen screen = new Screen(cols, height);
        int i = 0;
        int n = text.length();
        while (i < n) {
            char c = text.charAt(i);
            if (c == ESC || c == '\u009B') {
                i = c == ESC ? escape(text, i + 1, screen) : csi(text, i + 1, screen);
            } else if (c == '\r') {
                if (i + 1 < n && text.charAt(i + 1) == '\n') {
                    i++;
                    screen.newLine();
                } else {
                    screen.column = 0;
                }
                i++;
            } else if (c == '\n') {
                screen.newLine();
                i++;
            } else if (c == '\t') {
                screen.tab();
                i++;
            } else if (c == '\b') {
                screen.column = Math.max(0, screen.column - 1);
                i++;
            } else if (c < 0x20 || c == 0x7F || (c >= 0x80 && c < 0xA0)) {
                i++; // other control characters (BEL and so on) show nothing
            } else {
                int cp = text.codePointAt(i);
                screen.put(cp);
                i += Character.charCount(cp);
            }
        }
        return screen.lines();
    }

    /**
     * @param text  the text
     * @param i     the position after ESC
     * @param screen where the style is kept
     * @return the position after the escape sequence
     */
    private static int escape(String text, int i, Screen screen) {
        if (i >= text.length()) {
            return i;
        }
        char c = text.charAt(i);
        return switch (c) {
            case '[' -> csi(text, i + 1, screen);
            case ']', 'P', 'X', '^', '_' -> stringEnd(text, i + 1, c == ']');
            default -> {
                // ESC with intermediate bytes (like ESC ( B), then one final byte
                while (i < text.length() && text.charAt(i) >= 0x20 && text.charAt(i) <= 0x2F) {
                    i++;
                }
                yield Math.min(text.length(), i + 1);
            }
        };
    }

    /**
     * Skips a control sequence ({@code ESC [ params intermediates final}) and applies it, if it is SGR.
     */
    private static int csi(String text, int i, Screen screen) {
        int start = i;
        while (i < text.length() && text.charAt(i) >= 0x30 && text.charAt(i) <= 0x3F) {
            i++;
        }
        String params = text.substring(start, i);
        while (i < text.length() && text.charAt(i) >= 0x20 && text.charAt(i) <= 0x2F) {
            i++;
        }
        if (i >= text.length()) {
            return i; // a sequence cut off at the end
        }
        char fin = text.charAt(i);
        boolean plain = params.isEmpty() || Character.isDigit(params.charAt(0)) || params.charAt(0) == ';';
        if (fin == 'm' && plain) {
            screen.style = sgr(screen.style, params);
        } else if (plain) {
            screen.control(fin, params);
        }
        return fin >= 0x40 && fin <= 0x7E ? i + 1 : i;
    }

    /**
     * Skips a string of OSC (ended by BEL or ST) or of DCS, SOS, PM, APC (ended by ST, {@code ESC \}).
     */
    private static int stringEnd(String text, int i, boolean belEnds) {
        while (i < text.length()) {
            char c = text.charAt(i);
            if (belEnds && c == '\u0007' || c == '\u009C') {
                return i + 1;
            }
            if (c == ESC && i + 1 < text.length() && text.charAt(i + 1) == '\\') {
                return i + 2;
            }
            i++;
        }
        return i;
    }

    /**
     * @param style  the style before
     * @param params the parameters of {@code ESC[...m}, like {@code 1;38;5;208} or {@code 38:2::255:0:0}
     * @return the style after
     */
    static Style sgr(Style style, String params) {
        String[] parts = params.split(";", -1);
        for (int k = 0; k < parts.length; k++) {
            String part = parts[k];
            String[] sub = part.split(":", -1);
            int code = number(sub[0]);
            switch (code) {
                case 0 -> style = Style.PLAIN;
                case 1 -> style = style.intensity(true, style.dim());
                case 2 -> style = style.intensity(style.bold(), true);
                case 3 -> style = style.italic(true);
                case 4 -> style = style.underline(sub.length < 2 || number(sub[1]) != 0);
                case 7 -> style = style.inverse(true);
                case 9 -> style = style.strike(true);
                case 21 -> style = style.underline(true);
                case 22 -> style = style.intensity(false, false);
                case 23 -> style = style.italic(false);
                case 24 -> style = style.underline(false);
                case 27 -> style = style.inverse(false);
                case 29 -> style = style.strike(false);
                case 39 -> style = style.fg(null);
                case 49 -> style = style.bg(null);
                case 53 -> style = style.overline(true);
                case 55 -> style = style.overline(false);
                case 38, 48, 58 -> {
                    ExtColor ext = sub.length > 1 ? extColor(sub, 1, true) : extColor(parts, k + 1, false);
                    if (sub.length == 1) {
                        k += ext.used();
                    }
                    if (code == 38) {
                        style = style.fg(ext.color());
                    } else if (code == 48) {
                        style = style.bg(ext.color());
                    } // 58 is the color of an underline: read and ignored
                }
                default -> {
                    if (code >= 30 && code <= 37) {
                        style = style.fg(Color.indexed(code - 30));
                    } else if (code >= 40 && code <= 47) {
                        style = style.bg(Color.indexed(code - 40));
                    } else if (code >= 90 && code <= 97) {
                        style = style.fg(Color.indexed(code - 90 + 8));
                    } else if (code >= 100 && code <= 107) {
                        style = style.bg(Color.indexed(code - 100 + 8));
                    } // blinking, hidden, fonts and the rest are ignored
                }
            }
        }
        return style;
    }

    private record ExtColor(Color color, int used) {
    }

    /**
     * Reads {@code 5;n} or {@code 2;r;g;b} (also {@code 2;colorspace;r;g;b} of the colon form).
     */
    private static ExtColor extColor(String[] p, int from, boolean colons) {
        if (from >= p.length) {
            return new ExtColor(null, 0);
        }
        int kind = number(p[from]);
        if (kind == 5 && from + 1 < p.length) {
            int index = number(p[from + 1]);
            return new ExtColor(index >= 0 && index <= 255 ? Color.indexed(index) : null, 2);
        }
        if (kind == 2) {
            int rest = p.length - from - 1;
            int skip = colons && rest >= 4 ? 1 : 0; // 38:2:<colorspace>:r:g:b
            if (rest >= 3 + skip) {
                int at = from + 1 + skip;
                return new ExtColor(Color.rgb(number(p[at]), number(p[at + 1]), number(p[at + 2])), 4 + skip);
            }
            return new ExtColor(null, 1 + rest);
        }
        return new ExtColor(null, 1);
    }

    private static int number(String s) {
        if (s.isEmpty()) {
            return 0;
        }
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException nfEx) {
            return -1;
        }
    }

    /**
     * The lines of characters as a terminal fills them, with the cursor and the current style.
     */
    private static final class Screen {
        /** what a cell shows: one character with its combining marks; "" for the right half of a wide character */
        private record Cell(String text, Style style) {
        }

        private static final Cell BLANK = new Cell(" ", Style.PLAIN);

        private final List<List<Cell>> rows = new ArrayList<>(List.of(new ArrayList<>()));
        /** the width of the terminal, 0 when unknown (a pipe): then lines never wrap */
        private final int cols;
        /** the height of the terminal, 0 when unknown: then a position counts from the first line */
        private final int height;
        private int row;
        private int column;
        private Style style = Style.PLAIN;
        /** whether the cursor was moved up or a line erased: blank lines at the end are then left-overs */
        private boolean redrawn;

        Screen(int cols, int height) {
            this.cols = Math.max(0, cols);
            this.height = Math.max(0, height);
        }

        /** the first line of the window that cursor positions count from */
        private int windowTop() {
            return height == 0 ? 0 : Math.max(0, rows.size() - height);
        }

        void put(int codePoint) {
            int width = SvgText.cellWidth(codePoint);
            if (cols > 0 && width > 0 && column + width > cols) {
                newLine();   // the terminal wraps a line that does not fit
            }
            List<Cell> row = rows.get(this.row);
            if (width == 0) {
                // a combining mark joins the character before it
                int last = Math.min(column, row.size()) - 1;
                while (last > 0 && row.get(last).text().isEmpty()) {
                    last--;
                }
                if (last >= 0) {
                    Cell before = row.get(last);
                    row.set(last, new Cell(before.text() + Character.toString(codePoint), before.style()));
                }
                return;
            }
            while (row.size() < column + width) {
                row.add(BLANK);
            }
            row.set(column, new Cell(Character.toString(codePoint), style));
            if (width == 2) {
                row.set(column + 1, new Cell("", style));   // the right half of a wide character
            }
            column += width;
        }

        void tab() {
            column = (column / 8 + 1) * 8; // the cells it passes stay as they are (blank when new)
        }

        void newLine() {
            down(1);
            column = 0;
        }

        private void down(int n) {
            row += n;
            while (rows.size() <= row) {
                rows.add(new ArrayList<>());
            }
        }

        /**
         * Cursor moves and erasing, the way progress lines redraw themselves (Gradle, npm, pip): up, down, forward,
         * back, to a column, to a position, erase in the line and in the display. The screen has no height yet: a
         * position counts from its first line.
         */
        void control(char fin, String params) {
            String[] p = params.split(";", -1);
            int n = Math.max(1, number(p[0]));
            int mode = number(p[0]);
            switch (fin) {
                case 'A' -> {
                    row = Math.max(windowTop(), row - n);
                    redrawn = true;
                }
                case 'B' -> down(n);
                case 'C' -> column = cols > 0 ? Math.min(cols - 1, column + n) : column + n;
                case 'D' -> column = Math.max(0, column - n);
                case 'G' -> column = n - 1;
                case 'H', 'f' -> {
                    row = windowTop();
                    down(Math.max(1, number(p[0])) - 1);
                    column = p.length > 1 ? Math.max(1, number(p[1])) - 1 : 0;
                    redrawn = true;
                }
                case 'K' -> {
                    erase(rows.get(row), mode);
                    redrawn = true;
                }
                case 'J' -> {
                    if (mode == 0) {
                        erase(rows.get(row), 0);
                        rows.subList(row + 1, rows.size()).forEach(List::clear);
                    } else if (mode == 1) {
                        rows.subList(windowTop(), row).forEach(List::clear);
                        erase(rows.get(row), 1);
                    } else {
                        rows.subList(windowTop(), rows.size()).forEach(List::clear);
                    }
                    redrawn = true;
                }
                default -> {
                    // other controls (scroll regions, modes, reports) change nothing that a picture shows
                }
            }
        }

        /** erase in a line: 0 from the cursor to the end, 1 from the start to the cursor, 2 all of it */
        private void erase(List<Cell> cells, int mode) {
            if (mode == 0) {
                if (column < cells.size()) {
                    cells.subList(column, cells.size()).clear();
                }
            } else if (mode == 1) {
                for (int i = 0; i <= column && i < cells.size(); i++) {
                    cells.set(i, BLANK);
                }
            } else {
                cells.clear();
            }
        }

        List<List<Span>> lines() {
            List<List<Cell>> all = rows;
            if (all.size() > 1 && all.getLast().isEmpty()) {
                all = all.subList(0, all.size() - 1); // the text ended with a line break
            }
            while (redrawn && all.size() > 1 && all.getLast().stream().allMatch(BLANK::equals)) {
                all = all.subList(0, all.size() - 1); // a progress area erased at the end
            }
            List<List<Span>> result = new ArrayList<>(all.size());
            for (List<Cell> row : all) {
                List<Span> spans = new ArrayList<>();
                StringBuilder sb = new StringBuilder();
                Style current = null;
                for (Cell cell : row) {
                    if (current != null && !cell.style().equals(current)) {
                        spans.add(new Span(sb.toString(), current));
                        sb.setLength(0);
                    }
                    current = cell.style();
                    sb.append(cell.text());
                }
                if (current != null) {
                    spans.add(new Span(sb.toString(), current));
                }
                result.add(List.copyOf(spans));
            }
            return List.copyOf(result);
        }
    }

    // -------------------------------------------- text ---------------------------------------------

    /**
     * @return the text without escape sequences, lines separated by {@code '\n'}, without a line break at the end
     */
    public String text() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) {
                sb.append('\n');
            }
            lines.get(i).forEach(span -> sb.append(span.text()));
        }
        return sb.toString();
    }

    /**
     * @return the last screen as text with ANSI escape sequences: the colors and attributes of each span as SGR
     *         sequences, reset at the end of each line; lines separated by {@code '\n'}, no line break at the end
     *         (what a terminal shows when it is printed: {@code th-tool replay --last})
     */
    public String ansiText() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) {
                sb.append('\n');
            }
            boolean styled = false;
            for (Span span : lines.get(i)) {
                String sgr = sgr(span.style());
                if (!sgr.isEmpty()) {
                    sb.append("\u001B[0;").append(sgr).append('m');
                    styled = true;
                } else if (styled) {
                    sb.append("\u001B[0m");
                    styled = false;
                }
                sb.append(span.text());
            }
            if (styled) {
                sb.append("\u001B[0m");
            }
        }
        return sb.toString();
    }

    /** the SGR parameters of a style ("" for plain) */
    private static String sgr(Style style) {
        List<String> p = new ArrayList<>();
        if (style.bold()) {
            p.add("1");
        }
        if (style.dim()) {
            p.add("2");
        }
        if (style.italic()) {
            p.add("3");
        }
        if (style.underline()) {
            p.add("4");
        }
        if (style.inverse()) {
            p.add("7");
        }
        if (style.strike()) {
            p.add("9");
        }
        if (style.overline()) {
            p.add("53");
        }
        color(p, style.foreground(), 30, 90, 38);
        color(p, style.background(), 40, 100, 48);
        return String.join(";", p);
    }

    private static void color(List<String> p, Color c, int base, int bright, int extended) {
        if (c == null) {
            return;
        }
        if (c.index() >= 0 && c.index() < 8) {
            p.add(String.valueOf(base + c.index()));
        } else if (c.index() >= 8 && c.index() < 16) {
            p.add(String.valueOf(bright + c.index() - 8));
        } else if (c.index() >= 16) {
            p.add(extended + ";5;" + c.index());
        } else {
            p.add(extended + ";2;" + (c.rgb() >> 16 & 0xFF) + ";" + (c.rgb() >> 8 & 0xFF) + ";" + (c.rgb() & 0xFF));
        }
    }

    // -------------------------------------------- colors -------------------------------------------

    /**
     * The colors and the attributes of a span, as CSS values or classes.
     */
    private record Look(String fg, String bg, List<String> classes) {
    }

    private Look look(Style style) {
        DumpTheme theme = shownTheme();
        boolean classes = theme.mode() == DumpTheme.Mode.CSS_CLASSES;
        List<String> names = new ArrayList<>();
        Color fgColor = style.inverse() ? style.background() : style.foreground();
        Color bgColor = style.inverse() ? style.foreground() : style.background();
        String fg = null;
        String bg = null;
        if (fgColor != null) {
            if (classes && fgColor.standard()) {
                names.add("cu-ansi-fg-" + fgColor.index());
            } else {
                fg = css(fgColor);
            }
        } else if (style.inverse()) {
            if (classes) {
                names.add("cu-ansi-fg-bg");
            } else {
                fg = theme.cssBackground();
            }
        }
        if (bgColor != null) {
            if (classes && bgColor.standard()) {
                names.add("cu-ansi-bg-" + bgColor.index());
            } else {
                bg = css(bgColor);
            }
        } else if (style.inverse()) {
            if (classes) {
                names.add("cu-ansi-bg-fg");
            } else {
                bg = theme.cssForeground();
            }
        }
        if (classes) {
            if (style.bold()) {
                names.add("cu-ansi-bold");
            }
            if (style.dim()) {
                names.add("cu-ansi-dim");
            }
            if (style.italic()) {
                names.add("cu-ansi-italic");
            }
            if (style.underline()) {
                names.add("cu-ansi-underline");
            }
            if (style.strike()) {
                names.add("cu-ansi-strike");
            }
            if (style.overline()) {
                names.add("cu-ansi-overline");
            }
        }
        return new Look(fg, bg, names);
    }

    private String css(Color color) {
        String hex = color.hex(palette());
        return shownTheme().mode() == DumpTheme.Mode.CSS_VARS && color.standard()
            ? "var(--cu-ansi-" + color.index() + "," + hex + ")" : hex;
    }

    static double luminance(String hex) {
        try {
            int rgb = Integer.parseInt(hex.substring(1), 16);
            return (0.2126 * (rgb >> 16 & 0xFF) + 0.7152 * (rgb >> 8 & 0xFF) + 0.0722 * (rgb & 0xFF)) / 255;
        } catch (RuntimeException rtEx) {
            return 1;
        }
    }

    /**
     * The style sheet of {@link DumpTheme.Mode#CSS_CLASSES}: the classes {@code cu-ansi-fg-0} ...
     * {@code cu-ansi-fg-15}, {@code cu-ansi-bg-0} ... {@code cu-ansi-bg-15}, {@code cu-ansi-bold}, {@code cu-ansi-dim},
     * {@code cu-ansi-italic}, {@code cu-ansi-underline}, {@code cu-ansi-strike}, {@code cu-ansi-overline} with the colors of this theme and
     * palette, for HTML and for SVG.
     *
     * @return CSS rules
     */
    public String styleSheet() {
        DumpTheme theme = shownTheme();
        StringBuilder sb = new StringBuilder();
        sb.append(".cu-ansi{background:").append(theme.background()).append(";color:").append(theme.foreground())
            .append(";fill:").append(theme.foreground()).append("}\n");
        for (int i = 0; i < 16; i++) {
            String hex = palette().colors().get(i);
            sb.append(".cu-ansi .cu-ansi-fg-").append(i).append("{color:").append(hex).append(";fill:").append(hex)
                .append("}\n");
            sb.append(".cu-ansi span.cu-ansi-bg-").append(i).append("{background:").append(hex).append("}\n");
            sb.append(".cu-ansi rect.cu-ansi-bg-").append(i).append("{fill:").append(hex).append("}\n");
        }
        sb.append(".cu-ansi .cu-ansi-fg-bg{color:").append(theme.background()).append(";fill:")
            .append(theme.background()).append("}\n");
        sb.append(".cu-ansi span.cu-ansi-bg-fg{background:").append(theme.foreground()).append("}\n");
        sb.append(".cu-ansi rect.cu-ansi-bg-fg{fill:").append(theme.foreground()).append("}\n");
        sb.append(".cu-ansi span.cu-ansi-bold{font-weight:bold}\n");
        sb.append(".cu-ansi g.cu-ansi-bold{stroke:currentColor;stroke-width:0.04em}\n");
        sb.append(".cu-ansi .cu-ansi-dim{opacity:0.6}\n");
        sb.append(".cu-ansi span.cu-ansi-italic{font-style:italic}\n");
        sb.append(".cu-ansi span.cu-ansi-underline{text-decoration:underline}\n");
        sb.append(".cu-ansi span.cu-ansi-strike{text-decoration:line-through}\n");
        sb.append(".cu-ansi span.cu-ansi-underline.cu-ansi-strike{text-decoration:underline line-through}\n");
        sb.append(".cu-ansi span.cu-ansi-overline{text-decoration:overline}\n");
        sb.append(".cu-ansi span.cu-ansi-overline.cu-ansi-underline{text-decoration:overline underline}\n");
        sb.append(".cu-ansi span.cu-ansi-overline.cu-ansi-strike{text-decoration:overline line-through}\n");
        sb.append(".cu-ansi span.cu-ansi-overline.cu-ansi-underline.cu-ansi-strike")
            .append("{text-decoration:overline underline line-through}\n");
        return sb.toString();
    }

    // -------------------------------------------- HTML ---------------------------------------------

    /**
     * @return the text as an HTML fragment: a {@code <pre class="cu-ansi">} element with styled spans
     */
    public String html() {
        DumpTheme theme = shownTheme();
        StringBuilder sb = new StringBuilder();
        sb.append("<pre class=\"cu-ansi cu-dump-theme-").append(theme.name()).append('"');
        if (theme.mode() != DumpTheme.Mode.CSS_CLASSES) {
            sb.append(" style=\"background:").append(theme.cssBackground())
                .append(";color:").append(theme.cssForeground())
                .append(";font-family:ui-monospace,SFMono-Regular,Menlo,Consolas,&quot;Liberation Mono&quot;,monospace")
                .append(";font-size:").append(options.fontSize()).append("px;padding:0.75em 1em;border-radius:6px\"");
        }
        sb.append('>');
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) {
                sb.append('\n');
            }
            for (Span span : lines.get(i)) {
                String text = CuDump.Markup.escape(span.text());
                Look look = look(span.style());
                StringBuilder css = new StringBuilder();
                if (look.fg() != null) {
                    css.append("color:").append(look.fg());
                }
                if (look.bg() != null) {
                    css.append(css.isEmpty() ? "" : ";").append("background:").append(look.bg());
                }
                Style style = span.style();
                if (theme.mode() != DumpTheme.Mode.CSS_CLASSES) {
                    if (style.bold()) {
                        css.append(css.isEmpty() ? "" : ";").append("font-weight:bold");
                    }
                    if (style.dim()) {
                        css.append(css.isEmpty() ? "" : ";").append("opacity:0.6");
                    }
                    if (style.italic()) {
                        css.append(css.isEmpty() ? "" : ";").append("font-style:italic");
                    }
                    if (style.underline() || style.strike() || style.overline()) {
                        List<String> lines = new ArrayList<>();
                        if (style.overline()) {
                            lines.add("overline");
                        }
                        if (style.underline()) {
                            lines.add("underline");
                        }
                        if (style.strike()) {
                            lines.add("line-through");
                        }
                        css.append(css.isEmpty() ? "" : ";").append("text-decoration:").append(String.join(" ", lines));
                    }
                }
                StringBuilder attrs = new StringBuilder();
                if (!look.classes().isEmpty()) {
                    attrs.append(" class=\"").append(String.join(" ", look.classes())).append('"');
                }
                if (!css.isEmpty()) {
                    attrs.append(" style=\"").append(css).append('"');
                }
                sb.append(attrs.isEmpty() ? text : "<span" + attrs + ">" + text + "</span>");
            }
        }
        return sb.append("</pre>").toString();
    }

    /**
     * @param title the title of the page
     * @return a complete HTML page that shows the text (with the {@link #styleSheet()} in
     * {@link DumpTheme.Mode#CSS_CLASSES})
     */
    public String htmlPage(String title) {
        String style = shownTheme().mode() == DumpTheme.Mode.CSS_CLASSES
            ? "  <style>\n" + styleSheet() + "  </style>\n" : "";
        return """
            <!DOCTYPE html>
            <html lang="en">
            <head>
              <meta charset="utf-8">
              <meta name="viewport" content="width=device-width, initial-scale=1">
              <title>%s</title>
            %s</head>
            <body>
            %s
            </body>
            </html>
            """.formatted(CuDump.Markup.escape(title), style, html());
    }

    // --------------------------------------------- SVG ---------------------------------------------

    /**
     * @return the text as a standalone SVG picture (with a caption if {@link #terminal} was set, in the window of a terminal with {@link #skin}): the letters are
     * paths (LM Mono 10), so it needs no font and looks the same in every browser and viewer; each letter is drawn
     * once and reused ({@link SvgText.MonoGlyphs}), so long output stays small; bold letters get an outline, italic
     * ones a slant
     */
    public String svg() {
        DumpTheme theme = shownTheme();
        int fontSize = options.fontSize();
        TerminalSvg frame = frame();
        StringBuilder head = frame.open("terminal output", text());
        SvgText.MonoGlyphs glyphs = new SvgText.MonoGlyphs(fontSize);
        StringBuilder sb = new StringBuilder();
        sb.append("<g class=\"cu-ansi\" style=\"fill:").append(theme.cssForeground()).append("\">\n");
        if (steps != null) {
            return animatedSvg(head, sb, frame, glyphs);
        }
        return stillSvg(head, sb, frame, glyphs, lines);
    }

    /** the picture of one screen, in the frame given */
    private String stillSvg(StringBuilder head, StringBuilder sb, TerminalSvg frame, SvgText.MonoGlyphs glyphs,
                            List<List<Span>> screen) {
        for (int i = 0; i < screen.size(); i++) {
            appendLine(sb, screen.get(i), frame.baseline(i), frame, glyphs);
            sb.append('\n');
        }
        String defs = glyphs.defs();
        return SvgScope.svgScope(head.append(defs).append(defs.isEmpty() ? "" : "\n").append(sb).append("</g>\n</svg>\n")
            .toString());
    }

    /** the frame of the picture: as wide as the longest line of any step, as high as the most lines of any step */
    private TerminalSvg frame() {
        DumpTheme theme = shownTheme();
        int columns = (steps == null ? Stream.of(lines) : steps.stream().map(Step::lines))
            .flatMap(List::stream).mapToInt(line -> line.stream().mapToInt(Span::length).sum()).max().orElse(0);
        return new TerminalSvg(theme, options.fontSize(), options.terminalTitle(), columns,
            steps == null ? lines.size() : steps.stream().mapToInt(step -> step.lines().size()).max().orElse(0),
            options.skin(), luminance(options.theme().background()) < 0.5);
    }

    /** the still picture of one screen in the frame of the whole recording */
    private String screenSvg(List<List<Span>> screen) {
        TerminalSvg frame = frame();
        StringBuilder head = frame.open("terminal output", text());
        StringBuilder sb = new StringBuilder();
        sb.append("<g class=\"cu-ansi\" style=\"fill:").append(shownTheme().cssForeground()).append("\">\n");
        return stillSvg(head, sb, frame, new SvgText.MonoGlyphs(options.fontSize()), screen);
    }

    // --------------------------------------------- GIF ---------------------------------------------

    /** how long the poster frame (the last screen) is shown before the playback, in seconds */
    static final double POSTER = 1.5;

    /**
     * @return {@link #gif(double, boolean) gif(1, true)}
     */
    public byte[] gif() {
        return gif(1, true);
    }

    /**
     * An animated GIF of the playback (pure Java: {@link CuGif}), for places that show no SVG: mail, chats, slides.
     * Frame by frame as {@link #svg()} plays it: each step for its time; it plays once and stops on the last screen,
     * like the command it shows. A still text gives a GIF of one frame.
     *
     * @param scale  pixels per SVG unit (1: the size of the SVG; 2: sharp on high density screens, four times
     *               the pixels)
     * @param poster whether the first frame is the last screen, for {@link #POSTER} seconds: a mail program that
     *               shows the first frame only (Outlook on the desktop) shows the result, not an empty window
     * @return the GIF file
     */
    public byte[] gif(double scale, boolean poster) {
        if (!(scale > 0) || scale > 4) {
            throw new IllegalArgumentException("gif: the scale must be more than 0 and at most 4, not " + scale);
        }
        List<CuGif.Frame> frames = new ArrayList<>();
        int width = 0;
        int height = 0;
        List<Step> shown = steps == null ? List.of(new Step(0, lines)) : steps;
        if (poster && steps != null) {
            org.krmdemo.core.plot.SvgRaster.Image last = org.krmdemo.core.plot.SvgRaster.rasterize(
                screenSvg(shown.getLast().lines()), scale, org.krmdemo.core.plot.SvgRaster.Background.TRANSPARENT);
            frames.add(new CuGif.Frame(last.argb(), POSTER));
        }
        for (int i = 0; i < shown.size(); i++) {
            org.krmdemo.core.plot.SvgRaster.Image image = org.krmdemo.core.plot.SvgRaster.rasterize(
                screenSvg(shown.get(i).lines()), scale, org.krmdemo.core.plot.SvgRaster.Background.TRANSPARENT);
            width = image.width();
            height = image.height();
            // the last frame stays: without a loop its time only ends the playback; with one it is held a while
            double seconds = i + 1 < shown.size() ? shown.get(i + 1).time() - shown.get(i).time()
                : options.loop() ? HOLD : STEP;
            frames.add(new CuGif.Frame(image.argb(), seconds));
        }
        // the edges of the rounded corners are drawn on the border of the window (or on its background)
        String[] window = options.skin() == null ? null
            : options.skin().colors(luminance(options.theme().background()) < 0.5);
        String matte = window != null ? window[3] : shownTheme().background();
        int rgb;
        try {
            rgb = matte.matches("#[0-9a-fA-F]{6}") ? Integer.parseInt(matte.substring(1), 16) : 0xFFFFFF;
        } catch (NumberFormatException ex) {
            rgb = 0xFFFFFF;
        }
        return CuGif.encode(width, height, frames, rgb, options.loop());
    }

    /** draws one line of spans at the baseline y */
    private void appendLine(StringBuilder sb, List<Span> line, double y, TerminalSvg frame,
                            SvgText.MonoGlyphs glyphs) {
        DumpTheme theme = shownTheme();
        int fontSize = options.fontSize();
        boolean classes = theme.mode() == DumpTheme.Mode.CSS_CLASSES;
        int column = 0;
        boolean afterRoot = false;                           // the span before ends with a √ that this one follows
        for (Span span : line) {
            Style style = span.style();
            Look look = look(style);
            double x = frame.x(column);
            double w = span.length() * frame.charWidth();
            List<String> bgClasses = look.classes().stream().filter(c -> c.startsWith("cu-ansi-bg-")).toList();
            if (look.bg() != null || !bgClasses.isEmpty()) {
                // neighbouring backgrounds share their edges exactly, without seams between them
                double left = Math.round(x * 10) / 10.0;
                double right = Math.round((x + w) * 10) / 10.0;
                sb.append(String.format(Locale.ROOT,
                    "<rect x=\"%.1f\" y=\"%.1f\" width=\"%.1f\" height=\"%.1f\" shape-rendering=\"crispEdges\"",
                    left, y - fontSize * 0.95, right - left, frame.lineHeight()));
                sb.append(look.bg() != null ? " style=\"fill:" + look.bg() + "\""
                    : " class=\"" + String.join(" ", bgClasses) + "\"").append("/>");
            }
            List<String> textClasses = look.classes().stream().filter(c -> !c.startsWith("cu-ansi-bg-")).toList();
            String fill = look.fg() != null ? look.fg() : theme.cssForeground();
            StringBuilder attrs = new StringBuilder();
            if (!textClasses.isEmpty()) {
                attrs.append("class=\"").append(String.join(" ", textClasses)).append("\" ");
            }
            StringBuilder css = new StringBuilder();
            if (look.fg() != null) {
                css.append("fill:").append(look.fg());
            }
            if (!classes && style.bold()) {
                css.append(css.isEmpty() ? "" : ";").append("stroke:").append(fill)
                    .append(String.format(Locale.ROOT, ";stroke-width:%.2f", fontSize * 0.04));
            }
            if (!css.isEmpty()) {
                attrs.append("style=\"").append(css).append("\" ");
            }
            if (!classes && style.dim()) {
                attrs.append("opacity=\"0.6\" ");
            }
            if (style.italic()) {
                attrs.append(String.format(Locale.ROOT, "transform=\"matrix(1 0 -0.2 1 %.2f 0)\" ", 0.2 * y));
            }
            sb.append(glyphs.text(span.text(), x, y, attrs.toString().strip()));
            if (style.underline()) {
                sb.append(line(x, y + fontSize * 0.15, w, fontSize, look, textClasses, classes));
            }
            if (style.strike()) {
                sb.append(line(x, y - fontSize * 0.3, w, fontSize, look, textClasses, classes));
            }
            if (style.overline() && afterRoot) {             // the bar of a root: one sign with the √ before it
                sb.append(rootBar(frame.x(column - 1), x + w, y, fontSize, look, textClasses, classes));
            } else if (style.overline()) {                   // at the top of the cell, like the underline at its bottom
                sb.append(line(x, y - fontSize * 0.9, w, fontSize, look, textClasses, classes));
            }
            column += span.length();
            afterRoot = span.text().endsWith("\u221A");
        }
    }

    /**
     * The bar of a root right after its √ (LaTeX.ansi(): {@code √ESC[53m…ESC[55m}), drawn as one sign with it: the
     * rising stroke of the √ (DejaVu Sans Mono: its top edge from 0.441 to 0.504 em at 0.722 em over the baseline)
     * goes on up to the bar, and the bar lies over the cells of the radicand at 0.784 to 0.840 em, clear of digits
     * (0.729 em) and of tall letters (0.760 em). A terminal draws SGR 53 at the top of each cell, apart from the √;
     * this picture is our own drawing (#280).
     *
     * @param rootX the left edge of the cell of the √
     * @param end   the right edge of the radicand
     */
    private static String rootBar(double rootX, double end, double y, int fontSize, Look look, List<String> textClasses,
                                  boolean classes) {
        String paint = look.fg() != null ? " style=\"fill:" + look.fg() + "\""
            : classes && !textClasses.isEmpty() ? " class=\"" + String.join(" ", textClasses) + "\"" : "";
        double em = fontSize / 1000.0;
        double tip = y - 722 * em;                          // the top of the √
        double top = y - 840 * em;                          // the top of the bar
        double bottom = y - 784 * em;
        double slope = (441 - 242) / (722.0 - 96);         // dx per dy of the rising stroke of the √
        double x0 = rootX + 441 * em;                       // the top edge of the √: from x0 to x1
        double x1 = rootX + 504 * em;
        double rise = 118 * em;                             // from the tip of the √ to the top of the bar
        return String.format(Locale.ROOT, "<path d=\"M%.2f %.2f L%.2f %.2f L%.2f %.2f L%.2f %.2f L%.2f %.2f L%.2f %.2f Z\"%s/>",
            x0, tip, x0 + rise * slope, top, end, top, end, bottom, x1 + (rise - 56 * em) * slope, bottom, x1, tip, paint);
    }

    private static String line(double x, double y, double w, int fontSize, Look look, List<String> textClasses,
                               boolean classes) {
        String paint = look.fg() != null ? " style=\"fill:" + look.fg() + "\""
            : classes && !textClasses.isEmpty() ? " class=\"" + String.join(" ", textClasses) + "\"" : "";
        return String.format(Locale.ROOT, "<rect x=\"%.1f\" y=\"%.1f\" width=\"%.1f\" height=\"%.2f\"%s/>",
            x, y, w, fontSize * 0.07, paint);
    }

    /**
     * @return the {@link #svg()} as a {@code data:} URI, for {@code <img src="...">}
     */
    public String svgDataUri() {
        return "data:image/svg+xml;base64," +
            Base64.getEncoder().encodeToString(svg().getBytes(StandardCharsets.UTF_8));
    }

    // ------------------------------------------- playback -------------------------------------------

    /** steps closer than this (in seconds) are shown as one, so that typing does not give a frame per key */
    static final double STEP = 0.05;

    /** with {@link #loop(boolean)}: how long the last screen stays before the playback starts again, in seconds */
    static final double HOLD = 3;

    /** the longest recording, in steps, that is drawn: a longer one would give a picture too big for a page */
    static final int MAX_STEPS = 2000;

    /**
     * A terminal recording of <a href="https://docs.asciinema.org/manual/asciicast/v2/">asciinema</a> (asciicast
     * version 2 or 3: {@code asciinema rec demo.cast}), to be played back as an animated SVG. Only the output
     * ({@code "o"} events) is used; pauses longer than {@code idle_time_limit} of the header (2 seconds when there is
     * none) are shortened to it. A recording of {@code th-tool record} keeps its window ({@code env.TH_TOOL_SKIN}, with the
     * {@code title}) and its theme ({@code env.TH_TOOL_THEME}: {@code light} or {@code dark}).
     *
     * @param asciicast the content of a {@code .cast} file: a JSON header, then one JSON array per event
     * @return the recording: {@link #svg()} plays it back, {@link #text()} and {@link #html()} show its last screen
     * @throws IllegalArgumentException when it is not an asciicast of version 2 or 3
     */
    public static CuAnsi cast(String asciicast) {
        return cast(asciicast, 0);
    }

    /**
     * @param asciicast the content of a {@code .cast} file, as {@link #cast(String)}
     * @param idleLimit pauses longer than this many seconds are shortened to it; 0 - the {@code idle_time_limit} of
     *                  the header (2 seconds when there is none)
     * @return the recording; its {@code "m"} events are its {@link #marks()}
     * @throws IllegalArgumentException when it is not an asciicast of version 2 or 3, or the limit is negative
     */
    public static CuAnsi cast(String asciicast, double idleLimit) {
        Objects.requireNonNull(asciicast, "asciicast");
        if (!(idleLimit >= 0)) {
            throw new IllegalArgumentException("the idle limit must be 0 (that of the recording) or more, not " + idleLimit);
        }
        ObjectMapper mapper = new JsonMapper();
        List<String> rows = asciicast.lines().filter(line -> !line.isBlank()).toList();
        if (rows.isEmpty() || !isCast(asciicast)) {
            throw new IllegalArgumentException("not an asciicast: the first line must be a JSON object with "
                + "\"version\": 2 or 3 (asciinema rec demo.cast)");
        }
        JsonNode header = read(mapper, rows.getFirst(), 1);
        int version = header.path("version").asInt();
        double idle = idleLimit > 0 ? idleLimit
            : header.path("idle_time_limit").isNumber() ? header.path("idle_time_limit").asDouble() : 2;
        TerminalSkin skin = TerminalSkin.byId(header.path("env").path("TH_TOOL_SKIN").asString("")).orElse(null);
        String title = header.path("title").isString() ? header.path("title").asString() : null;
        boolean dark = "dark".equals(header.path("env").path("TH_TOOL_THEME").asString(""));
        List<Double> at = new ArrayList<>();
        List<String> chunks = new ArrayList<>();
        List<Mark> marks = new ArrayList<>();
        double time = 0;
        double last = 0;
        double start = -1;   // the first output: the movie starts there, nothing is shown before it
        for (int i = 1; i < rows.size(); i++) {
            JsonNode event = read(mapper, rows.get(i), i + 1);
            if (!event.isArray() || event.size() < 3 || !event.get(0).isNumber()) {
                throw new IllegalArgumentException("asciicast, line " + (i + 1) + ": an event is [time, code, data], not "
                    + rows.get(i));
            }
            // version 2 gives the time since the start, version 3 the time since the previous event
            double gap = version == 3 ? event.get(0).asDouble() : event.get(0).asDouble() - last;
            last = event.get(0).asDouble();
            time += Math.max(0, Math.min(gap, idle));
            if ("o".equals(event.get(1).asString())) {
                if (start < 0) {
                    start = time;
                }
                at.add(time - start);
                chunks.add(event.get(2).asString());
            } else if ("m".equals(event.get(1).asString())) {
                marks.add(new Mark(Math.round(Math.max(0, time - Math.max(start, 0)) / STEP) * STEP, event.get(2).asString()));
            }
        }
        // asciinema knew the terminal: its lines wrap at the width, positions count in the window of the height; a
        // recording of th-tool record read a pipe, whose writer knew no width (its lines stay as long as they were)
        boolean pipe = header.path("env").has("TH_TOOL_SKIN");
        CuAnsi played = played(at, chunks, pipe ? 0 : header.path("width").asInt(0),
            pipe ? 0 : header.path("height").asInt(0));
        played = new CuAnsi(played.lines, played.steps, played.options.withMarks(List.copyOf(marks)));
        if (dark) {
            played = played.theme(DumpTheme.DARK);
        }
        if (skin != null) {
            played = played.skin(skin);   // a recording of th-tool record keeps its window, its theme and its title
            if (title != null) {
                played = played.terminal(title);
            }
        }
        return played;
    }

    /**
     * @param text any text
     * @return whether it looks like an asciinema recording (its first line a JSON object with a {@code version})
     */
    public static boolean isCast(String text) {
        String first = text.strip().lines().findFirst().orElse("");
        return first.startsWith("{") && first.matches("\\{.*\"version\"\\s*:\\s*[23]\\b.*\\}");
    }

    private static JsonNode read(ObjectMapper mapper, String row, int lineNo) {
        try {
            return mapper.readTree(row);
        } catch (JacksonException ex) {
            throw new IllegalArgumentException("asciicast, line " + lineNo + ": not JSON: " + row, ex);
        }
    }

    /**
     * @param secondsPerLine the time between two lines
     * @return the same text, whose {@link #svg()} shows its lines one after another, like a command that prints
     *         them; it plays once and stops on the whole text
     */
    public CuAnsi typed(double secondsPerLine) {
        if (!(secondsPerLine > 0) || secondsPerLine > 60) {
            throw new IllegalArgumentException("typed: the time per line must be more than 0 and at most 60 seconds, not "
                + secondsPerLine);
        }
        if (lines.stream().allMatch(List::isEmpty)) {
            return still();   // nothing to play
        }
        List<Step> typed = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            typed.add(new Step(i * secondsPerLine, List.copyOf(lines.subList(0, i + 1))));
        }
        // the markers belong to the real timing: line by line has none
        return new CuAnsi(lines, typed.isEmpty() ? null : typed, options.withMarks(List.of()));
    }

    /**
     * By default a playback runs once and stops on its last screen, as the command it shows ended there. A loop
     * starts it again after the last screen (held {@link #HOLD} seconds), forever: rarely wanted, a movie without
     * an end, but it may suit a page that shows a recording in a corner.
     *
     * @param loop whether the animated SVG, the GIF and the player start again after the last screen
     * @return the same text, with that playback
     */
    public CuAnsi loop(boolean loop) {
        return loop == options.loop() ? this : new CuAnsi(lines, steps, options.withLoop(loop));
    }

    /** @return whether the playback starts again after the last screen ({@link #loop(boolean)}) */
    public boolean loops() {
        return options.loop();
    }

    /**
     * @param factor how much faster the playback is: 2 - twice as fast, 0.5 - half as fast
     * @return the same recording, its steps and markers that much closer together (a still text stays as it is)
     */
    public CuAnsi speed(double factor) {
        if (!(factor >= 0.1) || factor > 100) {
            throw new IllegalArgumentException("speed: the factor must be from 0.1 to 100, not " + factor);
        }
        if (steps == null || factor == 1) {
            return this;
        }
        List<Step> faster = steps.stream().map(step -> new Step(step.time() / factor, step.lines())).toList();
        List<Mark> marks = options.marks().stream().map(m -> new Mark(m.time() / factor, m.label())).toList();
        return new CuAnsi(lines, faster, options.withMarks(marks));
    }

    /**
     * @return the same text without its timing: {@link #svg()} draws the last screen only
     */
    public CuAnsi still() {
        return new CuAnsi(lines, null, options);
    }

    /**
     * @return whether {@link #svg()} is animated (a recording, or {@link #typed(double)})
     */
    public boolean animated() {
        return steps != null;
    }

    /**
     * @return the times (seconds from the start) when the screen changes: the start of each step of the playback;
     *         empty for a still text
     */
    public List<Double> stepTimes() {
        return steps == null ? List.of() : steps.stream().map(Step::time).toList();
    }

    /**
     * @return how long the playback lasts in seconds: from the first screen to the last one, which then stays (nothing
     *         is played after it); 0 for a still text
     */
    public double duration() {
        return steps == null ? 0 : Math.max(steps.getLast().time(), STEP) + (options.loop() ? HOLD : 0);
    }

    /** the screens after each chunk of output, steps closer than {@link #STEP} merged into one */
    private static CuAnsi played(List<Double> at, List<String> chunks, int cols, int height) {
        StringBuilder all = new StringBuilder();
        List<Step> steps = new ArrayList<>();
        for (int i = 0; i < chunks.size(); i++) {
            all.append(chunks.get(i));
            boolean merged = i + 1 < chunks.size() && at.get(i + 1) - at.get(i) < STEP;
            if (!merged) {
                List<List<Span>> screen = parse(all.toString(), cols, height);
                double t = Math.round(at.get(i) / STEP) * STEP;
                if (!steps.isEmpty() && steps.getLast().lines().equals(screen)) {
                    continue;
                }
                if (!steps.isEmpty() && t <= steps.getLast().time()) {
                    steps.removeLast();
                }
                steps.add(new Step(t, screen));
            }
        }
        if (steps.size() > MAX_STEPS) {
            throw new IllegalArgumentException("the recording has " + steps.size() + " changes of the screen; "
                + MAX_STEPS + " at most are drawn (record a shorter one, or with fewer updates of a progress bar)");
        }
        List<List<Span>> last = steps.isEmpty() ? List.of() : steps.getLast().lines();
        return new CuAnsi(last, steps.isEmpty() ? null : steps, Options.DEFAULT);
    }

    /**
     * Each version of each line is drawn once, as a {@code <g>} that CSS {@code @keyframes} show from the time it
     * appears to the time it is replaced; the playback runs once and stops on the last screen. Where CSS animations do not run (a PNG, a viewer
     * without them) and with {@code prefers-reduced-motion: reduce}, the last screen stands still.
     */
    private String animatedSvg(StringBuilder head, StringBuilder sb, TerminalSvg frame, SvgText.MonoGlyphs glyphs) {
        double total = duration();
        Map<String, String> keyframes = new LinkedHashMap<>();
        StringBuilder css = new StringBuilder();
        int rows = steps.stream().mapToInt(step -> step.lines().size()).max().orElse(0);
        for (int row = 0; row < rows; row++) {
            List<Span> shown = null;
            double from = 0;
            for (int k = 0; k <= steps.size(); k++) {
                List<Span> now = k == steps.size() ? null
                    : row < steps.get(k).lines().size() ? steps.get(k).lines().get(row) : null;
                double t = k == steps.size() ? total : steps.get(k).time();
                if (k < steps.size() && Objects.equals(now, shown)) {
                    continue;
                }
                if (shown != null && !shown.isEmpty()) {
                    boolean last = k == steps.size();
                    String name = keyframes.computeIfAbsent(percent(from, total) + "-" + (last ? "" : percent(t, total)),
                        key -> "cu-k" + keyframes.size());
                    sb.append("<g class=\"").append(name).append(last ? "" : " cu-z").append("\">");
                    appendLine(sb, shown, frame.baseline(row), frame, glyphs);
                    sb.append("</g>\n");
                }
                shown = now;
                from = t;
            }
        }
        css.append("<style>.cu-z{opacity:0}");
        for (Map.Entry<String, String> kf : keyframes.entrySet()) {
            String[] range = kf.getKey().split("-", -1);
            css.append('.').append(kf.getValue()).append("{animation:").append(kf.getValue()).append(' ')
                .append(String.format(Locale.ROOT, "%.2f", total)).append(options.loop() ? "s step-end infinite}" : "s step-end 1 forwards}");
            css.append("@keyframes ").append(kf.getValue()).append('{')
                .append(range[0].equals("0.00") ? "" : "0%{opacity:0}").append(range[0]).append("%{opacity:1}");
            if (!range[1].isEmpty()) {
                css.append(range[1]).append("%{opacity:0}");
            }
            css.append("100%{opacity:").append(range[1].isEmpty() ? 1 : 0).append("}}");
        }
        css.append("@media (prefers-reduced-motion: reduce){.cu-ansi g{animation:none}}</style>\n");
        String defs = glyphs.defs();
        // for a player (htmlPlayer): when the screen changes, and how long one playback lasts
        head.insert(head.indexOf("<svg ") + 5, "data-steps=\"" + String.join(" ", stepTimes().stream()
            .map(t -> String.format(Locale.ROOT, "%.2f", t)).toList()) + "\" data-duration=\""
            + String.format(Locale.ROOT, "%.2f", total) + "\" " + (options.loop() ? "data-loop=\"true\" " : ""));
        return SvgScope.svgScope(head.append(css).append(defs).append(defs.isEmpty() ? "" : "\n").append(sb)
            .append("</g>\n</svg>\n").toString());
    }

    private static String percent(double t, double total) {
        return String.format(Locale.ROOT, "%.2f", 100 * t / total);
    }

    /**
     * One HTML page that plays the recording back with controls: the animated {@link #svg()} inline, and a few lines
     * of script that pause it, seek, change the speed, and step through it line by line (the moments when the screen
     * changes) instead of in real time. Keys: space (play/pause), {@code .} and {@code ,} (next and previous step),
     * {@code >} and {@code <} (faster, slower), {@code 0}...{@code 9} (jump to 0%...90%), {@code l} (real time or
     * line by line); {@code page.html#t=4.5} opens it paused at 4.5 seconds. No other file and no network: it works from {@code file://} and as an attachment. Without
     * scripts the recording plays on its own; with {@code prefers-reduced-motion} it shows the last screen.
     *
     * @param title the title of the page
     * @return the page; for a still text, the {@link #htmlPage(String)}
     */
    public String htmlPlayer(String title) {
        if (!animated()) {
            return htmlPage(title);
        }
        return AnsiPlayer.page(title, svg(), luminance(shownTheme().background()) < 0.5, marks());
    }

    // -------------------------------------------- files --------------------------------------------

    /**
     * Saves the text in the format that the file extension asks for:
     * {@code .svg} - {@link #svg()}, {@code .html}/{@code .htm} - {@link #htmlPage(String)} (a recording:
     * {@link #htmlPlayer(String)}),
     * anything else - {@link #text()}. Missing parent directories are created.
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
            content = animated() ? htmlPlayer(file.getFileName().toString()) : htmlPage(file.getFileName().toString());
        } else {
            content = text() + "\n";
        }
        try {
            Files.createDirectories(file.toAbsolutePath().getParent());
            return Files.writeString(file, content, StandardCharsets.UTF_8);
        } catch (IOException ioEx) {
            throw new UncheckedIOException("could not save the ANSI text into '" + file + "'", ioEx);
        }
    }

    @Override
    public String toString() {
        return text();
    }
}
