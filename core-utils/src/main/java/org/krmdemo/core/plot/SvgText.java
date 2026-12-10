package org.krmdemo.core.plot;

import java.util.Map;
import java.util.TreeMap;

/**
 * Text for SVG pictures without fonts: the letters are paths (Latin Modern, the Computer Modern of LaTeX), so a
 * picture looks the same in every browser, on GitHub, in Inkscape and in a PDF, and nothing can get lost.
 * <ul>
 *     <li>formulas and labels: {@link LaTeX#paths(double, double, String)}, {@link LaTeXSvg#toPaths};</li>
 *     <li>plain text in any language: {@link LaTeX#text(String)};</li>
 *     <li>monospace (code, JSON, YAML): {@link #mono(String, double, double, double, String)}.</li>
 * </ul>
 * <p>Source: {@cu.src} &middot; tests: {@cu.tested}</p>
 */
public final class SvgText {

    /** the width of a character of LM Mono 10, in em */
    public static final double MONO_ADVANCE = LaTeXLayout.MONO_ADVANCE;

    /**
     * @param cp a code point
     * @return how many cells of a terminal it takes: 2 for East Asian wide and full-width characters and emoji
     *         (CJK, Hangul, kana, full-width forms, the emoji blocks), 0 for combining marks and zero-width
     *         characters, 1 for every other one (the approximation of {@code wcwidth} that terminals use)
     */
    public static int cellWidth(int cp) {
        int type = Character.getType(cp);
        if (type == Character.NON_SPACING_MARK || type == Character.ENCLOSING_MARK || type == Character.FORMAT
            || cp == 0x200B) {
            return 0;
        }
        boolean wide = cp >= 0x1100 && cp <= 0x115F          // Hangul Jamo
            || cp >= 0x2E80 && cp <= 0x303E                  // CJK radicals, punctuation
            || cp >= 0x3041 && cp <= 0x33FF                  // kana, CJK compatibility
            || cp >= 0x3400 && cp <= 0x4DBF                  // CJK extension A
            || cp >= 0x4E00 && cp <= 0x9FFF                  // CJK unified ideographs
            || cp >= 0xA000 && cp <= 0xA4CF                  // Yi
            || cp >= 0xAC00 && cp <= 0xD7A3                  // Hangul syllables
            || cp >= 0xF900 && cp <= 0xFAFF                  // CJK compatibility ideographs
            || cp >= 0xFE30 && cp <= 0xFE4F                  // CJK compatibility forms
            || cp >= 0xFF00 && cp <= 0xFF60                  // full-width forms
            || cp >= 0xFFE0 && cp <= 0xFFE6
            || cp >= 0x1F300 && cp <= 0x1F64F                // emoji: pictographs, emoticons
            || cp >= 0x1F680 && cp <= 0x1F6FF                // transport and map
            || cp >= 0x1F900 && cp <= 0x1F9FF                // supplemental symbols and pictographs
            || cp >= 0x1FA70 && cp <= 0x1FAFF
            || cp >= 0x20000 && cp <= 0x3FFFD;               // CJK extensions B and later
        return wide ? 2 : 1;
    }

    /**
     * @param text a line of text
     * @return how many cells of a terminal it takes ({@link #cellWidth} of each character)
     */
    public static int cellWidth(String text) {
        return text.codePoints().map(SvgText::cellWidth).sum();
    }

    private SvgText() {
    }

    /**
     * @param text  one line of monospace text
     * @param x     the left of the first character
     * @param y     the baseline
     * @param size  the font size, px (a character is {@link #MONO_ADVANCE} of it wide)
     * @param attrs attributes of the {@code <path>}, like {@code class="k"} or {@code style="fill:#c00"} ("" - none)
     * @return a {@code <path>} with all the letters, or "" for blank text
     */
    public static String mono(String text, double x, double y, double size, String attrs) {
        return LaTeXLayout.mono(text, x, y, size, attrs);
    }

    /**
     * Monospace text for long pictures (a terminal, a log): each character is drawn once, in {@code <defs>}, and
     * placed with {@code <use>} wherever it occurs, so the picture grows by a short element per character, not by
     * the outline of its glyph. The ids ({@code cu-mono-<size>-<code point>}) are the same for the same glyph at the
     * same size, so several such pictures can be put into one HTML page.
     */
    public static final class MonoGlyphs {
        private final double size;
        private final Map<Integer, String> glyphs = new TreeMap<>();

        /**
         * @param size the font size, px
         */
        public MonoGlyphs(double size) {
            this.size = size;
        }

        /**
         * @param text  one line of monospace text
         * @param x     the left of the first character
         * @param y     the baseline
         * @param attrs attributes of the group of the characters, like {@code style="fill:#c00"} ("" - none)
         * @return a {@code <g>} with a {@code <use>} per character, or "" for blank text; box drawing and block
         *         characters are drawn as lines and rectangles that fill the cell, any other character without a
         *         glyph as an empty box, so the picture never needs a font ({@link SvgRaster} draws it)
         */
        public String text(String text, double x, double y, String attrs) {
            StringBuilder sb = new StringBuilder();
            int[] cps = text.codePoints().toArray();
            int column = 0;
            for (int i = 0; i < cps.length; i++) {
                double cell = x + column * MONO_ADVANCE * size;
                column += cellWidth(cps[i]);
                String d = glyphs.containsKey(cps[i]) ? glyphs.get(cps[i]) : glyph(cps[i]);
                if (!d.isEmpty()) {
                    glyphs.put(cps[i], d);
                    sb.append("<use href=\"#").append(id(cps[i])).append("\" x=\"").append(LaTeXLayout.n(cell))
                        .append("\" y=\"").append(LaTeXLayout.n(y)).append("\"/>");
                }
            }
            if (sb.isEmpty()) {
                return "";
            }
            String at = attrs == null || attrs.isBlank() ? "" : " " + attrs.strip();
            return "<g" + at + ">" + sb + "</g>";
        }

        /**
         * @return {@code <defs>} with every glyph used so far (put it anywhere into the same SVG), or ""
         */
        public String defs() {
            if (glyphs.values().stream().allMatch(String::isEmpty)) {
                return "";
            }
            StringBuilder sb = new StringBuilder("<defs>");
            glyphs.forEach((cp, d) -> {
                if (!d.isEmpty()) {
                    sb.append("<path id=\"").append(id(cp)).append("\" d=\"").append(d).append("\"/>");
                }
            });
            return sb.append("</defs>").toString();
        }

        private String glyph(int cp) {
            String d = MonoCells.box(cp, MONO_ADVANCE * size, size);   // cells that join up, before any font
            if (d == null) {
                d = LaTeXLayout.monoGlyph(cp, size);
            }
            return d != null ? d : cellWidth(cp) == 0 ? "" : MonoCells.missing(cellWidth(cp) * MONO_ADVANCE * size, size);
        }

        private String id(int cp) {
            return "cu-mono-" + LaTeXLayout.n(size).replace('.', '_') + "-" + Integer.toHexString(cp);
        }
    }
}
