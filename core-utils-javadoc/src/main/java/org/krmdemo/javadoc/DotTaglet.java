package org.krmdemo.javadoc;

import javax.lang.model.element.Element;

/**
 * {@code {@cu.dot graph}} - a graph in the <a href="https://graphviz.org/doc/info/lang.html">DOT language</a>
 * of Graphviz, drawn in the browser by Viz.js (Graphviz compiled to WebAssembly, see {@code cu-javadoc.js}).
 * Braces inside the tag are fine as long as they are balanced:
 * {@snippet :
 * /**
 *  * The states of an order:
 *  * {@cu.dot digraph { rankdir=LR; new -> paid -> shipped; paid -> refunded }}
 *  *}
 * }
 * Without JavaScript the reader sees the DOT source.
 */
public class DotTaglet extends CuTaglet {

    /** the name of the tag */
    public static final String NAME = "cu.dot";

    @Override
    public String getName() {
        return NAME;
    }

    @Override
    protected String render(String text, Element element) {
        if (text.isEmpty()) {
            return error(NAME, "the graph is missing");
        }
        return "<pre class=\"cu-dot\">" + escape(text) + "</pre>";
    }
}
