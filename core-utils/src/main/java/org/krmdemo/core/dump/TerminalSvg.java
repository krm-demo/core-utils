package org.krmdemo.core.dump;

import org.krmdemo.core.plot.SvgText;

import java.util.Locale;

/**
 * The geometry and the frame of a monospace SVG picture, shared by {@link CuDump#svg()} and {@link CuAnsi#svg()}:
 * a rounded background and, when there is a title, the bar of a terminal window with three dots.
 *
 * @param theme    background and foreground colors
 * @param fontSize font size in pixels
 * @param title    title of the terminal window, or {@code null} for no window bar
 * @param columns  the width of the longest line in characters
 * @param rows     the number of lines
 * @param skin     the window ({@code data-skin} on the root), or {@code null} for the frame of {@link TerminalSkin#PLAIN}
 *                 without a {@code data-skin}
 */
record TerminalSvg(DumpTheme theme, int fontSize, String title, int columns, int rows, TerminalSkin skin) {

    TerminalSvg {
        if (title == null && skin != null && skin.alwaysBar()) {
            title = "";
        }
    }

    TerminalSvg(DumpTheme theme, int fontSize, String title, int columns, int rows) {
        this(theme, fontSize, title, columns, rows, null);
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

    double barHeight() {
        return title == null ? 0 : fontSize * 2;
    }

    long width() {
        double content = columns * charWidth();
        if (title != null) {
            // the title is centered and keeps clear of the three dots on the left
            double titleW = title.codePointCount(0, title.length()) * fontSize * 0.85 * SvgText.MONO_ADVANCE;
            content = Math.max(content, Math.max(160, titleW + 2 * fontSize * 4.8 - 2 * pad()));
        }
        return Math.round(content + 2 * pad());
    }

    long height() {
        return Math.round(barHeight() + rows * lineHeight() + 2 * pad() - (lineHeight() - fontSize));
    }

    /**
     * @param column a column, from 0
     * @return the left of that column
     */
    double x(int column) {
        return pad() + column * charWidth();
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
        String[] window = skin == null ? null : skin.colors(theme);
        if (window != null) {
            windowFrame(sb, width, height, window);
            return sb;
        }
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
            double titleSize = fontSize * 0.85;
            double titleW = title.codePointCount(0, title.length()) * titleSize * SvgText.MONO_ADVANCE;
            sb.append(SvgText.mono(title, (width - titleW) / 2, cy + fontSize * 0.35, titleSize,
                "style=\"fill:" + theme.cssForeground() + "\" opacity=\"0.7\""));
            sb.append("</g>\n");
        }
        return sb;
    }

    /**
     * A window of a terminal application: rounded corners, a title bar with three circles on the left and the title
     * in the middle, a thin border.
     *
     * @param colors background, text, title bar and border of the window
     */
    private void windowFrame(StringBuilder sb, long width, long height, String[] colors) {
        double r = 10;
        double bar = barHeight();
        sb.append(String.format(Locale.ROOT, "<rect x=\"0.5\" y=\"0.5\" width=\"%d\" height=\"%d\" rx=\"%.0f\" "
            + "style=\"fill:%s;stroke:%s;stroke-width:1\"/>\n", width - 1, height - 1, r, colors[0], colors[3]));
        double c = (r - 1) * 0.5523;   // quarter circles as cubic curves (SvgRaster draws no arcs)
        sb.append(String.format(Locale.ROOT, "<path d=\"M1 %.1fV%.1fC1 %.2f %.2f 1 %.1f 1H%.1fC%.2f 1 %.1f %.2f %.1f %.1fV%.1fZ\" "
                + "style=\"fill:%s\"/>\n", bar, r, r - c, r - c, r, width - r,
            width - r + c, width - 1.0, r - c, width - 1.0, r, bar, colors[2]));
        sb.append(String.format(Locale.ROOT, "<rect x=\"1\" y=\"%.1f\" width=\"%d\" height=\"1\" style=\"fill:%s\"/>\n",
            bar - 1, width - 2, colors[3]));
        double dot = fontSize * 0.42;
        double cy = bar / 2;
        sb.append("<g>");
        String[] dots = {"#ff5f57", "#febc2e", "#28c840"};
        for (int i = 0; i < dots.length; i++) {
            sb.append(String.format(Locale.ROOT, "<circle cx=\"%.1f\" cy=\"%.1f\" r=\"%.1f\" style=\"fill:%s\"/>",
                pad() + i * dot * 3.2, cy, dot, dots[i]));
        }
        if (!title.isEmpty()) {
            double titleSize = fontSize * 0.85;
            double titleW = title.codePointCount(0, title.length()) * titleSize * SvgText.MONO_ADVANCE;
            sb.append(SvgText.mono(title, (width - titleW) / 2, cy + fontSize * 0.35, titleSize,
                "style=\"fill:" + colors[1] + "\" opacity=\"0.85\""));
        }
        sb.append("</g>\n");
    }
}
