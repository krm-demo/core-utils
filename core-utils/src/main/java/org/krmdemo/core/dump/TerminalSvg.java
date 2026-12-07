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
 */
record TerminalSvg(DumpTheme theme, int fontSize, String title, int columns, int rows) {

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
            .append("\" font-size=\"").append(fontSize).append("\" role=\"img\" aria-label=\"").append(CuDump.Markup.escape(
                title == null || title.isEmpty() ? defaultLabel : title))
            .append("\">\n");
        sb.append("<desc>").append(CuDump.Markup.escape(plainText)).append("</desc>\n");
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
}
