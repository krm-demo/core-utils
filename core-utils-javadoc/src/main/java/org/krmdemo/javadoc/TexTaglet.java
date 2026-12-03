package org.krmdemo.javadoc;

import javax.lang.model.element.Element;

/**
 * {@code {@cu.tex formula}} - a LaTeX formula inside the text, like {@code {@cu.tex O(n \log n)}}.
 * The formula is rendered in the browser by KaTeX (see {@code cu-javadoc.js}); without JavaScript
 * the reader still sees the LaTeX source.
 */
public class TexTaglet extends CuTaglet {

    /** the name of the tag */
    public static final String NAME = "cu.tex";

    @Override
    public String getName() {
        return NAME;
    }

    @Override
    protected String render(String text, Element element) {
        return "<span class=\"cu-tex\">" + escape(text) + "</span>";
    }

    /**
     * {@code {@cu.tex.block formula}} - a LaTeX formula on a line of its own, centered.
     */
    public static class Block extends CuTaglet {

        /** the name of the tag */
        public static final String NAME = "cu.tex.block";

        @Override
        public String getName() {
            return NAME;
        }

        @Override
        protected String render(String text, Element element) {
            return "<span class=\"cu-tex cu-tex-block\">" + escape(text) + "</span>";
        }
    }
}
