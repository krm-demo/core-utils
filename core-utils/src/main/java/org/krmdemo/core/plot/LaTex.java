package org.krmdemo.core.plot;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * One formula, written once in TeX, for every output, so TeX stays transparent: the template or the code says
 * what the formula is, and each output asks for its own form, with the same colors, symbols and text everywhere.
 * <pre>
 *   [(${ cu.tex(f.tex).svg() })]                 an SVG picture: the letters are paths, no font is needed
 *   [(${ cu.tex(f.tex).html() })]                the same SVG inline in an HTML page
 *   &lt;g th:utext="${ cu.tex(f.tex).size(28).paths(430, 132, 'middle') }"/&gt;   inside your own SVG
 *   [(${ cu.tex(f.tex).md() })]                  $...$ for GitHub Markdown (its MathJax); colors C0..C9 as #hex
 *   [(${ cu.tex(f.tex).mdBlock() })]             $$...$$ on a line of its own
 *   [(${ cu.tex(f.tex).katex() })]               the TeX for KaTeX or MathJax in your own page
 *   [(${ cu.tex(f.tex) })]                       plain Unicode text (x², α₁): alt texts, the terminal, th-tool eval
 * </pre>
 * SVG and HTML come from one layout ({@link TexLayout}: TeX's rules, Latin Modern glyphs as paths) and are identical
 * in every browser and viewer. Markdown on GitHub is drawn by GitHub's MathJax from the same TeX, in the same
 * Computer Modern style. {@link #text(String)} is the same for plain text in any language (no TeX in it).
 */
public final class LaTex {

    private static final Pattern COLOR = Pattern.compile("\\\\(?:color|textcolor)\\{\\s*([^}]*)}");

    private final String source;
    private final double fontSize;
    /** {@code null} - TeX math; {@link SvgGlyphs#RM}, {@link SvgGlyphs#BF} - plain text */
    private final String textFont;

    private LaTex(String source, double fontSize, String textFont) {
        this.source = source == null ? "" : source;
        this.fontSize = fontSize;
        this.textFont = textFont;
    }

    /**
     * @param tex a formula in TeX (the subset of {@link LaTexSvg}; colors with {@code \color{C3}{i}})
     * @return the formula
     */
    public static LaTex of(String tex) {
        return new LaTex(tex, 28, null);
    }

    /**
     * @param text plain text in any language (English, Russian, Spanish ...): every character as written
     * @return the text, drawn with the same (Computer Modern) letters as the formulas
     */
    public static LaTex text(String text) {
        return new LaTex(text, 16, SvgGlyphs.RM);
    }

    /**
     * @param size the font size of {@link #svg()}, {@link #html()} and {@link #paths}, in pixels
     * @return the same formula at that size
     */
    public LaTex size(double size) {
        return new LaTex(source, size, textFont);
    }

    /**
     * @param maxWidth the most it may take, px
     * @return the same at a smaller size when it is wider (a long word of another language in a fixed card)
     */
    public LaTex fit(double maxWidth) {
        double w = width();
        return w <= maxWidth || w == 0 ? this : size(fontSize * maxWidth / w);
    }

    /** @return the same text in bold (for {@link #text(String)}; a formula uses {@code \mathbf{...}}) */
    public LaTex bold() {
        return new LaTex(source, fontSize, textFont == null ? null : SvgGlyphs.BF);
    }

    /** @return the TeX (or the text) as written */
    public String source() {
        return source;
    }

    private TexLayout.Box box() {
        return TexLayout.layout(source, textFont);
    }

    /**
     * @param x      where it starts (its middle, its end: after {@code anchor})
     * @param y      the baseline
     * @param anchor {@code start}, {@code middle} or {@code end}, like SVG's {@code text-anchor}
     * @return {@code <path>} elements for an SVG of your own; the default color is the fill of the parent
     */
    public String paths(double x, double y, String anchor) {
        return TexLayout.svg(box(), x, y, fontSize, anchor);
    }

    /**
     * @param x where it starts
     * @param y the baseline
     * @return {@code <path>} elements, see {@link #paths(double, double, String)}
     */
    public String paths(double x, double y) {
        return paths(x, y, "start");
    }

    /** @return the width, in pixels at {@link #size(double)} */
    public double width() {
        return box().w * fontSize;
    }

    /** @return the height above the baseline, in pixels */
    public double ascent() {
        return box().h * fontSize;
    }

    /** @return the depth below the baseline, in pixels */
    public double descent() {
        return box().d * fontSize;
    }

    /** @return plain Unicode text: x², α₁, 1/(1 + e^(−x)) */
    public String plain() {
        return textFont != null ? source : LaTexSvg.toPlain(source);
    }

    /** @return the TeX for MathJax and KaTeX: the same formula, colors C0..C9 as #hex */
    public String katex() {
        return textFont != null ? "\\text{" + source.replaceAll("([{}$%#&_\\\\])", "\\\\$1") + "}" : LaTexSvg.mathJax(source);
    }

    /** @return {@code $...$}: inline math of GitHub Markdown (the text itself for {@link #text(String)}) */
    public String md() {
        return textFont != null ? source : "$" + katex() + "$";
    }

    /** @return {@code $$...$$}: display math of GitHub Markdown */
    public String mdBlock() {
        return "$$" + katex() + "$$";
    }

    /**
     * @return the colors of the formula as CSS colors (#hex for C0..C9), in order: the same in every output
     */
    public Set<String> colors() {
        Set<String> colors = new LinkedHashSet<>();
        if (textFont == null) {
            Matcher m = COLOR.matcher(source);
            while (m.find()) {
                colors.add(LaTexSvg.cssColor(m.group(1)));
            }
        }
        return colors;
    }

    /**
     * @return a standalone SVG of the formula: paths only, light or dark after the viewer
     */
    public String svg() {
        TexLayout.Box box = box();
        double pad = fontSize * 0.3;
        int width = (int) Math.ceil(box.w * fontSize + 2 * pad);
        int height = (int) Math.ceil((box.h + box.d) * fontSize + 2 * pad);
        return String.format(Locale.ROOT, """
            <svg xmlns="http://www.w3.org/2000/svg" width="%d" height="%d" viewBox="0 0 %d %d" role="img" aria-label="%s">
            <style>.ink{fill:#262626}@media (prefers-color-scheme: dark){.ink{fill:#e6edf3}}</style>
            <g class="ink">%s</g>
            </svg>
            """, width, height, width, height, LaTexSvg.escape(plain()),
            TexLayout.svg(box, pad, pad + box.h * fontSize, fontSize, "start"));
    }

    /**
     * @return the same SVG as {@link #svg()}, for an HTML page (nothing to load: no fonts, no scripts)
     */
    public String html() {
        return svg().strip();
    }

    /** @return the plain text, so a formula reads well in a terminal ({@code th-tool eval "cu.tex('x^2')"}) */
    @Override
    public String toString() {
        return plain();
    }

    /**
     * @param tex formulas
     * @return them, for one template loop
     */
    public static List<LaTex> all(List<String> tex) {
        return tex.stream().map(LaTex::of).toList();
    }
}
