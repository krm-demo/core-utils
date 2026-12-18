package org.krmdemo.core.plot;

import org.krmdemo.cu.CU;

import java.util.Map;
import java.util.regex.Pattern;

/**
 * LaTeX math for SVG, HTML and Markdown, with no fonts and no JavaScript: every letter of an SVG formula is a
 * {@code <path>} (Latin Modern, the Computer Modern of LaTeX), so it looks like LaTeX and the same everywhere.
 * <ul>
 *     <li>runs of one or two letters are math italic (variables: {@code x}, {@code 4ac}); words, digits and
 *         operators are upright; {@code -} becomes a real minus sign; LaTeX's spacing around {@code +}, {@code =};</li>
 *     <li>{@code x^2}, {@code x^{n+1}}, {@code a_1}, {@code a_{ij}}: superscripts and subscripts;</li>
 *     <li>{@code \alpha ... \omega}, {@code \Delta}, {@code \pi}: Greek letters;</li>
 *     <li>{@code \cdot \times \pm \mp \le \ge \ne \approx \infty \to \in \sum \int \partial \circ}: symbols;</li>
 *     <li>{@code \frac{a}{b}} stacked with a rule, {@code \sqrt{x}} with a radical sign and a bar,
 *         {@code \text{...}}, {@code \mathrm{...}}, {@code \mathbf{...}}; {@code $...$} delimiters are ignored, so
 *         {@code y = $x^2$} works too; words in any language (Latin, Cyrillic) are upright text.</li>
 * </ul>
 * Colors: {@code \color{red}{i}} or {@code \textcolor{#d62728}{i}}, with CSS names, {@code #hex}, or matplotlib's
 * {@code C0 ... C9}; GitHub renders the same {@code \color} in Markdown math, so one formula colors all outputs.
 * <p>
 * Anything else is shown as written, so a label never disappears.
 * <p>Source: {@cu.src} &middot; tests: {@cu.tested LaTeXCommandsTest}</p>
 */
@CU
public final class LaTeXSvg {

    private static final Pattern COLOR = Pattern.compile("#[0-9a-fA-F]{3,8}|[a-zA-Z]{3,20}|C[0-9]");

    private static final Map<String, String> SYMBOLS = Map.ofEntries(
        Map.entry("alpha", "α"), Map.entry("beta", "β"), Map.entry("gamma", "γ"), Map.entry("delta", "δ"),
        Map.entry("epsilon", "ε"), Map.entry("varepsilon", "ε"), Map.entry("zeta", "ζ"), Map.entry("eta", "η"),
        Map.entry("theta", "θ"), Map.entry("iota", "ι"), Map.entry("kappa", "κ"), Map.entry("lambda", "λ"),
        Map.entry("mu", "μ"), Map.entry("nu", "ν"), Map.entry("xi", "ξ"), Map.entry("pi", "π"),
        Map.entry("rho", "ρ"), Map.entry("sigma", "σ"), Map.entry("tau", "τ"), Map.entry("upsilon", "υ"),
        Map.entry("phi", "φ"), Map.entry("varphi", "φ"), Map.entry("chi", "χ"), Map.entry("psi", "ψ"),
        Map.entry("omega", "ω"), Map.entry("Gamma", "Γ"), Map.entry("Delta", "Δ"), Map.entry("Theta", "Θ"),
        Map.entry("Lambda", "Λ"), Map.entry("Xi", "Ξ"), Map.entry("Pi", "Π"), Map.entry("Sigma", "Σ"),
        Map.entry("Phi", "Φ"), Map.entry("Psi", "Ψ"), Map.entry("Omega", "Ω"),
        Map.entry("cdot", "·"), Map.entry("times", "×"), Map.entry("div", "÷"), Map.entry("pm", "±"),
        Map.entry("mp", "∓"), Map.entry("le", "≤"), Map.entry("leq", "≤"), Map.entry("ge", "≥"),
        Map.entry("geq", "≥"), Map.entry("ne", "≠"), Map.entry("neq", "≠"), Map.entry("approx", "≈"),
        Map.entry("equiv", "≡"), Map.entry("infty", "∞"), Map.entry("to", "→"), Map.entry("rightarrow", "→"),
        Map.entry("Rightarrow", "⇒"), Map.entry("in", "∈"), Map.entry("sum", "∑"), Map.entry("prod", "∏"),
        Map.entry("int", "∫"), Map.entry("partial", "∂"), Map.entry("circ", "∘"), Map.entry("degree", "°"),
        Map.entry("ldots", "…"), Map.entry("cdots", "⋯"), Map.entry("dots", "…"),
        Map.entry("vert", "|"), Map.entry("lvert", "|"), Map.entry("rvert", "|"), Map.entry("mid", " | "),
        Map.entry("Vert", "‖"), Map.entry("lVert", "‖"), Map.entry("rVert", "‖"), Map.entry("|", "‖"),
        Map.entry("bmod", "mod"), Map.entry("quad", " "), Map.entry(",", " "),
        Map.entry(" ", " "), Map.entry("{", "{"), Map.entry("}", "}"), Map.entry("%", "%"), Map.entry("$", "$"));

    /** two-letter English words, upright in a label; any other run of one or two letters is a product: 4ac */
    private static final java.util.Set<String> ENGLISH = java.util.Set.of(
        "of", "to", "in", "is", "it", "at", "by", "or", "if", "on", "as", "an", "be", "do", "no", "so", "up", "we",
        "vs", "my", "me", "he", "us", "go", "am");

    /** words that are written upright, like in LaTeX: \sin, \cos, \ln ... */
    private static final java.util.Set<String> OPERATOR_NAMES = java.util.Set.of(
        "sin", "cos", "tan", "cot", "arcsin", "arccos", "arctan", "sinh", "cosh", "tanh",
        "exp", "ln", "log", "lg", "min", "max", "lim", "det", "gcd");

    private LaTeXSvg() {
    }

    /**
     * @param latex    a label with LaTeX math, like {@code y = x^2 - 2x - 3} or {@code \alpha_1 \le \frac{\pi}{2}}
     * @param x      where the label starts (its middle, its end: after {@code anchor})
     * @param y      its baseline
     * @param size   the font size, px
     * @param anchor {@code start}, {@code middle} or {@code end}, like SVG's {@code text-anchor}
     * @return SVG {@code <path>} elements (no text, no font): the fill of the default color comes from the parent
     */
    public static String toPaths(String latex, double x, double y, double size, String anchor) {
        return LaTeXLayout.svg(LaTeXLayout.layout(latex, null), x, y, size, anchor);
    }

    /**
     * @param latex  a label with LaTeX math
     * @param size the font size, px
     * @return its width, px
     */
    public static double width(String latex, double size) {
        return LaTeXLayout.layout(latex, null).w * size;
    }

    /**
     * @param text plain text, in any language: no LaTeX in it
     * @return it, for every output: {@code cu.text('Euler’s number').size(14).bold().paths(75, 84, 'middle')}
     */
    public static LaTeX text(String text) {
        return LaTeX.text(text);
    }

    /**
     * @param latex a label with LaTeX math
     * @return the same label as plain Unicode text (for a {@code <title>} or a width estimate)
     */
    public static String toPlain(String latex) {
        return render(latex, Mode.PLAIN);
    }

    /** the text forms of a formula: what {@code \sqrt} looks like in each */
    enum Mode {
        /** {@code √(1 + x²)}: no bar, any font */
        PLAIN,
        /** {@code √1̅ ̅+̅ ̅x̅²̅}: U+0305 COMBINING OVERLINE after every character under the root */
        OVERLINE,
        /** {@code √ESC[53m1 + x²ESC[55m}: the terminal draws the bar (SGR 53); colors as 24-bit SGR */
        ANSI,
        /** a line of {@code ‾} over the radicand, the formula below */
        TWO_LINE
    }

    /** where the radicand of an outer root starts and ends in {@link Mode#TWO_LINE} (private use characters) */
    private static final char BAR_START = '\uE000';
    private static final char BAR_END = '\uE001';
    private static final char OVERLINE = '\u0305';
    private static final String ESC = "\u001B[";

    /**
     * @param latex a label with LaTeX math
     * @param mode  the text form
     * @return the label as text in that form
     */
    static String render(String latex, Mode mode) {
        StringBuilder out = new StringBuilder();
        Renderer renderer = new Renderer(latex == null ? "" : latex.replace("$", ""), out, mode);
        renderer.group(false, 0);
        String text = out.toString().replaceAll("<[^>]+>", "").replace("\u200B", "")
            .replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&amp;", "&");
        return mode == Mode.TWO_LINE ? twoLines(text) : text;
    }

    /** the bar line over the formula line: columns in terminal cells ({@link SvgText#cellWidth(int)}) */
    private static String twoLines(String marked) {
        StringBuilder formula = new StringBuilder();
        StringBuilder bar = new StringBuilder();
        boolean under = false;
        boolean any = false;
        for (int i = 0; i < marked.length(); ) {
            int cp = marked.codePointAt(i);
            i += Character.charCount(cp);
            if (cp == BAR_START || cp == BAR_END) {
                under = cp == BAR_START;
                any = true;
                continue;
            }
            formula.appendCodePoint(cp);
            bar.append((under ? "\u203E" : " ").repeat(SvgText.cellWidth(cp)));
        }
        return any ? bar.toString().stripTrailing() + "\n" + formula : formula.toString();
    }

    /** @return {@code text} with U+0305 after every character that has none yet (combining marks stay with theirs) */
    private static String overlined(String text) {
        StringBuilder sb = new StringBuilder();
        boolean open = false;                                  // a base character without its bar yet
        for (int i = 0; i < text.length(); ) {
            int cp = text.codePointAt(i);
            i += Character.charCount(cp);
            int type = Character.getType(cp);
            boolean mark = type == Character.NON_SPACING_MARK || type == Character.ENCLOSING_MARK;
            if (!mark && open) {
                sb.append(OVERLINE);
            }
            if (cp == OVERLINE) {
                open = false;
            } else if (!mark) {
                open = true;
            }
            sb.appendCodePoint(cp);
        }
        if (open) {
            sb.append(OVERLINE);
        }
        return sb.toString();
    }

    /** the eight basic colors of a terminal, for {@code \color{red}} in {@link Mode#ANSI} */
    private static final java.util.List<String> ANSI_NAMES = java.util.List.of(
        "black", "red", "green", "yellow", "blue", "magenta", "cyan", "white");

    /**
     * @param color a color of {@code \color{...}}
     * @return the SGR parameters of that foreground color: 24-bit for C0..C9 and #hex (the same color as the SVG),
     * 30..37 for the eight basic names; {@code null} for other names (the text keeps the color of the terminal)
     */
    static String ansiColor(String color) {
        String css = cssColor(color);
        if (css.matches("#[0-9a-fA-F]{6}") || css.matches("#[0-9a-fA-F]{3}")) {
            String hex = css.length() == 4
                ? "" + css.charAt(1) + css.charAt(1) + css.charAt(2) + css.charAt(2) + css.charAt(3) + css.charAt(3)
                : css.substring(1);
            int rgb = Integer.parseInt(hex, 16);
            return "38;2;" + (rgb >> 16 & 0xFF) + ";" + (rgb >> 8 & 0xFF) + ";" + (rgb & 0xFF);
        }
        int basic = ANSI_NAMES.indexOf(css.toLowerCase(java.util.Locale.ROOT));
        return basic < 0 ? null : String.valueOf(30 + basic);
    }

    /**
     * @param texts     labels with LaTeX math, like the lines of a caption
     * @param separator what goes between them
     * @return the labels as plain Unicode text, joined
     */
    public static String toPlain(java.util.Collection<?> texts, String separator) {
        return texts.stream().map(t -> toPlain(String.valueOf(t)))
            .collect(java.util.stream.Collectors.joining(separator));
    }

    private static final String PLAIN = "0123456789+\u2212=()ni";
    private static final String SUPER = "\u2070\u00B9\u00B2\u00B3\u2074\u2075\u2076\u2077\u2078\u2079\u207A\u207B\u207C\u207D\u207E\u207F\u2071";
    private static final String SUB = "\u2080\u2081\u2082\u2083\u2084\u2085\u2086\u2087\u2088\u2089\u208A\u208B\u208C\u208D\u208E";

    /**
     * @param color a CSS color name, {@code #hex}, or matplotlib's {@code C0 ... C9}
     * @return the color for SVG and CSS
     * @throws IllegalArgumentException for anything that is not a color
     */
    public static String cssColor(String color) {
        String c = color == null ? "" : color.strip();
        if (c.matches("C[0-9]")) {
            return CuPlot.COLORS.get(c.charAt(1) - '0');
        }
        if (!COLOR.matcher(c).matches()) {
            throw new IllegalArgumentException("'" + color + "' is not a color: use a CSS name, #hex, or C0 ... C9");
        }
        return c;
    }

    /**
     * @param latex LaTeX math as this class takes it
     * @return the same LaTeX for MathJax and KaTeX (GitHub Markdown, HTML pages): matplotlib colors become {@code #hex}
     */
    public static String mathJax(String latex) {
        return java.util.regex.Pattern.compile("\\\\(color|textcolor)\\{\\s*(C[0-9])\\s*}").matcher(latex == null ? "" : latex)
            .replaceAll(m -> java.util.regex.Matcher.quoteReplacement("\\" + m.group(1) + "{" + cssColor(m.group(2)) + "}"));
    }

    /**
     * @param latex a formula in LaTeX
     * @return the formula for every output: {@code cu.latex(f).svg()}, {@code .md()}, {@code .html()}, plain text
     */
    public static LaTeX latex(String latex) {
        return LaTeX.of(latex);
    }

    /**
     * @param color a CSS color, {@code #hex} or {@code C0 ... C9}
     * @param latex   LaTeX math
     * @return {@code \color{#hex}{latex}}, for templates (expression strings cannot hold a backslash command)
     */
    public static String colored(String color, String latex) {
        return "\\color{" + cssColor(color) + "}{" + latex + "}";
    }

    /**
     * @param text any text
     * @return the text escaped for SVG/XML content and attributes
     */
    public static String escape(String text) {
        StringBuilder sb = new StringBuilder();
        for (char c : text.toCharArray()) {
            switch (c) {
                case '<' -> sb.append("&lt;");
                case '>' -> sb.append("&gt;");
                case '&' -> sb.append("&amp;");
                case '"' -> sb.append("&quot;");
                default -> sb.append(c);
            }
        }
        return sb.toString();
    }

    // --------------------------------------------------------------------------------------------

    /** LaTeX as plain Unicode text: x², α₁, 1/(1 + e^(−x)) */
    private static final class Renderer {
        private final String src;
        private final StringBuilder out;
        private final Mode mode;
        private int pos;
        /** how many roots are open: only the outermost draws its bar ({@link Mode#ANSI}, {@link Mode#TWO_LINE}) */
        private int roots;
        /** the SGR colors that are open in {@link Mode#ANSI}, innermost last */
        private final java.util.Deque<String> colors = new java.util.ArrayDeque<>();

        Renderer(String src, StringBuilder out, Mode mode) {
            this.src = src;
            this.out = out;
            this.mode = mode;
        }

        /** appends text (escaped) */
        private void emit(String text) {
            out.append(text);
        }

        /** renders until the end, or until '}' when {@code inBraces}; {@code level} is the script depth */
        void group(boolean inBraces, int level) {
            while (pos < src.length()) {
                char c = src.charAt(pos);
                if (c == '}' && inBraces) {
                    pos++;
                    return;
                }
                if (c == '{') {
                    pos++;
                    group(true, level);
                } else if (c == '^' || c == '_') {
                    pos++;
                    script(c == '^', level);
                } else if (c == '\\') {
                    command(level);
                } else if (Character.isLetter(c)) {
                    int start = pos;
                    while (pos < src.length() && Character.isLetter(src.charAt(pos))) {
                        pos++;
                    }
                    String word = src.substring(start, pos);
                    if (OPERATOR_NAMES.contains(word) || word.length() > 2 || ENGLISH.contains(word.toLowerCase())) {
                        emit(escape(word));                             // sin, cos, words: upright
                    } else {
                        emit(escape(word));                             // x, ac, dx
                    }
                } else {
                    pos++;
                    emit(switch (c) {
                        case '-' -> pos >= 2 && pos < src.length() && Character.isLetter(src.charAt(pos - 2))
                            && Character.isLetter(src.charAt(pos)) ? "-" : "−";   // log-normal keeps its hyphen
                        case '*' -> "·";
                        case '\'' -> pos >= 2 && pos < src.length() && Character.isLetter(src.charAt(pos - 2))
                            && Character.isLetter(src.charAt(pos)) ? "’" : "′";   // Euler's, but f'
                        default -> escape(String.valueOf(c));
                    });
                }
            }
        }

        private void plainScript(boolean sup, int level) {
            int mark = out.length();
            if (pos < src.length() && src.charAt(pos) == '{') {
                pos++;
                group(true, level + 1);
            } else if (pos < src.length() && src.charAt(pos) == '\\') {
                command(level + 1);
            } else if (pos < src.length()) {
                char c = src.charAt(pos++);
                out.append(c == '-' ? "\u2212" : escape(String.valueOf(c)));
            }
            String inner = out.substring(mark).replaceAll("<[^>]+>", "");
            String table = sup ? SUPER : SUB;
            StringBuilder mapped = new StringBuilder();
            int shown = 0;                                       // the characters, not the colors, bars and marks
            boolean fits = true;
            for (int k = 0; k < inner.length(); k++) {
                char c = inner.charAt(k);
                if (c == '\u001B') {                             // SGR of ansi(): kept as it is
                    int end = inner.indexOf('m', k);
                    end = end < 0 ? inner.length() - 1 : end;
                    mapped.append(inner, k, end + 1);
                    k = end;
                    continue;
                }
                if (c == OVERLINE || c == BAR_START || c == BAR_END) {
                    mapped.append(c);
                    continue;
                }
                shown++;
                int i = PLAIN.indexOf(c);
                if (i < 0 || i >= table.length()) {
                    fits = false;
                } else {
                    mapped.append(table.charAt(i));
                }
            }
            out.setLength(mark);
            if (fits) {
                out.append(mapped);                                  // x², e⁻ⁿ, a₁
            } else {
                out.append(sup ? '^' : '_').append(shown == 1 ? inner : "(" + inner + ")");
            }
        }

        private void script(boolean sup, int level) {
            plainScript(sup, level);
        }

        private void command(int level) {
            pos++; // backslash
            int start = pos;
            if (pos < src.length() && !Character.isLetter(src.charAt(pos))) {
                pos++;                                              // \, \{ \} \% ...
            } else {
                while (pos < src.length() && Character.isLetter(src.charAt(pos))) {
                    pos++;
                }
            }
            String name = src.substring(start, pos);
            switch (name) {
                case "frac", "tfrac", "dfrac", "cfrac" -> {
                    // a/b, with parentheses around a compound part: \frac{1}{1+e^{-x}} is 1/(1+e^-x)
                    fracPart(level);
                    emit("/");                                       // the fraction slash is missing in many fonts
                    fracPart(level);
                }
                case "color", "textcolor" -> {
                    String color = rawBraced();
                    cssColor(color);                                // a wrong color is an error in every output
                    String sgr = mode == Mode.ANSI ? ansiColor(color) : null;
                    if (sgr == null) {
                        braced(level);
                    } else {
                        emit(ESC + sgr + "m");
                        colors.push(sgr);
                        braced(level);
                        colors.pop();
                        emit(ESC + (colors.isEmpty() ? "39" : colors.peek()) + "m");   // back to the outer color
                    }
                }
                case "sqrt" -> {
                    // \sqrt[3]{x} is ∛x, \sqrt[4]{x} is ∜x, \sqrt[5]{x} is ⁵√x, in every mode
                    emit(radicalSign(rawBracket()));
                    switch (mode) {
                        // \sqrt{x} is √x, \sqrt{1 + x^2} is √(1 + x²): an overline is not drawn the same everywhere
                        case PLAIN -> fracPart(level);
                        case OVERLINE -> {                         // the inner bar is a part of the outer one
                            int mark = out.length();
                            braced(level);
                            String radicand = overlined(out.substring(mark));
                            out.setLength(mark);
                            out.append(radicand);
                        }
                        case ANSI, TWO_LINE -> {                   // one bar: the outermost root's
                            if (roots++ == 0) {
                                emit(mode == Mode.ANSI ? ESC + "53m" : String.valueOf(BAR_START));
                            }
                            braced(level);
                            if (--roots == 0) {
                                emit(mode == Mode.ANSI ? ESC + "55m" : String.valueOf(BAR_END));
                            }
                        }
                    }
                }
                case "text", "mathrm", "operatorname" -> {
                    if (pos < src.length() && src.charAt(pos) == '{') {
                        int end = src.indexOf('}', pos);
                        end = end < 0 ? src.length() : end;
                        emit(escape(src.substring(pos + 1, end)));
                        pos = Math.min(src.length(), end + 1);
                    }
                }
                case "left", "right", "displaystyle", "textstyle", "big", "Big", "bigg", "Bigg", "bigl", "bigr", "Bigl",
                     "Bigr", "biggl", "biggr", "Biggl", "Biggr" -> {   // sizing: ignored
                    if ((name.equals("left") || name.equals("right")) && pos < src.length() && src.charAt(pos) == '.') {
                        pos++;                                    // \left. : nothing, as in the layout
                    }
                }
                default -> {
                    String symbol = SYMBOLS.get(name);
                    if (symbol != null) {
                        emit(escape(symbol));
                    } else if (OPERATOR_NAMES.contains(name)) {
                        boolean before = out.length() > 0 && !Character.isWhitespace(out.charAt(out.length() - 1));
                        boolean after = pos < src.length() && (Character.isLetter(src.charAt(pos)) || src.charAt(pos) == '\\');
                        emit((before ? " " : "") + name + (after ? " " : ""));   // i\sin\theta is i sin θ

                    } else {
                        emit(escape("\\" + name));                 // unknown: shown as written
                    }
                }
            }
        }

        private void fracPart(int level) {
            int mark = out.length();
            braced(level);
            String part = out.substring(mark).replaceAll("<[^>]+>", "");
            int depth = 0;
            boolean compound = false;
            for (char c : part.toCharArray()) {               // only a sum at the top level needs parentheses
                if (c == '(') {
                    depth++;
                } else if (c == ')') {
                    depth--;
                } else if (depth == 0 && "+−=· ".indexOf(c) >= 0) {
                    compound = true;
                }
            }
            if (compound) {
                out.insert(mark, '(');
                emit(")");
            }
        }

        /** the text of an optional [...] argument (the index of a root), not rendered; {@code null} - none */
        private String rawBracket() {
            int p = pos;
            while (p < src.length() && src.charAt(p) == ' ') {
                p++;
            }
            if (p < src.length() && src.charAt(p) == '[') {
                int end = src.indexOf(']', p);
                if (end > 0) {
                    pos = end + 1;
                    return src.substring(p + 1, end).strip();
                }
            }
            return null;
        }

        /** √, ∛, ∜, or the index as a superscript before √ (⁵√, ⁿ√) */
        private static String radicalSign(String index) {
            if (index == null || index.isEmpty() || index.equals("2")) {
                return "√";
            }
            if (index.equals("3")) {
                return "∛";
            }
            if (index.equals("4")) {
                return "∜";
            }
            String text = render(index, Mode.PLAIN);
            StringBuilder sup = new StringBuilder();
            for (char c : text.toCharArray()) {
                int i = PLAIN.indexOf(c);
                if (i < 0) {
                    return "(" + text + ")√";                  // no superscript for it
                }
                sup.append(SUPER.charAt(i));
            }
            return sup + "√";
        }

        /** the text of a {...} argument, not rendered */
        private String rawBraced() {
            while (pos < src.length() && src.charAt(pos) == ' ') {
                pos++;
            }
            if (pos < src.length() && src.charAt(pos) == '{') {
                int end = src.indexOf('}', pos);
                end = end < 0 ? src.length() : end;
                String text = src.substring(pos + 1, end).strip();
                pos = Math.min(src.length(), end + 1);
                return text;
            }
            return "";
        }

        private void braced(int level) {
            while (pos < src.length() && src.charAt(pos) == ' ') {
                pos++;
            }
            if (pos < src.length() && src.charAt(pos) == '{') {
                pos++;
                group(true, level);
            } else if (pos < src.length()) {
                emit(escape(String.valueOf(src.charAt(pos++))));
            }
        }
    }
}
