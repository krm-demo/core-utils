package org.krmdemo.badges;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * A badge: a label on the left, a message on a colored background on the right, and an optional link.
 * The same badge can be written as a <a href="https://shields.io">shields.io</a> image address,
 * as Markdown or HTML for a README or a web page, or drawn locally as SVG (no network needed).
 * {@snippet :
 * Badge badge = new Badge("coverage", "96.4%", "4c1");
 * badge.shieldsUrl();  // https://img.shields.io/badge/coverage-96.4%25-4c1
 * badge.markdown();    // ![coverage: 96.4%](https://img.shields.io/badge/...)
 * badge.svg();         // <svg ...> the badge itself, in the flat style of shields.io
 * }
 *
 * @param label   the text on the left (may be empty)
 * @param message the text on the right
 * @param color   the color of the right side: a shields.io name ({@code brightgreen}, {@code red}, ...) or hex digits
 * @param logo    a <a href="https://simpleicons.org">Simple Icons</a> name for shields.io, or {@code null}
 * @param link    the address the badge leads to, or {@code null}
 */
public record Badge(String label, String message, String color, String logo, String link) {

    /** shields.io color names and their hex values */
    public static final Map<String, String> NAMED_COLORS = Map.ofEntries(
        Map.entry("brightgreen", "4c1"), Map.entry("green", "97ca00"), Map.entry("yellowgreen", "a4a61d"),
        Map.entry("yellow", "dfb317"), Map.entry("orange", "fe7d37"), Map.entry("red", "e05d44"),
        Map.entry("blue", "007ec6"), Map.entry("lightgrey", "9f9f9f"), Map.entry("grey", "555"),
        Map.entry("blueviolet", "8a2be2"), Map.entry("success", "4c1"), Map.entry("important", "fe7d37"),
        Map.entry("critical", "e05d44"), Map.entry("informational", "007ec6"), Map.entry("inactive", "9f9f9f"));

    /**
     * @param label   the text on the left
     * @param message the text on the right
     * @param color   the color of the right side
     * @param logo    a Simple Icons name, or {@code null}
     * @param link    the address the badge leads to, or {@code null}
     */
    public Badge {
        label = label == null ? "" : label;
        Objects.requireNonNull(message, "message");
        Objects.requireNonNull(color, "color");
    }

    /**
     * @param label   the text on the left
     * @param message the text on the right
     * @param color   the color of the right side
     */
    public Badge(String label, String message, String color) {
        this(label, message, color, null, null);
    }

    /**
     * @param link the address the badge leads to
     * @return the same badge with a link
     */
    public Badge withLink(String link) {
        return new Badge(label, message, color, logo, link);
    }

    /**
     * @param logo a Simple Icons name, like {@code github}
     * @return the same badge with a logo (shown by shields.io only)
     */
    public Badge withLogo(String logo) {
        return new Badge(label, message, color, logo, link);
    }

    /**
     * @return the color as {@code #rrggbb} (or {@code #rgb})
     */
    public String hexColor() {
        String named = NAMED_COLORS.get(color.toLowerCase(Locale.ROOT));
        String hex = named != null ? named : color.replaceFirst("^#", "");
        return "#" + hex;
    }

    /**
     * @return the alternative text of the image: {@code "label: message"}
     */
    public String altText() {
        return label.isEmpty() ? message : label + ": " + message;
    }

    // ------------------------------------------- shields.io --------------------------------------------

    /**
     * @return the address of this badge on shields.io
     */
    public String shieldsUrl() {
        String url = "https://img.shields.io/badge/" + shieldsPart(label) + "-" + shieldsPart(message) + "-"
            + encode(hexColor().substring(1));
        return logo == null ? url : url + "?logo=" + encode(logo) + "&logoColor=white";
    }

    /**
     * @return Markdown of the shields.io image, linked when the badge has a link
     */
    public String markdown() {
        String image = "![" + altText().replace("]", "\\]") + "](" + shieldsUrl() + ")";
        return link == null ? image : "[" + image + "](" + link + ")";
    }

    /**
     * @return HTML of the shields.io image, linked when the badge has a link
     */
    public String html() {
        String image = "<img src=\"" + escape(shieldsUrl()) + "\" alt=\"" + escape(altText()) + "\">";
        return link == null ? image : "<a href=\"" + escape(link) + "\">" + image + "</a>";
    }

    /** shields.io path escaping: "-" becomes "--", "_" becomes "__", spaces become "_" */
    private static String shieldsPart(String text) {
        return encode(text.replace("-", "--").replace("_", "__")).replace("+", "_");
    }

    private static String encode(String text) {
        return URLEncoder.encode(text, StandardCharsets.UTF_8);
    }

    // ---------------------------------------------- SVG ----------------------------------------------

    /**
     * Draws the badge locally in the flat style of shields.io (Verdana 11px, 20px high, rounded corners),
     * linked when the badge has a link.
     *
     * @return a standalone SVG picture
     */
    public String svg() {
        int labelWidth = label.isEmpty() ? 0 : textWidth(label) + 10;
        int messageWidth = textWidth(message) + 10;
        int width = labelWidth + messageWidth;
        String title = escape(altText());
        String id = "b" + Integer.toHexString(Objects.hash(label, message, color));  // unique ids when inlined together
        String body = """
            <linearGradient id="%1$s-s" x2="0" y2="100%%"><stop offset="0" stop-color="#bbb" stop-opacity=".1"/>\
            <stop offset="1" stop-opacity=".1"/></linearGradient>\
            <clipPath id="%1$s-r"><rect width="%2$d" height="20" rx="3" fill="#fff"/></clipPath>\
            <g clip-path="url(#%1$s-r)"><rect width="%3$d" height="20" fill="#555"/>\
            <rect x="%4$d" width="%5$d" height="20" fill="%6$s"/><rect width="%7$d" height="20" fill="url(#%1$s-s)"/></g>\
            <g fill="#fff" text-anchor="middle" font-family="Verdana,Geneva,DejaVu Sans,sans-serif" font-size="11">\
            %8$s\
            <text x="%9$.1f" y="15" fill="#010101" fill-opacity=".3">%10$s</text><text x="%11$.1f" y="14">%12$s</text></g>""";
        body = String.format(Locale.ROOT, body, id, width, labelWidth, labelWidth, messageWidth, hexColor(), width,
                label.isEmpty() ? "" : String.format(Locale.ROOT,
                    "<text x=\"%.1f\" y=\"15\" fill=\"#010101\" fill-opacity=\".3\">%s</text><text x=\"%.1f\" y=\"14\">%s</text>",
                    labelWidth / 2.0, escape(label), labelWidth / 2.0, escape(label)),
                labelWidth + messageWidth / 2.0, escape(message), labelWidth + messageWidth / 2.0, escape(message));
        if (link != null) {
            body = "<a href=\"" + escape(link) + "\">" + body + "</a>";
        }
        return ("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"%d\" height=\"20\" role=\"img\" aria-label=\"%s\">"
            + "<title>%s</title>%s</svg>").formatted(width, title, title, body);
    }

    /**
     * The badge as a <a href="https://shields.io/badges/endpoint-badge">shields.io endpoint</a>: a small JSON file
     * on any web server (like GitHub Pages) that {@code https://img.shields.io/endpoint?url=...} turns into the image,
     * so the numbers of a build can change without changing the README that shows them.
     *
     * @return {@code {"schemaVersion":1,"label":"...","message":"...","color":"..."}} (and {@code "namedLogo"} if there is a logo)
     */
    public String endpointJson() {
        return "{\"schemaVersion\":1,\"label\":" + jsonString(label) + ",\"message\":" + jsonString(message)
            + ",\"color\":" + jsonString(hexColor().substring(1))
            + (logo == null ? "" : ",\"namedLogo\":" + jsonString(logo)) + "}";
    }

    private static String jsonString(String text) {
        StringBuilder sb = new StringBuilder("\"");
        for (char ch : text.toCharArray()) {
            switch (ch) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                default -> {
                    if (ch < 0x20) {
                        sb.append(String.format(Locale.ROOT, "\\u%04x", (int) ch));
                    } else {
                        sb.append(ch);
                    }
                }
            }
        }
        return sb.append('"').toString();
    }

    /**
     * @return the {@link #svg()} as a {@code data:} URI, for {@code <img src="...">} without network
     */
    public String svgDataUri() {
        return "data:image/svg+xml;base64," + Base64.getEncoder().encodeToString(svg().getBytes(StandardCharsets.UTF_8));
    }

    /** approximate width of a text in Verdana 11px, the font of shields.io badges */
    static int textWidth(String text) {
        double width = 0;
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if ("iljI|.,:;'!".indexOf(ch) >= 0) {
                width += 3.4;
            } else if ("ft()[]{} -/\\\"".indexOf(ch) >= 0) {
                width += 4.6;
            } else if ("mwMW%@".indexOf(ch) >= 0) {
                width += 10.4;
            } else if (Character.isUpperCase(ch) || Character.isDigit(ch) || "#&$?+=<>~_".indexOf(ch) >= 0) {
                width += 7.6;
            } else {
                width += 6.6;
            }
        }
        return (int) Math.ceil(width);
    }

    static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
            .replace("\"", "&quot;").replace("'", "&#39;");
    }

    @Override
    public String toString() {
        return markdown();
    }
}
