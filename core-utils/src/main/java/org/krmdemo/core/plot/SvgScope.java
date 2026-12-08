package org.krmdemo.core.plot;

import org.krmdemo.cu.CU;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.CRC32;

/**
 * Makes an SVG picture look the same in an {@code <img>}, as a file, and pasted into any HTML page.
 * <p>
 * A {@code <style>} of an SVG that is inlined into a page is a style sheet of the whole page: its {@code .ink} paints
 * the page's own {@code .ink} too, and two pictures with the same class names paint each other. So the root
 * {@code <svg>} gets an id of its own, {@code cu-} and a hash of the picture (the same picture, the same id, so the
 * output stays the same from build to build), and every rule is written under it: {@code .ink} becomes
 * {@code #cu-1a2b3c4d .ink}, which also wins over the usual rules of a page ({@code path}, {@code .icon path}) by its
 * specificity. The names of {@code @keyframes} get the id too.
 * <p>
 * The other way round, the rules of the page must not reach the picture: {@code svg {fill: red}} or
 * {@code svg path {fill: currentColor}} of an icon set would paint the letters, and a color given by an attribute
 * ({@code fill="#1f77b4"}) loses to any rule of CSS. So the colors of the attributes move into {@code style}, which
 * wins over the rules of a page, the root starts with the defaults of SVG ({@link #BASELINE}), and every element
 * of the picture takes its colors from its parent again ({@code #id *}), unless a rule of the picture says otherwise.
 * <p>
 * Light and dark: the rules of {@code @media (prefers-color-scheme: dark)} also apply when the page asks for dark
 * itself ({@code <html data-theme="dark">} or {@code <html class="dark">}), and the light ones when it asks for
 * light on a dark system ({@code data-theme="light"}, {@code class="light"}). {@link SvgRaster} draws the light
 * picture.
 * <p>
 * The ids inside the picture ({@code <clipPath id="area">}, the glyphs of {@code <defs>}) get the id of the
 * picture in front, and so do the references to them ({@code url(#area)}): two pictures in one page never take
 * each other's clip. Ids that start with {@code cu-} are left as they are: they are made from what they stand for
 * (the glyph {@code cu-mono-14-58} is the letter {@code X} at 14 pixels), so two pictures may share them.
 * <p>
 * The style sheets are those that core-utils writes: rules, {@code @media} and {@code @keyframes}, no comments and no
 * strings. In a th-tool template: {@code cu.svgScope(svg)}.
 * <p>Source: {@cu.src} &middot; tests: {@cu.tested}</p>
 */
@CU
public final class SvgScope {

    private static final Pattern STYLE = Pattern.compile("(?s)<style>(.*?)</style>");
    private static final Pattern ROOT = Pattern.compile("<svg\\b([^>]*)>");
    private static final Pattern KEYFRAMES = Pattern.compile("@keyframes\\s+([\\w-]+)");
    private static final String DARK_MEDIA = "@media (prefers-color-scheme: dark)";

    /** what a page sets to ask for dark: a {@code data-theme} attribute or a class of the root element */
    static final List<String> PAGE_DARK = List.of(":root[data-theme=dark]", ":root.dark");

    /** what a page sets to ask for light */
    static final List<String> PAGE_LIGHT = List.of(":root[data-theme=light]", ":root.light");

    /** the painting properties that the page could set and that every element takes from its parent */
    static final List<String> PAINT = List.of("fill", "fill-opacity", "fill-rule", "stroke", "stroke-width",
        "stroke-opacity", "stroke-dasharray", "stroke-linecap", "stroke-linejoin", "color");

    /** the defaults of SVG for the root, and inheritance for every element below it */
    static final String BASELINE = "#%1$s{fill:#000;fill-opacity:1;fill-rule:nonzero;stroke:none;stroke-width:1;"
        + "stroke-opacity:1;stroke-dasharray:none;stroke-linecap:butt;stroke-linejoin:miter;color:#000;opacity:1}"
        + "#%1$s *{" + String.join("", PAINT.stream().map(p -> p + ":inherit;").toList()) + "}";

    private static final Pattern TAG = Pattern.compile("<([a-zA-Z][\\w:-]*)(\\s[^>]*?)?(/?)>");
    private static final Pattern PRESENTATION = Pattern.compile(
        "\\s(fill|fill-opacity|fill-rule|stroke|stroke-width|stroke-opacity|stroke-dasharray|stroke-linecap|"
            + "stroke-linejoin|opacity)=\"([^\"]*)\"");
    private static final Pattern STYLE_ATTR = Pattern.compile("\\sstyle=\"([^\"]*)\"");

    private SvgScope() {
    }

    /**
     * @param svg a standalone SVG picture of core-utils (with or without a {@code <style>})
     * @return the same picture, its root with an id of its own, its inner ids and its style sheets under that id;
     *         a picture whose root has an id already is returned as it is
     */
    public static String svgScope(String svg) {
        Objects.requireNonNull(svg, "svg");
        Matcher root = ROOT.matcher(svg);
        if (!root.find() || root.group(1).contains(" id=\"")) {
            return svg;
        }
        String id = id(svg);
        String withId = svg.substring(0, root.start()) + "<svg id=\"" + id + "\"" + root.group(1) + ">"
            + styled(ids(id, svg.substring(root.end())));
        Matcher style = STYLE.matcher(withId);
        StringBuilder sb = new StringBuilder();
        boolean any = false;
        while (style.find()) {
            style.appendReplacement(sb, Matcher.quoteReplacement("<style>" + css(id, style.group(1)) + "</style>"));
            any = true;
        }
        style.appendTail(sb);
        if (!any) {
            int body = sb.indexOf(">", sb.indexOf("<svg id=")) + 1;
            sb.insert(body, "<style>" + css(id, "") + "</style>");
        }
        return sb.toString();
    }

    /** the colors of the attributes of the elements, moved into their {@code style} (before what it says) */
    private static String styled(String body) {
        return TAG.matcher(body).replaceAll(t -> {
            String attrs = t.group(2);
            if (attrs == null || !PRESENTATION.matcher(attrs).find()) {
                return Matcher.quoteReplacement(t.group());
            }
            StringBuilder decl = new StringBuilder();
            Matcher p = PRESENTATION.matcher(attrs);
            while (p.find()) {
                decl.append(p.group(1)).append(':').append(p.group(2)).append(';');
            }
            String rest = PRESENTATION.matcher(attrs).replaceAll("");
            Matcher st = STYLE_ATTR.matcher(rest);
            if (st.find()) {
                rest = rest.substring(0, st.start()) + " style=\"" + decl + st.group(1) + "\"" + rest.substring(st.end());
            } else {
                decl.setLength(decl.length() - 1);
                rest = rest + " style=\"" + decl + "\"";
            }
            return Matcher.quoteReplacement("<" + t.group(1) + rest + t.group(3) + ">");
        });
    }

    private static final Pattern INNER_ID = Pattern.compile("\\bid=\"([^\"]+)\"");

    /** the inner ids and the references to them, with the id of the picture in front */
    private static String ids(String id, String body) {
        List<String> inner = new ArrayList<>();
        Matcher m = INNER_ID.matcher(body);
        while (m.find()) {
            if (!m.group(1).startsWith("cu-")) {
                inner.add(m.group(1));
            }
        }
        if (inner.isEmpty()) {
            return body;
        }
        String alternatives = String.join("|", inner.stream().map(Pattern::quote).toList());
        return Pattern.compile("(\\bid=\"|url\\(#|href=\"#)(" + alternatives + ")(?=[\")])").matcher(body)
            .replaceAll(r -> Matcher.quoteReplacement(r.group(1) + id + "-" + r.group(2)));
    }

    /**
     * @param svg a picture
     * @return its id: {@code cu-} and 8 hex digits of a hash of it
     */
    static String id(String svg) {
        CRC32 crc = new CRC32();
        crc.update(svg.getBytes(StandardCharsets.UTF_8));
        return String.format(Locale.ROOT, "cu-%08x", crc.getValue());
    }

    /**
     * @param id  the id of the picture
     * @param css a style sheet of it
     * @return the style sheet written under {@code #id}
     */
    static String css(String id, String css) {
        List<String> names = new ArrayList<>();
        Matcher kf = KEYFRAMES.matcher(css);
        while (kf.find()) {
            names.add(kf.group(1));
        }
        List<Block> blocks = blocks(css);
        String light = blocks.stream().filter(b -> b.at() == null).map(b -> b.text()).reduce("", String::concat);
        StringBuilder sb = new StringBuilder(String.format(Locale.ROOT, BASELINE, id));
        for (Block block : blocks) {
            if (block.at() == null) {
                sb.append(rules(block.text(), List.of("#" + id)));
            } else if (block.at().startsWith("@keyframes")) {
                sb.append(block.at()).append('{').append(block.text()).append('}');
            } else if (block.at().equals(DARK_MEDIA)) {
                sb.append(DARK_MEDIA).append('{').append(rules(block.text(), List.of("#" + id)))
                    .append(rules(light, prefixed(PAGE_LIGHT, id))).append('}');
                sb.append(rules(block.text(), prefixed(PAGE_DARK, id)));
            } else {
                sb.append(block.at()).append('{').append(rules(block.text(), List.of("#" + id))).append('}');
            }
        }
        String scoped = sb.toString();
        for (String name : names) {
            scoped = scoped.replaceAll("(?<=@keyframes |animation:|animation-name:)" + Pattern.quote(name) + "\\b",
                Matcher.quoteReplacement(id + "-" + name));
        }
        return scoped;
    }

    private static List<String> prefixed(List<String> page, String id) {
        return page.stream().map(p -> p + " #" + id).toList();
    }

    /** a rule set ({@code at} is null) or an at-rule with its body */
    private record Block(String at, String text) {
    }

    private static List<Block> blocks(String css) {
        List<Block> blocks = new ArrayList<>();
        StringBuilder plain = new StringBuilder();
        int i = 0;
        while (i < css.length()) {
            if (css.charAt(i) == '@') {
                if (!plain.isEmpty()) {
                    blocks.add(new Block(null, plain.toString()));
                    plain.setLength(0);
                }
                int open = css.indexOf('{', i);
                int close = matching(css, open);
                blocks.add(new Block(css.substring(i, open).strip(), css.substring(open + 1, close)));
                i = close + 1;
            } else {
                int close = css.indexOf('}', i);
                if (close < 0) {
                    plain.append(css.substring(i));
                    break;
                }
                plain.append(css, i, close + 1);
                i = close + 1;
            }
        }
        if (!plain.toString().isBlank()) {
            blocks.add(new Block(null, plain.toString()));
        }
        return blocks;
    }

    private static int matching(String css, int open) {
        int depth = 0;
        for (int k = open; k < css.length(); k++) {
            if (css.charAt(k) == '{') {
                depth++;
            } else if (css.charAt(k) == '}' && --depth == 0) {
                return k;
            }
        }
        throw new IllegalArgumentException("a CSS block is not closed: " + css.substring(open));
    }

    /** every selector of the rules, once under each of the scopes */
    private static String rules(String rules, List<String> scopes) {
        StringBuilder sb = new StringBuilder();
        int i = 0;
        while (i < rules.length()) {
            int open = rules.indexOf('{', i);
            if (open < 0) {
                break;
            }
            int close = rules.indexOf('}', open);
            List<String> selectors = new ArrayList<>();
            for (String selector : rules.substring(i, open).split(",")) {
                if (!selector.isBlank()) {
                    for (String scope : scopes) {
                        selectors.add(scope + " " + selector.strip());
                    }
                }
            }
            sb.append(String.join(",", selectors)).append(rules, open, close + 1);
            i = close + 1;
        }
        return sb.toString();
    }
}
