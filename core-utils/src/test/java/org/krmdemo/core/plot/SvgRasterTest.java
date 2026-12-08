package org.krmdemo.core.plot;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.krmdemo.core.dump.CuAnsi;
import org.krmdemo.core.dump.CuDump;
import org.krmdemo.core.dump.DumpTheme;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SvgRasterTest {

    static final int WHITE = 0xFFFFFFFF;
    static final int RED = 0xFFFF0000;

    static SvgRaster.Image draw(String body) {
        return SvgRaster.rasterize("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"10\" height=\"10\">"
            + body + "</svg>", 1);
    }

    static int rgb(int argb) {
        return argb & 0xFFFFFF;
    }

    // ------------------------------------------------------------------------------------ pixels ---

    @Test
    void filledSquare_coversExactlyItsPixels() {
        SvgRaster.Image img = draw("<rect x=\"2\" y=\"3\" width=\"4\" height=\"5\" fill=\"#ff0000\"/>");
        assertThat(img.width()).isEqualTo(10);
        assertThat(img.height()).isEqualTo(10);
        for (int y = 0; y < 10; y++) {
            for (int x = 0; x < 10; x++) {
                boolean inside = x >= 2 && x < 6 && y >= 3 && y < 8;
                assertThat(img.pixel(x, y)).as("(%d, %d)", x, y).isEqualTo(inside ? RED : WHITE);
            }
        }
    }

    @Test
    void halfCoveredPixels_areBlended() {
        SvgRaster.Image img = draw("<rect x=\"2.5\" y=\"2\" width=\"3\" height=\"2.5\" fill=\"#000\"/>");
        assertThat(rgb(img.pixel(2, 2))).isEqualTo(0x808080);  // half of the pixel in x
        assertThat(rgb(img.pixel(3, 2))).isEqualTo(0x000000);
        assertThat(rgb(img.pixel(5, 2))).isEqualTo(0x808080);
        assertThat(rgb(img.pixel(3, 4))).isEqualTo(0x808080);  // half in y
        assertThat(rgb(img.pixel(2, 4))).isEqualTo(0xbfbfbf);  // a quarter: 255 * 3/4
    }

    @Test
    void triangle_fillsBelowTheDiagonal() {
        SvgRaster.Image img = draw("<path d=\"M0 0 L10 10 L0 10 Z\" fill=\"#0000ff\"/>");
        assertThat(rgb(img.pixel(1, 8))).isEqualTo(0x0000ff);
        assertThat(rgb(img.pixel(8, 1))).isEqualTo(0xffffff);
        int diagonal = img.pixel(5, 5) & 0xFF;          // half of the pixel is blue
        assertThat(rgb(img.pixel(5, 5)) >> 16).isBetween(0x70, 0x90);
        assertThat(diagonal).isEqualTo(0xFF);
    }

    @Test
    void scale_multipliesThePixels() {
        SvgRaster.Image img = SvgRaster.rasterize("<svg width=\"10\" height=\"5\" viewBox=\"0 0 20 10\">"
            + "<rect width=\"10\" height=\"10\" fill=\"red\"/></svg>", 3);
        assertThat(img.width()).isEqualTo(30);
        assertThat(img.height()).isEqualTo(15);
        assertThat(img.pixel(14, 7)).isEqualTo(RED);
        assertThat(img.pixel(15, 7)).isEqualTo(WHITE);
    }

    @Test
    void relativeCommandsAndCurves() {
        // the same square, written with relative commands, H and V
        SvgRaster.Image a = draw("<path d=\"m2 3h4v5h-4z\" fill=\"red\"/>");
        SvgRaster.Image b = draw("<rect x=\"2\" y=\"3\" width=\"4\" height=\"5\" fill=\"red\"/>");
        assertThat(a.argb()).isEqualTo(b.argb());
        // a circle made of curves: the centre is filled, the corner is not
        SvgRaster.Image c = draw("<path d=\"M1 5 C1 -0.33 9 -0.33 9 5 S1 10.33 1 5 Z\" fill=\"red\"/>"
            + "<path d=\"M0 0 Q 1 0 1 1 T 2 2 L0 2Z\" fill=\"#00ff00\"/>");
        assertThat(c.pixel(5, 5)).isEqualTo(RED);
        assertThat(c.pixel(9, 9)).isEqualTo(WHITE);
        assertThat(rgb(c.pixel(0, 1))).isEqualTo(0x00ff00);
    }

    @Test
    void evenOdd_leavesAHole() {
        String ring = "M1 1H9V9H1Z M3 3H7V7H3Z";
        assertThat(draw("<path d=\"" + ring + "\" fill=\"red\" fill-rule=\"evenodd\"/>").pixel(5, 5)).isEqualTo(WHITE);
        assertThat(draw("<path d=\"" + ring + "\" fill=\"red\"/>").pixel(5, 5)).isEqualTo(RED);
    }

    @Test
    void strokes_widthCapsDashes() {
        SvgRaster.Image line = draw("<line x1=\"1\" y1=\"5\" x2=\"9\" y2=\"5\" stroke=\"red\" stroke-width=\"2\"/>");
        assertThat(line.pixel(5, 4)).isEqualTo(RED);
        assertThat(line.pixel(5, 5)).isEqualTo(RED);
        assertThat(line.pixel(5, 3)).isEqualTo(WHITE);
        assertThat(line.pixel(0, 5)).as("butt caps end at the ends").isEqualTo(WHITE);
        SvgRaster.Image square = draw("<line x1=\"1\" y1=\"5\" x2=\"8\" y2=\"5\" stroke=\"red\" stroke-width=\"2\""
            + " stroke-linecap=\"square\"/>");
        assertThat(square.pixel(0, 5)).isEqualTo(RED);
        SvgRaster.Image dashed = draw("<line x1=\"0\" y1=\"5\" x2=\"10\" y2=\"5\" stroke=\"red\" stroke-width=\"2\""
            + " stroke-dasharray=\"2 2\"/>");
        assertThat(dashed.pixel(0, 5)).isEqualTo(RED);
        assertThat(dashed.pixel(2, 5)).isEqualTo(WHITE);
        assertThat(dashed.pixel(4, 5)).isEqualTo(RED);
        SvgRaster.Image outline = draw("<rect x=\"2\" y=\"2\" width=\"6\" height=\"6\" fill=\"none\" stroke=\"red\""
            + " stroke-width=\"2\"/>");
        assertThat(outline.pixel(1, 1)).as("a miter corner is square").isEqualTo(RED);
        assertThat(outline.pixel(5, 5)).isEqualTo(WHITE);
        SvgRaster.Image round = draw("<polyline points=\"2,2 8,2 8,8\" fill=\"none\" stroke=\"red\" stroke-width=\"2\""
            + " stroke-linejoin=\"round\" stroke-linecap=\"round\"/><polygon points=\"0,9 1,9 1,10\" fill=\"blue\"/>");
        assertThat(round.pixel(5, 2)).isEqualTo(RED);
        assertThat(round.pixel(8, 5)).isEqualTo(RED);
        assertThat(rgb(round.pixel(8, 1))).as("round: the corner is cut").isNotEqualTo(0xff0000);
    }

    @Test
    void paintOrder_strokeUnderTheFill() {
        String rect = "<rect x=\"3\" y=\"3\" width=\"4\" height=\"4\" fill=\"blue\" stroke=\"red\" stroke-width=\"4\"";
        assertThat(rgb(draw(rect + "/>").pixel(4, 4))).isEqualTo(0xff0000);
        assertThat(rgb(draw(rect + " paint-order=\"stroke\"/>").pixel(4, 4))).isEqualTo(0x0000ff);
    }

    @Test
    void opacities() {
        assertThat(rgb(draw("<rect width=\"10\" height=\"10\" fill=\"#000\" fill-opacity=\".5\"/>").pixel(5, 5)))
            .isEqualTo(0x808080);
        assertThat(rgb(draw("<g opacity=\"0.5\"><rect width=\"10\" height=\"10\" fill=\"#000\"/></g>").pixel(5, 5)))
            .isEqualTo(0x808080);
        assertThat(rgb(draw("<rect width=\"10\" height=\"10\" fill=\"#00000080\"/>").pixel(5, 5))).isEqualTo(0x7f7f7f);
        assertThat(rgb(draw("<rect width=\"10\" height=\"10\" style=\"fill:rgba(0,0,0,0.5)\"/>").pixel(5, 5)))
            .isEqualTo(0x808080);
    }

    @Test
    void transformsAndUse() {
        SvgRaster.Image img = draw("<defs><rect id=\"r\" width=\"2\" height=\"2\" fill=\"red\"/></defs>"
            + "<g transform=\"translate(4,4)\"><use href=\"#r\" x=\"1\" y=\"1\"/></g>"
            + "<use xlink:href=\"#r\" transform=\"scale(0.5) matrix(1 0 0 1 0 0) rotate(0) skewX(0)\"/>");
        assertThat(img.pixel(5, 5)).isEqualTo(RED);
        assertThat(img.pixel(6, 6)).isEqualTo(RED);
        assertThat(img.pixel(4, 4)).isEqualTo(WHITE);
        assertThat(img.pixel(0, 0)).isEqualTo(RED);
        assertThat(img.pixel(1, 1)).isEqualTo(WHITE);
        SvgRaster.Image rotated = draw("<rect x=\"0\" y=\"0\" width=\"4\" height=\"2\" fill=\"red\""
            + " transform=\"rotate(90 5 5)\"/>");
        // (x, y) -> (10 - y, x): the rectangle 4 x 2 at the top left goes to x in [8, 10], y in [0, 4]
        assertThat(rotated.pixel(9, 2)).isEqualTo(RED);
        assertThat(rotated.pixel(2, 1)).isEqualTo(WHITE);
    }

    @Test
    void clipPath_cutsTheShape() {
        SvgRaster.Image img = draw("<defs><clipPath id=\"c\"><rect x=\"0\" y=\"0\" width=\"5\" height=\"10\"/>"
            + "</clipPath></defs><g clip-path=\"url(#c)\"><rect width=\"10\" height=\"10\" fill=\"red\"/></g>");
        assertThat(img.pixel(4, 5)).isEqualTo(RED);
        assertThat(img.pixel(5, 5)).isEqualTo(WHITE);
    }

    @Test
    void styleSheet_classesMediaAndVar() {
        SvgRaster.Image img = draw("<style>/* a comment */ .bg{fill:#00ff00} rect.box.big { fill: red } "
            + ".soft, .ink { fill: var(--ink, #0000ff) } @import url(x.css); "
            + "@media (prefers-color-scheme: dark) { .bg { fill: #000 } .ink { fill: #fff } }</style>"
            + "<rect class=\"bg\" width=\"100%\" height=\"100%\"/>"
            + "<rect class=\"box big\" width=\"2\" height=\"2\" fill=\"#000\"/>"
            + "<g class=\"ink\"><rect x=\"4\" width=\"2\" height=\"2\"/><rect x=\"7\" width=\"2\" height=\"2\""
            + " fill=\"#000\" style=\"fill: #ff0000\"/></g>");
        assertThat(rgb(img.pixel(5, 5))).as("the light theme").isEqualTo(0x00ff00);
        assertThat(img.pixel(1, 1)).as("CSS over the attribute").isEqualTo(RED);
        assertThat(rgb(img.pixel(5, 1))).as("inherited, var() fallback").isEqualTo(0x0000ff);
        assertThat(img.pixel(8, 1)).as("style=\"...\" over all").isEqualTo(RED);
    }

    @Test
    void xmlDetails() {
        SvgRaster.Image img = SvgRaster.rasterize("<?xml version=\"1.0\"?>\n<!DOCTYPE svg [ <!ENTITY x \"y\"> ]>\n"
            + "<!-- comment --><svg width=\"4px\" height=\"4\"><title>a &amp; b &#x3b1; &#946;</title>"
            + "<style><![CDATA[ .r { fill: red } ]]></style><desc>d</desc>"
            + "<rect class='r' width='4' height='4'/><g display=\"none\"><rect width=\"4\" height=\"4\"/></g></svg>", 1);
        assertThat(img.pixel(2, 2)).isEqualTo(RED);
    }

    // ------------------------------------------------------------------------------------ errors ---

    @ParameterizedTest
    @ValueSource(strings = {
        "<text x=\"1\" y=\"5\">A</text>|<text>",
        "<image href=\"a.png\"/>|<image>",
        "<path d=\"M0 0 A 5 5 0 0 1 10 10\"/>|arcs",
        "<rect width=\"5\" height=\"5\" fill=\"url(#g)\"/>|gradients",
        "<rect width=\"5\" height=\"5\" fill=\"hotpink\"/>|the color 'hotpink'",
        "<rect width=\"5\" height=\"5\" style=\"fill: var(--x)\"/>|no fallback",
        "<style>g > path { fill: red }</style>|CSS selector 'g > path'",
        "<rect width=\"5\" height=\"5\" filter=\"url(#f)\"/>|filter",
        "<g clip-path=\"url(#nope)\"/>|clip-path",
        "<use href=\"#nope\"/>|<use>",
        "<path d=\"0 0 L 1 1\"/>|does not start with a command",
        "<path d=\"M 0 0 L x 1\"/>|a number is expected",
        "<g transform=\"wobble(3)\"/>|transform",
        "<svg/>|<svg> inside <svg>",
        "<line x1=\"0\" y1=\"0\" x2=\"5\" y2=\"5\" stroke=\"red\" stroke-linejoin=\"wavy\"/>|stroke-linejoin",
    })
    void unsupported_isAClearError(String caseText) {
        String[] parts = caseText.split("\\|");
        assertThatThrownBy(() -> draw(parts[0]))
            .isInstanceOf(SvgRaster.UnsupportedSvgException.class)
            .hasMessageContaining(parts[1]);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "<html/>|not an SVG document",
        "<svg><rect></svg>|does not close",
        "<svg><rect/>|is not closed",
        "<svg width=\"5\" height=\"5\"><rect x=5/></svg>|not quoted",
        "<svg/><svg/>|a second root",
        "<svg/>|the size is unknown",
        "<svg width=\"5em\" height=\"5\"/>|only pixels",
        "<svg width=\"9000\" height=\"9000\"/>|too large",
        "just text|text outside",
        "|no elements",
        "<svg width=\"5\" height=\"5\" viewBox=\"0 0 5\"/>|viewBox",
    })
    void notADrawableDocument_isAClearError(String caseText) {
        String[] parts = caseText.split("\\|");
        assertThatThrownBy(() -> SvgRaster.rasterize(parts[0], 1))
            .isInstanceOf(SvgRaster.UnsupportedSvgException.class)
            .hasMessageContaining(parts[1]);
    }

    @Test
    void wrongScale() {
        assertThatIllegalArgumentException().isThrownBy(() -> SvgRaster.rasterize("<svg/>", 0));
        assertThatIllegalArgumentException().isThrownBy(() -> SvgRaster.png("<svg/>", 100));
    }

    // ------------------------------------------------------------------------------------ PNG ------

    static BufferedImage read(byte[] png) {
        try {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(png));
            assertThat(image).as("a PNG that ImageIO reads").isNotNull();
            return image;
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    @Test
    void png_readsBackPixelForPixel() {
        SvgRaster.Image img = SvgRaster.rasterize(LaTeX.of("e^{i\\pi} + 1 = 0").svg(), 2);
        BufferedImage back = read(img.png());
        assertThat(back.getWidth()).isEqualTo(img.width());
        assertThat(back.getHeight()).isEqualTo(img.height());
        for (int y = 0; y < img.height(); y++) {
            for (int x = 0; x < img.width(); x++) {
                assertThat(back.getRGB(x, y)).isEqualTo(img.pixel(x, y));
            }
        }
    }

    @Test
    void png_encoderEdgeCases() {
        int[] gradient = new int[17 * 3];
        for (int k = 0; k < gradient.length; k++) {
            gradient[k] = (k * 5) << 24 | k * 0x010203;
        }
        BufferedImage back = read(Png.encode(17, 3, gradient));
        assertThat(back.getRGB(16, 2)).isEqualTo(gradient[50]);
        assertThat(back.getColorModel().hasAlpha()).isTrue();
        assertThatIllegalArgumentException().isThrownBy(() -> Png.encode(0, 1, new int[0]));
        assertThatIllegalArgumentException().isThrownBy(() -> Png.encode(2, 2, new int[3]));
    }

    // ------------------------------------------------------------------------- what core-utils draws ---

    static Path repo() {
        Path here = Path.of("").toAbsolutePath();
        return Files.isDirectory(here.resolve("examples")) ? here : here.getParent();
    }

    static Stream<Path> pictures() throws IOException {
        Path root = repo();
        List<Path> dirs = List.of(root.resolve("examples/th-tool/gallery/rendered"), root.resolve("docs/images/ansi"),
            root.resolve("th-tool/docs"));
        return dirs.stream().flatMap(dir -> {
            try (Stream<Path> files = Files.list(dir)) {
                return files.filter(f -> f.toString().endsWith(".svg")).sorted().toList().stream();
            } catch (IOException ex) {
                throw new UncheckedIOException(ex);
            }
        });
    }

    /** the share of pixels that are not white */
    static double ink(SvgRaster.Image img) {
        long count = 0;
        for (int p : img.argb()) {
            if (rgb(p) != 0xffffff) {
                count++;
            }
        }
        return (double) count / img.argb().length;
    }

    @ParameterizedTest
    @MethodSource("pictures")
    void everyPictureOfTheRepository_isDrawn(Path svg) throws IOException {
        SvgRaster.Image img = SvgRaster.rasterize(Files.readString(svg), 1);
        assertThat(ink(img)).as("%s is not blank", svg.getFileName()).isGreaterThan(0.005);
        assertThat(read(img.png()).getWidth()).isEqualTo(img.width());
    }

    @Test
    void gaussCard_hasItsColors() throws IOException {
        String svg = Files.readString(repo().resolve("examples/th-tool/gallery/rendered/gauss.svg"));
        SvgRaster.Image img = SvgRaster.rasterize(svg, 2);
        assertThat(img.width()).isEqualTo(1720);
        assertThat(img.height()).isEqualTo(880);
        Map<Integer, Long> colors = new java.util.HashMap<>();
        for (int p : img.argb()) {
            colors.merge(rgb(p), 1L, Long::sum);
        }
        assertThat(colors).containsKeys(0xffffff, 0x262626, 0x57606a, 0xd62728, 0x1f77b4, 0x2ca02c);
        assertThat(img.pixel(0, 0)).as("the light background, not the dark one").isEqualTo(WHITE);
    }

    @Test
    void plotsFormulasAndDumps() {
        assertThat(read(LaTeX.of("\\int_{-\\infty}^{\\infty} e^{-x^2/2}\\,dx = \\sqrt{2\\pi}").png()).getWidth())
            .isGreaterThan(100);
        CuPlot plot = CuPlot.plot().title("parabola").function("x^2 - 1").markExtrema();
        BufferedImage png = read(plot.png());
        assertThat(png.getWidth()).isEqualTo(1280);
        assertThat(ink(SvgRaster.rasterize(plot.svg(), 1))).isGreaterThan(0.01);
        for (DumpTheme.Mode mode : List.of(DumpTheme.Mode.INLINE, DumpTheme.Mode.CSS_VARS)) {
            assertThat(ink(SvgRaster.rasterize(CuDump.yaml(Map.of("a", 1)).theme(DumpTheme.DARK.withMode(mode))
                .terminal("$ cat a.yaml").svg(), 1))).isGreaterThan(0.3);
            assertThat(ink(SvgRaster.rasterize(CuAnsi.of("\u001B[1;3;4;9;2;31;44mall\u001B[0m \u001B[7mrev")
                .theme(DumpTheme.LIGHT.withMode(mode)).terminal("$ x").svg(), 2))).isGreaterThan(0.05);
        }
    }

    @Test
    void cuShortcut() {
        byte[] png = SvgRaster.png("<svg width=\"3\" height=\"2\"><rect width=\"1\" height=\"1\" fill=\"red\"/></svg>");
        BufferedImage back = read(png);
        assertThat(back.getWidth()).isEqualTo(6);
        assertThat(back.getRGB(1, 1)).isEqualTo(RED);
        assertThat(back.getRGB(2, 2)).isEqualTo(WHITE);
    }

    // ------------------------------------------------------------------------------- transparent (icons) ---

    static final String TILE = "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"32\" height=\"32\">"
        + "<rect width=\"32\" height=\"32\" rx=\"8\" fill=\"#1f77b4\"/></svg>";

    @Test
    void transparentBackground_cornersAreEmpty_edgesKeepTheColor() {
        SvgRaster.Image img = SvgRaster.rasterize(TILE, 1, SvgRaster.Background.TRANSPARENT);
        assertThat(img.pixel(0, 0)).as("outside the rounded corner: nothing").isZero();
        assertThat(img.pixel(16, 16)).as("inside: the color, opaque").isEqualTo(0xFF1f77b4);
        int edge = img.pixel(2, 2);     // on the arc of the corner
        assertThat(edge >>> 24).as("anti-aliased edge: partial alpha").isBetween(1, 254);
        assertThat(edge & 0xFFFFFF).as("not mixed with white").isEqualTo(0x1f77b4);
        int[] rgba = rgba(SvgRaster.png(TILE, 1, SvgRaster.Background.TRANSPARENT), 0, 0);
        assertThat(rgba[3]).as("the PNG keeps the alpha").isZero();
        assertThat(SvgRaster.rasterize(TILE, 1).pixel(0, 0)).as("the default stays white").isEqualTo(0xFFFFFFFF);
        assertThat(SvgRaster.png(TILE, 1)).isEqualTo(SvgRaster.png(TILE, 1, SvgRaster.Background.WHITE));
    }

    @Test
    void transparentBackground_halfTransparentShapesAddUp() {
        String svg = "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"4\" height=\"4\">"
            + "<rect width=\"4\" height=\"4\" fill=\"#ff0000\" fill-opacity=\"0.5\"/>"
            + "<rect width=\"4\" height=\"4\" fill=\"#0000ff\" fill-opacity=\"0.5\"/></svg>";
        int p = SvgRaster.rasterize(svg, 1, SvgRaster.Background.TRANSPARENT).pixel(1, 1);
        assertThat(p >>> 24).as("0.5 over 0.5 covers 0.75").isEqualTo(191);
        assertThat(p >> 16 & 0xFF).as("a third red").isBetween(84, 86);
        assertThat(p & 0xFF).as("two thirds blue").isBetween(169, 171);
    }

    @Test
    void anIconOnWholePixelsStaysSharp() {
        String icon = "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"16\" height=\"16\" shape-rendering=\"crispEdges\">"
            + "<rect x=\"2\" y=\"2\" width=\"12\" height=\"12\" fill=\"#000\"/></svg>";
        SvgRaster.Image img = SvgRaster.rasterize(icon, 1, SvgRaster.Background.TRANSPARENT);
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                boolean inside = x >= 2 && x < 14 && y >= 2 && y < 14;
                assertThat(img.pixel(x, y)).as("(%d, %d)", x, y).isEqualTo(inside ? 0xFF000000 : 0);
            }
        }
    }

    @Test
    void ico_holdsThePngsOfTheSizes() {
        List<byte[]> pngs = List.of(16, 32, 48).stream()
            .map(n -> SvgRaster.png(TILE, n / 32.0, SvgRaster.Background.TRANSPARENT)).toList();
        byte[] ico = Png.ico(pngs);
        assertThat(ico).startsWith(0, 0, 1, 0, 3, 0);
        assertThat(ico[6]).as("the first entry is 16 wide").isEqualTo((byte) 16);
        assertThat(ico[6 + 32]).as("the third is 48 wide").isEqualTo((byte) 48);
        int offset = (ico[6 + 12] & 0xFF) | (ico[6 + 13] & 0xFF) << 8;
        assertThat(offset).isEqualTo(6 + 3 * 16);
        assertThat(java.util.Arrays.copyOfRange(ico, offset, offset + pngs.get(0).length)).isEqualTo(pngs.get(0));
        assertThat(ico).hasSize(6 + 3 * 16 + pngs.stream().mapToInt(b -> b.length).sum());
        assertThatIllegalArgumentException().isThrownBy(() -> Png.ico(List.of(new byte[]{1, 2, 3})))
            .withMessageContaining("not a PNG");
        assertThatIllegalArgumentException().isThrownBy(() -> Png.ico(List.of(SvgRaster.png(TILE, 9))))
            .withMessageContaining("at most 256x256");
    }

    private static int[] rgba(byte[] png, int x, int y) {
        try {
            BufferedImage img = ImageIO.read(new ByteArrayInputStream(png));
            int p = img.getRGB(x, y);
            return new int[]{p >> 16 & 0xFF, p >> 8 & 0xFF, p & 0xFF, p >>> 24};
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }
}
