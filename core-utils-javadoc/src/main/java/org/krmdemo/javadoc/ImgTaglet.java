package org.krmdemo.javadoc;

import javax.lang.model.element.Element;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.Locale;
import java.util.Map;

/**
 * {@code {@cu.img path [caption]}} - puts an image file into the page itself, so the docs need no copied files:
 * an SVG is inlined (it keeps its links and can follow the page's CSS), other images become {@code data:} URIs.
 * The path is relative to {@code cu.img.root} (by default the repository root). Text after the path is the
 * caption and the alternative text.
 * {@snippet :
 * /**
 *  * How the tree is balanced: {@cu.img docs/images/rotation.svg left rotation}
 *  *}
 * }
 */
public class ImgTaglet extends CuTaglet {

    /** the name of the tag */
    public static final String NAME = "cu.img";

    private static final Map<String, String> MIME = Map.of(
        "png", "image/png", "jpg", "image/jpeg", "jpeg", "image/jpeg", "gif", "image/gif",
        "webp", "image/webp", "svg", "image/svg+xml");

    @Override
    public String getName() {
        return NAME;
    }

    @Override
    protected String render(String text, Element element) {
        if (text.isEmpty()) {
            return error(NAME, "the path of an image is missing");
        }
        String[] parts = text.split("\\s+", 2);
        String path = parts[0];
        String caption = parts.length > 1 ? parts[1].strip() : "";
        Path root = Path.of(setting(PROP_IMG_ROOT, repoRoot().toString()));
        Path file = root.resolve(path).normalize();
        String ext = path.substring(path.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        String mime = MIME.get(ext);
        if (mime == null) {
            return error(NAME, "unknown image type: " + path);
        }
        if (!Files.isRegularFile(file)) {
            return error(NAME, "no such file: " + path);
        }
        try {
            String image;
            if (ext.equals("svg")) {
                String svg = Files.readString(file)
                    .replaceAll("(?s)<\\?xml.*?\\?>", "")
                    .replaceAll("(?s)<!DOCTYPE.*?>", "")
                    .strip();
                image = caption.isEmpty() ? svg : svg.replaceFirst("<svg\\b",
                    "<svg role=\"img\" aria-label=\"" + escape(caption).replace("$", "\\$") + "\"");
            } else {
                image = "<img src=\"data:" + mime + ";base64,"
                    + Base64.getEncoder().encodeToString(Files.readAllBytes(file))
                    + "\" alt=\"" + escape(caption.isEmpty() ? path : caption) + "\">";
            }
            return "<figure class=\"cu-img\">" + image
                + (caption.isEmpty() ? "" : "<figcaption>" + escape(caption) + "</figcaption>")
                + "</figure>";
        } catch (IOException ioEx) {
            return error(NAME, "could not read " + file + ": " + ioEx.getMessage());
        }
    }
}
