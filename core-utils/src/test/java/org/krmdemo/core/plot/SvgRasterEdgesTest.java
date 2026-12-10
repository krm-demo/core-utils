package org.krmdemo.core.plot;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.krmdemo.core.plot.SvgRasterTest.RED;
import static org.krmdemo.core.plot.SvgRasterTest.WHITE;
import static org.krmdemo.core.plot.SvgRasterTest.draw;
import static org.krmdemo.core.plot.SvgRasterTest.rgb;

/**
 * The corners of {@link SvgRaster} that pictures of the docs do not reach: broken XML and CSS with a message that
 * says what is wrong, entities, {@code currentColor}, transforms, dashes, caps of one-point lines, ellipses, hidden
 * elements and nested clip paths.
 */
class SvgRasterEdgesTest {

    static int at(SvgRaster.Image img, int x, int y) {
        return img.argb()[y * img.width() + x];
    }

    static int inkCount(SvgRaster.Image img) {
        int n = 0;
        for (int p : img.argb()) {
            if (p != WHITE) {
                n++;
            }
        }
        return n;
    }

    @Test
    void brokenXmlSaysWhatIsWrongAndWhere() {
        assertThatThrownBy(() -> draw("<![CDATA[ x")).hasMessageContaining("CDATA is not closed");
        assertThatThrownBy(() -> draw("<rect width=\"5/>")).hasMessageContaining("'width' is not closed");
        assertThatThrownBy(() -> draw("<rect =\"5\"/>")).hasMessageContaining("a name is expected");
        assertThatThrownBy(() -> draw("<rect width\"5\"/>")).hasMessageContaining("'=' is expected");
        assertThatThrownBy(() -> draw("<!-- x")).hasMessageContaining("is missing");
        assertThatThrownBy(() -> SvgRaster.rasterize("<svg width=\"9\" height=\"9\">\n\n<rect =\"1\"/></svg>", 1))
            .hasMessageContaining("line 3");
    }

    @Test
    void entitiesOfText() {
        assertThat(SvgRaster.Xml.decode("&lt;&gt;&amp;&quot;&apos;&#65;&#x42;&nbsp;")).isEqualTo("<>&\"'AB&nbsp;");
    }

    @Test
    void brokenCssIsRejected() {
        assertThatThrownBy(() -> draw("<style>rect</style><rect width=\"5\" height=\"5\"/>"))
            .hasMessageContaining("a CSS rule without a body");
        assertThatThrownBy(() -> draw("<style>rect { fill:red</style><rect width=\"5\" height=\"5\"/>"))
            .hasMessageContaining("a CSS rule is not closed");
        // rules for the page around the picture and @media blocks: not applied, and nothing breaks
        SvgRaster.Image img = draw("<style>:root rect{fill:red} html rect{fill:red} @media print{rect{fill:red}"
            + "</style><rect width=\"10\" height=\"10\"/>");
        assertThat(rgb(at(img, 5, 5))).isEqualTo(0);
        img = draw("<style>@media (x) { rect { fill:red }</style><rect width=\"10\" height=\"10\"/>");
        assertThat(img.argb()).isNotEmpty();
    }

    @Test
    void currentColorAndBadColors() {
        assertThat(rgb(at(draw("<rect width=\"10\" height=\"10\" fill=\"currentColor\"/>"), 5, 5))).isEqualTo(0);
        assertThat(at(draw("<g color=\"red\"><rect width=\"10\" height=\"10\" fill=\"currentColor\"/></g>"), 5, 5)).isEqualTo(RED);
        assertThatThrownBy(() -> draw("<rect width=\"10\" height=\"10\" fill=\"rgb(1,x,3)\"/>"))
            .isInstanceOf(SvgRaster.UnsupportedSvgException.class);
    }

    @Test
    void transforms() {
        assertThat(inkCount(draw("<rect width=\"4\" height=\"4\" fill=\"red\" transform=\"skewX(30)\"/>"))).isPositive();
        assertThat(inkCount(draw("<rect width=\"4\" height=\"4\" fill=\"red\" transform=\"skewY(30)\"/>"))).isPositive();
        assertThat(inkCount(draw("<rect width=\"4\" height=\"4\" fill=\"red\" transform=\"rotate(10, 2, 2)\"/>"))).isPositive();
        assertThat(inkCount(draw("<rect width=\"4\" height=\"4\" fill=\"red\" transform=\"scale(0)\"/>")))
            .as("a singular matrix draws nothing").isZero();
        assertThatThrownBy(() -> draw("<rect width=\"4\" height=\"4\" transform=\"oops translate(1)\"/>"))
            .hasMessageContaining("is not readable");
        assertThatThrownBy(() -> draw("<rect width=\"4\" height=\"4\" transform=\"translate(1) oops\"/>"))
            .hasMessageContaining("is not readable");
        assertThatThrownBy(() -> draw("<rect width=\"4\" height=\"4\" transform=\"rotate()\"/>"))
            .hasMessageContaining("'rotate()' is not supported");
    }

    @Test
    void pathsThatStartWithoutAMove() {
        // numbers with exponents, and drawing commands after a close path
        assertThat(inkCount(draw("<path d=\"M1e0 1 L9 1 L9 9 Z L1 9 C 1 5 5 5 5 1 Z\" fill=\"red\"/>"))).isPositive();
        assertThat(inkCount(draw("<path d=\"M2 2 h6 v6 h-6 z\" fill=\"red\" fill-rule=\"evenodd\"/>"))).isPositive();
    }

    @Test
    void dashesAndCapsOfOnePointLines() {
        String line = "<line x1=\"0\" y1=\"5\" x2=\"10\" y2=\"5\" stroke=\"red\" stroke-width=\"2\" %s/>";
        SvgRaster.Image dashed = draw(line.formatted("stroke-dasharray=\"3 3\""));     // dash 0..3, gap 3..6
        assertThat(at(dashed, 1, 5)).isNotEqualTo(WHITE);
        assertThat(at(dashed, 4, 5)).isEqualTo(WHITE);
        SvgRaster.Image shifted = draw(line.formatted("stroke-dasharray=\"3\" stroke-dashoffset=\"3\""));   // gap first
        assertThat(at(shifted, 1, 5)).isEqualTo(WHITE);
        assertThat(at(shifted, 4, 5)).isNotEqualTo(WHITE);
        assertThat(inkCount(draw("<line x1=\"0\" y1=\"5\" x2=\"10\" y2=\"5\" stroke=\"red\" stroke-dasharray=\"0 0\"/>")))
            .as("an empty pattern: solid").isPositive();
        assertThat(inkCount(draw("<line x1=\"0\" y1=\"5\" x2=\"10\" y2=\"5\" stroke=\"red\" stroke-width=\"0\"/>"))).isZero();
        String dot = "<path d=\"M5 5 Z\" stroke=\"red\" stroke-width=\"4\" stroke-linecap=\"%s\"/>";
        assertThat(inkCount(draw(dot.formatted("round")))).isPositive();
        assertThat(at(draw(dot.formatted("square")), 3, 3)).as("the corner of the square").isEqualTo(RED);
        assertThat(at(draw(dot.formatted("round")), 3, 3)).as("outside the circle, mostly").isNotEqualTo(RED);
        assertThat(inkCount(draw(dot.formatted("butt")))).isZero();
    }

    @Test
    void shapesAndHiddenElements() {
        assertThat(at(draw("<ellipse cx=\"5\" cy=\"5\" rx=\"4\" ry=\"2\" fill=\"red\"/>"), 5, 5)).isEqualTo(RED);
        assertThat(rgb(at(draw("<ellipse cx=\"5\" cy=\"5\" rx=\"4\" ry=\"2\" fill=\"red\"/>"), 5, 1))).isEqualTo(0xFFFFFF);
        assertThat(inkCount(draw("<rect width=\"10\" height=\"10\" fill=\"red\" display=\"none\"/>"))).isZero();
        assertThat(inkCount(draw("<rect width=\"10\" height=\"10\" fill=\"red\" visibility=\"hidden\"/>"))).isZero();
        assertThat(inkCount(draw("<title>t</title><desc>d</desc><polyline points=\"\" stroke=\"red\"/>"))).isZero();
        assertThat(inkCount(draw("<rect width=\"50%\" height=\"100%\" fill=\"red\"/>"))).isEqualTo(50);
        assertThatThrownBy(() -> draw("<rect width=\"abc\" height=\"5\"/>")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void nestedClipPathsAndSelfReference() {
        String clip = "<defs><clipPath id=\"a\"><rect width=\"6\" height=\"10\"/></clipPath>"
            + "<clipPath id=\"b\"><rect x=\"4\" width=\"6\" height=\"10\"/></clipPath></defs>";
        SvgRaster.Image img = draw(clip + "<g clip-path=\"url(#a)\"><rect width=\"10\" height=\"10\" fill=\"red\""
            + " clip-path=\"url(#b)\"/></g>");
        assertThat(at(img, 5, 5)).isEqualTo(RED);
        assertThat(at(img, 1, 5)).isEqualTo(WHITE);
        assertThat(at(img, 8, 5)).isEqualTo(WHITE);
        assertThatThrownBy(() -> draw("<defs><clipPath id=\"o\" clipPathUnits=\"objectBoundingBox\"><rect width=\"1\""
            + " height=\"1\"/></clipPath></defs><rect width=\"5\" height=\"5\" clip-path=\"url(#o)\"/>"))
            .hasMessageContaining("objectBoundingBox");
        assertThatThrownBy(() -> draw("<g id=\"me\"><use href=\"#me\"/></g>")).hasMessageContaining("too deeply nested");
    }
}
