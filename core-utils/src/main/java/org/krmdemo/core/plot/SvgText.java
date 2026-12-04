package org.krmdemo.core.plot;

/**
 * Text for SVG pictures without fonts: the letters are paths (Latin Modern, the Computer Modern of LaTeX), so a
 * picture looks the same in every browser, on GitHub, in Inkscape and in a PDF, and nothing can get lost.
 * <ul>
 *     <li>formulas and labels: {@link LaTeX#paths(double, double, String)}, {@link LaTeXSvg#toPaths};</li>
 *     <li>plain text in any language: {@link LaTeX#text(String)};</li>
 *     <li>monospace (code, JSON, YAML): {@link #mono(String, double, double, double, String)}.</li>
 * </ul>
 */
public final class SvgText {

    /** the width of a character of LM Mono 10, in em */
    public static final double MONO_ADVANCE = LaTeXLayout.MONO_ADVANCE;

    private SvgText() {
    }

    /**
     * @param text  one line of monospace text
     * @param x     the left of the first character
     * @param y     the baseline
     * @param size  the font size, px (a character is {@link #MONO_ADVANCE} of it wide)
     * @param attrs attributes of the {@code <path>}, like {@code class="k"} or {@code style="fill:#c00"} ("" - none)
     * @return a {@code <path>} with all the letters, or "" for blank text
     */
    public static String mono(String text, double x, double y, double size, String attrs) {
        return LaTeXLayout.mono(text, x, y, size, attrs);
    }
}
