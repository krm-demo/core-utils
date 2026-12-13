package org.krmdemo.core.plot;

import org.krmdemo.cu.CU;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * SVG to pixels (and {@link Png PNG}) without AWT, so that the same code works in a GraalVM native binary.
 * <p>
 * It draws the SVG that core-utils itself writes: letters as filled paths ({@link LaTeX}, {@link SvgText}, the cards of
 * th-tool), plots ({@link CuPlot}), dumps ({@link org.krmdemo.core.dump.CuDump},
 * {@link org.krmdemo.core.dump.CuAnsi}). That is:
 * <ul>
 *     <li>{@code <path>} (the commands M L H V C S Q T Z, absolute and relative), {@code <rect>} (also rounded),
 *         {@code <circle>}, {@code <ellipse>}, {@code <line>}, {@code <polyline>}, {@code <polygon>}, {@code <g>},
 *         {@code <use>}, {@code <defs>}, {@code <clipPath>} (by {@code clip-path="url(#id)"});</li>
 *     <li>fill (non-zero or even-odd) and stroke: width, joins, caps, dashes, {@code paint-order}; the opacities;</li>
 *     <li>{@code transform}: matrix, translate, scale, rotate, skewX, skewY;</li>
 *     <li>style from presentation attributes, {@code style="..."} and a {@code <style>} sheet of class selectors
 *         ({@code .ink}, {@code rect.bg}, {@code .a.b}); {@code @media} rules are skipped, so the light theme is
 *         drawn; {@code var(--name, #fallback)} takes the fallback.</li>
 * </ul>
 * Anything else ({@code <text>}, {@code <image>}, gradients, filters, arcs in paths, ...) is an
 * {@link UnsupportedSvgException} that names the element, never a silently wrong picture.
 * <p>
 * The picture is drawn on white, or on nothing ({@link Background#TRANSPARENT}: an icon, whose anti-aliased edges
 * become alpha with the color of the shape), anti-aliased (16 sub-rows per pixel, exact coverage along a row), at
 * {@link #DEFAULT_SCALE} times its size by default: sharp on a retina screen. {@code shape-rendering} is ignored: the
 * edges are always anti-aliased, and a shape on whole pixels stays sharp anyway.
 *
 * {@snippet :
 * byte[] png = SvgRaster.png(LaTeX.of("e^{i\\pi} + 1 = 0").svg());   // also LaTeX.png(), CuPlot.png()
 * Files.write(Path.of("euler.png"), png);
 * }
 * <p>Source: {@cu.src} &middot; tests: {@cu.tested}</p>
 */
@CU
public final class SvgRaster {

    /** the default scale: 2 pixels per unit of the SVG, as a retina screen shows it */
    public static final double DEFAULT_SCALE = 2;

    /** the largest picture drawn, in pixels: 8192 x 8192 */
    public static final long MAX_PIXELS = 8192L * 8192L;

    private SvgRaster() {
    }

    /** what the picture is drawn on */
    public enum Background {
        /** white, as a page shows it (the default) */
        WHITE,
        /** nothing: the pixels outside the shapes have alpha 0, as an icon needs them */
        TRANSPARENT
    }

    /**
     * An SVG that this renderer cannot draw (an element or a feature out of its subset), or one that is not SVG.
     */
    public static final class UnsupportedSvgException extends IllegalArgumentException {
        UnsupportedSvgException(String message) {
            super(message);
        }
    }

    /**
     * Pixels.
     *
     * @param width  the width in pixels
     * @param height the height in pixels
     * @param argb   the pixels row by row, each {@code 0xAARRGGBB}
     */
    public record Image(int width, int height, int[] argb) {
        /**
         * @param x a column
         * @param y a row
         * @return the pixel there, {@code 0xAARRGGBB}
         */
        public int pixel(int x, int y) {
            return argb[y * width + x];
        }

        /**
         * @return the picture as a PNG file
         */
        public byte[] png() {
            return Png.encode(width, height, argb);
        }
    }

    /**
     * @param svg an SVG document, like the one of {@link LaTeX#svg()} or {@link CuPlot#svg()}
     * @return it as a PNG file, at {@link #DEFAULT_SCALE} (2 pixels per unit)
     * @throws UnsupportedSvgException when the SVG has something this renderer does not draw
     */
    public static byte[] png(String svg) {
        return png(svg, DEFAULT_SCALE);
    }

    /**
     * @param svg   an SVG document
     * @param scale pixels per unit of the SVG (1 - its own size, 2 - retina)
     * @return it as a PNG file
     * @throws UnsupportedSvgException when the SVG has something this renderer does not draw
     */
    public static byte[] png(String svg, double scale) {
        return rasterize(svg, scale).png();
    }

    /**
     * @param svg        an SVG document
     * @param scale      pixels per unit of the SVG
     * @param background white or transparent
     * @return it as a PNG file
     * @throws UnsupportedSvgException when the SVG has something this renderer does not draw
     */
    public static byte[] png(String svg, double scale, Background background) {
        return rasterize(svg, scale, background).png();
    }

    /**
     * @param svg   an SVG document
     * @param scale pixels per unit of the SVG
     * @return its pixels, on white
     * @throws UnsupportedSvgException when the SVG has something this renderer does not draw
     */
    public static Image rasterize(String svg, double scale) {
        return rasterize(svg, scale, Background.WHITE);
    }

    /**
     * @param svg        an SVG document
     * @param scale      pixels per unit of the SVG
     * @param background white or transparent
     * @return its pixels
     * @throws UnsupportedSvgException when the SVG has something this renderer does not draw
     */
    public static Image rasterize(String svg, double scale, Background background) {
        Objects.requireNonNull(svg, "svg");
        Objects.requireNonNull(background, "background");
        if (!(scale > 0) || scale > 64) {
            throw new IllegalArgumentException("the scale must be in (0, 64], not " + scale);
        }
        Node root = Xml.parse(svg);
        if (!root.name.equals("svg")) {
            throw new UnsupportedSvgException("not an SVG document: the root element is <" + root.name + ">");
        }
        return new Renderer(root, scale, background).render();
    }

    // ============================================================================================== XML ===

    /** an element of the document */
    static final class Node {
        final String name;
        final Map<String, String> attrs;
        final List<Node> children = new ArrayList<>();
        final StringBuilder text = new StringBuilder();

        Node(String name, Map<String, String> attrs) {
            this.name = name;
            this.attrs = attrs;
        }

        String attr(String key) {
            return attrs.get(key);
        }
    }

    /** a small XML reader: elements, attributes, text, CDATA, comments, entities; enough for SVG */
    static final class Xml {
        private final String s;
        private int i;

        private Xml(String s) {
            this.s = s;
        }

        static Node parse(String xml) {
            return new Xml(xml).document();
        }

        private Node document() {
            Node root = null;
            List<Node> stack = new ArrayList<>();
            while (i < s.length()) {
                char c = s.charAt(i);
                if (c != '<') {
                    int end = s.indexOf('<', i);
                    end = end < 0 ? s.length() : end;
                    String text = s.substring(i, end);
                    if (!stack.isEmpty()) {
                        stack.getLast().text.append(decode(text));
                    } else if (!text.isBlank()) {
                        throw error("text outside of the root element");
                    }
                    i = end;
                } else if (s.startsWith("<!--", i)) {
                    i = skipPast("-->");
                } else if (s.startsWith("<![CDATA[", i)) {
                    int end = s.indexOf("]]>", i);
                    if (end < 0) {
                        throw error("CDATA is not closed");
                    }
                    if (!stack.isEmpty()) {
                        stack.getLast().text.append(s, i + 9, end);
                    }
                    i = end + 3;
                } else if (s.startsWith("<!", i)) {
                    int bracket = s.indexOf('[', i);
                    int gt = s.indexOf('>', i);
                    i = bracket >= 0 && bracket < gt ? skipPast("]>") : skipPast(">");
                } else if (s.startsWith("<?", i)) {
                    i = skipPast("?>");
                } else if (s.startsWith("</", i)) {
                    i += 2;
                    String name = name();
                    skipSpaces();
                    expect('>');
                    if (stack.isEmpty() || !stack.getLast().name.equals(name)) {
                        throw error("</" + name + "> does not close "
                            + (stack.isEmpty() ? "anything" : "<" + stack.getLast().name + ">"));
                    }
                    stack.removeLast();
                } else {
                    i++;
                    String name = name();
                    Map<String, String> attrs = new LinkedHashMap<>();
                    while (true) {
                        skipSpaces();
                        if (s.startsWith("/>", i) || s.startsWith(">", i)) {
                            break;
                        }
                        String key = name();
                        skipSpaces();
                        expect('=');
                        skipSpaces();
                        char quote = i < s.length() ? s.charAt(i) : 0;
                        if (quote != '"' && quote != '\'') {
                            throw error("the value of the attribute '" + key + "' is not quoted");
                        }
                        int end = s.indexOf(quote, i + 1);
                        if (end < 0) {
                            throw error("the value of the attribute '" + key + "' is not closed");
                        }
                        attrs.put(key, decode(s.substring(i + 1, end)));
                        i = end + 1;
                    }
                    Node node = new Node(name, attrs);
                    if (stack.isEmpty()) {
                        if (root != null) {
                            throw error("a second root element <" + name + ">");
                        }
                        root = node;
                    } else {
                        stack.getLast().children.add(node);
                    }
                    if (s.startsWith("/>", i)) {
                        i += 2;
                    } else {
                        i++;
                        stack.add(node);
                    }
                }
            }
            if (!stack.isEmpty()) {
                throw error("<" + stack.getLast().name + "> is not closed");
            }
            if (root == null) {
                throw new UnsupportedSvgException("not an SVG document: no elements");
            }
            return root;
        }

        private String name() {
            int start = i;
            while (i < s.length()) {
                char c = s.charAt(i);
                if (Character.isLetterOrDigit(c) || c == '_' || c == '-' || c == ':' || c == '.') {
                    i++;
                } else {
                    break;
                }
            }
            if (start == i) {
                throw error("a name is expected");
            }
            return s.substring(start, i);
        }

        private void skipSpaces() {
            while (i < s.length() && Character.isWhitespace(s.charAt(i))) {
                i++;
            }
        }

        private void expect(char c) {
            if (i >= s.length() || s.charAt(i) != c) {
                throw error("'" + c + "' is expected");
            }
            i++;
        }

        private int skipPast(String end) {
            int at = s.indexOf(end, i);
            if (at < 0) {
                throw error("'" + end + "' is missing");
            }
            return at + end.length();
        }

        private UnsupportedSvgException error(String what) {
            int line = 1;
            for (int k = 0; k < Math.min(i, s.length()); k++) {
                if (s.charAt(k) == '\n') {
                    line++;
                }
            }
            return new UnsupportedSvgException("not well-formed XML at line " + line + ": " + what);
        }

        static String decode(String text) {
            if (text.indexOf('&') < 0) {
                return text;
            }
            StringBuilder sb = new StringBuilder(text.length());
            for (int k = 0; k < text.length(); k++) {
                char c = text.charAt(k);
                int semi = c == '&' ? text.indexOf(';', k) : -1;
                if (semi < 0) {
                    sb.append(c);
                    continue;
                }
                String entity = text.substring(k + 1, semi);
                switch (entity) {
                    case "amp" -> sb.append('&');
                    case "lt" -> sb.append('<');
                    case "gt" -> sb.append('>');
                    case "quot" -> sb.append('"');
                    case "apos" -> sb.append('\'');
                    default -> {
                        if (entity.startsWith("#x") || entity.startsWith("#X")) {
                            sb.appendCodePoint(Integer.parseInt(entity.substring(2), 16));
                        } else if (entity.startsWith("#")) {
                            sb.appendCodePoint(Integer.parseInt(entity.substring(1)));
                        } else {
                            sb.append(c);
                            continue;
                        }
                    }
                }
                k = semi;
            }
            return sb.toString();
        }
    }

    // ============================================================================================== CSS ===

    /**
     * a rule of a style sheet: one compound selector ({@code rect.a.b}), maybe under the id of the picture
     * ({@code #cu-1a2b3c4d .ink}, see {@link SvgScope}: {@code scope} is that id, else {@code null}), and its
     * declarations
     */
    record Rule(String scope, String tag, Set<String> classes, int specificity, int order,
                Map<String, String> declarations) {
        boolean matches(Node node) {
            if (tag != null && !tag.equals(node.name)) {
                return false;
            }
            if (classes.isEmpty()) {
                return true;
            }
            String attr = node.attr("class");
            if (attr == null) {
                return false;
            }
            Set<String> own = new HashSet<>(Arrays.asList(attr.strip().split("\\s+")));
            return own.containsAll(classes);
        }
    }

    private static final Pattern SCOPED = Pattern.compile("#([\\w-]+)\\s+(\\S+)");

    private static final Pattern SELECTOR = Pattern.compile("(\\*|[a-zA-Z][\\w-]*)?((?:\\.[\\w-]+)*)");

    /**
     * @param css   a style sheet
     * @param rules where to add its rules (not those of {@code @media} and other at-rules)
     */
    static void parseCss(String css, List<Rule> rules) {
        String text = css.replaceAll("(?s)/\\*.*?\\*/", "");
        int i = 0;
        while (i < text.length()) {
            while (i < text.length() && Character.isWhitespace(text.charAt(i))) {
                i++;
            }
            if (i >= text.length()) {
                break;
            }
            if (text.charAt(i) == '@') {
                int brace = text.indexOf('{', i);
                int semi = text.indexOf(';', i);
                if (semi >= 0 && (brace < 0 || semi < brace)) {
                    i = semi + 1;  // @import, @charset
                    continue;
                }
                i = matching(text, brace) + 1;  // @media (prefers-color-scheme: dark) and the like: the light theme
                continue;
            }
            int open = text.indexOf('{', i);
            if (open < 0) {
                throw new UnsupportedSvgException("a CSS rule without a body: " + text.substring(i).strip());
            }
            int close = text.indexOf('}', open);
            if (close < 0) {
                throw new UnsupportedSvgException("a CSS rule is not closed: " + text.substring(i, open).strip());
            }
            Map<String, String> declarations = declarations(text.substring(open + 1, close));
            for (String selector : text.substring(i, open).split(",")) {
                String sel = selector.strip();
                if (sel.startsWith(":root") || sel.startsWith("html")) {
                    continue;   // for the page around an inlined picture (its light or dark theme): not here
                }
                if (sel.matches("#[\\w-]+( \\*)?")) {
                    continue;   // the defaults of SVG against the rules of a page (SvgScope.BASELINE): nothing to do here
                }
                String scope = null;
                Matcher scoped = SCOPED.matcher(sel);
                if (scoped.matches()) {
                    scope = scoped.group(1);
                    sel = scoped.group(2);
                }
                Matcher m = SELECTOR.matcher(sel);
                if (sel.isEmpty() || !m.matches()) {
                    throw new UnsupportedSvgException("the CSS selector '" + selector.strip() + "' is not supported "
                        + "(only an element and classes, like .ink, rect.bg or .a.b, maybe under an id: #p .ink)");
                }
                String tag = m.group(1) == null || m.group(1).equals("*") ? null : m.group(1);
                Set<String> classes = m.group(2).isEmpty() ? Set.of()
                    : new HashSet<>(Arrays.asList(m.group(2).substring(1).split("\\.")));
                rules.add(new Rule(scope, tag, classes,
                    (scope == null ? 0 : 100) + classes.size() * 10 + (tag == null ? 0 : 1), rules.size(),
                    declarations));
            }
            i = close + 1;
        }
    }

    private static int matching(String text, int open) {
        if (open < 0) {
            return text.length() - 1;
        }
        int depth = 0;
        for (int k = open; k < text.length(); k++) {
            if (text.charAt(k) == '{') {
                depth++;
            } else if (text.charAt(k) == '}' && --depth == 0) {
                return k;
            }
        }
        return text.length() - 1;
    }

    static Map<String, String> declarations(String body) {
        Map<String, String> map = new LinkedHashMap<>();
        for (String decl : body.split(";")) {
            int colon = decl.indexOf(':');
            if (colon > 0) {
                String value = decl.substring(colon + 1).replace("!important", "").strip();
                map.put(decl.substring(0, colon).strip().toLowerCase(Locale.ROOT), value);
            }
        }
        return map;
    }

    // ============================================================================================ style ===

    /** properties that children inherit */
    private static final List<String> INHERITED = List.of("fill", "fill-opacity", "fill-rule", "stroke",
        "stroke-width", "stroke-opacity", "stroke-dasharray", "stroke-dashoffset", "stroke-linejoin",
        "stroke-linecap", "stroke-miterlimit", "paint-order", "color", "visibility", "clip-rule");

    /** properties read from attributes and CSS */
    private static final List<String> PROPERTIES;

    static {
        List<String> all = new ArrayList<>(INHERITED);
        all.addAll(List.of("opacity", "clip-path", "display", "filter", "mask", "marker-start", "marker-mid",
            "marker-end"));
        PROPERTIES = List.copyOf(all);
    }

    private static final Map<String, String> INITIAL = Map.of(
        "fill", "#000000", "fill-opacity", "1", "stroke", "none", "stroke-width", "1", "stroke-opacity", "1",
        "stroke-linejoin", "miter", "stroke-linecap", "butt", "stroke-miterlimit", "4", "color", "#000000");

    private static final Map<String, Integer> NAMED_COLORS = Map.ofEntries(
        Map.entry("black", 0x000000), Map.entry("white", 0xffffff), Map.entry("red", 0xff0000),
        Map.entry("green", 0x008000), Map.entry("blue", 0x0000ff), Map.entry("yellow", 0xffff00),
        Map.entry("gray", 0x808080), Map.entry("grey", 0x808080), Map.entry("silver", 0xc0c0c0),
        Map.entry("orange", 0xffa500), Map.entry("purple", 0x800080), Map.entry("navy", 0x000080),
        Map.entry("whitesmoke", 0xf5f5f5), Map.entry("lightgray", 0xd3d3d3), Map.entry("lightgrey", 0xd3d3d3),
        Map.entry("darkgray", 0xa9a9a9), Map.entry("darkgrey", 0xa9a9a9));

    /** a color with its own alpha, or none */
    record Paint(int rgb, double alpha) {
        static final Paint NONE = new Paint(0, 0);

        boolean none() {
            return alpha <= 0;
        }
    }

    /**
     * @param value a CSS value, maybe with {@code var(--x, fallback)}
     * @return the value without {@code var(...)}
     */
    static String resolveVar(String value) {
        String v = value.strip();
        int guard = 0;
        while (v.startsWith("var(") && guard++ < 16) {
            int depth = 0;
            int comma = -1;
            int close = -1;
            for (int k = 3; k < v.length(); k++) {
                char c = v.charAt(k);
                if (c == '(') {
                    depth++;
                } else if (c == ')' && --depth == 0) {
                    close = k;
                    break;
                } else if (c == ',' && depth == 1 && comma < 0) {
                    comma = k;
                }
            }
            if (close < 0 || comma < 0) {
                throw new UnsupportedSvgException("'" + value + "' has no fallback value: write var(--name, #rrggbb)");
            }
            v = (v.substring(comma + 1, close) + v.substring(close + 1)).strip();
        }
        return v;
    }

    /**
     * @param value a color: #rgb, #rrggbb, #rrggbbaa, rgb(...), rgba(...), a basic name, none, currentColor
     * @param color the value of {@code color} for currentColor
     * @param where the element, for errors
     * @return the paint
     */
    static Paint paint(String value, String color, String where) {
        String v = resolveVar(value).toLowerCase(Locale.ROOT);
        if (v.equals("none") || v.equals("transparent")) {
            return Paint.NONE;
        }
        if (v.equals("currentcolor")) {
            return paint(color == null ? "#000000" : color, "#000000", where);
        }
        if (v.startsWith("url(")) {
            throw new UnsupportedSvgException("<" + where + ">: paint '" + value + "' (gradients and patterns)"
                + " is not supported");
        }
        try {
            if (v.startsWith("#")) {
                String hex = v.substring(1);
                if (hex.length() == 3 || hex.length() == 4) {
                    StringBuilder sb = new StringBuilder();
                    for (char c : hex.toCharArray()) {
                        sb.append(c).append(c);
                    }
                    hex = sb.toString();
                }
                if (hex.length() == 6) {
                    return new Paint(Integer.parseInt(hex, 16), 1);
                }
                if (hex.length() == 8) {
                    long rgba = Long.parseLong(hex, 16);
                    return new Paint((int) (rgba >> 8), (rgba & 0xFF) / 255.0);
                }
            } else if (v.startsWith("rgb(") || v.startsWith("rgba(")) {
                String[] parts = v.substring(v.indexOf('(') + 1, v.lastIndexOf(')')).split("[,\\s/]+");
                int rgb = 0;
                for (int k = 0; k < 3; k++) {
                    String p = parts[k].strip();
                    double n = p.endsWith("%") ? Double.parseDouble(p.substring(0, p.length() - 1)) * 2.55
                        : Double.parseDouble(p);
                    rgb = rgb << 8 | (int) Math.round(Math.max(0, Math.min(255, n)));
                }
                double alpha = parts.length > 3 ? number(parts[3].strip()) : 1;
                return new Paint(rgb, alpha);
            } else if (NAMED_COLORS.containsKey(v)) {
                return new Paint(NAMED_COLORS.get(v), 1);
            }
        } catch (RuntimeException badNumber) {
            // reported below
        }
        throw new UnsupportedSvgException("<" + where + ">: the color '" + value + "' is not supported");
    }

    /**
     * @param value a number, maybe in px or a percentage (of 1)
     * @return the number
     */
    static double number(String value) {
        String v = value.strip().toLowerCase(Locale.ROOT);
        if (v.endsWith("%")) {
            return Double.parseDouble(v.substring(0, v.length() - 1)) / 100;
        }
        if (v.endsWith("px")) {
            v = v.substring(0, v.length() - 2);
        }
        return Double.parseDouble(v);
    }

    // ======================================================================================== geometry ===

    /** an affine transform: x' = a x + c y + e, y' = b x + d y + f */
    record Affine(double a, double b, double c, double d, double e, double f) {
        static final Affine IDENTITY = new Affine(1, 0, 0, 1, 0, 0);

        Affine then(Affine t) {  // this * t: t is applied first
            return new Affine(a * t.a + c * t.b, b * t.a + d * t.b, a * t.c + c * t.d, b * t.c + d * t.d,
                a * t.e + c * t.f + e, b * t.e + d * t.f + f);
        }

        double x(double x, double y) {
            return a * x + c * y + e;
        }

        double y(double x, double y) {
            return b * x + d * y + f;
        }

        double scale() {
            return Math.sqrt(Math.abs(a * d - b * c));
        }

        static Affine translate(double x, double y) {
            return new Affine(1, 0, 0, 1, x, y);
        }
    }

    private static final Pattern TRANSFORM = Pattern.compile("(\\w+)\\s*\\(([^)]*)\\)");

    static Affine transform(String value, String where) {
        Affine result = Affine.IDENTITY;
        Matcher m = TRANSFORM.matcher(value);
        int end = 0;
        while (m.find()) {
            if (!value.substring(end, m.start()).replace(",", "").isBlank()) {
                throw new UnsupportedSvgException("<" + where + ">: the transform '" + value + "' is not readable");
            }
            end = m.end();
            double[] p = numbers(m.group(2));
            Affine t = switch (m.group(1)) {
                case "matrix" -> p.length == 6 ? new Affine(p[0], p[1], p[2], p[3], p[4], p[5]) : null;
                case "translate" -> p.length >= 1 ? Affine.translate(p[0], p.length > 1 ? p[1] : 0) : null;
                case "scale" -> p.length >= 1 ? new Affine(p[0], 0, 0, p.length > 1 ? p[1] : p[0], 0, 0) : null;
                case "rotate" -> {
                    if (p.length < 1) {
                        yield null;
                    }
                    double r = Math.toRadians(p[0]);
                    Affine rot = new Affine(Math.cos(r), Math.sin(r), -Math.sin(r), Math.cos(r), 0, 0);
                    yield p.length >= 3 ? Affine.translate(p[1], p[2]).then(rot).then(Affine.translate(-p[1], -p[2]))
                        : rot;
                }
                case "skewX" -> p.length == 1 ? new Affine(1, 0, Math.tan(Math.toRadians(p[0])), 1, 0, 0) : null;
                case "skewY" -> p.length == 1 ? new Affine(1, Math.tan(Math.toRadians(p[0])), 0, 1, 0, 0) : null;
                default -> null;
            };
            if (t == null) {
                throw new UnsupportedSvgException("<" + where + ">: the transform '" + m.group() + "' is not supported");
            }
            result = result.then(t);
        }
        if (!value.substring(end).replace(",", "").isBlank()) {
            throw new UnsupportedSvgException("<" + where + ">: the transform '" + value + "' is not readable");
        }
        return result;
    }

    private static final Pattern NUMBER = Pattern.compile("[-+]?(?:\\d+\\.?\\d*|\\.\\d+)(?:[eE][-+]?\\d+)?");

    static double[] numbers(String text) {
        Matcher m = NUMBER.matcher(text);
        List<Double> list = new ArrayList<>();
        while (m.find()) {
            list.add(Double.parseDouble(m.group()));
        }
        return list.stream().mapToDouble(Double::doubleValue).toArray();
    }

    /** a polyline in device pixels; closed or open */
    static final class Poly {
        double[] xy = new double[16];
        int n;
        boolean closed;

        void add(double x, double y) {
            if (n > 0 && xy[2 * n - 2] == x && xy[2 * n - 1] == y) {
                return;
            }
            if (2 * n + 2 > xy.length) {
                xy = Arrays.copyOf(xy, xy.length * 2);
            }
            xy[2 * n] = x;
            xy[2 * n + 1] = y;
            n++;
        }

        double x(int k) {
            return xy[2 * k];
        }

        double y(int k) {
            return xy[2 * k + 1];
        }
    }

    /** builds polylines from path commands, flattening the curves in device space */
    static final class Shape {
        final Affine ctm;
        final List<Poly> polys = new ArrayList<>();
        private Poly current;
        private double ux;
        private double uy;

        Shape(Affine ctm) {
            this.ctm = ctm;
        }

        void moveTo(double x, double y) {
            current = new Poly();
            polys.add(current);
            current.add(ctm.x(x, y), ctm.y(x, y));
            ux = x;
            uy = y;
        }

        void lineTo(double x, double y) {
            if (current == null) {
                moveTo(ux, uy);
            }
            current.add(ctm.x(x, y), ctm.y(x, y));
            ux = x;
            uy = y;
        }

        void cubicTo(double x1, double y1, double x2, double y2, double x, double y) {
            if (current == null) {
                moveTo(ux, uy);
            }
            double p0x = ctm.x(ux, uy);
            double p0y = ctm.y(ux, uy);
            double p1x = ctm.x(x1, y1);
            double p1y = ctm.y(x1, y1);
            double p2x = ctm.x(x2, y2);
            double p2y = ctm.y(x2, y2);
            double p3x = ctm.x(x, y);
            double p3y = ctm.y(x, y);
            double len = Math.hypot(p1x - p0x, p1y - p0y) + Math.hypot(p2x - p1x, p2y - p1y)
                + Math.hypot(p3x - p2x, p3y - p2y);
            int steps = (int) Math.max(1, Math.min(256, Math.ceil(Math.sqrt(len * 4))));
            for (int k = 1; k <= steps; k++) {
                double t = (double) k / steps;
                double u = 1 - t;
                double b0 = u * u * u;
                double b1 = 3 * u * u * t;
                double b2 = 3 * u * t * t;
                double b3 = t * t * t;
                current.add(b0 * p0x + b1 * p1x + b2 * p2x + b3 * p3x, b0 * p0y + b1 * p1y + b2 * p2y + b3 * p3y);
            }
            ux = x;
            uy = y;
        }

        void quadTo(double x1, double y1, double x, double y) {
            cubicTo(ux + 2.0 / 3 * (x1 - ux), uy + 2.0 / 3 * (y1 - uy),
                x + 2.0 / 3 * (x1 - x), y + 2.0 / 3 * (y1 - y), x, y);
        }

        void close() {
            if (current != null) {
                current.closed = true;
                double x = current.x(0);
                double y = current.y(0);
                current = null;
                // after Z the pen is at the start of the closed subpath (in user space)
                Affine inv = inverse(ctm);
                ux = inv.x(x, y);
                uy = inv.y(x, y);
            }
        }

        private static Affine inverse(Affine m) {
            double det = m.a() * m.d() - m.b() * m.c();
            if (det == 0) {
                return Affine.IDENTITY;
            }
            double a = m.d() / det;
            double b = -m.b() / det;
            double c = -m.c() / det;
            double d = m.a() / det;
            return new Affine(a, b, c, d, -(a * m.e() + c * m.f()), -(b * m.e() + d * m.f()));
        }

        void ellipse(double cx, double cy, double rx, double ry) {
            double k = 0.5522847498;
            moveTo(cx + rx, cy);
            cubicTo(cx + rx, cy + k * ry, cx + k * rx, cy + ry, cx, cy + ry);
            cubicTo(cx - k * rx, cy + ry, cx - rx, cy + k * ry, cx - rx, cy);
            cubicTo(cx - rx, cy - k * ry, cx - k * rx, cy - ry, cx, cy - ry);
            cubicTo(cx + k * rx, cy - ry, cx + rx, cy - k * ry, cx + rx, cy);
            close();
        }

        void rect(double x, double y, double w, double h, double rx, double ry) {
            if (rx <= 0 || ry <= 0) {
                moveTo(x, y);
                lineTo(x + w, y);
                lineTo(x + w, y + h);
                lineTo(x, y + h);
                close();
                return;
            }
            double k = 0.5522847498;
            moveTo(x + rx, y);
            lineTo(x + w - rx, y);
            cubicTo(x + w - rx + k * rx, y, x + w, y + ry - k * ry, x + w, y + ry);
            lineTo(x + w, y + h - ry);
            cubicTo(x + w, y + h - ry + k * ry, x + w - rx + k * rx, y + h, x + w - rx, y + h);
            lineTo(x + rx, y + h);
            cubicTo(x + rx - k * rx, y + h, x, y + h - ry + k * ry, x, y + h - ry);
            lineTo(x, y + ry);
            cubicTo(x, y + ry - k * ry, x + rx - k * rx, y, x + rx, y);
            close();
        }

        /** the commands of {@code d}: M L H V C S Q T Z, absolute and relative */
        void path(String d, String where) {
            int i = 0;
            char cmd = 0;
            double sx = 0;
            double sy = 0;       // the start of the subpath
            double cx2 = 0;
            double cy2 = 0;      // the last control point, for S and T
            char last = 0;
            int len = d.length();
            double[] buf = new double[6];
            while (true) {
                while (i < len && (Character.isWhitespace(d.charAt(i)) || d.charAt(i) == ',')) {
                    i++;
                }
                if (i >= len) {
                    break;
                }
                char c = d.charAt(i);
                if (Character.isLetter(c) && c != 'e' && c != 'E') {
                    cmd = c;
                    i++;
                    if (cmd == 'Z' || cmd == 'z') {
                        close();
                        ux = sx;
                        uy = sy;
                        last = 'Z';
                        continue;
                    }
                    if ("MmLlHhVvCcSsQqTt".indexOf(cmd) < 0) {
                        throw new UnsupportedSvgException("<" + where + ">: the path command '" + cmd + "' is not "
                            + "supported" + (cmd == 'A' || cmd == 'a' ? " (arcs)" : ""));
                    }
                } else if (cmd == 0) {
                    throw new UnsupportedSvgException("<" + where + ">: the path data does not start with a command");
                }
                int count = switch (Character.toUpperCase(cmd)) {
                    case 'H', 'V' -> 1;
                    case 'M', 'L', 'T' -> 2;
                    case 'S', 'Q' -> 4;
                    case 'C' -> 6;
                    default -> 0;
                };
                for (int k = 0; k < count; k++) {
                    while (i < len && (Character.isWhitespace(d.charAt(i)) || d.charAt(i) == ',')) {
                        i++;
                    }
                    int start = i;
                    if (i < len && (d.charAt(i) == '-' || d.charAt(i) == '+')) {
                        i++;
                    }
                    boolean dot = false;
                    while (i < len && (Character.isDigit(d.charAt(i)) || d.charAt(i) == '.' && !dot)) {
                        dot |= d.charAt(i) == '.';
                        i++;
                    }
                    if (i < len && (d.charAt(i) == 'e' || d.charAt(i) == 'E')) {
                        i++;
                        if (i < len && (d.charAt(i) == '-' || d.charAt(i) == '+')) {
                            i++;
                        }
                        while (i < len && Character.isDigit(d.charAt(i))) {
                            i++;
                        }
                    }
                    if (start == i) {
                        throw new UnsupportedSvgException("<" + where + ">: a number is expected in the path data at "
                            + start + ": '" + d.substring(start, Math.min(len, start + 20)) + "'");
                    }
                    buf[k] = Double.parseDouble(d.substring(start, i));
                }
                boolean rel = Character.isLowerCase(cmd);
                double ox = rel ? ux : 0;
                double oy = rel ? uy : 0;
                switch (Character.toUpperCase(cmd)) {
                    case 'M' -> {
                        moveTo(ox + buf[0], oy + buf[1]);
                        sx = ux;
                        sy = uy;
                        cmd = rel ? 'l' : 'L';  // the next pairs are lines
                        last = 'M';
                        continue;
                    }
                    case 'L' -> lineTo(ox + buf[0], oy + buf[1]);
                    case 'H' -> lineTo(ox + buf[0], uy);
                    case 'V' -> lineTo(ux, oy + buf[0]);
                    case 'C' -> {
                        cx2 = ox + buf[2];
                        cy2 = oy + buf[3];
                        cubicTo(ox + buf[0], oy + buf[1], cx2, cy2, ox + buf[4], oy + buf[5]);
                    }
                    case 'S' -> {
                        double x1 = "CS".indexOf(last) >= 0 ? 2 * ux - cx2 : ux;
                        double y1 = "CS".indexOf(last) >= 0 ? 2 * uy - cy2 : uy;
                        cx2 = ox + buf[0];
                        cy2 = oy + buf[1];
                        cubicTo(x1, y1, cx2, cy2, ox + buf[2], oy + buf[3]);
                    }
                    case 'Q' -> {
                        cx2 = ox + buf[0];
                        cy2 = oy + buf[1];
                        quadTo(cx2, cy2, ox + buf[2], oy + buf[3]);
                    }
                    case 'T' -> {
                        cx2 = "QT".indexOf(last) >= 0 ? 2 * ux - cx2 : ux;
                        cy2 = "QT".indexOf(last) >= 0 ? 2 * uy - cy2 : uy;
                        quadTo(cx2, cy2, ox + buf[0], oy + buf[1]);
                    }
                    default -> throw new IllegalStateException("unreachable: " + cmd);
                }
                last = Character.toUpperCase(cmd);
            }
        }
    }

    // ========================================================================================= raster ===

    /** receives the coverage of one row of pixels */
    interface RowSink {
        void row(int y, int x0, float[] coverage, int length);
    }

    /** sub-rows per pixel row */
    private static final int SUB = 16;

    /**
     * Scan-converts closed polygons (non-zero or even-odd), with exact coverage along each of {@link #SUB} sub-rows.
     */
    static void scan(List<Poly> polys, boolean evenOdd, int width, int height, RowSink sink) {
        int edges = 0;
        for (Poly p : polys) {
            edges += p.n;
        }
        double[] x0s = new double[edges];
        double[] y0s = new double[edges];
        double[] slopes = new double[edges];
        double[] y1s = new double[edges];
        int[] dirs = new int[edges];
        int count = 0;
        double minX = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE;
        double minY = Double.MAX_VALUE;
        double maxY = -Double.MAX_VALUE;
        for (Poly p : polys) {
            for (int k = 0; k < p.n; k++) {
                double ax = p.x(k);
                double ay = p.y(k);
                double bx = p.x((k + 1) % p.n);
                double by = p.y((k + 1) % p.n);
                minX = Math.min(minX, ax);
                maxX = Math.max(maxX, ax);
                minY = Math.min(minY, ay);
                maxY = Math.max(maxY, ay);
                if (ay == by || !Double.isFinite(ax + ay + bx + by)) {
                    continue;
                }
                int dir = ay < by ? 1 : -1;
                if (dir < 0) {
                    double t = ax;
                    ax = bx;
                    bx = t;
                    t = ay;
                    ay = by;
                    by = t;
                }
                x0s[count] = ax;
                y0s[count] = ay;
                y1s[count] = by;
                slopes[count] = (bx - ax) / (by - ay);
                dirs[count] = dir;
                count++;
            }
        }
        if (count == 0) {
            return;
        }
        int rowFrom = (int) Math.max(0, Math.floor(minY));
        int rowTo = (int) Math.min(height, Math.ceil(maxY));
        int colFrom = (int) Math.max(0, Math.floor(minX));
        int colTo = (int) Math.min(width, Math.ceil(maxX) + 1);
        if (rowFrom >= rowTo || colFrom >= colTo) {
            return;
        }
        Integer[] boxed = new Integer[count];
        for (int k = 0; k < count; k++) {
            boxed[k] = k;
        }
        Arrays.sort(boxed, (p, q) -> Double.compare(y0s[p], y0s[q]));
        int[] order = new int[count];
        for (int k = 0; k < count; k++) {
            order[k] = boxed[k];
        }
        int w = colTo - colFrom;
        float[] direct = new float[w + 2];
        float[] carry = new float[w + 2];
        float[] coverage = new float[w];
        int[] active = new int[count];
        int activeCount = 0;
        int next = 0;
        double[] xs = new double[count];
        int[] ds = new int[count];
        float weight = 1f / SUB;
        for (int row = rowFrom; row < rowTo; row++) {
            Arrays.fill(direct, 0);
            Arrays.fill(carry, 0);
            boolean any = false;
            for (int sub = 0; sub < SUB; sub++) {
                double sy = row + (sub + 0.5) / SUB;
                while (next < count && y0s[order[next]] <= sy) {
                    active[activeCount++] = order[next++];
                }
                int n = 0;
                for (int k = 0; k < activeCount; k++) {
                    int e = active[k];
                    if (y1s[e] <= sy) {
                        active[k--] = active[--activeCount];
                        continue;
                    }
                    if (y0s[e] > sy) {
                        continue;
                    }
                    double x = x0s[e] + (sy - y0s[e]) * slopes[e];
                    int at = n++;
                    while (at > 0 && xs[at - 1] > x) {
                        xs[at] = xs[at - 1];
                        ds[at] = ds[at - 1];
                        at--;
                    }
                    xs[at] = x;
                    ds[at] = dirs[e];
                }
                int winding = 0;
                for (int k = 0; k + 1 <= n; k++) {
                    winding += ds[k];
                    boolean inside = evenOdd ? (winding & 1) != 0 : winding != 0;
                    if (!inside || k + 1 >= n) {
                        continue;
                    }
                    double xa = Math.max(colFrom, Math.min(colTo, xs[k])) - colFrom;
                    double xb = Math.max(colFrom, Math.min(colTo, xs[k + 1])) - colFrom;
                    if (xb <= xa) {
                        continue;
                    }
                    any = true;
                    int pa = (int) xa;
                    int pb = (int) xb;
                    direct[pa] += (float) ((1 - (xa - pa)) * weight);
                    carry[pa + 1] += weight;
                    direct[pb] -= (float) ((1 - (xb - pb)) * weight);
                    carry[pb + 1] -= weight;
                }
            }
            if (!any) {
                continue;
            }
            float run = 0;
            for (int k = 0; k < w; k++) {
                run += carry[k];
                float c = direct[k] + run;
                coverage[k] = c < 0 ? 0 : Math.min(1, c);
            }
            sink.row(row, colFrom, coverage, w);
        }
    }

    // ========================================================================================= stroke ===

    /** outlines of a stroke as polygons, all counter-clockwise, so that their non-zero union is the stroke */
    static List<Poly> strokeOutline(List<Poly> lines, double halfWidth, String join, String cap, double miterLimit,
                                    double[] dashes, double dashOffset) {
        List<Poly> out = new ArrayList<>();
        for (Poly line : lines) {
            List<Poly> pieces = dashes == null ? List.of(line) : dash(line, dashes, dashOffset);
            for (Poly p : pieces) {
                outline(p, halfWidth, join, cap, miterLimit, out);
            }
        }
        return out;
    }

    private static List<Poly> dash(Poly line, double[] pattern, double offset) {
        List<Poly> out = new ArrayList<>();
        double total = 0;
        for (double v : pattern) {
            total += v;
        }
        if (total <= 0) {
            return List.of(line);
        }
        int index = 0;
        double left = pattern[0];
        double off = ((offset % total) + total) % total;
        while (off > 0) {
            if (off >= left) {
                off -= left;
                index = (index + 1) % pattern.length;
                left = pattern[index];
            } else {
                left -= off;
                off = 0;
            }
        }
        int segments = line.closed ? line.n : line.n - 1;
        Poly current = null;
        for (int k = 0; k < segments; k++) {
            double ax = line.x(k);
            double ay = line.y(k);
            double bx = line.x((k + 1) % line.n);
            double by = line.y((k + 1) % line.n);
            double len = Math.hypot(bx - ax, by - ay);
            double pos = 0;
            while (pos < len) {
                double step = Math.min(left, len - pos);
                boolean on = index % 2 == 0;
                if (on) {
                    if (current == null) {
                        current = new Poly();
                        current.add(ax + (bx - ax) * pos / len, ay + (by - ay) * pos / len);
                    }
                    current.add(ax + (bx - ax) * (pos + step) / len, ay + (by - ay) * (pos + step) / len);
                }
                pos += step;
                left -= step;
                if (left <= 1e-9) {
                    if (on && current != null) {
                        out.add(current);
                        current = null;
                    }
                    index = (index + 1) % pattern.length;
                    left = pattern[index];
                }
            }
        }
        if (current != null) {
            out.add(current);
        }
        return out;
    }

    private static void outline(Poly p, double hw, String join, String cap, double miterLimit, List<Poly> out) {
        int n = p.n;
        if (n == 1) {
            if (cap.equals("round")) {
                out.add(circle(p.x(0), p.y(0), hw));
            } else if (cap.equals("square")) {
                out.add(ccw(box(p.x(0) - hw, p.y(0) - hw, p.x(0) + hw, p.y(0) + hw)));
            }
            return;
        }
        boolean closed = p.closed && n > 2;
        int segments = closed ? n : n - 1;
        for (int k = 0; k < segments; k++) {
            double ax = p.x(k);
            double ay = p.y(k);
            double bx = p.x((k + 1) % n);
            double by = p.y((k + 1) % n);
            double len = Math.hypot(bx - ax, by - ay);
            if (len == 0) {
                continue;
            }
            double dx = (bx - ax) / len;
            double dy = (by - ay) / len;
            if (!closed && cap.equals("square")) {
                if (k == 0) {
                    ax -= dx * hw;
                    ay -= dy * hw;
                }
                if (k == segments - 1) {
                    bx += dx * hw;
                    by += dy * hw;
                }
            }
            double nx = -dy * hw;
            double ny = dx * hw;
            Poly quad = new Poly();
            quad.add(ax + nx, ay + ny);
            quad.add(bx + nx, by + ny);
            quad.add(bx - nx, by - ny);
            quad.add(ax - nx, ay - ny);
            out.add(ccw(quad));
        }
        int from = closed ? 0 : 1;
        int to = closed ? n : n - 1;
        for (int k = from; k < to; k++) {
            double vx = p.x(k);
            double vy = p.y(k);
            double px = p.x((k - 1 + n) % n);
            double py = p.y((k - 1 + n) % n);
            double qx = p.x((k + 1) % n);
            double qy = p.y((k + 1) % n);
            double l1 = Math.hypot(vx - px, vy - py);
            double l2 = Math.hypot(qx - vx, qy - vy);
            if (l1 == 0 || l2 == 0) {
                continue;
            }
            double d1x = (vx - px) / l1;
            double d1y = (vy - py) / l1;
            double d2x = (qx - vx) / l2;
            double d2y = (qy - vy) / l2;
            double cross = d1x * d2y - d1y * d2x;
            if (Math.abs(cross) < 1e-9 && d1x * d2x + d1y * d2y > 0) {
                continue;  // straight on
            }
            if (join.equals("round")) {
                out.add(circle(vx, vy, hw));
                continue;
            }
            // the outer side is the one the next segment turns away from
            double n1x = -d1y;
            double n1y = d1x;
            double side = n1x * d2x + n1y * d2y < 0 ? 1 : -1;
            double o1x = n1x * side * hw;
            double o1y = n1y * side * hw;
            double o2x = -d2y * side * hw;
            double o2y = d2x * side * hw;
            double cosHalf = Math.sqrt(Math.max(0, (1 + (o1x * o2x + o1y * o2y) / (hw * hw)) / 2));
            Poly wedge = new Poly();
            wedge.add(vx, vy);
            wedge.add(vx + o1x, vy + o1y);
            if (join.startsWith("miter") && cosHalf > 1e-9 && 1 / cosHalf <= miterLimit) {
                double mx = o1x + o2x;
                double my = o1y + o2y;
                double ml = Math.hypot(mx, my);
                double dist = hw / cosHalf;
                wedge.add(vx + mx / ml * dist, vy + my / ml * dist);
            }
            wedge.add(vx + o2x, vy + o2y);
            out.add(ccw(wedge));
        }
        if (!closed && cap.equals("round")) {
            out.add(circle(p.x(0), p.y(0), hw));
            out.add(circle(p.x(n - 1), p.y(n - 1), hw));
        }
    }

    private static Poly box(double x0, double y0, double x1, double y1) {
        Poly b = new Poly();
        b.add(x0, y0);
        b.add(x1, y0);
        b.add(x1, y1);
        b.add(x0, y1);
        return b;
    }

    private static Poly circle(double cx, double cy, double r) {
        int steps = (int) Math.max(8, Math.min(256, Math.ceil(2 * Math.PI * r / 1.5)));
        Poly c = new Poly();
        for (int k = 0; k < steps; k++) {
            double t = 2 * Math.PI * k / steps;
            c.add(cx + r * Math.cos(t), cy + r * Math.sin(t));
        }
        return ccw(c);
    }

    /** the same polygon, turned so that its signed area is positive */
    private static Poly ccw(Poly p) {
        double area = 0;
        for (int k = 0; k < p.n; k++) {
            int j = (k + 1) % p.n;
            area += p.x(k) * p.y(j) - p.x(j) * p.y(k);
        }
        if (area >= 0) {
            return p;
        }
        Poly r = new Poly();
        for (int k = p.n - 1; k >= 0; k--) {
            r.add(p.x(k), p.y(k));
        }
        return r;
    }

    // ======================================================================================= renderer ===

    /** draws a parsed document */
    static final class Renderer {
        private final Node root;
        private final double scale;
        private final Background background;
        private final List<Rule> rules = new ArrayList<>();
        private final Map<String, Node> ids = new HashMap<>();
        private int width;
        private int height;
        private double viewW;
        private double viewH;
        private float[] red;
        private float[] green;
        private float[] blue;
        /** the coverage of each pixel; the colors are premultiplied by it */
        private float[] cover;
        private int depth;

        Renderer(Node root, double scale, Background background) {
            this.root = root;
            this.scale = scale;
            this.background = background;
            collect(root);
        }

        private void collect(Node node) {
            String id = node.attr("id");
            if (id != null) {
                ids.putIfAbsent(id, node);
            }
            if (node.name.equals("style")) {
                parseCss(node.text.toString(), rules);
            }
            node.children.forEach(this::collect);
        }

        Image render() {
            double[] viewBox = root.attr("viewBox") == null ? null : numbers(root.attr("viewBox"));
            if (viewBox != null && viewBox.length != 4) {
                throw new UnsupportedSvgException("<svg>: the viewBox '" + root.attr("viewBox") + "' is not readable");
            }
            double w = size(root.attr("width"), viewBox == null ? -1 : viewBox[2]);
            double h = size(root.attr("height"), viewBox == null ? -1 : viewBox[3]);
            if (w <= 0 || h <= 0) {
                throw new UnsupportedSvgException("<svg>: the size is unknown (no width and height, no viewBox)");
            }
            viewW = viewBox == null ? w : viewBox[2];
            viewH = viewBox == null ? h : viewBox[3];
            width = (int) Math.ceil(w * scale - 1e-9);
            height = (int) Math.ceil(h * scale - 1e-9);
            if ((long) width * height > MAX_PIXELS) {
                throw new UnsupportedSvgException("<svg>: " + width + "x" + height + " pixels is too large "
                    + "(at most " + MAX_PIXELS + " pixels): use a smaller scale");
            }
            red = new float[width * height];
            green = new float[width * height];
            blue = new float[width * height];
            cover = new float[width * height];
            if (background == Background.WHITE) {
                Arrays.fill(red, 1);
                Arrays.fill(green, 1);
                Arrays.fill(blue, 1);
                Arrays.fill(cover, 1);
            }
            Affine base = new Affine(scale, 0, 0, scale, 0, 0);
            if (viewBox != null) {
                base = base.then(new Affine(w / viewBox[2], 0, 0, h / viewBox[3], 0, 0))
                    .then(Affine.translate(-viewBox[0], -viewBox[1]));
            }
            Map<String, String> initial = new HashMap<>(INITIAL);
            draw(root, base, computed(root, initial), 1, null);
            int[] argb = new int[width * height];
            for (int k = 0; k < argb.length; k++) {
                float a = cover[k];
                int a8 = channel(a);
                argb[k] = a8 == 0 ? 0 : a8 << 24 | channel(red[k] / a) << 16 | channel(green[k] / a) << 8
                    | channel(blue[k] / a);
            }
            return new Image(width, height, argb);
        }

        private static int channel(float v) {
            return Math.round(Math.max(0, Math.min(1, v)) * 255);
        }

        private static double size(String value, double fallback) {
            if (value == null || value.isBlank() || value.strip().endsWith("%")) {
                return fallback;
            }
            String v = value.strip();
            if (!v.matches("[-+]?[\\d.]+(px)?")) {
                throw new UnsupportedSvgException("<svg>: the size '" + value + "' is not supported (only pixels)");
            }
            return number(v);
        }

        /** the style of an element: inherited values, then attributes, then the style sheet, then style="..." */
        private Map<String, String> computed(Node node, Map<String, String> parent) {
            Map<String, String> style = new HashMap<>();
            for (String key : INHERITED) {
                String v = parent.get(key);
                if (v != null) {
                    style.put(key, v);
                }
            }
            for (String key : PROPERTIES) {
                String v = node.attr(key);
                if (v != null) {
                    style.put(key, v.strip());
                }
            }
            List<Rule> matching = new ArrayList<>();
            for (Rule rule : rules) {
                if ((rule.scope() == null || rule.scope().equals(root.attr("id"))) && rule.matches(node)) {
                    matching.add(rule);
                }
            }
            matching.sort((p, q) -> p.specificity() != q.specificity()
                ? Integer.compare(p.specificity(), q.specificity()) : Integer.compare(p.order(), q.order()));
            for (Rule rule : matching) {
                style.putAll(rule.declarations());
            }
            String inline = node.attr("style");
            if (inline != null) {
                style.putAll(declarations(inline));
            }
            for (String key : List.of("filter", "mask", "marker-start", "marker-mid", "marker-end")) {
                String v = style.get(key);
                if (v != null && !v.equals("none")) {
                    throw new UnsupportedSvgException("<" + node.name + ">: " + key + " is not supported");
                }
            }
            return style;
        }

        private void draw(Node node, Affine ctm, Map<String, String> style, double alpha, float[] mask) {
            if (++depth > 64) {
                throw new UnsupportedSvgException("<" + node.name + ">: too deeply nested (or <use> refers to itself)");
            }
            try {
                if ("none".equals(style.get("display")) || "hidden".equals(style.get("visibility"))
                        && !node.name.equals("g") && !node.name.equals("svg")) {
                    return;
                }
                Affine m = node.attr("transform") == null || node == root ? ctm
                    : ctm.then(transform(node.attr("transform"), node.name));
                double a = alpha * opacity(style.get("opacity"));
                float[] clip = clip(style.get("clip-path"), m, mask, node.name);
                switch (node.name) {
                    case "svg" -> {
                        if (node != root) {
                            throw new UnsupportedSvgException("<svg> inside <svg> is not supported");
                        }
                        children(node, m, style, a, clip);
                    }
                    case "g", "a" -> children(node, m, style, a, clip);
                    case "defs", "clipPath", "title", "desc", "metadata", "style", "symbol", "linearGradient",
                         "radialGradient", "pattern", "marker", "mask", "filter" -> {
                        // not drawn by themselves
                    }
                    case "script" -> {
                        // a picture as it is before any script runs (the cross of CuPlot.crosshair() stays hidden)
                    }
                    case "use" -> {
                        String href = node.attr("href") != null ? node.attr("href") : node.attr("xlink:href");
                        Node target = href != null && href.startsWith("#") ? ids.get(href.substring(1)) : null;
                        if (target == null) {
                            throw new UnsupportedSvgException("<use>: '" + href + "' is not an element of this SVG");
                        }
                        Affine at = m.then(Affine.translate(len(node, "x", viewW), len(node, "y", viewH)));
                        draw(target, at, computed(target, style), a, clip);
                    }
                    case "path", "rect", "circle", "ellipse", "line", "polyline", "polygon" ->
                        shape(node, geometry(node, m), style, a, clip);
                    default -> throw new UnsupportedSvgException("the SVG element <" + node.name + "> is not "
                        + "supported by the PNG renderer" + (node.name.equals("text")
                        ? " (text is drawn as paths in core-utils; a character without a glyph in its fonts?)" : ""));
                }
            } finally {
                depth--;
            }
        }

        private void children(Node node, Affine m, Map<String, String> style, double alpha, float[] mask) {
            for (Node child : node.children) {
                draw(child, m, computed(child, style), alpha, mask);
            }
        }

        private static double opacity(String value) {
            if (value == null) {
                return 1;
            }
            double v = number(resolveVar(value));
            return Math.max(0, Math.min(1, v));
        }

        private double len(Node node, String key, double reference) {
            String v = node.attr(key);
            if (v == null || v.isBlank()) {
                return 0;
            }
            v = v.strip();
            try {
                return v.endsWith("%") ? number(v) * reference : number(v);
            } catch (NumberFormatException ex) {
                throw new UnsupportedSvgException("<" + node.name + ">: " + key + "=\"" + v + "\" is not supported");
            }
        }

        private Shape geometry(Node node, Affine m) {
            Shape shape = new Shape(m);
            switch (node.name) {
                case "path" -> {
                    String d = node.attr("d");
                    if (d != null) {
                        shape.path(d, "path");
                    }
                }
                case "rect" -> {
                    double w = len(node, "width", viewW);
                    double h = len(node, "height", viewH);
                    if (w > 0 && h > 0) {
                        double rx = node.attr("rx") != null ? len(node, "rx", viewW) : len(node, "ry", viewH);
                        double ry = node.attr("ry") != null ? len(node, "ry", viewH) : rx;
                        shape.rect(len(node, "x", viewW), len(node, "y", viewH), w, h,
                            Math.min(rx, w / 2), Math.min(ry, h / 2));
                    }
                }
                case "circle" -> {
                    double r = len(node, "r", Math.hypot(viewW, viewH) / Math.sqrt(2));
                    if (r > 0) {
                        shape.ellipse(len(node, "cx", viewW), len(node, "cy", viewH), r, r);
                    }
                }
                case "ellipse" -> {
                    double rx = len(node, "rx", viewW);
                    double ry = len(node, "ry", viewH);
                    if (rx > 0 && ry > 0) {
                        shape.ellipse(len(node, "cx", viewW), len(node, "cy", viewH), rx, ry);
                    }
                }
                case "line" -> {
                    shape.moveTo(len(node, "x1", viewW), len(node, "y1", viewH));
                    shape.lineTo(len(node, "x2", viewW), len(node, "y2", viewH));
                }
                case "polyline", "polygon" -> {
                    double[] p = numbers(node.attr("points") == null ? "" : node.attr("points"));
                    for (int k = 0; k + 1 < p.length; k += 2) {
                        if (k == 0) {
                            shape.moveTo(p[0], p[1]);
                        } else {
                            shape.lineTo(p[k], p[k + 1]);
                        }
                    }
                    if (node.name.equals("polygon") && p.length >= 2) {
                        shape.close();
                    }
                }
                default -> throw new IllegalStateException("not a shape: " + node.name);
            }
            return shape;
        }

        private void shape(Node node, Shape shape, Map<String, String> style, double alpha, float[] mask) {
            if (shape.polys.isEmpty()) {
                return;
            }
            String color = style.getOrDefault("color", "#000000");
            Paint fill = paint(style.getOrDefault("fill", "#000000"), color, node.name);
            Paint stroke = paint(style.getOrDefault("stroke", "none"), color, node.name);
            double fillAlpha = alpha * fill.alpha() * opacity(style.get("fill-opacity"));
            double strokeAlpha = alpha * stroke.alpha() * opacity(style.get("stroke-opacity"));
            boolean strokeFirst = style.getOrDefault("paint-order", "normal").strip().startsWith("stroke");
            if (strokeFirst) {
                stroke(shape, style, stroke, strokeAlpha, mask, node.name);
            }
            if (!fill.none() && fillAlpha > 0) {
                boolean evenOdd = "evenodd".equals(style.get("fill-rule"));
                fill(shape.polys, evenOdd, fill.rgb(), fillAlpha, mask);
            }
            if (!strokeFirst) {
                stroke(shape, style, stroke, strokeAlpha, mask, node.name);
            }
        }

        private void stroke(Shape shape, Map<String, String> style, Paint stroke, double alpha, float[] mask,
                            String where) {
            if (stroke.none() || alpha <= 0) {
                return;
            }
            double k = shape.ctm.scale();
            double w = number(resolveVar(style.getOrDefault("stroke-width", "1"))) * k;
            if (w <= 0) {
                return;
            }
            double[] dashes = null;
            String dash = style.get("stroke-dasharray");
            if (dash != null && !dash.isBlank() && !dash.strip().equals("none")) {
                double[] d = numbers(resolveVar(dash));
                if (d.length > 0 && Arrays.stream(d).anyMatch(v -> v > 0) && Arrays.stream(d).noneMatch(v -> v < 0)) {
                    dashes = d.length % 2 == 0 ? d : concat(d, d);
                    for (int i = 0; i < dashes.length; i++) {
                        dashes[i] *= k;
                    }
                }
            }
            double offset = style.get("stroke-dashoffset") == null ? 0
                : number(resolveVar(style.get("stroke-dashoffset"))) * k;
            String join = style.getOrDefault("stroke-linejoin", "miter").strip();
            String cap = style.getOrDefault("stroke-linecap", "butt").strip();
            if (!Set.of("miter", "miter-clip", "round", "bevel", "arcs").contains(join)
                    || !Set.of("butt", "round", "square").contains(cap)) {
                throw new UnsupportedSvgException("<" + where + ">: stroke-linejoin '" + join + "' or stroke-linecap '"
                    + cap + "' is not supported");
            }
            double limit = number(style.getOrDefault("stroke-miterlimit", "4"));
            fill(strokeOutline(shape.polys, w / 2, join, cap, limit, dashes, offset), false, stroke.rgb(), alpha, mask);
        }

        private static double[] concat(double[] a, double[] b) {
            double[] r = Arrays.copyOf(a, a.length + b.length);
            System.arraycopy(b, 0, r, a.length, b.length);
            return r;
        }

        private void fill(List<Poly> polys, boolean evenOdd, int rgb, double alpha, float[] mask) {
            float r = (rgb >> 16 & 0xFF) / 255f;
            float g = (rgb >> 8 & 0xFF) / 255f;
            float b = (rgb & 0xFF) / 255f;
            float a = (float) alpha;
            scan(polys, evenOdd, width, height, (y, x0, coverage, length) -> {
                int base = y * width + x0;
                for (int k = 0; k < length; k++) {
                    float c = coverage[k];
                    if (c <= 0) {
                        continue;
                    }
                    int at = base + k;
                    float s = c * a * (mask == null ? 1 : mask[at]);
                    red[at] += (r - red[at]) * s;      // source over, premultiplied: on white the same as
                    green[at] += (g - green[at]) * s;  // mixing with white, on nothing the color with alpha s
                    blue[at] += (b - blue[at]) * s;
                    cover[at] += (1 - cover[at]) * s;
                }
            });
        }

        /** the coverage of a clipPath, multiplied by the clip of the parent */
        private float[] clip(String value, Affine m, float[] parentMask, String where) {
            if (value == null || value.isBlank() || value.strip().equals("none")) {
                return parentMask;
            }
            Matcher url = Pattern.compile("url\\(\\s*['\"]?#([^)'\"]+)['\"]?\\s*\\)").matcher(value.strip());
            Node clipPath = url.matches() ? ids.get(url.group(1)) : null;
            if (clipPath == null || !clipPath.name.equals("clipPath")) {
                throw new UnsupportedSvgException("<" + where + ">: clip-path '" + value + "' is not a <clipPath> of "
                    + "this SVG");
            }
            if ("objectBoundingBox".equals(clipPath.attr("clipPathUnits"))) {
                throw new UnsupportedSvgException("<clipPath>: clipPathUnits=\"objectBoundingBox\" is not supported");
            }
            float[] mask = new float[width * height];
            Affine cm = clipPath.attr("transform") == null ? m : m.then(transform(clipPath.attr("transform"), "clipPath"));
            List<Poly> polys = new ArrayList<>();
            for (Node child : clipPath.children) {
                switch (child.name) {
                    case "path", "rect", "circle", "ellipse", "polygon" -> {
                        Affine at = child.attr("transform") == null ? cm : cm.then(transform(child.attr("transform"),
                            child.name));
                        polys.addAll(geometry(child, at).polys);
                    }
                    case "title", "desc" -> {
                        // nothing to draw
                    }
                    default -> throw new UnsupportedSvgException("<clipPath>: <" + child.name + "> inside is not "
                        + "supported");
                }
            }
            scan(polys, false, width, height, (y, x0, coverage, length) ->
                System.arraycopy(coverage, 0, mask, y * width + x0, length));
            if (parentMask != null) {
                for (int k = 0; k < mask.length; k++) {
                    mask[k] *= parentMask[k];
                }
            }
            return mask;
        }
    }
}
