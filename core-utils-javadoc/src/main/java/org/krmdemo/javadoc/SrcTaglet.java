package org.krmdemo.javadoc;

import javax.lang.model.element.Element;

/**
 * {@code {@cu.src}} - a link to the source of the documented element on GitHub, at the line where it starts
 * and at the exact tag or commit of the build ({@code cu.repo.ref}). An optional text replaces the default label:
 * {@code {@cu.src see how it works}}.
 */
public class SrcTaglet extends CuTaglet {

    /** the name of the tag */
    public static final String NAME = "cu.src";

    @Override
    public String getName() {
        return NAME;
    }

    @Override
    protected String render(String text, Element element) {
        SourcePosition position = sourcePosition(element);
        if (position == null) {
            return error(NAME, "no source for this element");
        }
        String url = repoFileUrl(position.relativePath(), position.line());
        String label = text.isEmpty()
            ? position.relativePath().substring(position.relativePath().lastIndexOf('/') + 1)
                + (position.line() > 0 ? ":" + position.line() : "")
            : text;
        if (url == null) {
            return "<code class=\"cu-src\">" + escape(label) + "</code>";
        }
        return "<a class=\"cu-src\" href=\"" + escape(url) + "\" title=\"" + escape(position.relativePath())
            + " on GitHub (" + escape(setting(PROP_REPO_REF, "main")) + ")\">" + escape(label) + "</a>";
    }
}
