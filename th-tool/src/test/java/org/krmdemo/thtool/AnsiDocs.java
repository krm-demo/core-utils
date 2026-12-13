package org.krmdemo.thtool;

import org.krmdemo.core.dump.CuAnsi;
import org.krmdemo.core.dump.DumpTheme;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * The generated parts of {@code docs/ansi-escape-sequences.md}: its pictures (drawn by {@link CuAnsi}) and the
 * sections with the hexdump and the HTML of the example. {@link ThToolDocs} writes and checks them with the other
 * generated documentation ({@code ./gradlew :th-tool:updateDocs}).
 */
final class AnsiDocs {

    /** the page */
    static final Path PAGE = Path.of("docs/ansi-escape-sequences.md");

    /** where its pictures are */
    static final Path IMAGES = Path.of("docs/images/ansi");

    /** the example of the page: what {@code echo -e "This is a \x1b[31mred fragment\x1b[39m of text"} prints */
    static final String RED_FRAGMENT = "This is a \u001B[31mred fragment\u001B[39m of text\n";

    private static final String ESC = "\u001B[";

    private AnsiDocs() {
    }

    /**
     * @return the pictures of the page: the path of each, relative to the root of the repository, and its SVG
     */
    static Map<Path, String> pictures() {
        Map<Path, String> pictures = new LinkedHashMap<>();
        String echo = "$ echo -e \"This is a \\x1b[31mred fragment\\x1b[39m of text\"";
        pictures.put(IMAGES.resolve("red-fragment.svg"), CuAnsi.of(RED_FRAGMENT).terminal(echo).svg());
        pictures.put(IMAGES.resolve("red-fragment-dark.svg"),
            CuAnsi.of(RED_FRAGMENT).theme(DumpTheme.DARK).terminal(echo).svg());
        pictures.put(IMAGES.resolve("attributes.svg"), CuAnsi.of(attributes()).fontSize(13).svg());
        pictures.put(IMAGES.resolve("colors-16-light.svg"), CuAnsi.of(colors16(CuAnsi.Palette.LIGHT)).fontSize(13).svg());
        pictures.put(IMAGES.resolve("colors-16-dark.svg"),
            CuAnsi.of(colors16(CuAnsi.Palette.DARK)).theme(DumpTheme.DARK).fontSize(13).svg());
        pictures.put(IMAGES.resolve("colors-256.svg"), CuAnsi.of(colors256()).theme(DumpTheme.DARK).fontSize(11).svg());
        pictures.put(IMAGES.resolve("truecolor.svg"), CuAnsi.of(trueColor()).theme(DumpTheme.DARK).fontSize(13).svg());
        pictures.put(IMAGES.resolve("progress.svg"), CuAnsi.of(progress()).terminal("$ ./download.sh").svg());
        pictures.put(IMAGES.resolve("test-run.cast"), recording());
        pictures.put(IMAGES.resolve("test-run.svg"), CuAnsi.cast(recording()).terminal("~/project").svg());
        pictures.put(IMAGES.resolve("typed.svg"),
            CuAnsi.of(TYPED).theme(DumpTheme.DARK).terminal("$ ./gradlew test").typed(0.5).svg());
        return pictures;
    }

    /**
     * @param name the name of a generated section of the page
     * @return its content, or {@code null} for a name that is not of this page
     */
    static String section(String name) {
        return switch (name) {
            case "ansi-hexdump" -> "```console\n$ echo -e \"This is a \\x1b[31mred fragment\\x1b[39m of text\" | hexdump -C\n"
                + hexdump(RED_FRAGMENT.getBytes(StandardCharsets.UTF_8)) + "```\n";
            case "ansi-html" -> "```html\n" + CuAnsi.of(RED_FRAGMENT).html() + "\n```\n";
            case "ansi-html-vars" -> "```html\n"
                + CuAnsi.of(RED_FRAGMENT).theme(DumpTheme.LIGHT.withMode(DumpTheme.Mode.CSS_VARS)).html() + "\n```\n";
            case "ansi-html-classes" -> {
                CuAnsi classes = CuAnsi.of(RED_FRAGMENT).theme(DumpTheme.LIGHT.withMode(DumpTheme.Mode.CSS_CLASSES));
                StringBuilder css = new StringBuilder();
                for (String rule : classes.styleSheet().split("\n")) {
                    if (rule.startsWith(".cu-ansi{") || rule.contains("-fg-1{") || rule.contains("span.cu-ansi-bold")) {
                        css.append(rule).append('\n');
                    }
                }
                yield "```html\n" + classes.html() + "\n```\n\n```css\n" + css + "/* ... */\n```\n";
            }
            default -> null;
        };
    }

    /**
     * @param bytes some bytes
     * @return them as {@code hexdump -C} prints them
     */
    static String hexdump(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        for (int offset = 0; offset < bytes.length; offset += 16) {
            StringBuilder hex = new StringBuilder();
            StringBuilder chars = new StringBuilder();
            for (int i = 0; i < 16; i++) {
                if (offset + i < bytes.length) {
                    int b = bytes[offset + i] & 0xFF;
                    hex.append(String.format(Locale.ROOT, "%02x ", b));
                    chars.append(b >= 0x20 && b < 0x7F ? (char) b : '.');
                } else {
                    hex.append("   ");
                }
                if (i == 7) {
                    hex.append(' ');
                }
            }
            sb.append(String.format(Locale.ROOT, "%08x  %s |%s|%n", offset, hex, chars));
        }
        return sb.append(String.format(Locale.ROOT, "%08x%n", bytes.length)).toString().replace("\r\n", "\n");
    }

    private static String attributes() {
        String[][] rows = {
            {"1", "bold"}, {"2", "dim"}, {"3", "italic"}, {"4", "underline"}, {"7", "inverse"},
            {"9", "strike-through"}, {"53", "overline"}, {"1;3;4;35", "bold, italic, underlined, magenta"},
        };
        StringBuilder sb = new StringBuilder();
        for (String[] row : rows) {
            String code = "ESC[" + row[0] + "m";
            sb.append(code).append(" ".repeat(16 - code.length()))
                .append(ESC).append(row[0]).append('m').append(row[1]).append(ESC).append("0m\n");
        }
        return sb.toString();
    }

    private static String colors16(CuAnsi.Palette palette) {
        String[] names = {"black", "red", "green", "yellow", "blue", "magenta", "cyan", "white"};
        StringBuilder sb = new StringBuilder("         text  bright   background  bright\n");
        for (int i = 0; i < 8; i++) {
            sb.append(String.format(Locale.ROOT, "%-8s ", names[i]))
                .append(ESC).append(30 + i).append("m ").append(30 + i).append(" ").append(ESC).append("0m   ")
                .append(ESC).append(90 + i).append("m ").append(90 + i).append(" ").append(ESC).append("0m     ")
                .append(ESC).append(40 + i).append(';').append(readable(palette, i)).append("m  ").append(40 + i).append("  ").append(ESC).append("0m     ")
                .append(ESC).append(100 + i).append(';').append(readable(palette, 8 + i)).append("m ").append(100 + i).append(" ").append(ESC).append("0m\n");
        }
        return sb.toString();
    }

    private static String colors256() {
        StringBuilder sb = new StringBuilder();
        for (int row = 0; row < 2; row++) {
            for (int i = row * 8; i < row * 8 + 8; i++) {
                sb.append(cell(i));
            }
            sb.append('\n');
        }
        sb.append('\n');
        for (int r = 0; r < 6; r++) {
            for (int gb = 0; gb < 36; gb++) {
                sb.append(cell(16 + 36 * r + gb));
            }
            sb.append('\n');
        }
        sb.append('\n');
        for (int i = 232; i < 256; i++) {
            sb.append(cell(i));
        }
        return sb.append('\n').toString();
    }

    /** the code of black or white text, whichever is easier to read on this color of the palette */
    private static String readable(CuAnsi.Palette palette, int index) {
        return luminance(palette.colors().get(index)) > 128 ? "38;5;16" : "38;5;231";
    }

    private static double luminance(String hex) {
        int rgb = Integer.parseInt(hex.substring(1), 16);
        return 0.2126 * (rgb >> 16 & 0xFF) + 0.7152 * (rgb >> 8 & 0xFF) + 0.0722 * (rgb & 0xFF);
    }

    /** a cell of the 256 colors: its number on its color, in black or white, whichever is easier to read */
    private static String cell(int index) {
        double luminance = luminance(CuAnsi.Color.indexed(index).hex(CuAnsi.Palette.DARK));
        return ESC + "48;5;" + index + ";38;5;" + (luminance > 128 ? 16 : 231) + "m"
            + String.format(Locale.ROOT, "%4d", index) + ESC + "0m";
    }

    private static String trueColor() {
        StringBuilder sb = new StringBuilder();
        int width = 72;
        for (int row = 0; row < 3; row++) {
            for (int i = 0; i < width; i++) {
                double t = (double) i / (width - 1);
                int[] rgb = switch (row) {
                    case 0 -> hsv(t * 360);
                    case 1 -> new int[]{(int) Math.round(255 * t), (int) Math.round(255 * (1 - t)), 128};
                    default -> new int[]{(int) Math.round(255 * t), (int) Math.round(255 * t), (int) Math.round(255 * t)};
                };
                sb.append(ESC).append("48;2;").append(rgb[0]).append(';').append(rgb[1]).append(';').append(rgb[2])
                    .append("m ");
            }
            sb.append(ESC).append("0m\n");
        }
        return sb.toString();
    }

    private static int[] hsv(double hue) {
        double x = 1 - Math.abs(hue / 60 % 2 - 1);
        double[] rgb = switch ((int) (hue / 60) % 6) {
            case 0 -> new double[]{1, x, 0};
            case 1 -> new double[]{x, 1, 0};
            case 2 -> new double[]{0, 1, x};
            case 3 -> new double[]{0, x, 1};
            case 4 -> new double[]{x, 0, 1};
            default -> new double[]{1, 0, x};
        };
        return new int[]{(int) Math.round(rgb[0] * 255), (int) Math.round(rgb[1] * 255), (int) Math.round(rgb[2] * 255)};
    }

    /** the lines of {@code typed.svg}: the result of a test run, line by line */
    static final String TYPED = ESC + "1mcore-utils" + ESC + "0m  " + ESC + "32m412 passed" + ESC + "0m\n"
        + ESC + "1mth-tool" + ESC + "0m     " + ESC + "32m286 passed" + ESC + "0m, " + ESC + "33m2 skipped" + ESC + "0m\n"
        + ESC + "1mplugins" + ESC + "0m     " + ESC + "32m31 passed" + ESC + "0m\n"
        + ESC + "1;32mBUILD SUCCESSFUL" + ESC + "0m in 41s\n";

    /**
     * @return a recording of asciinema (asciicast version 2), made up so that it is the same on every build: a
     *         command typed key by key, a progress bar rewritten with {@code \r}, and the result
     */
    static String recording() {
        StringBuilder sb = new StringBuilder("{\"version\": 2, \"width\": 60, \"height\": 5, \"idle_time_limit\": 1.5}\n");
        double[] t = {0.4};
        java.util.function.BiConsumer<Double, String> out = (gap, text) -> {
            t[0] += gap;
            sb.append(String.format(java.util.Locale.ROOT, "[%.2f, \"o\", \"%s\"]%n", t[0],
                text.replace("\\", "\\\\").replace("\"", "\\\"").replace("\u001B", "\\u001b")
                    .replace("\r", "\\r").replace("\n", "\\n")));
        };
        out.accept(0.0, ESC + "36m$" + ESC + "0m ");
        for (char c : "./gradlew test".toCharArray()) {
            out.accept(0.12, String.valueOf(c));
        }
        out.accept(0.6, "\r\n");
        for (int done = 0; done <= 20; done += 4) {
            String bar = ESC + "32m" + "#".repeat(done) + ESC + "0m" + " ".repeat(20 - done);
            out.accept(0.35, "\r> " + ESC + "1m:core-utils:test" + ESC + "0m [" + bar + "] " + (done * 5) + "%");
        }
        out.accept(0.3, "\r\n" + ESC + "32m412 tests passed" + ESC + "0m\r\n");
        out.accept(0.5, ESC + "1;32mBUILD SUCCESSFUL" + ESC + "0m in 41s\r\n");
        return sb.toString().replace(System.lineSeparator(), "\n");
    }

    private static String progress() {
        return "Downloading core-utils.jar\n"
            + "[" + ESC + "32m#####" + ESC + "0m               ]  25%\r"
            + "[" + ESC + "32m##########" + ESC + "0m          ]  50%\r"
            + "[" + ESC + "32m####################" + ESC + "0m] 100%\n"
            + ESC + "1;32mdone" + ESC + "0m in 1.2 s\n";
    }
}
