package org.krmdemo.core.plot;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The outlines of the letters that {@link LaTeXSvg} draws: Latin Modern (the OpenType Computer Modern of LaTeX, GUST
 * Font License) and the matching AMS Computer Modern Cyrillic (SIL Open Font License). An SVG made with them has no
 * text and refers to no font: every letter is a {@code <path>}, so it looks the same in every browser, on GitHub, in
 * Inkscape and in a PDF.
 * <p>
 * The table {@code glyphs/latin-modern.glyphs} is made by {@code core-utils/src/fonts/make_glyphs.py}.
 */
final class SvgGlyphs {

    /** upright: Latin Modern Math, Cyrillic from AMS wncyr10 */
    static final String RM = "rm";
    /** math italic: {@code x} is drawn as U+1D465 */
    static final String IT = "it";
    /** bold: LM Roman 10 Bold, AMS wncyb10 */
    static final String BF = "bf";

    /**
     * One glyph, in 1/1000 em, y down, the origin on the baseline.
     *
     * @param advance the width
     * @param x0      the left of the ink
     * @param y0      the top of the ink (negative above the baseline)
     * @param x1      the right of the ink
     * @param y1      the bottom of the ink
     * @param ops     path commands: M L C Q Z
     * @param coords  their coordinates, in order
     */
    record Glyph(int advance, int x0, int y0, int x1, int y1, char[] ops, int[] coords) {
    }

    private static final Map<String, Glyph> GLYPHS = new HashMap<>();
    private static final List<Glyph> RADICALS = new ArrayList<>();
    private static final Map<String, Integer> CONSTANTS = new HashMap<>();

    static {
        try (InputStream in = SvgGlyphs.class.getResourceAsStream("glyphs/latin-modern.glyphs")) {
            if (in == null) {
                throw new IllegalStateException("glyphs/latin-modern.glyphs is not on the class path");
            }
            BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            for (String line = reader.readLine(); line != null; line = reader.readLine()) {
                if (line.isBlank() || line.startsWith("#")) {
                    continue;
                }
                String[] t = line.split(" ");
                if (t[0].equals("const")) {
                    CONSTANTS.put(t[1], Integer.parseInt(t[2]));
                } else if (t[0].equals("rad")) {
                    RADICALS.add(parse(t));
                } else {
                    GLYPHS.put(t[0] + Integer.parseInt(t[1], 16), parse(t));
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private SvgGlyphs() {
    }

    private static Glyph parse(String[] t) {
        int n = t.length - 7;
        StringBuilder ops = new StringBuilder();
        int[] coords = new int[n];
        int k = 0;
        for (int i = 7; i < t.length; i++) {
            String s = t[i];
            if (!s.isEmpty() && Character.isLetter(s.charAt(0))) {
                ops.append(s.charAt(0));
                s = s.substring(1);
            }
            if (!s.isEmpty()) {
                coords[k++] = Integer.parseInt(s);
            }
        }
        return new Glyph(Integer.parseInt(t[2]), Integer.parseInt(t[3]), Integer.parseInt(t[4]),
            Integer.parseInt(t[5]), Integer.parseInt(t[6]), ops.toString().toCharArray(), java.util.Arrays.copyOf(coords, k));
    }

    /**
     * @param set       {@link #RM}, {@link #IT} or {@link #BF}
     * @param codePoint a character
     * @return its glyph, or {@code null} when the fonts have none
     */
    static Glyph get(String set, int codePoint) {
        return GLYPHS.get(set + codePoint);
    }

    /**
     * @param codePoint a character
     * @return its monospace glyph from DejaVu Sans Mono (Greek, Cyrillic, arrows, symbols, dingbats), scaled to the
     *         advance of LM Mono 10, or {@code null}; the file is read the first time a terminal picture needs it
     */
    static Glyph monoSymbol(int codePoint) {
        return MonoSymbols.GLYPHS.get(codePoint);
    }

    /** the glyphs of dejavu-mono.glyphs (made by core-utils/src/fonts/make_mono_symbols.py), read on first use */
    private static final class MonoSymbols {
        static final Map<Integer, Glyph> GLYPHS = new HashMap<>();

        static {
            try (InputStream in = SvgGlyphs.class.getResourceAsStream("glyphs/dejavu-mono.glyphs")) {
                if (in == null) {
                    throw new IllegalStateException("glyphs/dejavu-mono.glyphs is not on the class path");
                }
                BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
                for (String line = reader.readLine(); line != null; line = reader.readLine()) {
                    if (!line.isBlank() && !line.startsWith("#")) {
                        String[] t = line.split(" ");
                        GLYPHS.put(Integer.parseInt(t[1], 16), parse(t));
                    }
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
    }

    /** @return the radical sign, from the text size up (each one taller) */
    static List<Glyph> radicals() {
        return RADICALS;
    }

    /**
     * @param name a constant of the MATH table of Latin Modern Math, like {@code SuperscriptShiftUp}
     * @return its value in em
     */
    static double constant(String name) {
        Integer v = CONSTANTS.get(name);
        if (v == null) {
            throw new IllegalArgumentException("no MATH constant " + name);
        }
        return v / 1000.0;
    }
}
