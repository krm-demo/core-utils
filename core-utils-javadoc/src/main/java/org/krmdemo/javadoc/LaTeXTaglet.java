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
        LaTeX formula = LaTeX.of(text.strip()).size(INLINE_SIZE);
        // LaTeX.svg() pads by 0.3 of the size on every side: the baseline is the pad plus the depth above the bottom,
        // and a negative margin takes the side pads back, so the formula sits in the text like a word
        double pad = INLINE_SIZE * 0.3;
        return String.format(Locale.ROOT, "<span class=\"cu-latex\" style=\"vertical-align:-%.1fpx;margin:0 -%.1fpx\">%s</span>",
            formula.descent() + pad, pad, formula.html());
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
            return "<span class=\"cu-latex cu-latex-block\">" + LaTeX.of(text.strip()).size(BLOCK_SIZE).html() + "</span>";
        }
    }
}
