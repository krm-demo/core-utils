package org.krmdemo.core.dump;

import org.krmdemo.cu.CuUtility;

/**
 * Shortcuts to {@link Dump} for the most common cases: an object as JSON or YAML text, HTML or SVG
 * with the default {@link Theme#LIGHT} colors. Use {@link Dump} directly for other themes, ANSI colors
 * or a terminal-window frame.
 * <p>Source: {@cu.src} &middot; tests: {@cu.tested}</p>
 */
@CuUtility
public final class DumpUtils {

    private DumpUtils() {
        throw new UnsupportedOperationException("Cannot instantiate utility-class " + getClass().getName());
    }

    /**
     * @param value object to dump
     * @return JSON text of the object, ending with a line separator
     */
    public static String dumpAsJsonTxt(Object value) {
        return Dump.json(value).text();
    }

    /**
     * @param value object to dump
     * @return JSON of the object as an HTML fragment ({@code <pre>} with colored spans)
     */
    public static String dumpAsJsonHtml(Object value) {
        return Dump.json(value).html();
    }

    /**
     * @param value object to dump
     * @return JSON of the object as an SVG picture
     */
    public static String dumpAsJsonSvg(Object value) {
        return Dump.json(value).svg();
    }

    /**
     * @param value object to dump
     * @return YAML text of the object, ending with a line separator
     */
    public static String dumpAsYamlTxt(Object value) {
        return Dump.yaml(value).text();
    }

    /**
     * @param value object to dump
     * @return YAML of the object as an HTML fragment ({@code <pre>} with colored spans)
     */
    public static String dumpAsYamlHtml(Object value) {
        return Dump.yaml(value).html();
    }

    /**
     * @param value object to dump
     * @return YAML of the object as an SVG picture
     */
    public static String dumpAsYamlSvg(Object value) {
        return Dump.yaml(value).svg();
    }
}
