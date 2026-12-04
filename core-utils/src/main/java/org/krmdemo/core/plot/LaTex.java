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
 *   [(${ cu.tex(f.tex).svg() })]        an SVG picture (embedded fonts: the same in every viewer)
 *   [(${ cu.tex(f.tex).html() })]       the same SVG inline in an HTML page; the page embeds the fonts once:
 *                                       {@code <style th:utext="${cu.fontFaces()}"></style>}
 *   [(${ cu.tex(f.tex).md() })]         $...$ for GitHub Markdown (its MathJax); colors C0..C9 as #hex
 *   [(${ cu.tex(f.tex).mdBlock() })]    $$...$$ on a line of its own
 *   [(${ cu.tex(f.tex).katex() })]      the TeX for KaTeX or MathJax in your own page
 *   [(${ cu.tex(f.tex) })]              plain Unicode text (x², α₁): alt texts, the terminal, th-tool eval
 * </pre>
 * SVG and HTML come from one renderer ({@link LaTexSvg}) and are identical; Markdown on GitHub is drawn by GitHub's
 * MathJax from the same TeX, so it has the same symbols and colors, with MathJax's own layout (a stacked fraction
 * where the SVG writes {@code a/b}). For a formula that must look exactly the same in Markdown too, put the SVG in:
 * {@code ![formula](formula.svg)}.
 */
public final class LaTex {

    private static final Pattern COLOR = Pattern.compile("\\\\(?:color|textcolor)\\{\\s*([^}]*)}");

    private final String source;
    private final int fontSize;

    private LaTex(String source, int fontSize) {
        this.source = source == null ? "" : source;
        this.fontSize = fontSize;
    }

    /**
     * @param tex a formula in TeX (the subset of {@link LaTexSvg}; colors with {@code \color{C3}{i}})
     * @return the formula
     */
    public static LaTex of(String tex) {
        return new LaTex(tex, 28);
    }

    /**
     * @param size the font size of {@link #svg()} and {@link #html()}, in pixels
     * @return the same formula at that size
     */
    public LaTex size(int size) {
        return new LaTex(source, size);
    }

    /** @return the TeX as written */
    public String source() {
        return source;
    }

    /** @return the content of an SVG {@code <text>}: tspans */
    public String tspans() {
        return LaTexSvg.toTspans(source);
    }

    /** @return plain Unicode text: x², α₁, 1/(1 + e^(−x)) */
    public String plain() {
        return LaTexSvg.toPlain(source);
    }

    /** @return the TeX for MathJax and KaTeX: the same formula, colors C0..C9 as #hex */
    public String katex() {
        return LaTexSvg.mathJax(source);
    }

    /** @return {@code $...$}: inline math of GitHub Markdown */
    public String md() {
        return "$" + katex() + "$";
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
        Matcher m = COLOR.matcher(source);
        while (m.find()) {
            colors.add(LaTexSvg.cssColor(m.group(1)));
        }
        return colors;
    }

    /**
     * @return a standalone SVG of the formula, with embedded fonts, light or dark after the viewer
     */
    public String svg() {
        return svg(true);
    }

    private String svg(boolean embedFonts) {
        int width = (int) Math.ceil(plain().length() * fontSize * 0.62) + 2 * fontSize;
        int height = (int) Math.ceil(fontSize * 2.4);
        return String.format(Locale.ROOT, """
            <svg xmlns="http://www.w3.org/2000/svg" width="%d" height="%d" viewBox="0 0 %d %d" font-family="%s" \
            role="img" aria-label="%s">
            <style>%s.ink{fill:#262626}@media (prefers-color-scheme: dark){.ink{fill:#e6edf3}}</style>
            <text class="ink" x="%d" y="%d" text-anchor="middle" font-size="%d">%s</text>
            </svg>
            """, width, height, width, height, SvgFonts.SANS, LaTexSvg.escape(plain()), embedFonts ? SvgFonts.fontFaces() : "",
            width / 2, (int) Math.round(height * 0.62), fontSize, tspans());
    }

    /**
     * @return the same SVG as {@link #svg()} for an HTML page, without the fonts: a page with many formulas embeds
     * them once ({@link SvgFonts#fontFaces()} in its {@code <style>}), or the viewer's fonts are used
     */
    public String html() {
        return svg(false).strip();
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
