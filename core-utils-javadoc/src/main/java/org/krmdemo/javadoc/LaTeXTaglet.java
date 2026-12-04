package org.krmdemo.javadoc;

import javax.lang.model.element.Element;

/**
 * {@code {@cu.latex formula}} - a LaTeX formula inside the text, like {@code {@cu.latex O(n \log n)}}.
 * The formula is rendered in the browser by KaTeX (see {@code cu-javadoc.js}); without JavaScript
 * the reader still sees the LaTeX source.
 */
public class LaTeXTaglet extends CuTaglet {

    /** the name of the tag */
    public static final String NAME = "cu.latex";

    @Override
    public String getName() {
        return NAME;
    }

    @Override
    protected String render(String text, Element element) {
        return "<span class=\"cu-latex\">" + escape(text) + "</span>";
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
            return "<span class=\"cu-latex cu-latex-block\">" + escape(text) + "</span>";
        }
    }
}
