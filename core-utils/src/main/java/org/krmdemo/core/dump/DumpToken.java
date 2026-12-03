package org.krmdemo.core.dump;

import java.util.Objects;

/**
 * A piece of a dumped line: its {@link Kind} decides how a {@link DumpTheme} colors it,
 * the {@link #text()} is the raw, unescaped text (renderers escape it for their target).
 *
 * @param kind what this piece is
 * @param text raw text of this piece
 * <p>Source: {@cu.src} &middot; tests: {@cu.tested}</p>
 */
public record DumpToken(Kind kind, String text) {

    /**
     * Kinds of tokens that JSON and YAML layouts produce.
     */
    public enum Kind {
        /** braces, brackets, commas, colons, dashes, quotes */
        PUNCT,
        /** the name of an object property (mapping key) */
        KEY,
        /** a string value */
        STRING,
        /** a number value */
        NUMBER,
        /** {@code true} or {@code false} */
        BOOLEAN,
        /** {@code null} */
        NULL,
        /** spaces of indentation and around punctuation */
        SPACE
    }

    /**
     * @param kind what this piece is
     * @param text raw text of this piece
     */
    public DumpToken {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(text, "text");
    }

    static DumpToken punct(String text) {
        return new DumpToken(Kind.PUNCT, text);
    }

    static DumpToken space(String text) {
        return new DumpToken(Kind.SPACE, text);
    }
}
