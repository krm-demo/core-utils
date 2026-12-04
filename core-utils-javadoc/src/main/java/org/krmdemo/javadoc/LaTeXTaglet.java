package org.krmdemo.javadoc;

import org.krmdemo.core.plot.LaTeX;

import javax.lang.model.element.Element;
import java.util.Locale;

/**
 * {@code {@cu.latex formula}} - a LaTeX formula inside the text, like {@code {@cu.latex O(n \log n)}}.
 * <p>
 * The formula is drawn while JavaDoc runs, by {@link LaTeX} of core-utils: an inline SVG whose letters are paths
 * (Latin Modern), so the page needs no JavaScript, no fonts and no CDN, works offline and looks the same as the
 * formulas in th-tool pictures and pages. Screen readers get the formula as plain text ({@code x²}, {@code α₁}).
 * <p>
 * core-utils draws a subset of LaTeX math (see {@code LaTeXSvg}); unknown commands are shown as written.
 * Pages that need all of LaTeX can still use KaTeX or MathJax with {@link LaTeX#katex()}.
 */
public class LaTeXTaglet extends CuTaglet {

    /** the name of the tag */
    public static final String NAME = "cu.latex";

    /** the font size of an inline formula, px: a little larger than the JavaDoc text */
    static final double INLINE_SIZE = 17;

    /** the font size of a block formula, px */
    static final double BLOCK_SIZE = 21;

    @Override
    public String getName() {
        return NAME;
    }

    @Override
    protected String render(String text, Element element) {
        return draw(text, INLINE_SIZE, "cu-latex");
    }

    /**
     * @param latex   the formula
     * @param size    the font size, px
     * @param classes CSS classes of the wrapping {@code <span>}
     * @return the SVG, its baseline on the baseline of the text around it
     */
    static String draw(String latex, double size, String classes) {
        LaTeX formula = LaTeX.of(latex.strip()).size(size);
        // LaTeX.svg() pads by 0.3 of the size: the baseline is that much above the bottom, plus the depth
        double below = formula.descent() + size * 0.3;
        return String.format(Locale.ROOT, "<span class=\"%s\" style=\"vertical-align:-%.1fpx\">%s</span>",
            classes, below, formula.html());
    }

    /**
     * {@code {@cu.latex.block formula}} - a LaTeX formula on a line of its own, centered.
     */
    public static class Block extends CuTaglet {

        /** the name of the tag */
        public static final String NAME = "cu.latex.block";

        @Override
        public String getName() {
            return NAME;
        }

        @Override
        protected String render(String text, Element element) {
            return draw(text, BLOCK_SIZE, "cu-latex cu-latex-block");
        }
    }
}
