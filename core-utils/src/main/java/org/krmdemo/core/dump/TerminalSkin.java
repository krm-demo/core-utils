package org.krmdemo.core.dump;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * The window that {@link CuAnsi#svg()} draws around the output of a command: its frame and, for a skin that stands
 * for a real terminal, that terminal's colors. The skins are generic look-alikes: shapes and colors only, no logos
 * and no product names in the picture.
 * <p>Source: {@cu.src} &middot; tests: {@cu.tested}</p>
 */
public enum TerminalSkin {

    /** a rounded background; with a title, a window bar with three dots (the look of {@link CuDump} pictures) */
    PLAIN("plain", null, null, null),

    /**
     * a window of the macOS terminal: a grey title bar with three colored circles and the title in its middle,
     * black on white (or white on dark grey with {@code --theme dark}), the 16 colors of its basic profile
     */
    MACOS("macos", new String[]{"#ffffff", "#000000", "#ececec", "#c9c9c9"},
        new String[]{"#1e1e1e", "#ffffff", "#383838", "#000000"},
        new CuAnsi.Palette("macos", List.of(
            "#000000", "#990000", "#00a600", "#999900", "#0000b2", "#b200b2", "#00a6b2", "#bfbfbf",
            "#666666", "#e50000", "#00d900", "#e5e500", "#0000ff", "#e500e5", "#00e5e5", "#e5e5e5")));

    /** the name on the command line and in {@code data-skin} of the SVG */
    public final String id;
    private final String[] light;
    private final String[] dark;
    private final CuAnsi.Palette palette;

    /**
     * @param light   background, text, title bar and border of the light window
     * @param dark    the same for the dark one
     */
    TerminalSkin(String id, String[] light, String[] dark, CuAnsi.Palette palette) {
        this.id = id;
        this.light = light;
        this.dark = dark;
        this.palette = palette;
    }

    /**
     * @param id a name like {@code macos} (any case)
     * @return the skin of that name
     */
    public static Optional<TerminalSkin> byId(String id) {
        return Arrays.stream(values()).filter(s -> s.id.equalsIgnoreCase(id == null ? "" : id.strip())).findFirst();
    }

    /**
     * @return the skin of the system th-tool runs on: {@link #MACOS} on macOS, else {@link #PLAIN} (the skins of the
     *         other systems come later)
     */
    public static TerminalSkin auto() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("mac") ? MACOS : PLAIN;
    }

    /**
     * @param theme the theme asked for (light or dark by its background)
     * @return that theme with the background and the text color of this terminal
     */
    DumpTheme theme(DumpTheme theme) {
        String[] c = colors(theme);
        if (c == null) {
            return theme;
        }
        return new DumpTheme(theme.name(), c[0], c[1], theme.colors(), theme.ansi(), theme.mode(), theme.marks());
    }

    /**
     * @return the 16 standard colors of this terminal, or {@code null} to choose them by the background
     */
    CuAnsi.Palette palette() {
        return palette;
    }

    /** background, text, title bar, border, or {@code null} for the colors of the theme */
    String[] colors(DumpTheme theme) {
        if (light == null) {
            return null;
        }
        return CuAnsi.luminance(theme.background()) < 0.5 ? dark : light;
    }

    /** whether the window bar is drawn even without a title */
    boolean alwaysBar() {
        return this != PLAIN;
    }

    @Override
    public String toString() {
        return id;
    }
}
