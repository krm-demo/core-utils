package org.krmdemo.core.dump;

import java.util.Objects;

/**
 * A piece of a dumped line: its {@link Kind} decides how a {@link DumpTheme} colors it,
 * the {@link #text()} is the raw, unescaped text (renderers escape it for their target).
 *
 * Two marks change how it looks on top of its kind: {@link #readOnly()} (a property that Jackson writes but cannot
 * read back, see {@link org.krmdemo.core.json.JsonReadOnly}) and {@link #highlighted()} (chosen by a JsonPath).
 *
 * @param kind        what this piece is
 * @param text        raw text of this piece
 * @param readOnly    a part of a read-only property
 * @param highlighted a part of something highlighted
 * <p>Source: {@cu.src} &middot; tests: {@cu.tested}</p>
 */
public record DumpToken(Kind kind, String text, boolean readOnly, boolean highlighted) {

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
     * @param kind        what this piece is
     * @param text        raw text of this piece
     * @param readOnly    a part of a read-only property
     * @param highlighted a part of something highlighted
     */
    public DumpToken {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(text, "text");
    }

    /**
     * @param kind what this piece is
     * @param text raw text of this piece
     */
    public DumpToken(Kind kind, String text) {
        this(kind, text, false, false);
    }

    /**
     * @param readOnly    a part of a read-only property
     * @param highlighted a part of something highlighted
     * @return this piece with these marks (spaces never take marks)
     */
    public DumpToken marked(boolean readOnly, boolean highlighted) {
        return kind == Kind.SPACE || (readOnly == this.readOnly && highlighted == this.highlighted)
            ? this : new DumpToken(kind, text, readOnly, highlighted);
    }

    static DumpToken punct(String text) {
        return new DumpToken(Kind.PUNCT, text);
    }

    static DumpToken space(String text) {
        return new DumpToken(Kind.SPACE, text);
    }
}
