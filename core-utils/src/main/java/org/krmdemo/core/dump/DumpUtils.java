package org.krmdemo.core.dump;

import org.krmdemo.core.json.CuJson;

import org.krmdemo.cu.CU;

/**
 * Shortcuts to {@link CuDump} for the most common cases: an object as JSON or YAML text, HTML or SVG
 * with the default {@link DumpTheme#LIGHT} colors. Use {@link CuDump} directly for other themes, ANSI colors
 * or a terminal-window frame.
 * <p>Source: {@cu.src} &middot; tests: {@cu.tested}</p>
 */
@CU
public final class DumpUtils {

    private DumpUtils() {
        throw new UnsupportedOperationException("Cannot instantiate utility-class " + getClass().getName());
    }

    /**
     * @param value object to dump
     * @return JSON text of the object, ending with a line separator
     */
    public static String dumpAsJsonTxt(Object value) {
        return CuDump.json(value).text();
    }

    /**
     * JSON to store, send or compare, not to read with eyes: one line without spaces, and without the read-only
     * properties (what Jackson writes but cannot read back, like a derived {@code getDurationText()}), so
     * {@code CuJson.jsonValueFromString(dumpAsJsonString(x), X.class)} gives {@code x} back.
     * See {@link org.krmdemo.core.json.JsonReadOnly}.
     *
     * @param value object to dump
     * @return compact JSON of the object, without a line separator
     */
    public static String dumpAsJsonString(Object value) {
        return CuJson.jsonString(value);
    }

    /**
     * @param before the left value: an object, a map, a list
     * @param after  the right value
     * @return what was added, removed and changed: {@code cu.reconcile(a, b).changes},
     *         {@code cu.reconcile(a, b).yaml().text()}, with {@code .ignore(...)}, {@code .matchBy(...)},
     *         {@code .unordered(...)}
     */
    public static CuReconcile reconcile(Object before, Object after) {
        return CuReconcile.of(before, after);
    }

    /**
     * @param value object to dump
     * @return JSON of the object as an HTML fragment ({@code <pre>} with colored spans)
     */
    public static String dumpAsJsonHtml(Object value) {
        return CuDump.json(value).html();
    }

    /**
     * @param value object to dump
     * @return JSON of the object as an SVG picture
     */
    public static String dumpAsJsonSvg(Object value) {
        return CuDump.json(value).svg();
    }

    /**
     * @param value object to dump
     * @return YAML text of the object, ending with a line separator
     */
    public static String dumpAsYamlTxt(Object value) {
        return CuDump.yaml(value).text();
    }

    /**
     * @param value object to dump
     * @return YAML of the object as an HTML fragment ({@code <pre>} with colored spans)
     */
    public static String dumpAsYamlHtml(Object value) {
        return CuDump.yaml(value).html();
    }

    /**
     * @param value object to dump
     * @return YAML of the object as an SVG picture
     */
    public static String dumpAsYamlSvg(Object value) {
        return CuDump.yaml(value).svg();
    }

    /**
     * @param ansiText text with ANSI escape sequences, like the colored output of a command, or an asciinema
     *                 recording ({@code .cast}), which {@link CuAnsi#svg()} then plays back
     * @return that text ready to render: {@code cu.ansi(out).html()}, {@code cu.ansi(out).terminal("$ ls").svg()},
     *         with {@code .theme(...)}, {@code .fontSize(...)}, {@code .typed(0.4)} for lines that appear one by one
     */
    public static CuAnsi ansi(String ansiText) {
        return CuAnsi.isCast(ansiText) ? CuAnsi.cast(ansiText) : CuAnsi.of(ansiText);
    }

    /**
     * @param ansiText text with ANSI escape sequences
     * @return the text without them, as a terminal shows it
     */
    public static String ansiStrip(String ansiText) {
        return CuAnsi.strip(ansiText);
    }

    /**
     * @param ansiText text with ANSI escape sequences
     * @return the text as an HTML fragment ({@code <pre>} with styled spans)
     */
    public static String ansiToHtml(String ansiText) {
        return CuAnsi.of(ansiText).html();
    }

    /**
     * @param ansiText text with ANSI escape sequences
     * @return the text as an SVG picture
     */
    public static String ansiToSvg(String ansiText) {
        return CuAnsi.of(ansiText).svg();
    }
}
