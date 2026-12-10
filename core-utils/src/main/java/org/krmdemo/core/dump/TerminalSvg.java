package org.krmdemo.core.dump;

import org.krmdemo.core.plot.SvgText;

import java.util.Locale;

/**
 * The geometry and the frame of a monospace SVG picture, shared by {@link CuDump#svg()} and {@link CuAnsi#svg()}:
 * without a skin, a card with a caption above the text that looks like no system (so data or a test's output is not
 * taken for a terminal); with a {@link TerminalSkin}, the window of that terminal.
 *
 * @param theme      background and foreground colors (of the text area)
 * @param fontSize   font size in pixels
 * @param title      title of the terminal window, or {@code null} for no window bar
 * @param columns    the width of the longest line in characters
 * @param rows       the number of lines
 * @param skin       the window ({@code data-skin} on the root), or {@code null} for the frame of
 *                   {@link TerminalSkin#PLAIN} without a {@code data-skin}
 * @param darkWindow whether the window around the text is the dark one ({@code --theme dark})
 */
record TerminalSvg(DumpTheme theme, int fontSize, String title, int columns, int rows, TerminalSkin skin,
                   boolean darkWindow) {

    TerminalSvg {
        if (skin == TerminalSkin.NONE) {
            title = null;
        } else if (title == null && skin != null && skin.alwaysBar()) {
            title = "";
        }
    }

    TerminalSvg(DumpTheme theme, int fontSize, String title, int columns, int rows) {
        this(theme, fontSize, title, columns, rows, null, false);
    }

    private TerminalSkin.Frame frame() {
        return skin == null ? TerminalSkin.Frame.CAPTION : skin.frame;
    }

    double charWidth() {
        return fontSize * SvgText.MONO_ADVANCE;
    }

    double lineHeight() {
        return fontSize * 1.3;
    }

    double pad() {
        return fontSize;
    }

    /** the height of everything above the text: the title bar, the tabs, the address bar */
    double barHeight() {
        if (title == null) {
            return 0;
        }
        return switch (frame()) {
            case WINDOWS_TERMINAL -> fontSize * 2.6;
            case BROWSER, BROWSER_NAV -> fontSize * 4.6;
            default -> fontSize * 2;
        };
    }

    /** the width of what is left of the text: the navigation strip of a web console */
    double leftInset() {
        return frame() == TerminalSkin.Frame.BROWSER_NAV ? fontSize * 4 : 0;
    }

    long width() {
        double content = columns * charWidth();
        if (title != null) {
            // the title keeps clear of the buttons: three dots on the left or three buttons on the right
            double titleW = title.codePointCount(0, title.length()) * fontSize * 0.85 * SvgText.MONO_ADVANCE;
            double least = switch (frame()) {
                case BROWSER, BROWSER_NAV -> 420;
                case WINDOWS_TERMINAL, WINDOWS_CMD -> 300;
                default -> 160;
            };
            content = Math.max(content, Math.max(least - leftInset(), titleW + 2 * fontSize * 4.8 - 2 * pad()));
        }
        return Math.round(leftInset() + content + 2 * pad());
    }

    long height() {
        return Math.round(barHeight() + rows * lineHeight() + 2 * pad() - (lineHeight() - fontSize));
    }

    /**
     * @param column a column, from 0
     * @return the left of that column
     */
    double x(int column) {
        return leftInset() + pad() + column * charWidth();
    }

    /**
     * @param row a line, from 0
     * @return the baseline of that line
     */
    double baseline(int row) {
        return barHeight() + pad() + fontSize * 0.8 + row * lineHeight();
    }

    /**
     * @param defaultLabel the label of the picture when there is no title
     * @param plainText    the text of the picture, for {@code <desc>}
     * @return the opening of the SVG: the root element, the description, the background and the window bar
     */
    StringBuilder open(String defaultLabel, String plainText) {
        long width = width();
        long height = height();
        StringBuilder sb = new StringBuilder();
        sb.append("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"").append(width)
            .append("\" height=\"").append(height).append("\" viewBox=\"0 0 ").append(width).append(' ').append(height)
            .append("\" font-size=\"").append(fontSize).append(skin == null ? "" : "\" data-skin=\"" + skin.id)
            .append("\" role=\"img\" aria-label=\"").append(CuDump.Markup.escape(
                title == null || title.isEmpty() ? defaultLabel : title))
            .append("\">\n");
        sb.append("<desc>").append(CuDump.Markup.escape(plainText)).append("</desc>\n");
        String[] window = skin == null ? null : skin.colors(darkWindow);
        switch (frame()) {
            case NONE -> sb.append("<rect width=\"").append(width).append("\" height=\"").append(height)
                .append("\" style=\"fill:").append(theme.cssBackground()).append("\"/>\n");
            case MACOS -> macosFrame(sb, width, height, window);
            case WINDOWS_CMD -> windowsCmdFrame(sb, width, height, window);
            case WINDOWS_TERMINAL -> windowsTerminalFrame(sb, width, height, window);
            case BROWSER, BROWSER_NAV -> browserFrame(sb, width, height, window);
            case CAPTION -> captionFrame(sb, width, height);
            default -> plainFrame(sb, width, height);
        }
        return sb;
    }

    /**
     * The frame without a skin: no window of any system, but a card. A thin outline; with a title, a caption above a
     * hairline: a small triangle and the title on the left, in the muted ink of the text.
     */
    private void captionFrame(StringBuilder sb, long width, long height) {
        String ink = theme.cssForeground();
        if (title == null) {
            sb.append("<rect width=\"").append(width).append("\" height=\"").append(height)
                .append("\" rx=\"6\" style=\"fill:").append(theme.cssBackground()).append("\"/>\n");
            return;
        }
        sb.append(String.format(Locale.ROOT, "<rect x=\"0.5\" y=\"0.5\" width=\"%d\" height=\"%d\" rx=\"6\" "
            + "style=\"fill:%s;stroke:%s;stroke-opacity:0.3\"/>\n", width - 1, height - 1, theme.cssBackground(), ink));
        double bar = barHeight();
        double cy = bar / 2;
        double s = fontSize * 0.3;
        sb.append("<g>");
        sb.append(String.format(Locale.ROOT, "<path d=\"M0.5 %.1fH%.1f\" style=\"fill:none;stroke:%s;stroke-opacity:0.3\"/>",
            bar, width - 0.5, ink));
        sb.append(String.format(Locale.ROOT, "<path d=\"M%.1f %.1fL%.1f %.1fL%.1f %.1fZ\" style=\"fill:%s\" opacity=\"0.5\"/>",
            pad(), cy - s, pad() + s * 1.6, cy, pad(), cy + s, ink));
        if (!title.isEmpty()) {
            sb.append(SvgText.mono(title, pad() + s * 1.6 + fontSize * 0.6, cy + fontSize * 0.3, fontSize * 0.85,
                "style=\"fill:" + ink + "\" opacity=\"0.75\""));
        }
        sb.append("</g>\n");
    }

    /** a rounded background; with a title, a bar with three dots and the title in its middle */
    private void plainFrame(StringBuilder sb, long width, long height) {
        sb.append("<rect width=\"").append(width).append("\" height=\"").append(height)
            .append("\" rx=\"").append(title == null ? 6 : 10)
            .append("\" style=\"fill:").append(theme.cssBackground()).append("\"/>\n");
        if (title != null) {
            double r = fontSize * 0.42;
            double cy = barHeight() / 2;
            sb.append("<g>");
            String[] dots = {"#ff5f56", "#ffbd2e", "#27c93f"};
            for (int i = 0; i < dots.length; i++) {
                sb.append(String.format(Locale.ROOT, "<circle cx=\"%.1f\" cy=\"%.1f\" r=\"%.1f\" fill=\"%s\"/>",
                    pad() + i * r * 3.2, cy, r, dots[i]));
            }
            centeredTitle(sb, width, cy, theme.cssForeground(), 0.7);
            sb.append("</g>\n");
        }
    }

    /**
     * A window of the macOS terminal: rounded corners, a title bar with three circles on the left and the title in
     * the middle, a thin border.
     *
     * @param colors background, text, title bar and border of the window
     */
    private void macosFrame(StringBuilder sb, long width, long height, String[] colors) {
        double r = 10;
        double bar = barHeight();
        windowWithBar(sb, width, height, r, bar, colors);
        double dot = fontSize * 0.42;
        double cy = bar / 2;
        sb.append("<g>");
        String[] dots = {"#ff5f57", "#febc2e", "#28c840"};
        for (int i = 0; i < dots.length; i++) {
            sb.append(String.format(Locale.ROOT, "<circle cx=\"%.1f\" cy=\"%.1f\" r=\"%.1f\" style=\"fill:%s\"/>",
                pad() + i * dot * 3.2, cy, dot, dots[i]));
        }
        centeredTitle(sb, width, cy, colors[1], 0.85);
        sb.append("</g>\n");
    }

    /**
     * A window of the Windows console: square corners, the title on the left of the title bar (after a small square
     * that stands for the icon), minimize, maximize and close on the right.
     */
    private void windowsCmdFrame(StringBuilder sb, long width, long height, String[] colors) {
        double bar = barHeight();
        windowWithBar(sb, width, height, 0, bar, colors);
        String ink = darkWindow ? "#ffffff" : "#000000";
        double cy = bar / 2;
        double icon = fontSize * 0.8;
        sb.append("<g>");
        sb.append(String.format(Locale.ROOT, "<rect x=\"%.1f\" y=\"%.1f\" width=\"%.1f\" height=\"%.1f\" "
            + "style=\"fill:%s\"/>", pad() * 0.7, cy - icon / 2, icon, icon, colors[0]));
        sb.append(String.format(Locale.ROOT, "<rect x=\"%.1f\" y=\"%.1f\" width=\"%.1f\" height=\"%.1f\" "
            + "style=\"fill:%s\"/>", pad() * 0.7 + icon * 0.2, cy - icon * 0.05, icon * 0.35, icon * 0.12, "#cccccc"));
        if (!title.isEmpty()) {
            double titleSize = fontSize * 0.8;
            sb.append(SvgText.mono(title, pad() * 0.7 + icon + fontSize * 0.6, cy + fontSize * 0.3, titleSize,
                "style=\"fill:" + ink + "\""));
        }
        windowButtons(sb, width, cy, ink);
        sb.append("</g>\n");
    }

    /**
     * A window of Windows Terminal: slightly rounded corners, a strip of tabs: the active tab (the color of the
     * text area) with the title and a close cross, a plus and a down arrow after it; the window buttons on the right.
     */
    private void windowsTerminalFrame(StringBuilder sb, long width, long height, String[] colors) {
        double bar = barHeight();
        windowWithBar(sb, width, height, 7, bar, colors);
        String ink = darkWindow ? "#ffffff" : "#000000";
        double tabTop = fontSize * 0.6;
        double tabW = Math.min(width * 0.45, Math.max(fontSize * 10,
            title.codePointCount(0, title.length()) * fontSize * 0.8 * SvgText.MONO_ADVANCE + fontSize * 4));
        double left = fontSize * 0.5;
        double c = 6 * 0.5523;
        // the active tab joins the text area: the same color, rounded at the top only
        sb.append(String.format(Locale.ROOT, "<path d=\"M%.1f %.1fV%.1fC%.1f %.2f %.2f %.1f %.1f %.1fH%.1f"
                + "C%.2f %.1f %.1f %.2f %.1f %.1fV%.1fZ\" style=\"fill:%s\"/>\n",
            left, bar, tabTop + 6, left, tabTop + 6 - c, left + 6 - c, tabTop, left + 6, tabTop,
            left + tabW - 6, left + tabW - 6 + c, tabTop, left + tabW, tabTop + 6 - c, left + tabW, tabTop + 6, bar,
            theme.cssBackground()));
        double cy = (tabTop + bar) / 2;
        sb.append("<g>");
        if (!title.isEmpty()) {
            double titleSize = fontSize * 0.8;
            int fit = (int) ((tabW - fontSize * 3.2) / (titleSize * SvgText.MONO_ADVANCE));
            String shown = title.codePointCount(0, title.length()) <= fit ? title
                : title.substring(0, title.offsetByCodePoints(0, Math.max(1, fit - 1))) + "…";
            sb.append(SvgText.mono(shown, left + fontSize * 0.8, cy + fontSize * 0.3, titleSize,
                "style=\"fill:" + theme.cssForeground() + "\""));
        }
        cross(sb, left + tabW - fontSize * 1.1, cy, fontSize * 0.28, theme.cssForeground());
        // a plus and a down arrow after the tab
        double plus = left + tabW + fontSize * 1.1;
        double s = fontSize * 0.35;
        sb.append(String.format(Locale.ROOT, "<path d=\"M%.1f %.1fH%.1fM%.1f %.1fV%.1f\" style=\"fill:none;"
            + "stroke:%s;stroke-width:1.2\"/>", plus - s, cy, plus + s, plus, cy - s, cy + s, ink));
        double arrow = plus + fontSize * 1.5;
        sb.append(String.format(Locale.ROOT, "<path d=\"M%.1f %.1fL%.1f %.1fL%.1f %.1f\" style=\"fill:none;"
            + "stroke:%s;stroke-width:1.2\"/>", arrow - s * 0.8, cy - s * 0.4, arrow, cy + s * 0.4, arrow + s * 0.8,
            cy - s * 0.4, ink));
        windowButtons(sb, width, cy, ink);
        sb.append("</g>\n");
    }

    /**
     * The terminal of a web console in a browser window: a strip with one tab (the title), an address bar with
     * {@code https://host:9090/system/terminal}, then the page; with a navigation strip on the left of the page
     * for {@link TerminalSkin#RHEL_WEB} (abstract bars, no words).
     */
    private void browserFrame(StringBuilder sb, long width, long height, String[] colors) {
        double r = 8;
        double bar = barHeight();
        windowWithBar(sb, width, height, r, bar, colors);
        String ink = darkWindow ? "#e8eaed" : "#3c4043";
        String field = darkWindow ? "#202124" : "#ffffff";
        String toolbar = darkWindow ? "#35363a" : "#ffffff";
        double strip = fontSize * 2.2;
        // the toolbar under the tabs, with the address field
        sb.append(String.format(Locale.ROOT, "<rect x=\"1\" y=\"%.1f\" width=\"%d\" height=\"%.1f\" "
            + "style=\"fill:%s\"/>\n", strip, width - 2, bar - strip - 1, toolbar));
        sb.append("<g>");
        double dot = fontSize * 0.36;
        String[] dots = {"#ff5f57", "#febc2e", "#28c840"};
        for (int i = 0; i < dots.length; i++) {
            sb.append(String.format(Locale.ROOT, "<circle cx=\"%.1f\" cy=\"%.1f\" r=\"%.1f\" style=\"fill:%s\"/>",
                pad() + i * dot * 3.2, strip / 2 + 1, dot, dots[i]));
        }
        // the tab: the color of the toolbar, with the title
        double tabLeft = pad() + dot * 9;
        double tabW = Math.min(width - tabLeft - pad(), fontSize * 16);
        sb.append(String.format(Locale.ROOT, "<rect x=\"%.1f\" y=\"%.1f\" width=\"%.1f\" height=\"%.1f\" rx=\"6\" "
            + "style=\"fill:%s\"/>", tabLeft, strip * 0.22, tabW, strip, toolbar));
        if (!title.isEmpty()) {
            double titleSize = fontSize * 0.75;
            int fit = (int) ((tabW - fontSize * 1.6) / (titleSize * SvgText.MONO_ADVANCE));
            String shown = title.codePointCount(0, title.length()) <= fit ? title
                : title.substring(0, title.offsetByCodePoints(0, Math.max(1, fit - 1))) + "…";
            sb.append(SvgText.mono(shown, tabLeft + fontSize * 0.8, strip * 0.62 + fontSize * 0.3, titleSize,
                "style=\"fill:" + ink + "\""));
        }
        // back, forward, reload, then the address field
        double cy = strip + (bar - strip) / 2;
        double s = fontSize * 0.3;
        double x = pad();
        sb.append(String.format(Locale.ROOT, "<path d=\"M%.1f %.1fL%.1f %.1fL%.1f %.1fM%.1f %.1fL%.1f %.1fL%.1f %.1f\" "
                + "style=\"fill:none;stroke:%s;stroke-width:1.2\" opacity=\"0.8\"/>",
            x + s, cy - s, x, cy, x + s, cy + s, x + fontSize * 1.6, cy - s, x + fontSize * 1.6 + s, cy,
            x + fontSize * 1.6, cy + s, ink));
        double fieldX = x + fontSize * 3.4;
        double fieldH = (bar - strip) * 0.62;
        sb.append(String.format(Locale.ROOT, "<rect x=\"%.1f\" y=\"%.1f\" width=\"%.1f\" height=\"%.1f\" rx=\"%.1f\" "
                + "style=\"fill:%s;stroke:%s;stroke-width:1\"/>", fieldX, cy - fieldH / 2,
            width - fieldX - pad(), fieldH, fieldH / 2, field, colors[3]));
        sb.append(SvgText.mono("https://host:9090/system/terminal", fieldX + fontSize * 0.9, cy + fontSize * 0.28,
            fontSize * 0.72, "style=\"fill:" + ink + "\""));
        sb.append("</g>\n");
        if (frame() == TerminalSkin.Frame.BROWSER_NAV) {
            // the navigation strip of the console: a dark column with light bars, one of them marked
            String nav = darkWindow ? "#212427" : "#292e34";
            sb.append(String.format(Locale.ROOT, "<path d=\"M1 %.1fH%.1fV%dH%.1fC%.2f %d 1 %.2f 1 %.1fZ\" "
                    + "style=\"fill:%s\"/>\n", bar, leftInset(), height - 1, r, r - (r - 1) * 0.5523, height - 1,
                height - r + (r - 1) * 0.5523, (double) height - r, nav));
            sb.append("<g>");
            for (int i = 0; i < 6; i++) {
                double y = bar + pad() + i * fontSize * 1.4;
                if (y + fontSize > height - pad()) {
                    break;
                }
                if (i == 1) {
                    sb.append(String.format(Locale.ROOT, "<rect x=\"1\" y=\"%.1f\" width=\"3\" height=\"%.1f\" "
                        + "style=\"fill:#73bcf7\"/>", y - fontSize * 0.25, fontSize * 0.9));
                }
                sb.append(String.format(Locale.ROOT, "<rect x=\"%.1f\" y=\"%.1f\" width=\"%.1f\" height=\"%.1f\" "
                        + "rx=\"1.5\" style=\"fill:%s\" opacity=\"%s\"/>", fontSize * 0.7, y, fontSize * (i % 2 == 0
                        ? 2.4 : 2.0), fontSize * 0.4, i == 1 ? "#ffffff" : "#d2d2d2", i == 1 ? "1" : "0.6"));
            }
            sb.append("</g>\n");
        }
    }

    /**
     * The window: its background (the color of the text area), the title bar of the given height in the color of
     * the bar, a border and a line under the bar.
     *
     * @param r      the radius of the corners (0: square)
     * @param colors background, text, title bar and border of the window
     */
    private void windowWithBar(StringBuilder sb, long width, long height, double r, double bar, String[] colors) {
        sb.append(String.format(Locale.ROOT, "<rect x=\"0.5\" y=\"0.5\" width=\"%d\" height=\"%d\"%s "
                + "style=\"fill:%s;stroke:%s;stroke-width:1\"/>\n", width - 1, height - 1,
            r > 0 ? String.format(Locale.ROOT, " rx=\"%.0f\"", r) : "", theme.cssBackground(), colors[3]));
        if (r > 0) {
            double c = (r - 1) * 0.5523;   // quarter circles as cubic curves (SvgRaster draws no arcs)
            sb.append(String.format(Locale.ROOT, "<path d=\"M1 %.1fV%.1fC1 %.2f %.2f 1 %.1f 1H%.1fC%.2f 1 %.1f %.2f "
                    + "%.1f %.1fV%.1fZ\" style=\"fill:%s\"/>\n", bar, r, r - c, r - c, r, width - r,
                width - r + c, width - 1.0, r - c, width - 1.0, r, bar, colors[2]));
        } else {
            sb.append(String.format(Locale.ROOT, "<rect x=\"1\" y=\"1\" width=\"%d\" height=\"%.1f\" "
                + "style=\"fill:%s\"/>\n", width - 2, bar - 1, colors[2]));
        }
        sb.append(String.format(Locale.ROOT, "<rect x=\"1\" y=\"%.1f\" width=\"%d\" height=\"1\" style=\"fill:%s\"/>\n",
            bar - 1, width - 2, colors[3]));
    }

    /** the title in the middle of the bar */
    private void centeredTitle(StringBuilder sb, long width, double cy, String color, double opacity) {
        if (title == null || title.isEmpty()) {
            return;
        }
        double titleSize = fontSize * 0.85;
        double titleW = title.codePointCount(0, title.length()) * titleSize * SvgText.MONO_ADVANCE;
        sb.append(SvgText.mono(title, (width - titleW) / 2, cy + fontSize * 0.35, titleSize,
            "style=\"fill:" + color + "\" opacity=\"" + opacity + "\""));
    }

    /** minimize, maximize and close on the right of a Windows title bar, as thin lines */
    private void windowButtons(StringBuilder sb, long width, double cy, String ink) {
        double s = fontSize * 0.32;
        double step = fontSize * 3.2;
        double close = width - step / 2;
        double max = close - step;
        double min = max - step;
        sb.append(String.format(Locale.ROOT, "<path d=\"M%.1f %.1fH%.1f\" style=\"fill:none;stroke:%s;"
            + "stroke-width:1\"/>", min - s, cy, min + s, ink));
        sb.append(String.format(Locale.ROOT, "<rect x=\"%.1f\" y=\"%.1f\" width=\"%.1f\" height=\"%.1f\" "
            + "style=\"fill:none;stroke:%s;stroke-width:1\"/>", max - s, cy - s, 2 * s, 2 * s, ink));
        cross(sb, close, cy, s, ink);
    }

    /** a close cross of half-size s around (x, y) */
    private static void cross(StringBuilder sb, double x, double y, double s, String ink) {
        sb.append(String.format(Locale.ROOT, "<path d=\"M%.1f %.1fL%.1f %.1fM%.1f %.1fL%.1f %.1f\" "
            + "style=\"fill:none;stroke:%s;stroke-width:1\"/>", x - s, y - s, x + s, y + s, x + s, y - s, x - s, y + s,
            ink));
    }
}
