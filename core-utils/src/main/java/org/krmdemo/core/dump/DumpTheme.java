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
 * <p>Source: {@cu.src} &middot; tests: {@cu.tested}</p>
 */
public record DumpTheme(
    String name,
    String background,
    String foreground,
    Map<DumpToken.Kind, String> colors,
    Map<DumpToken.Kind, String> ansi,
    Mode mode
) {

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
    }

    /** dark blue keys, green strings, blue numbers, purple keywords, grey punctuation on white */
    public static final DumpTheme LIGHT = new DumpTheme("light", "#ffffff", "#1f2328",
        kinds("#808080", "#000080", "#008000", "#1750eb", "#800080", "#800080"),
        kinds("90", "34", "32", "36", "35", "35"),
        Mode.INLINE);

    /** the look of a dark terminal (GitHub dark colors) */
    public static final DumpTheme DARK = new DumpTheme("dark", "#0d1117", "#e6edf3",
        kinds("#8b949e", "#79c0ff", "#a5d6ff", "#ffa657", "#ff7b72", "#d2a8ff"),
        kinds("90", "94", "96", "93", "91", "95"),
        Mode.INLINE);

    /** no colors at all */
    public static final DumpTheme PLAIN = new DumpTheme("plain", "#ffffff", "#000000",
        Map.of(), Map.of(), Mode.INLINE);

    /**
     * @param mode how colors are written into HTML and SVG
     * @return the same colors with another {@link Mode}
     */
    public DumpTheme withMode(Mode mode) {
        return new DumpTheme(name, background, foreground, colors, ansi, mode);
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
