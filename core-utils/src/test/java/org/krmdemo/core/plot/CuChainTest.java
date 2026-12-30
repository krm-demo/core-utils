package org.krmdemo.core.plot;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleUnaryOperator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.within;

class CuChainTest {

    /** the length of the curve by Simpson's rule, from its heights alone */
    static double arcLength(CuChain c, double span) {
        int n = 20000;
        double h = span / n;
        DoubleUnaryOperator f = x -> {
            double e = h * 1e-3;
            double p = (c.y(Math.min(span, x + e)) - c.y(Math.max(0, x - e))) / (Math.min(span, x + e) - Math.max(0, x - e));
            return Math.sqrt(1 + p * p);
        };
        double sum = f.applyAsDouble(0) + f.applyAsDouble(span);
        for (int i = 1; i < n; i++) {
            sum += f.applyAsDouble(i * h) * (i % 2 == 0 ? 2 : 4);
        }
        return sum * h / 3;
    }

    @ParameterizedTest(name = "span {0}, rise {1}, length {2}")
    @CsvSource({"100, 0, 130", "100, 30, 130", "100, -45, 125", "80, 0, 80.01", "100, 0, 1000", "10, 7, 12.5",
        "100, 60, 117"})
    void theEndsAndTheLength(double span, double rise, double length) {
        CuChain c = CuChain.chain().span(span).rise(rise).length(length);
        assertThat(c.y(0)).isCloseTo(0, within(1e-9 * span));
        assertThat(c.y(span)).isCloseTo(rise, within(1e-7 * Math.max(span, length)));
        assertThat(c.length()).isCloseTo(length, within(1e-9 * length));
        assertThat(arcLength(c, span)).as("the length by numeric integration").isCloseTo(length, within(1e-5 * length));
    }

    @Test
    void levelEndsAreSymmetric() {
        CuChain c = CuChain.chain().span(100).length(130);
        assertThat(c.lowest()[0]).isCloseTo(50, within(1e-9));
        assertThat(c.sag()).isCloseTo(-c.y(50), within(1e-9));
        assertThat(c.angles()[0]).isCloseTo(c.angles()[1], within(1e-9));
        assertThat(c.y(20)).isCloseTo(c.y(80), within(1e-9));
        // 2a·sinh(d/(2a)) = L for level ends
        double a = c.a();
        assertThat(2 * a * Math.sinh(100 / (2 * a))).isCloseTo(130, within(1e-9));
        // the shape is a·cosh(x/a), moved
        assertThat(c.y(80) - c.y(50)).isCloseTo(a * Math.cosh(30 / a) - a, within(1e-9));
    }

    @Test
    void differentLevels() {
        CuChain c = CuChain.chain().span(100).rise(30).length(130);
        assertThat(c.lowest()[0]).as("nearer the lower end").isBetween(0.0, 50.0);
        assertThat(c.angles()[0]).as("it goes down from the left end").isPositive().isLessThan(c.angles()[1]);
        double x = c.lowest()[0];
        assertThat(c.y(x - 1)).isGreaterThan(c.y(x));
        assertThat(c.y(x + 1)).isGreaterThan(c.y(x));
        // the sag is measured from the line between the ends, where the tangent is parallel to it
        double max = 0;
        for (int i = 0; i <= 10000; i++) {
            double xi = i / 100.0;
            max = Math.max(max, 0.3 * xi - c.y(xi));
        }
        assertThat(c.sag()).isCloseTo(max, within(1e-6));
    }

    @Test
    void theLowestPointOutsideTheSpan() {
        CuChain c = CuChain.chain().span(100).rise(60).length(117);
        assertThat(c.lowest()[0]).isNegative();
        assertThat(c.angles()[0]).as("it goes up from the left end").isNegative();
        assertThat(c.y(1)).isGreaterThan(0);
    }

    @Test
    void aNearlyStraightAndAVeryLooseChain() {
        CuChain tight = CuChain.chain().span(100).length(100.0001);
        assertThat(tight.sag()).isCloseTo(Math.sqrt(3 * 100 * 0.0001 / 8) * 2 / 2, within(0.01));
        assertThat(tight.a()).isGreaterThan(1000);
        assertThat(tight.tension(0) / tight.horizontalTension()).isCloseTo(1, within(1e-3));
        CuChain loose = CuChain.chain().span(100).length(1000);
        assertThat(loose.sag()).isBetween(400.0, 500.0);
        assertThat(loose.angles()[0]).isGreaterThan(80);
        assertThat(loose.svg()).contains("class=\"cable\"");
        assertThatIllegalArgumentException().isThrownBy(() -> CuChain.chain().span(100).rise(20).length(100).a())
            .withMessage("length(100): the ends are 101.98 apart, so the chain must be longer than that");
        assertThatIllegalArgumentException().isThrownBy(() -> CuChain.chain().span(100).length(-1))
            .withMessage("length(-1.0): a positive length");
    }

    @Test
    void theSagAndTheParameterGiveTheSameChain() {
        CuChain byLength = CuChain.chain().span(100).rise(-20).length(140);
        CuChain bySag = CuChain.chain().span(100).rise(-20).sag(byLength.sag());
        CuChain byA = CuChain.chain().span(100).rise(-20).parameter(byLength.a());
        for (CuChain c : List.of(bySag, byA)) {
            assertThat(c.length()).isCloseTo(140, within(1e-6));
            assertThat(c.y(37)).isCloseTo(byLength.y(37), within(1e-6));
        }
        assertThat(CuChain.chain().span(100).sag(25).sag()).isCloseTo(25, within(1e-9));
        assertThat(CuChain.chain().sag()).as("a quarter of the span by default").isCloseTo(25, within(1e-9));
    }

    @Test
    void theTension() {
        CuChain c = CuChain.chain().span(100).rise(25).length(140).weight(3);
        assertThat(c.horizontalTension()).isCloseTo(3 * c.a(), within(1e-9));
        // T = w·(y − the directrix): the tension minus the weight of a column of chain is the same everywhere
        double k = c.tension(0) - 3 * c.y(0);
        for (double x : new double[]{10, 40, 77, 100}) {
            assertThat(c.tension(x) - 3 * c.y(x)).isCloseTo(k, within(1e-7));
        }
        assertThat(c.tension(c.lowest()[0])).isCloseTo(c.horizontalTension(), within(1e-9));
        // the vertical forces at the ends carry the weight of the chain
        double[] angles = c.angles();
        double up = c.tension(0) * Math.sin(Math.toRadians(angles[0])) + c.tension(100) * Math.sin(Math.toRadians(angles[1]));
        assertThat(up).isCloseTo(3 * 140, within(1e-6));
    }

    @Test
    void theParabolaOfASuspensionBridge() {
        CuChain b = CuChain.suspension().span(200).sag(20).weight(5);
        assertThat(b.horizontalTension()).as("H = w·d²/(8·sag)").isCloseTo(5 * 200 * 200 / (8 * 20.0), within(1e-9));
        assertThat(b.y(100)).isCloseTo(-20, within(1e-9));
        assertThat(b.y(50)).isCloseTo(-15, within(1e-9));
        assertThat(b.y(200)).isCloseTo(0, within(1e-9));
        assertThat(arcLength(b, 200)).isCloseTo(b.length(), within(1e-5 * b.length()));
        CuChain byLength = CuChain.suspension().span(200).rise(30).length(b.length() + 5);
        assertThat(byLength.length()).isCloseTo(b.length() + 5, within(1e-9));
        assertThat(byLength.y(200)).isCloseTo(30, within(1e-9));
        assertThat(CuChain.suspension().span(200).sag()).as("a tenth of the span by default").isCloseTo(20, within(1e-9));
        // the vertical forces at the ends carry the deck: w·d
        double up = b.tension(0) * Math.sin(Math.toRadians(b.angles()[0])) + b.tension(200) * Math.sin(Math.toRadians(b.angles()[1]));
        assertThat(up).isCloseTo(5 * 200, within(1e-6));
        // the chain of the same sag is deeper in between: a catenary is flatter at the bottom
        CuChain chain = CuChain.chain().span(200).sag(20);
        assertThat(chain.y(50)).isLessThan(b.y(50));
    }

    @Test
    void straightLinks() {
        CuChain c = CuChain.chain().span(100).rise(20).length(150).links(8).weight(2);
        List<double[]> joints = c.joints();
        assertThat(joints).hasSize(9);
        assertThat(joints.getLast()[0]).isCloseTo(100, within(1e-6));
        assertThat(joints.getLast()[1]).isCloseTo(20, within(1e-6));
        double l = 150 / 8.0;
        double grow = 2 * l / c.linkTension();      // w·l/H
        double previous = Double.NaN;
        for (int i = 1; i < joints.size(); i++) {
            double[] p = joints.get(i - 1);
            double[] q = joints.get(i);
            assertThat(Math.hypot(q[0] - p[0], q[1] - p[1])).isCloseTo(l, within(1e-9));
            double slope = (q[1] - p[1]) / (q[0] - p[0]);
            if (i > 1) {
                assertThat(slope - previous).as("the slopes grow by w·l/H").isCloseTo(grow, within(1e-9));
            }
            previous = slope;
        }
        // many links: the catenary
        CuChain many = CuChain.chain().span(100).rise(20).length(150).links(400);
        double worst = 0;
        for (double[] j : many.joints()) {
            worst = Math.max(worst, Math.abs(j[1] - many.y(Math.clamp(j[0], 0, 100))));
        }
        assertThat(worst).isLessThan(0.05);
        assertThat(Math.abs(many.linkTension() - many.horizontalTension()) / many.horizontalTension()).isLessThan(1e-3);
        assertThat(CuChain.chain().joints()).hasSize(2);
        assertThatIllegalArgumentException().isThrownBy(() -> CuChain.chain().links(1))
            .withMessage("links(1): from 2 to 400, or 0 for the smooth curve");
        assertThatIllegalArgumentException().isThrownBy(() -> CuChain.chain().span(10).length(100).links(3).joints())
            .withMessageContaining("3 links of 33.333 cannot hang between ends 10 apart");
    }

    @Test
    void aCableStayedBridgeHasNoCurve() {
        assertThatIllegalStateException().isThrownBy(() -> CuChain.cableStayed().sag())
            .withMessage("a cable-stayed bridge has straight stays: no length, sag or a");
        assertThatIllegalStateException().isThrownBy(() -> CuChain.cableStayed().marks());
        assertThatIllegalArgumentException().isThrownBy(() -> CuChain.cableStayed().look("rope"));
        assertThatIllegalArgumentException().isThrownBy(() -> CuChain.suspension().sway())
            .withMessage("sway(): a suspension bridge stands still");
        assertThatIllegalArgumentException().isThrownBy(() -> CuChain.chain().stays("fan"))
            .withMessage("stays(\"fan\"): only a cable-stayed bridge has stays");
        assertThat(CuChain.cableStayed().stays("harp", 7)).hasToString(
            "A cable-stayed bridge: towers 100 apart, a harp of 7 stays");
    }

    @Test
    void fromJson() {
        CuChain c = CuChain.chainOf(Map.of("span", 80, "rise", 10, "length", 100, "look", "chain", "marks", true));
        assertThat(c.length()).isCloseTo(100, within(1e-9));
        assertThat(c.svg()).contains("class=\"link\"").contains("class=\"ml\"");
        CuChain b = CuChain.chainOf(Map.of("kind", "suspension", "sag", 11, "size", List.of(480, 480)));
        assertThat(b.sag()).isCloseTo(11, within(1e-9));
        assertThat(b.svg()).contains("width=\"480\" height=\"480\"");
        assertThat(CuChain.chainOf(Map.of("kind", "stayed", "stays", "harp", "stayCount", 4)))
            .hasToString("A cable-stayed bridge: towers 100 apart, a harp of 4 stays");
        assertThatIllegalArgumentException().isThrownBy(() -> CuChain.chainOf(Map.of("lenght", 100)))
            .withMessageStartingWith("unknown key \"lenght\" of a chain: kind, span, rise, length,");
        assertThatIllegalArgumentException().isThrownBy(() -> CuChain.chainOf(Map.of("kind", "arch")))
            .withMessage("\"kind\" is one of [chain, suspension, stayed], not 'arch'");
        assertThatIllegalArgumentException().isThrownBy(() -> CuChain.chainOf(Map.of("span", "far")))
            .withMessage("\"span\" must be a number, not 'far'");
        assertThatIllegalArgumentException().isThrownBy(() -> CuChain.chainOf(Map.of("sway", "yes")))
            .withMessage("\"sway\" must be true or false, not 'yes'");
    }

    /** every kind, look and scene, in several sizes */
    static List<CuChain> everything() {
        List<CuChain> all = new ArrayList<>();
        int[][] sizes = {{640, 360}, {360, 200}, {480, 480}, {960, 400}, {360, 640}};
        int i = 0;
        for (String scene : CuChain.SCENES) {
            for (String look : List.of("rope", "chain", "footbridge", "bridge")) {
                for (double rise : new double[]{0, 35, -50}) {
                    int[] size = sizes[i++ % sizes.length];
                    all.add(CuChain.chain().rise(rise).length(rise == 0 ? 125 : 160).look(look).scene(scene).size(size[0], size[1]));
                }
            }
            all.add(CuChain.chain().scene(scene).length(140).links(9).look("chain"));
            all.add(CuChain.chain().scene(scene).length(140).links(12).sway());
            all.add(CuChain.chain().scene(scene).cabins(3).marks().parabola());
            all.add(CuChain.suspension().scene(scene).rise(20).marks().parabola().size(360, 200));
            all.add(CuChain.cableStayed().scene(scene).size(360, 220));
            all.add(CuChain.cableStayed().scene(scene).stays("harp", 9).rise(-15));
        }
        for (double length : new double[]{100.5, 112, 140, 200, 400, 1000}) {
            for (double rise : new double[]{0, 40, -70}) {
                all.add(CuChain.chain().scene("none").rise(rise).length(Math.hypot(100, rise) + length - 100).marks().parabola());
            }
        }
        return all;
    }

    @Test
    void nothingIsClippedAndNoLabelsOverlap() throws Exception {
        for (CuChain c : everything()) {
            CuChain.Drawn drawn = c.draw();
            DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(new ByteArrayInputStream(drawn.svg().getBytes(StandardCharsets.UTF_8)));
            double[] seen = drawn.seen();
            assertThat(seen[0]).as("%s: left", c).isGreaterThanOrEqualTo(0);
            assertThat(seen[1]).as("%s: top", c).isGreaterThanOrEqualTo(0);
            assertThat(seen[2]).as("%s: right", c).isLessThanOrEqualTo(drawn.width());
            assertThat(seen[3]).as("%s: bottom", c).isLessThanOrEqualTo(drawn.height());
            List<double[]> labels = drawn.labels();
            for (int i = 0; i < labels.size(); i++) {
                double[] a = labels.get(i);
                assertThat(a[0] >= 0 && a[1] >= 0 && a[2] <= drawn.width() && a[3] <= drawn.height()).as("%s: a label inside", c).isTrue();
                for (int j = 0; j < i; j++) {
                    double[] b = labels.get(j);
                    boolean overlap = a[0] < b[2] && b[0] < a[2] && a[1] < b[3] && b[1] < a[3];
                    assertThat(overlap).as("%s: labels %s and %s overlap", c, i, j).isFalse();
                }
            }
            assertThat(drawn.svg()).doesNotContain("<script").contains("prefers-color-scheme: dark").contains("class=\"halo");
        }
    }

    @Test
    void theMarks() {
        String svg = CuChain.chain().scene("none").length(140).marks().svg();
        for (String label : List.of("h", "a", "s", "45°")) {
            assertThat(svg).contains("aria-label=\"" + label + "\"");
        }
        assertThat(CuChain.chain().scene("none").length(140).marks().draw().labels()).hasSize(4);
        // a tight chain: a is much larger than the span, its mark is left out
        assertThat(CuChain.chain().scene("none").length(104).marks().svg()).doesNotContain("aria-label=\"a\"")
            .contains("aria-label=\"h\"");
        // the lowest point outside the span: no s and no a
        assertThat(CuChain.chain().scene("none").rise(60).length(117).marks().svg()).doesNotContain("aria-label=\"s\"");
        assertThat(CuChain.suspension().marks().svg()).doesNotContain("aria-label=\"a\"").contains("aria-label=\"s\"");
    }

    @Test
    void theSwayStandsStillWhenAsked() {
        String svg = CuChain.chain().sway().svg();
        assertThat(svg).contains("chain-sway{from{transform:none}").contains("prefers-reduced-motion:reduce")
            .contains("class=\"sway\"");
        assertThat(CuChain.chain().svg()).doesNotContain("@keyframes");
    }

    /** every picture also as a PNG: SvgRaster draws lines and curves, no arcs (A); a mark drawn with one failed */
    @Test
    void everyPictureAsAPng() throws Exception {
        for (CuChain c : everything()) {
            byte[] png = c.png();
            assertThat(javax.imageio.ImageIO.read(new ByteArrayInputStream(png))).as("%s", c).isNotNull();
        }
        assertThat(CuChain.chain().scene("none").length(140).marks().svg()).doesNotContainPattern("[0-9] A[0-9]");
    }

    @Test
    void aPng() throws Exception {
        byte[] png = CuChain.chain().look("footbridge").scene("river").png();
        assertThat(javax.imageio.ImageIO.read(new ByteArrayInputStream(png)).getWidth()).isGreaterThan(600);
    }

    @Test
    void theTitle() {
        assertThat(CuChain.chain().span(100).length(130)).hasToString(
            "A hanging rope: ends 100 apart, level, length 130, sag 36.9, a = 38.8");
        assertThat(CuChain.suspension().rise(-10)).hasToString(
            "A suspension bridge: ends 100 apart, the right one 10 lower, length 103.1, sag 10, a = 125");
        assertThat(CuChain.chain().look("footbridge").svg()).contains("<title>A footbridge: ends 100 apart");
    }
}
