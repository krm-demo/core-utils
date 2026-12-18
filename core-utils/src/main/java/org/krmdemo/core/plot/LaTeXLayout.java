package org.krmdemo.core.plot;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Lays out a formula the way LaTeX does, and draws it as SVG paths: math italic letters, upright digits, words and
 * operators; LaTeX's spacing around {@code +} and {@code =}; scripts at 70% and 50%; stacked fractions with a rule;
 * a radical sign with a bar. The measures come from the MATH table of Latin Modern Math, the glyphs from
 * {@link SvgGlyphs}: no font is needed to show the result.
 * <p>
 * All lengths are in em of the base size; y grows down, 0 is the baseline.
 */
final class LaTeXLayout {

    /** LaTeX's atom classes: they decide the spacing */
    enum Kind { ORD, OP, BIN, REL, OPEN, CLOSE, PUNCT }

    /** a glyph (or, when the fonts have none, a character for a {@code <text>}) or a rule */
    static final class Item {
        SvgGlyphs.Glyph glyph;
        String fallback;
        boolean rule;
        double x;
        double y;
        double scale;                 // em of the glyph, or the width of a rule
        double height;                // of a rule
        String color;

        Item copy(double dx, double dy) {
            Item i = new Item();
            i.glyph = glyph;
            i.fallback = fallback;
            i.rule = rule;
            i.x = x + dx;
            i.y = y + dy;
            i.scale = scale;
            i.height = height;
            i.color = color;
            return i;
        }
    }

    /** what is drawn, and how big it is */
    static final class Box {
        final List<Item> items = new ArrayList<>();
        double w;
        double h;                     // above the baseline
        double d;                     // below the baseline
        Kind kind = Kind.ORD;
        boolean italicEnd;
        /** a word of text: a space in the source next to it is a word space (math ignores spaces, like LaTeX) */
        boolean word;

        void add(Box other, double dx, double dy) {
            other.items.forEach(i -> items.add(i.copy(dx, dy)));
            h = Math.max(h, other.h - dy);
            d = Math.max(d, other.d + dy);
        }
    }

    private static final String BIN_CHARS = "+−±∓·×÷∘∧∨∩∪";
    private static final String REL_CHARS = "=<>≤≥≠≈≡→⇒←⇔∈∉∼≃≪≫∝⊂⊆";

    private static final Map<String, String> SYMBOLS = Map.ofEntries(
        Map.entry("alpha", "α"), Map.entry("beta", "β"), Map.entry("gamma", "γ"), Map.entry("delta", "δ"),
        Map.entry("epsilon", "ϵ"), Map.entry("varepsilon", "ε"), Map.entry("zeta", "ζ"), Map.entry("eta", "η"),
        Map.entry("theta", "θ"), Map.entry("vartheta", "ϑ"), Map.entry("iota", "ι"), Map.entry("kappa", "κ"),
        Map.entry("lambda", "λ"), Map.entry("mu", "μ"), Map.entry("nu", "ν"), Map.entry("xi", "ξ"),
        Map.entry("pi", "π"), Map.entry("rho", "ρ"), Map.entry("sigma", "σ"), Map.entry("tau", "τ"),
        Map.entry("upsilon", "υ"), Map.entry("phi", "ϕ"), Map.entry("varphi", "φ"), Map.entry("chi", "χ"),
        Map.entry("psi", "ψ"), Map.entry("omega", "ω"), Map.entry("Gamma", "Γ"), Map.entry("Delta", "Δ"),
        Map.entry("Theta", "Θ"), Map.entry("Lambda", "Λ"), Map.entry("Xi", "Ξ"), Map.entry("Pi", "Π"),
        Map.entry("Sigma", "Σ"), Map.entry("Phi", "Φ"), Map.entry("Psi", "Ψ"), Map.entry("Omega", "Ω"),
        Map.entry("cdot", "·"), Map.entry("times", "×"), Map.entry("div", "÷"), Map.entry("pm", "±"),
        Map.entry("mp", "∓"), Map.entry("le", "≤"), Map.entry("leq", "≤"), Map.entry("ge", "≥"),
        Map.entry("geq", "≥"), Map.entry("ne", "≠"), Map.entry("neq", "≠"), Map.entry("approx", "≈"),
        Map.entry("equiv", "≡"), Map.entry("sim", "∼"), Map.entry("propto", "∝"), Map.entry("infty", "∞"),
        Map.entry("to", "→"), Map.entry("rightarrow", "→"), Map.entry("leftarrow", "←"), Map.entry("Rightarrow", "⇒"),
        Map.entry("Leftrightarrow", "⇔"), Map.entry("in", "∈"), Map.entry("notin", "∉"), Map.entry("subset", "⊂"),
        Map.entry("subseteq", "⊆"), Map.entry("cup", "∪"), Map.entry("cap", "∩"), Map.entry("land", "∧"),
        Map.entry("lor", "∨"), Map.entry("sum", "∑"), Map.entry("prod", "∏"), Map.entry("int", "∫"),
        Map.entry("partial", "∂"), Map.entry("nabla", "∇"), Map.entry("circ", "∘"), Map.entry("degree", "°"),
        Map.entry("ldots", "…"), Map.entry("dots", "…"), Map.entry("cdots", "⋯"), Map.entry("prime", "′"), Map.entry("forall", "∀"),
        Map.entry("exists", "∃"), Map.entry("emptyset", "∅"),
        Map.entry("{", "{"), Map.entry("}", "}"), Map.entry("%", "%"), Map.entry("$", "$"), Map.entry("#", "#"),
        Map.entry("&", "&"), Map.entry("_", "_"));

    /**
     * Two-letter words of English, Spanish, German and French, upright in a label; any other run of one or two
     * Latin letters is a product: {@code 4ac}. Words in other alphabets (Cyrillic) are always upright; for anything
     * else there is {@code \text{...}}.
     */
    static final Set<String> SHORT_WORDS = Set.of(
        "of", "to", "in", "is", "it", "at", "by", "or", "if", "on", "as", "an", "be", "do", "no", "so", "up", "we",
        "vs", "my", "me", "he", "us", "go", "am",
        "de", "la", "el", "al", "en", "es", "lo", "se", "da", "un",
        "le", "du", "et", "au", "ou", "ce", "il", "ne",
        "im", "um", "zu", "ab", "ob", "wo", "er");

    /** written upright with a thin space, like in LaTeX: \sin, \cos, \ln ... */
    static final Set<String> OPERATOR_NAMES = Set.of(
        "sin", "cos", "tan", "cot", "sec", "csc", "arcsin", "arccos", "arctan", "sinh", "cosh", "tanh",
        "exp", "ln", "log", "lg", "min", "max", "lim", "det", "gcd", "sup", "inf", "arg", "deg");

    private static final double THIN = 3 / 18.0;
    private static final double MEDIUM = 4 / 18.0;
    private static final double THICK = 5 / 18.0;
    private static final double WORD = 0.333;

    private final String src;
    private int pos;

    private LaTeXLayout(String src) {
        this.src = src;
    }

    /** the state of a group: size, font, color */
    private record Style(int level, String font, boolean text, String color) {
        double scale() {
            return level == 0 ? 1 : level == 1 ? SvgGlyphs.constant("ScriptPercentScaleDown") * 10
                : SvgGlyphs.constant("ScriptScriptPercentScaleDown") * 10;
        }

        Style smaller() {
            return new Style(Math.min(level + 1, 2), font, text, color);
        }

        Style font(String f, boolean t) {
            return new Style(level, f, t, color);
        }

        Style color(String c) {
            return new Style(level, font, text, c);
        }
    }

    /**
     * @param latex  a formula, like {@code e^{i\pi} + 1 = 0}
     * @param font {@code null} for math; {@link SvgGlyphs#RM} or {@link SvgGlyphs#BF} for literal text (no LaTeX)
     * @return the laid out formula, in em
     */
    static Box layout(String latex, String font) {
        String s = latex == null ? "" : latex;
        LaTeXLayout layout = new LaTeXLayout(s.replace("$", font == null ? "" : "$"));
        if (font != null) {
            return layout.literal(new Style(0, font, true, null));
        }
        return layout.row(false, new Style(0, null, false, null));
    }

    private Box literal(Style st) {
        List<Object> atoms = new ArrayList<>();
        src.codePoints().forEach(cp -> atoms.add(cp == ' ' ? (Object) WORD : glyphBox(cp, st, false)));
        return join(atoms, st);
    }

    // ------------------------------------------------------------------------------------------ parse ---

    private Box row(boolean inBraces, Style st) {
        List<Object> atoms = new ArrayList<>();      // Box, or Double for an explicit space, or SPACE
        while (pos < src.length()) {
            char c = src.charAt(pos);
            if (c == '}' && inBraces) {
                pos++;
                break;
            }
            if (c == '{') {
                pos++;
                atoms.add(row(true, st));
            } else if (c == '^' || c == '_') {
                scripts(atoms, st);
            } else if (c == '\\') {
                command(atoms, st);
            } else if (Character.isWhitespace(c)) {
                pos++;
                if (st.text) {
                    atoms.add(WORD * st.scale());
                } else if (!atoms.isEmpty() && atoms.getLast() != SOURCE_SPACE) {
                    atoms.add(SOURCE_SPACE);
                }
            } else if (Character.isLetter(c)) {
                word(atoms, st);
            } else if (Character.isDigit(c)) {
                int start = pos;
                while (pos < src.length() && (Character.isDigit(src.charAt(pos))
                    || src.charAt(pos) == '.' && pos + 1 < src.length() && Character.isDigit(src.charAt(pos + 1)))) {
                    pos++;
                }
                atoms.add(text(src.substring(start, pos), st, false));
            } else {
                int cp = src.codePointAt(pos);
                pos += Character.charCount(cp);
                atoms.add(symbol(cp, atoms, st));
            }
        }
        if (!atoms.isEmpty() && atoms.getLast() == SOURCE_SPACE) {
            atoms.removeLast();
        }
        return join(atoms, st);
    }

    private static final Object SOURCE_SPACE = new Object();

    private Box symbol(int cp, List<Object> atoms, Style st) {
        if (st.text) {
            return glyphBox(cp, st, false);
        }
        boolean betweenLetters = pos >= 2 && pos < src.length() && Character.isLetter(src.charAt(pos - 2))
            && Character.isLetter(src.charAt(pos));
        if (cp == '|') {
            return bars(1, st, "vert");                // no glyph of it in the fonts: a rule
        }
        int c = switch (cp) {
            case '-' -> '−';
            case '*' -> '·';
            case '\'' -> betweenLetters ? '’' : '′';
            default -> cp;
        };
        Box box = glyphBox(c, st, isGreekLower(c));
        if (c == '′') {                                  // f': a prime is a superscript-like ordinary
            box.kind = Kind.ORD;
        } else if (BIN_CHARS.indexOf(c) >= 0) {
            box.kind = Kind.BIN;
        } else if (REL_CHARS.indexOf(c) >= 0) {
            box.kind = Kind.REL;
        } else if (c == '(' || c == '[' || c == '{') {
            box.kind = Kind.OPEN;
        } else if (c == ')' || c == ']' || c == '}' || c == '!') {
            box.kind = Kind.CLOSE;
        } else if (c == ',' || c == ';' || c == ':') {
            box.kind = Kind.PUNCT;
        } else if (c == '∑' || c == '∏' || c == '∫') {
            box.kind = Kind.OP;
        }
        return box;
    }

    private static boolean isGreekLower(int c) {
        return c >= 0x3B1 && c <= 0x3C9 || c == 0x3D1 || c == 0x3D5 || c == 0x3F5;
    }

    /** a run of letters: a variable (italic), an operator name or a word (upright) */
    private void word(List<Object> atoms, Style st) {
        int start = pos;
        while (pos < src.length()) {
            char c = src.charAt(pos);
            if (Character.isLetter(c)) {
                pos++;
            } else if ((c == '’' || (c == '\'' || c == '-') && pos - start >= 3) && pos > start
                && pos + 1 < src.length() && Character.isLetter(src.charAt(pos + 1))) {
                pos++;                                        // Euler's, log-normal, l’élément: one word
            } else {
                break;
            }
        }
        String word = src.substring(start, pos).replace('\'', '’');
        if (st.text || st.font != null) {
            atoms.add(text(word, st, SvgGlyphs.IT.equals(st.font)));
        } else if (OPERATOR_NAMES.contains(word)) {
            Box op = text(word, st, false);
            op.kind = Kind.OP;
            atoms.add(op);
        } else if (word.length() > 2 || SHORT_WORDS.contains(word.toLowerCase(Locale.ROOT)) || !isLatinOrGreek(word)) {
            Box w = text(word, st, false);
            w.kind = Kind.ORD;
            w.word = true;
            atoms.add(w);
        } else {
            word.codePoints().forEach(cp -> atoms.add(glyphBox(cp, st, true)));     // x, ac, dx: a product
        }
    }

    private static boolean isLatinOrGreek(String word) {
        return word.codePoints().allMatch(c -> c < 0x80 || c >= 0x391 && c <= 0x3F5);
    }

    private void scripts(List<Object> atoms, Style st) {
        Box base;
        if (!atoms.isEmpty() && atoms.getLast() instanceof Box b) {
            base = b;
            atoms.removeLast();
        } else {
            base = new Box();
        }
        Box sup = null;
        Box sub = null;
        while (pos < src.length() && (src.charAt(pos) == '^' || src.charAt(pos) == '_')) {
            boolean up = src.charAt(pos++) == '^';
            Box arg = argument(st.smaller());
            if (up) {
                sup = arg;
            } else {
                sub = arg;
            }
        }
        atoms.add(attach(base, sup, sub, st.scale()));
    }

    /** {...}, a command or one character */
    private Box argument(Style st) {
        while (pos < src.length() && src.charAt(pos) == ' ') {
            pos++;
        }
        if (pos >= src.length()) {
            return new Box();
        }
        char c = src.charAt(pos);
        if (c == '{') {
            pos++;
            return row(true, st);
        }
        List<Object> atoms = new ArrayList<>();
        if (c == '\\') {
            command(atoms, st);
        } else if (Character.isLetter(c)) {
            pos++;
            atoms.add(glyphBox(c, st, !st.text && st.font == null && isLatinOrGreek(String.valueOf(c))
                || SvgGlyphs.IT.equals(st.font)));
        } else {
            int cp = src.codePointAt(pos);
            pos += Character.charCount(cp);
            atoms.add(symbol(cp, atoms, st));
        }
        return join(atoms, st);
    }

    private String name() {
        pos++;                                                // the backslash
        int start = pos;
        if (pos < src.length() && !Character.isLetter(src.charAt(pos))) {
            pos++;
        } else {
            while (pos < src.length() && Character.isLetter(src.charAt(pos))) {
                pos++;
            }
        }
        return src.substring(start, pos);
    }

    private void command(List<Object> atoms, Style st) {
        String name = name();
        switch (name) {
            case "frac", "tfrac", "dfrac", "cfrac" -> {
                boolean display = name.equals("dfrac") || name.equals("cfrac");
                Style part = display ? st : st.smaller();
                Box num = argument(part);
                Box den = argument(part);
                atoms.add(fraction(num, den, st, display));
            }
            case "sqrt" -> {
                Box index = rootIndex(st);
                Box root = radical(argument(st), st);
                atoms.add(index == null ? root : indexed(index, root, st));
            }
            case "color", "textcolor" -> {
                String color = rawArgument();
                atoms.add(argument(st.color(LaTeXSvg.cssColor(color))));
            }
            case "text", "textrm", "mbox" -> {
                Box b = argument(st.font(SvgGlyphs.RM, true));
                b.word = true;
                atoms.add(b);
            }
            case "mathrm", "operatorname" -> {
                Box b = argument(st.font(SvgGlyphs.RM, false));
                b.kind = name.equals("operatorname") ? Kind.OP : Kind.ORD;
                atoms.add(b);
            }
            case "mathbf", "textbf", "boldsymbol", "bm" -> atoms.add(argument(st.font(SvgGlyphs.BF, name.equals("textbf"))));
            case "mathit", "textit" -> atoms.add(argument(st.font(SvgGlyphs.IT, name.equals("textit"))));
            case "," -> atoms.add(THIN * st.scale());
            case ":", ">" -> atoms.add(MEDIUM * st.scale());
            case ";" -> atoms.add(THICK * st.scale());
            case "!" -> atoms.add(-THIN * st.scale());
            case " " -> atoms.add(WORD * st.scale());
            case "quad" -> atoms.add(1.0 * st.scale());
            case "qquad" -> atoms.add(2.0 * st.scale());
            case "vert", "lvert", "rvert", "mid" -> atoms.add(bars(1, st, name));
            case "Vert", "lVert", "rVert", "|" -> atoms.add(bars(2, st, name));
            case "bmod" -> {                                  // a mod b: upright, with a space on each side
                atoms.add(THICK * st.scale());
                atoms.add(text("mod", st, false));
                atoms.add(THICK * st.scale());
            }
            case "left", "right", "big", "Big", "bigg", "Bigg", "bigl", "bigr", "Bigl", "Bigr", "biggl", "biggr",
                 "Biggl", "Biggr", "displaystyle", "textstyle", "limits", "nolimits" -> {
                if ((name.equals("left") || name.equals("right")) && pos < src.length() && src.charAt(pos) == '.') {
                    pos++;                                    // \left. : nothing
                }
            }
            default -> {
                String symbol = SYMBOLS.get(name);
                if (symbol != null) {
                    atoms.add(symbol(symbol.codePointAt(0), atoms, st));
                } else if (OPERATOR_NAMES.contains(name)) {
                    Box op = text(name, st, false);
                    op.kind = Kind.OP;
                    atoms.add(op);
                } else {
                    atoms.add(text("\\" + name, st, false));  // unknown: shown as written
                }
            }
        }
    }

    /** the text of a {...} argument, not laid out */
    private String rawArgument() {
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

    // ----------------------------------------------------------------------------------------- boxes ---

    /**
     * {@code |} or {@code ‖} drawn as one or two vertical rules, as tall as a parenthesis: the fonts have no glyph of
     * the bar. {@code \lvert} opens, {@code \rvert} closes, {@code \mid} is a relation, the rest are ordinary.
     */
    private static Box bars(int count, Style st, String name) {
        double s = st.scale();
        double t = SvgGlyphs.constant("FractionRuleThickness") * s;
        double side = 0.11 * s;
        double gap = 0.12 * s;
        Box box = new Box();
        box.h = 0.75 * s;
        box.d = 0.25 * s;
        box.w = 2 * side + count * t + (count - 1) * gap;
        for (int i = 0; i < count; i++) {
            Item rule = new Item();
            rule.rule = true;
            rule.x = side + i * (t + gap);
            rule.y = -box.h;
            rule.scale = t;
            rule.height = box.h + box.d;
            rule.color = st.color;
            box.items.add(rule);
        }
        box.kind = switch (name) {
            case "lvert", "lVert" -> Kind.OPEN;
            case "rvert", "rVert" -> Kind.CLOSE;
            case "mid" -> Kind.REL;
            default -> Kind.ORD;
        };
        return box;
    }

    private static Box glyphBox(int cp, Style st, boolean italic) {
        String font = st.font != null ? st.font : italic ? SvgGlyphs.IT : SvgGlyphs.RM;
        double s = st.scale();
        SvgGlyphs.Glyph g = SvgGlyphs.get(font, cp);
        if (g == null && !font.equals(SvgGlyphs.RM)) {
            g = SvgGlyphs.get(SvgGlyphs.RM, cp);              // no italic Cyrillic: upright, like in LaTeX
        }
        Item item = new Item();
        item.scale = s;
        item.color = st.color;
        Box box = new Box();
        if (g == null) {
            item.fallback = new String(Character.toChars(cp));
            box.w = 0.55 * s;
            box.h = 0.7 * s;
        } else {
            item.glyph = g;
            box.w = g.advance() / 1000.0 * s;
            box.h = Math.max(0, -g.y0() / 1000.0 * s);
            box.d = Math.max(0, g.y1() / 1000.0 * s);
            box.italicEnd = SvgGlyphs.IT.equals(font) && SvgGlyphs.get(SvgGlyphs.IT, cp) != null;
        }
        box.items.add(item);
        return box;
    }

    private static Box text(String text, Style st, boolean italic) {
        List<Object> atoms = new ArrayList<>();
        text.codePoints().forEach(cp -> atoms.add(cp == ' ' ? (Object) (WORD * st.scale()) : glyphBox(cp, st, italic)));
        Box b = join(atoms, st.font(st.font, true));
        b.italicEnd = italic;
        return b;
    }

    /** LaTeX's spacing between atom classes (text style; scripts get only the thin spaces) */
    private static double space(Kind a, Kind b, Style st) {
        boolean script = st.level > 0;
        double s = st.scale();
        return switch (a) {
            case ORD, CLOSE -> switch (b) {
                case OP -> THIN * s;
                case BIN -> script ? 0 : MEDIUM * s;
                case REL -> script ? 0 : THICK * s;
                default -> 0;
            };
            case OP -> switch (b) {
                case ORD, OP -> THIN * s;
                case REL -> script ? 0 : THICK * s;
                default -> 0;
            };
            case BIN -> script || b == Kind.CLOSE || b == Kind.PUNCT || b == Kind.REL ? 0 : MEDIUM * s;
            case REL -> script || b == Kind.CLOSE || b == Kind.PUNCT || b == Kind.REL ? 0 : THICK * s;
            case PUNCT -> script ? 0 : THIN * s;
            case OPEN -> 0;
        };
    }

    private static Box join(List<Object> atoms, Style st) {
        // a binary operator with nothing on its left (or a relation, an open...) is unary: -x
        Kind prev = null;
        List<Box> boxes = new ArrayList<>();
        for (int j = 0; j < atoms.size(); j++) {
            if (atoms.get(j) instanceof Box b) {
                boolean spaceBefore = j > 0 && atoms.get(j - 1) == SOURCE_SPACE;
                boolean spaceAfter = j + 1 < atoms.size() && atoms.get(j + 1) == SOURCE_SPACE;
                if (b.kind == Kind.BIN && (prev == null || prev == Kind.BIN || prev == Kind.OP || prev == Kind.REL
                    || prev == Kind.OPEN || prev == Kind.PUNCT || spaceBefore && !spaceAfter)) {
                    b.kind = Kind.ORD;                        // the root of -1: a sign, not a minus
                }
                prev = b.kind;
                boxes.add(b);
            }
        }
        for (int i = boxes.size() - 1; i >= 0; i--) {         // ... or nothing on its right: x = -
            Box b = boxes.get(i);
            if (b.kind == Kind.BIN && (i == boxes.size() - 1 || boxes.get(i + 1).kind == Kind.REL
                || boxes.get(i + 1).kind == Kind.CLOSE || boxes.get(i + 1).kind == Kind.PUNCT)) {
                b.kind = Kind.ORD;
            }
            if (b.kind == Kind.BIN) {
                break;
            }
        }
        Box row = new Box();
        double x = 0;
        Box last = null;
        boolean sourceSpace = false;
        double explicit = 0;
        for (Object a : atoms) {
            if (a == SOURCE_SPACE) {
                sourceSpace = true;
            } else if (a instanceof Double d) {
                explicit += d;
            } else if (a instanceof Box b) {
                if (last != null) {
                    double gap = space(last.kind, b.kind, st);
                    boolean operator = last.kind == Kind.BIN || last.kind == Kind.REL || b.kind == Kind.BIN || b.kind == Kind.REL;
                    boolean words = last.word || b.word || last.kind == Kind.PUNCT;
                    if (sourceSpace && !operator && words) {
                        gap = Math.max(gap, WORD * st.scale());   // words of a label: a word space
                    }
                    x += gap;
                }
                x += explicit;
                row.add(b, x, 0);
                x += b.w;
                last = b;
                sourceSpace = false;
                explicit = 0;
            }
        }
        row.w = x + explicit;
        if (last != null) {
            row.italicEnd = last.italicEnd;
            if (atoms.stream().filter(a -> a instanceof Box).count() == 1) {
                row.kind = last.kind;
            }
        }
        return row;
    }

    private static Box attach(Box base, Box sup, Box sub, double s) {
        Box box = new Box();
        box.kind = base.kind;
        box.add(base, 0, 0);
        double scriptW = 0;
        double u = 0;
        double v = 0;
        if (sup != null) {
            u = Math.max(SvgGlyphs.constant("SuperscriptShiftUp") * s, base.h - 0.386 * s * 0.7);
            u = Math.max(u, sup.d + 0.108 * s);
        }
        if (sub != null) {
            v = Math.max(SvgGlyphs.constant("SubscriptShiftDown") * s, base.d + 0.05 * s);
            v = Math.max(v, sub.h - 0.344 * s);
        }
        if (sup != null && sub != null) {
            double gap = (u - sup.d) - (sub.h - v);
            if (gap < 0.16 * s) {
                v += 0.16 * s - gap;
            }
        }
        double ic = base.italicEnd ? 0.06 * s : 0;           // italic correction: e^x does not touch the e
        if (sup != null) {
            box.add(sup, base.w + ic, -u);
            scriptW = sup.w + ic;
        }
        if (sub != null) {
            box.add(sub, base.w, v);
            scriptW = Math.max(scriptW, sub.w);
        }
        box.w = base.w + scriptW + (sup != null || sub != null ? SvgGlyphs.constant("SpaceAfterScript") * s : 0);
        return box;
    }

    private static Box fraction(Box num, Box den, Style st, boolean display) {
        double s = st.scale();
        double axis = SvgGlyphs.constant("AxisHeight") * s;
        double t = SvgGlyphs.constant("FractionRuleThickness") * s;
        double gap = (display ? 3 : 1) * SvgGlyphs.constant("FractionNumeratorGapMin") * s;
        double u = Math.max((display ? 0.677 : SvgGlyphs.constant("FractionNumeratorShiftUp")) * s, axis + t / 2 + gap + num.d);
        double v = Math.max((display ? 0.686 : SvgGlyphs.constant("FractionDenominatorShiftDown")) * s, den.h - axis + t / 2 + gap);
        double pad = 0.12 * s;
        double inner = Math.max(num.w, den.w);
        Box box = new Box();
        box.add(num, pad + (inner - num.w) / 2, -u);
        box.add(den, pad + (inner - den.w) / 2, v);
        Item rule = new Item();
        rule.rule = true;
        rule.x = pad;
        rule.y = -axis - t / 2;
        rule.scale = inner;
        rule.height = t;
        rule.color = st.color;
        box.items.add(rule);
        box.w = inner + 2 * pad;
        return box;
    }

    /** the index of {@code \sqrt[3]{x}}, in scriptscript size; {@code null} when there is none */
    private Box rootIndex(Style st) {
        int p = pos;
        while (p < src.length() && src.charAt(p) == ' ') {
            p++;
        }
        int end = p < src.length() && src.charAt(p) == '[' ? src.indexOf(']', p) : -1;
        if (end < 0) {
            return null;
        }
        pos = end + 1;
        return new LaTeXLayout(src.substring(p + 1, end)).row(false, new Style(2, st.font(), st.text(), st.color()));
    }

    /** the index before the sign, as TeX's {@code \root}: kerns of 5/18 and -10/18 em, raised to 60% of the sign */
    private static Box indexed(Box index, Box root, Style st) {
        double s = st.scale();
        double before = 5 / 18.0 * s;
        double after = -10 / 18.0 * s;
        double raise = 0.6 * (root.h + root.d) - root.d;
        double x = Math.max(0, before + index.w + after);
        Box box = new Box();
        box.add(index, x - after - index.w, -raise);
        box.add(root, x, 0);
        box.w = x + root.w;
        return box;
    }

    private static Box radical(Box body, Style st) {
        double s = st.scale();
        double t = SvgGlyphs.constant("RadicalRuleThickness") * s;
        double gap = SvgGlyphs.constant("RadicalVerticalGap") * s;
        double need = body.h + body.d + gap + t;
        SvgGlyphs.Glyph g = SvgGlyphs.radicals().getFirst();
        for (SvgGlyphs.Glyph r : SvgGlyphs.radicals()) {
            g = r;
            if ((r.y1() - r.y0()) / 1000.0 * s >= need) {
                break;
            }
        }
        double top = -(body.h + gap + t);                     // the top of the bar
        Item sign = new Item();
        sign.glyph = g;
        sign.scale = s;
        sign.color = st.color;
        sign.y = top - g.y0() / 1000.0 * s;
        Box box = new Box();
        box.items.add(sign);
        double x = g.advance() / 1000.0 * s;
        Item bar = new Item();
        bar.rule = true;
        bar.x = g.x1() / 1000.0 * s - t;
        bar.y = top;
        bar.scale = x + body.w + 0.05 * s - bar.x;
        bar.height = t;
        bar.color = st.color;
        box.items.add(bar);
        box.add(body, x, 0);
        box.h = Math.max(box.h, -top + SvgGlyphs.constant("RadicalExtraAscender") * s);
        box.d = Math.max(box.d, sign.y + g.y1() / 1000.0 * s);
        box.w = x + body.w + 0.1 * s;
        return box;
    }

    // ------------------------------------------------------------------------------------------- SVG ---

    /**
     * @param box    a laid out formula
     * @param x      where it starts (or its middle, its end: after {@code anchor})
     * @param y      its baseline
     * @param size   the size of 1 em, in px
     * @param anchor {@code start}, {@code middle} or {@code end}, like SVG's {@code text-anchor}
     * @return {@code <path>} elements: one per color, the default one without a fill (it comes from the parent)
     */
    static String svg(Box box, double x, double y, double size, String anchor) {
        double left = x - switch (anchor == null ? "start" : anchor) {
            case "middle" -> box.w * size / 2;
            case "end" -> box.w * size;
            default -> 0.0;
        };
        Map<String, StringBuilder> paths = new LinkedHashMap<>();
        StringBuilder fallbacks = new StringBuilder();
        for (Item i : box.items) {
            String key = i.color == null ? "" : i.color;
            StringBuilder d = paths.computeIfAbsent(key, k -> new StringBuilder());
            double ox = left + i.x * size;
            double oy = y + i.y * size;
            if (i.rule) {
                d.append('M').append(n(ox)).append(' ').append(n(oy)).append('h').append(n(i.scale * size))
                    .append('v').append(n(i.height * size)).append('h').append(n(-i.scale * size)).append('Z');
            } else if (i.glyph != null) {
                glyphPath(d, i.glyph, ox, oy, i.scale * size / 1000);
            } else {
                fallbacks.append("<text x=\"").append(n(ox)).append("\" y=\"").append(n(oy)).append("\" font-size=\"")
                    .append(n(i.scale * size)).append("\" font-family=\"serif\"")
                    .append(i.color == null ? "" : " fill=\"" + i.color + "\"").append('>')
                    .append(LaTeXSvg.escape(i.fallback)).append("</text>");
            }
        }
        StringBuilder out = new StringBuilder();
        paths.forEach((color, d) -> {
            if (!d.isEmpty()) {
                out.append("<path").append(color.isEmpty() ? "" : " fill=\"" + LaTeXSvg.escape(color) + "\"")
                    .append(" d=\"").append(d).append("\"/>");
            }
        });
        return out.append(fallbacks).toString();
    }

    /** the advance of LM Mono 10: every character has the same width */
    static final double MONO_ADVANCE = 0.525;

    /**
     * Monospace text as one path: LM Mono 10, and the upright letters (Cyrillic) centered in the cell.
     *
     * @param text  one line
     * @param x     the left of the first cell
     * @param y     the baseline
     * @param size  the font size, px
     * @param attrs attributes of the {@code <path>}, like {@code class="k"} or {@code style="fill:#c00"}
     * @return a {@code <path>} (and {@code <text>} for the characters no font has), or "" for blank text
     */
    static String mono(String text, double x, double y, double size, String attrs) {
        StringBuilder d = new StringBuilder();
        StringBuilder fallbacks = new StringBuilder();
        int[] cps = text.codePoints().toArray();
        for (int i = 0; i < cps.length; i++) {
            double cell = x + i * MONO_ADVANCE * size;
            if (cps[i] == ' ' || cps[i] == '\t') {
                continue;
            }
            SvgGlyphs.Glyph g = SvgGlyphs.get("tt", cps[i]);
            if (g != null) {
                glyphPath(d, g, cell, y, size / 1000);
                continue;
            }
            g = SvgGlyphs.get(SvgGlyphs.RM, cps[i]);
            if (g != null) {
                double k = Math.min(1, MONO_ADVANCE * 1000 / Math.max(1, g.advance()));
                glyphPath(d, g, cell + (MONO_ADVANCE * size - g.advance() * k * size / 1000) / 2, y, k * size / 1000);
            } else {
                fallbacks.append("<text x=\"").append(n(cell)).append("\" y=\"").append(n(y)).append("\" font-size=\"")
                    .append(n(size)).append("\" font-family=\"monospace\"").append(attrs == null || attrs.isBlank() ? "" : " " + attrs.strip()).append('>')
                    .append(LaTeXSvg.escape(new String(Character.toChars(cps[i])))).append("</text>");
            }
        }
        String at = attrs == null || attrs.isBlank() ? "" : " " + attrs.strip();
        return (d.isEmpty() ? "" : "<path" + at + " d=\"" + d + "\"/>") + fallbacks;
    }

    /**
     * @param cp   a code point
     * @param size the font size, px
     * @return the path data of that monospace character with its left baseline at (0, 0), or {@code null} when the
     *         fonts have no glyph for it (an empty string for a blank)
     */
    static String monoGlyph(int cp, double size) {
        if (cp == ' ' || cp == '\t') {
            return "";
        }
        StringBuilder d = new StringBuilder();
        SvgGlyphs.Glyph g = SvgGlyphs.get("tt", cp);
        if (g != null) {
            glyphPath(d, g, 0, 0, size / 1000);
            return d.toString();
        }
        g = SvgGlyphs.monoSymbol(cp);
        if (g != null) {
            glyphPath(d, g, 0, 0, size / 1000);
            return d.toString();
        }
        g = SvgGlyphs.get(SvgGlyphs.RM, cp);
        if (g != null) {
            double k = Math.min(1, MONO_ADVANCE * 1000 / Math.max(1, g.advance()));
            glyphPath(d, g, (MONO_ADVANCE * size - g.advance() * k * size / 1000) / 2, 0, k * size / 1000);
            return d.toString();
        }
        return null;
    }

    private static void glyphPath(StringBuilder d, SvgGlyphs.Glyph g, double ox, double oy, double k) {
        int c = 0;
        for (char op : g.ops()) {
            d.append(op);
            int pairs = switch (op) {
                case 'M', 'L' -> 1;
                case 'Q' -> 2;
                case 'C' -> 3;
                default -> 0;
            };
            for (int p = 0; p < pairs; p++) {
                if (p > 0) {
                    d.append(' ');
                }
                d.append(n(ox + g.coords()[c++] * k)).append(' ').append(n(oy + g.coords()[c++] * k));
            }
        }
    }

    /** 2 decimals at most: enough for any screen */
    static String n(double v) {
        double r = Math.round(v * 100) / 100.0;
        if (r == Math.rint(r)) {
            return String.valueOf((long) r);
        }
        String s = String.valueOf(r);
        return s.startsWith("0.") ? s.substring(1) : s.startsWith("-0.") ? "-" + s.substring(2) : s;
    }
}
