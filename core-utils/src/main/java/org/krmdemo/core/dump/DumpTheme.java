package org.krmdemo.core.dump;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/**
 * Colors of a dump: one color per {@link DumpToken.Kind}, plus the background and the default text color.
 * <p>
 * How the colors get into HTML and SVG is decided by the {@link Mode}:
 * <ul>
 *   <li>{@link Mode#INLINE} - the hex colors themselves ({@code style="color:#000080"});</li>
 *   <li>{@link Mode#CSS_VARS} - CSS variables with the hex colors as fallbacks
 *       ({@code style="color:var(--cu-dump-key,#000080)"}), so that a page can restyle the dump
 *       (for example for its dark skin) and the same file still looks right where the variables are unknown;</li>
 *   <li>{@link Mode#CSS_CLASSES} - only class names ({@code class="cu-dump-key"}), styled by the page.</li>
 * </ul>
 * In ANSI text every kind gets the nearest of the 16 standard terminal colors.
 *
 * @param name        a short name used in CSS class names ({@code cu-dump-<name>})
 * @param background  background color, {@code #rrggbb}
 * @param foreground  default text color, {@code #rrggbb}
 * @param colors      color of each kind of token, {@code #rrggbb}; kinds without a color use the foreground
 * @param ansi        ANSI SGR code of each kind of token (like {@code "34"} for blue); kinds without one stay plain
 * @param mode        how colors are written into HTML and SVG
 * @param marks       how the two marks of a token look: {@link MarkStyle#NONE} for no marks
 * <p>Source: {@cu.src} &middot; tests: {@cu.tested}</p>
 */
public record DumpTheme(
    String name,
    String background,
    String foreground,
    Map<DumpToken.Kind, String> colors,
    Map<DumpToken.Kind, String> ansi,
    Mode mode,
    MarkStyle marks
) {
    /**
     * How the marks of a {@link DumpToken} look: a read-only part in its own color and italic, a highlighted part on
     * a background (a marker pen), in HTML, SVG and ANSI. A {@code null} value leaves that mark invisible.
     *
     * @param readOnlyColor       text color of a read-only part, {@code #rrggbb}
     * @param readOnlyAnsi        ANSI SGR codes of a read-only part, like {@code "3;33"} (italic yellow)
     * @param highlightBackground background of a highlighted part, {@code #rrggbb}
     * @param highlightAnsi       ANSI SGR codes added to a highlighted part, like {@code "43"} (yellow background)
     */
    public record MarkStyle(String readOnlyColor, String readOnlyAnsi, String highlightBackground, String highlightAnsi) {
        /** marks are not shown */
        public static final MarkStyle NONE = new MarkStyle(null, null, null, null);
        /** amber italic for read-only, a light yellow marker for highlights */
        public static final MarkStyle LIGHT = new MarkStyle("#9a6700", "3;33", "#fff3a3", "43");
        /** amber italic for read-only, a dark yellow marker for highlights */
        public static final MarkStyle DARK = new MarkStyle("#d29922", "3;93", "#5a4a00", "43");
    }

    /**
     * How a theme puts its colors into HTML and SVG.
     */
    public enum Mode {
        /** hex colors right in the markup */
        INLINE,
        /** CSS variables {@code --cu-dump-<kind>} with the hex colors as fallbacks */
        CSS_VARS,
        /** CSS classes {@code cu-dump-<kind>} only */
        CSS_CLASSES
    }

    /**
     * @param name        a short name used in CSS class names
     * @param background  background color
     * @param foreground  default text color
     * @param colors      color of each kind of token
     * @param ansi        ANSI SGR code of each kind of token
     * @param mode        how colors are written into HTML and SVG
     */
    public DumpTheme {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(background, "background");
        Objects.requireNonNull(foreground, "foreground");
        colors = Map.copyOf(colors);
        ansi = Map.copyOf(ansi);
        Objects.requireNonNull(mode, "mode");
        Objects.requireNonNull(marks, "marks");
    }

    /**
     * A theme with the marks of {@link MarkStyle#LIGHT}.
     *
     * @param name        a short name used in CSS class names
     * @param background  background color
     * @param foreground  default text color
     * @param colors      color of each kind of token
     * @param ansi        ANSI SGR code of each kind of token
     * @param mode        how colors are written into HTML and SVG
     */
    public DumpTheme(String name, String background, String foreground,
                     Map<DumpToken.Kind, String> colors, Map<DumpToken.Kind, String> ansi, Mode mode) {
        this(name, background, foreground, colors, ansi, mode, MarkStyle.LIGHT);
    }

    /** dark blue keys, green strings, blue numbers, purple keywords, grey punctuation on white */
    public static final DumpTheme LIGHT = new DumpTheme("light", "#ffffff", "#1f2328",
        kinds("#808080", "#000080", "#008000", "#1750eb", "#800080", "#800080"),
        kinds("90", "34", "32", "36", "35", "35"),
        Mode.INLINE, MarkStyle.LIGHT);

    /** the look of a dark terminal (GitHub dark colors) */
    public static final DumpTheme DARK = new DumpTheme("dark", "#0d1117", "#e6edf3",
        kinds("#8b949e", "#79c0ff", "#a5d6ff", "#ffa657", "#ff7b72", "#d2a8ff"),
        kinds("90", "94", "96", "93", "91", "95"),
        Mode.INLINE, MarkStyle.DARK);

    /** no colors at all */
    public static final DumpTheme PLAIN = new DumpTheme("plain", "#ffffff", "#000000",
        Map.of(), Map.of(), Mode.INLINE, MarkStyle.NONE);

    /**
     * @param mode how colors are written into HTML and SVG
     * @return the same colors with another {@link Mode}
     */
    public DumpTheme withMode(Mode mode) {
        return new DumpTheme(name, background, foreground, colors, ansi, mode, marks);
    }

    /**
     * @param marks how the marks look
     * @return the same colors with other marks ({@link MarkStyle#NONE} hides them)
     */
    public DumpTheme withMarks(MarkStyle marks) {
        return new DumpTheme(name, background, foreground, colors, ansi, mode, marks);
    }

    /**
     * @param token a token
     * @return the ANSI SGR codes of that token with its marks, or {@code null} for plain text
     */
    String ansiCodes(DumpToken token) {
        if (token.kind() == DumpToken.Kind.SPACE) {
            return null;
        }
        String code = token.readOnly() && marks.readOnlyAnsi() != null ? marks.readOnlyAnsi() : ansi.get(token.kind());
        if (token.highlighted() && marks.highlightAnsi() != null) {
            code = code == null ? marks.highlightAnsi() : code + ";" + marks.highlightAnsi();
        }
        return code;
    }

    /**
     * @param token a token
     * @return the CSS declarations of that token with its marks (without the background), or "" for plain text
     */
    String cssStyle(DumpToken token) {
        StringBuilder css = new StringBuilder();
        if (token.readOnly() && marks.readOnlyColor() != null) {
            css.append("color:").append(mode == Mode.CSS_VARS
                ? "var(--cu-dump-read-only," + marks.readOnlyColor() + ")" : marks.readOnlyColor())
                .append(";font-style:italic");
        } else if (colored(token.kind())) {
            css.append("color:").append(cssColor(token.kind()));
        }
        return css.toString();
    }

    /**
     * @param token a token
     * @return the CSS value of the background of a highlighted token, or {@code null}
     */
    String cssHighlight(DumpToken token) {
        if (!token.highlighted() || marks.highlightBackground() == null || token.kind() == DumpToken.Kind.SPACE) {
            return null;
        }
        return mode == Mode.CSS_VARS
            ? "var(--cu-dump-highlight," + marks.highlightBackground() + ")" : marks.highlightBackground();
    }

    /**
     * @param token a token
     * @return the CSS classes of that token with its marks ({@link Mode#CSS_CLASSES}), or "" for plain text
     */
    String cssClasses(DumpToken token) {
        StringBuilder classes = new StringBuilder(colored(token.kind()) ? cssClass(token.kind()) : "");
        if (token.readOnly() && token.kind() != DumpToken.Kind.SPACE) {
            classes.append(classes.isEmpty() ? "" : " ").append("cu-dump-read-only");
        }
        if (token.highlighted() && token.kind() != DumpToken.Kind.SPACE) {
            classes.append(classes.isEmpty() ? "" : " ").append("cu-dump-highlight");
        }
        return classes.toString();
    }

    /**
     * @param kind a kind of token
     * @return the hex color of that kind, or the {@link #foreground()} color
     */
    public String color(DumpToken.Kind kind) {
        return colors.getOrDefault(kind, foreground);
    }

    /**
     * @param kind a kind of token
     * @return the CSS class of that kind, like {@code cu-dump-key}
     */
    public static String cssClass(DumpToken.Kind kind) {
        return "cu-dump-" + kind.name().toLowerCase();
    }

    /**
     * @param kind a kind of token
     * @return CSS value of the color of that kind according to the {@link #mode()}
     */
    String cssColor(DumpToken.Kind kind) {
        return mode == Mode.CSS_VARS
            ? "var(--" + cssClass(kind) + "," + color(kind) + ")"
            : color(kind);
    }

    String cssBackground() {
        return mode == Mode.CSS_VARS ? "var(--cu-dump-bg," + background + ")" : background;
    }

    String cssForeground() {
        return mode == Mode.CSS_VARS ? "var(--cu-dump-fg," + foreground + ")" : foreground;
    }

    boolean colored(DumpToken.Kind kind) {
        return kind != DumpToken.Kind.SPACE && colors.containsKey(kind);
    }

    private static Map<DumpToken.Kind, String> kinds(
        String punct, String key, String string, String number, String bool, String nul) {
        Map<DumpToken.Kind, String> map = new EnumMap<>(DumpToken.Kind.class);
        map.put(DumpToken.Kind.PUNCT, punct);
        map.put(DumpToken.Kind.KEY, key);
        map.put(DumpToken.Kind.STRING, string);
        map.put(DumpToken.Kind.NUMBER, number);
        map.put(DumpToken.Kind.BOOLEAN, bool);
        map.put(DumpToken.Kind.NULL, nul);
        return map;
    }
}
