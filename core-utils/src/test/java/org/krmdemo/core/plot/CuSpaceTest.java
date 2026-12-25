package org.krmdemo.core.plot;

import org.junit.jupiter.api.Test;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class CuSpaceTest {

    private static int count(String svg, String what) {
        return svg.split(java.util.regex.Pattern.quote(what), -1).length - 1;
    }

    @Test
    void aCubeHasOneHiddenCorner() {
        String svg = CuSpace.space().cube().svg();
        assertThat(count(svg, "class=\"glass")).as("faces").isEqualTo(6);
        assertThat(count(svg, "class=\"dot")).as("corners").isEqualTo(8);
        assertThat(count(svg, "class=\"dot pale")).as("the corner behind").isEqualTo(1);
        String hidden = svg.substring(svg.indexOf("class=\"rib hid\""));
        assertThat(count(hidden.substring(0, hidden.indexOf("/>")), "M")).as("edges behind").isEqualTo(3);
        String ribs = svg.substring(svg.indexOf("class=\"rib\""));
        assertThat(count(ribs.substring(0, ribs.indexOf("/>")), "M")).as("edges in front").isEqualTo(9);
    }

    @Test
    void theOrderOfTheCornersDoesNotMatter() {
        double[] a = {1, 1, 1};
        double[] b = {1, -1, -1};
        double[] c = {-1, 1, -1};
        double[] d = {-1, -1, 1};
        String svg = CuSpace.space().face(a, b, c).face(a, b, d).face(a, c, d).face(b, c, d).svg();
        String other = CuSpace.space().face(c, b, a).face(d, b, a).face(a, c, d).face(d, c, b).svg();
        assertThat(count(svg, "class=\"glass")).isEqualTo(4);
        assertThat(count(other, "class=\"dot pale")).isEqualTo(count(svg, "class=\"dot pale"));
    }

    @Test
    void spinTurnsByCssAlone() throws Exception {
        CuSpace cube = CuSpace.space().cube().line(new double[]{0, 0, 0}, new double[]{1, 1, 1}).point(0.5, 0.5, 0.5);
        String svg = cube.spin();
        DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new ByteArrayInputStream(svg.getBytes(StandardCharsets.UTF_8)));
        assertThat(svg).contains("@keyframes").contains("prefers-reduced-motion").contains("class=\"f f179\"")
            .contains("class=\"knot\"").doesNotContain("<script").doesNotContain("NaN").hasSizeLessThan(600 * 1024);
        // the first frame is the still picture
        assertThat(SvgRaster.png(svg)).isEqualTo(cube.png());
    }

    @Test
    void fromJson() {
        assertThat(CuSpace.spaceOf(Map.of("cube", true, "view", List.of(10, 30), "size", 240,
            "lines", List.of(List.of(List.of(0, 0, 0), List.of(1, 1, 1))), "points", List.of(List.of(0.5, 0.5, 0.5)))).svg())
            .isEqualTo(CuSpace.space().cube().view(10, 30).size(240).line(new double[]{0, 0, 0}, new double[]{1, 1, 1})
                .point(0.5, 0.5, 0.5).svg());
        assertThatIllegalArgumentException().isThrownBy(() -> CuSpace.spaceOf(Map.of("kube", true))).withMessageContaining("kube");
        assertThatIllegalArgumentException().isThrownBy(() -> CuSpace.spaceOf(Map.of("cube", "yes")));
        assertThatIllegalArgumentException().isThrownBy(() -> CuSpace.spaceOf(Map.of("points", List.of(List.of(1, 2)))));
    }

    @Test
    void wrongSettings() {
        CuSpace space = CuSpace.space();
        assertThat(space.svg()).as("nothing to draw").contains("<svg");
        assertThatIllegalArgumentException().isThrownBy(() -> space.face(new double[]{0, 0, 0}, new double[]{1, 0, 0}));
        assertThatIllegalArgumentException().isThrownBy(() -> space.point(1, 2, Double.NaN));
        assertThatIllegalArgumentException().isThrownBy(() -> space.view(0, 91));
        assertThatIllegalArgumentException().isThrownBy(() -> space.size(1));
        assertThatIllegalArgumentException().isThrownBy(() -> space.spin(361, 1));
    }

    @Test
    void aHatchedPlane() {
        double[] a = {0, 0, 0};
        double[] b = {0, 0, 1};
        double[] c = {1, 1, 1};
        String svg = CuSpace.space().cube().hatch(a, b, a, c, 8).svg();
        String hatch = svg.substring(svg.indexOf("<path class=\"hatch"), svg.indexOf("class=\"glass", svg.indexOf("<path class=\"hatch")));
        assertThat(count(hatch, "L")).as("lines").isEqualTo(8);
        assertThat(CuSpace.spaceOf(Map.of("cube", true, "hatches", List.of(Map.of("from", List.of(List.of(0, 0, 0), List.of(0, 0, 1)),
            "to", List.of(List.of(0, 0, 0), List.of(1, 1, 1)), "lines", 8)))).svg()).isEqualTo(svg);
        assertThatIllegalArgumentException().isThrownBy(() -> CuSpace.space().hatch(a, b, a, c, 0));
        assertThatIllegalArgumentException().isThrownBy(() -> CuSpace.spaceOf(Map.of("hatches", List.of(Map.of("lines", 3)))));
    }

    @Test
    void theNetworkOfTheCorners() {
        String svg = CuSpace.space().cube().network().svg();
        assertThat(count(svg, "class=\"knot\"")).as("junctions").isEqualTo(6);
        assertThat(CuSpace.spaceOf(Map.of("network", true, "cube", true)).svg()).isEqualTo(svg);
        String square = CuSpace.space().dot(0, 0, 0).dot(1, 0, 0).dot(1, 1, 0).dot(0, 1, 0).network().svg();
        assertThat(count(square, "class=\"knot\"")).isEqualTo(2);
        assertThat(count(square, "class=\"dot\"")).isEqualTo(4);
    }
}
