package org.krmdemo.core.plot;

import org.krmdemo.cu.CU;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The fonts of the SVG that core-utils makes ({@link CuPlot}, {@link LaTex}, {@link org.krmdemo.core.dump.CuDump}):
 * subsets of DejaVu Sans (matplotlib's default font) and DejaVu Sans Mono, embedded as {@code @font-face} with a
 * data URI. A picture then looks the same in every browser, on GitHub and in SVG viewers, whatever fonts the
 * machine has: without them a Mac or a Windows machine falls back to another font, with other widths, and
 * characters like {@code ⁄} may be missing. About 19 KB per face (WOFF); the subsets and their license are in
 * {@code org/krmdemo/core/plot/fonts/}.
 */
@CU
public final class SvgFonts {

    /** the sans-serif stack: the embedded font first, then fonts with similar widths */
    public static final String SANS = "'cu-sans', 'DejaVu Sans', 'Helvetica Neue', Helvetica, Arial, sans-serif";

    /** the monospace stack: the embedded font first */
    public static final String MONO = "'cu-mono', 'DejaVu Sans Mono', ui-monospace, Menlo, Consolas, 'Liberation Mono', monospace";

    private static final Map<String, String> CACHE = new ConcurrentHashMap<>();

    private SvgFonts() {
    }

    /**
     * @return the {@code @font-face} rules of {@code cu-sans}: regular and italic (math variables)
     */
    public static String fontFaces() {
        return face("cu-sans", "DejaVuSans.woff", "normal", "normal")
            + face("cu-sans", "DejaVuSans-Oblique.woff", "italic", "normal");
    }

    /**
     * @return the {@code @font-face} rule of the bold {@code cu-sans}, for pictures with bold text
     */
    public static String boldFontFace() {
        return face("cu-sans", "DejaVuSans-Bold.woff", "normal", "bold");
    }

    /**
     * @return the {@code @font-face} rule of {@code cu-mono}
     */
    public static String monoFontFaces() {
        return face("cu-mono", "DejaVuSansMono.woff", "normal", "normal");
    }

    private static String face(String family, String file, String style, String weight) {
        return "@font-face{font-family:'" + family + "';font-style:" + style + ";font-weight:" + weight
            + ";src:url(data:font/woff;base64," + CACHE.computeIfAbsent(file, SvgFonts::base64) + ") format('woff')}";
    }

    private static String base64(String file) {
        try (InputStream in = SvgFonts.class.getResourceAsStream("fonts/" + file)) {
            if (in == null) {
                throw new IllegalStateException("the font resource fonts/" + file + " is missing");
            }
            return Base64.getEncoder().encodeToString(in.readAllBytes());
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }
}
