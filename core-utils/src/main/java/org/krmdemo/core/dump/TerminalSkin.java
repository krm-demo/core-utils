package org.krmdemo.core.dump;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * The window that {@link CuAnsi#svg()} draws around the output of a command: its frame and, for a skin that stands
 * for a real terminal, that terminal's colors. The skins are generic look-alikes: shapes and colors only, no logos
 * and no product names in the picture.
 * <p>Source: {@cu.src} &middot; tests: {@cu.tested}</p>
 */
public enum TerminalSkin {

    /** a rounded background; with a title, a neutral window bar with three dots (no system, but a window) */
    PLAIN("plain", Frame.PLAIN, null, null, null),

    /** no window at all: the background with square corners, no bar even with a title (to put into another frame) */
    NONE("none", Frame.NONE, null, null, null),

    /**
     * a window of the macOS terminal: a grey title bar with three colored circles and the title in its middle,
     * black on white (or white on dark grey with {@code --theme dark}), the 16 colors of its basic profile
     */
    MACOS("macos", Frame.MACOS,
        new String[]{"#ffffff", "#000000", "#ececec", "#c9c9c9"},
        new String[]{"#1e1e1e", "#ffffff", "#383838", "#000000"},
        new CuAnsi.Palette("macos", List.of(
            "#000000", "#990000", "#00a600", "#999900", "#0000b2", "#b200b2", "#00a6b2", "#bfbfbf",
            "#666666", "#e50000", "#00d900", "#e5e500", "#0000ff", "#e500e5", "#00e5e5", "#e5e5e5"))),

    /**
     * a window of the Windows console (cmd.exe): square corners, a title bar with the title on the left and the
     * minimize, maximize and close buttons on the right, light grey on black with the 16 "Campbell" colors; the
     * title bar is white or, with {@code --theme dark}, dark grey
     */
    WINDOWS_CMD("windows-cmd", Frame.WINDOWS_CMD,
        new String[]{"#0c0c0c", "#cccccc", "#ffffff", "#d0d0d0"},
        new String[]{"#0c0c0c", "#cccccc", "#202020", "#3a3a3a"},
        Palettes.CAMPBELL),

    /**
     * a window of Windows Terminal: a strip of tabs (the active one with the title and a close cross, then a plus
     * and a down arrow), the window buttons on the right, slightly rounded corners, the "Campbell" colors
     */
    WINDOWS_TERMINAL("windows-terminal", Frame.WINDOWS_TERMINAL,
        new String[]{"#0c0c0c", "#cccccc", "#e9e9e9", "#c8c8c8"},
        new String[]{"#0c0c0c", "#cccccc", "#202020", "#3a3a3a"},
        Palettes.CAMPBELL),

    /**
     * the terminal of a Linux web console in a browser window (tabs, an address bar with {@code https://host:9090}),
     * on Ubuntu: white on aubergine with the "Tango" colors (or dark on white with {@code --theme light})
     */
    UBUNTU_WEB("ubuntu-web", Frame.BROWSER,
        new String[]{"#ffffff", "#171421", "#dee1e6", "#c4c7cc"},
        new String[]{"#300a24", "#ffffff", "#202124", "#3c4043"},
        Palettes.TANGO),

    /**
     * the terminal of a Linux web console in a browser window, on Red Hat: the same browser frame, a dark navigation
     * strip on the left (abstract bars) and the terminal pane, light grey on near-black (or dark on white with
     * {@code --theme light})
     */
    RHEL_WEB("rhel-web", Frame.BROWSER_NAV,
        new String[]{"#ffffff", "#151515", "#dee1e6", "#c4c7cc"},
        new String[]{"#151515", "#d2d2d2", "#202124", "#3c4043"},
        Palettes.TANGO);

    /** how a skin draws its window ({@link TerminalSvg}) */
    /**
     * The shapes of frames. {@code CAPTION} belongs to no skin: it is the frame without a skin, a card with a caption
     * that looks like no system, so a picture of data or of a test's output is not taken for a terminal window.
     */
    enum Frame { PLAIN, NONE, MACOS, WINDOWS_CMD, WINDOWS_TERMINAL, BROWSER, BROWSER_NAV, CAPTION }

    /** the standard colors of the terminals that more than one skin stands for */
    private static final class Palettes {
        /** the default scheme of the Windows console and Windows Terminal */
        static final CuAnsi.Palette CAMPBELL = new CuAnsi.Palette("campbell", List.of(
            "#0c0c0c", "#c50f1f", "#13a10e", "#c19c00", "#0037da", "#881798", "#3a96dd", "#cccccc",
            "#767676", "#e74856", "#16c60c", "#f9f1a5", "#3b78ff", "#b4009e", "#61d6d6", "#f2f2f2"));
        /** the scheme of GNOME terminals and of the terminal in Linux web consoles */
        static final CuAnsi.Palette TANGO = new CuAnsi.Palette("tango", List.of(
            "#2e3436", "#cc0000", "#4e9a06", "#c4a000", "#3465a4", "#75507b", "#06989a", "#d3d7cf",
            "#555753", "#ef2929", "#8ae234", "#fce94f", "#729fcf", "#ad7fa8", "#34e2e2", "#eeeeec"));
    }

    /** the name on the command line and in {@code data-skin} of the SVG */
    public final String id;
    final Frame frame;
    private final String[] light;
    private final String[] dark;
    private final CuAnsi.Palette palette;

    /**
     * @param light   background, text, title bar and border of the light window
     * @param dark    the same for the dark one
     */
    TerminalSkin(String id, Frame frame, String[] light, String[] dark, CuAnsi.Palette palette) {
        this.id = id;
        this.frame = frame;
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
     * @return the skin of the system th-tool runs on: {@link #MACOS} on macOS; on Windows {@link #WINDOWS_TERMINAL}
     *         in Windows Terminal ({@code WT_SESSION} is set), else {@link #WINDOWS_CMD}; on Linux {@link #RHEL_WEB}
     *         for Red Hat, Fedora, CentOS and their kin ({@code ID} and {@code ID_LIKE} of {@code /etc/os-release}),
     *         else {@link #UBUNTU_WEB}; {@link #PLAIN} anywhere else
     */
    public static TerminalSkin auto() {
        String osRelease = "";
        try {
            java.nio.file.Path path = java.nio.file.Path.of("/etc/os-release");
            if (java.nio.file.Files.isReadable(path)) {
                osRelease = java.nio.file.Files.readString(path);
            }
        } catch (java.io.IOException | RuntimeException ignored) {
            // no os-release: not a Linux that tells
        }
        return auto(System.getProperty("os.name", ""), System.getenv(), osRelease);
    }

    /**
     * @param osName    the {@code os.name} of Java
     * @param env       the environment
     * @param osRelease the content of {@code /etc/os-release} ("" when there is none)
     * @return the skin for that system ({@link #auto()})
     */
    static TerminalSkin auto(String osName, Map<String, String> env, String osRelease) {
        String os = osName.toLowerCase(Locale.ROOT);
        if (os.startsWith("mac")) {
            return MACOS;
        }
        if (os.startsWith("windows")) {
            return env.containsKey("WT_SESSION") ? WINDOWS_TERMINAL : WINDOWS_CMD;
        }
        if (os.startsWith("linux")) {
            String ids = osRelease.lines()
                .filter(line -> line.startsWith("ID=") || line.startsWith("ID_LIKE="))
                .map(line -> line.substring(line.indexOf('=') + 1).replace("\"", "").toLowerCase(Locale.ROOT))
                .reduce("", (a, b) -> a + " " + b);
            return ids.matches(".*\\b(rhel|fedora|centos|rocky|almalinux|ol)\\b.*") ? RHEL_WEB : UBUNTU_WEB;
        }
        return PLAIN;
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
        return colors(CuAnsi.luminance(theme.background()) < 0.5);
    }

    /**
     * @param dark whether the dark window is asked for ({@code --theme dark})
     * @return background, text, title bar, border, or {@code null} for the colors of the theme
     */
    String[] colors(boolean dark) {
        if (light == null) {
            return null;
        }
        return dark ? this.dark : this.light;
    }

    /** whether the window bar is drawn even without a title */
    boolean alwaysBar() {
        return frame != Frame.PLAIN && frame != Frame.NONE;
    }

    @Override
    public String toString() {
        return id;
    }
}
