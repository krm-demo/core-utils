package org.krmdemo.core.plot;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import javax.imageio.ImageIO;
import javax.xml.parsers.DocumentBuilderFactory;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class CuGlobeTest {

    /** places far from any coast: latitude, longitude */
    static final double[][] LAND = {{23, 10}, {40, -100}, {-10, -52}, {62, 100}, {-25, 134}, {-82, 60}, {72, -40}, {50, 25}};
    static final double[][] SEA = {{0, -30}, {0, -150}, {30, -50}, {-30, 80}, {-45, -120}, {88, 0}, {42, 51}, {35, 18}, {20, 180}};

    /** the land must be land and the sea sea from everywhere: also where a coast is cut by the horizon */
    @Test
    void landAndSeaFromEverywhere() throws Exception {
        int checked = 0;
        for (int latitude = -90; latitude <= 90; latitude += 30) {
            for (int longitude = -180; longitude < 180; longitude += 40) {
                CuGlobe globe = CuGlobe.globe().center(latitude, longitude).grid(0).size(200);
                BufferedImage picture = ImageIO.read(new ByteArrayInputStream(globe.png()));
                for (double[][] places : List.of(LAND, SEA)) {
                    for (double[] place : places) {
                        double[] p = globe.pixel(place[0], place[1]);
                        if (p[2] < 0.25) {   // behind the horizon, or too near to it
                            continue;
                        }
                        int rgb = picture.getRGB((int) (p[0] * 2), (int) (p[1] * 2));
                        boolean green = (rgb >> 8 & 0xff) > (rgb & 0xff);
                        assertThat(green).as("%s, %s from above %s, %s is land", place[0], place[1], latitude, longitude)
                            .isEqualTo(places == LAND);
                        checked++;
                    }
                }
            }
        }
        assertThat(checked).isGreaterThan(300);
    }

    @Test
    void theCenterIsInTheMiddleAndNorthIsUp() {
        CuGlobe globe = CuGlobe.globe().center(48, 2).size(480);
        assertThat(globe.pixel(48, 2)).satisfies(p -> {
            assertThat(p[0]).isBetween(239.9, 240.1);
            assertThat(p[1]).isBetween(239.9, 240.1);
        });
        assertThat(globe.pixel(58, 2)[1]).as("the north is up").isLessThan(240);
        assertThat(globe.pixel(48, 12)[0]).as("the east is right").isGreaterThan(240);
        assertThat(globe.pixel(-48, -178)[2]).as("the other side").isLessThan(-0.99);
    }

    @ParameterizedTest
    @CsvSource({"720, detailed", "480, full", "200, full", "199, mini", "96, mini", "95, icon", "16, icon"})
    void theSizeChoosesTheLevel(int size, String level) {
        assertThat(CuGlobe.globe().size(size).svg()).contains("<g class=\"level " + level + "\">").containsOnlyOnce("<g ");
    }

    @Test
    void aSmallerPictureIsASmallerFile() {
        assertThat(CuGlobe.globe().size(720).svg()).hasSizeLessThan(64 * 1024);
        assertThat(CuGlobe.globe().size(480).svg()).hasSizeLessThan(32 * 1024);
        assertThat(CuGlobe.globe().size(48).svg()).hasSizeLessThan(6 * 1024);
    }

    @Test
    void responsiveHasEveryLevel() throws Exception {
        String svg = CuGlobe.globe().responsive().svg();
        assertThat(svg).contains("<g class=\"level icon\">").contains("<g class=\"level mini\">").contains("<g class=\"level full\">")
            .contains("<g class=\"level detailed\">").contains("@media (min-width:0px)").contains("@media (min-width:96px)")
            .contains("@media (min-width:200px)").contains("@media (min-width:600px)").hasSizeLessThan(120 * 1024);
        // a PNG has no viewport: the level of its size
        assertThat(CuGlobe.globe().responsive().png()).isEqualTo(CuGlobe.globe().png());
    }

    @ParameterizedTest
    @ValueSource(strings = {"atlas", "paper", "ink"})
    void oneLookNoScriptNoFont(String style) throws Exception {
        String svg = CuGlobe.globe().style(style).transparent(0.5).responsive().svg();
        DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new ByteArrayInputStream(svg.getBytes(StandardCharsets.UTF_8)));
        assertThat(svg).doesNotContain("<script").doesNotContain("<text").doesNotContain("NaN")
            .doesNotContain("prefers-color-scheme");
    }

    @Test
    void theFarSideOnlyThroughGlass() {
        assertThat(CuGlobe.globe().svg()).doesNotContain("\"land far\"").contains("fill-opacity:1}");
        assertThat(CuGlobe.globe().transparent(0.4).svg()).contains("\"land far\"").contains("\"grid back\"")
            .contains("fill-opacity:0.6}");
        assertThat(CuGlobe.globe().transparent(0.4).grid(0).svg()).contains("\"land far\"").doesNotContain("class=\"grid");
    }

    @Test
    void fromJson() {
        assertThat(CuGlobe.globeOf(Map.of()).svg()).isEqualTo(CuGlobe.globe().svg());
        assertThat(CuGlobe.globeOf(Map.of("center", List.of(20, -80), "grid", 30, "transparent", 0.4, "style", "paper", "size", 240,
            "responsive", true)).svg())
            .isEqualTo(CuGlobe.globe().center(20, -80).grid(30).transparent(0.4).style("paper").size(240).responsive().svg());
        assertThatIllegalArgumentException().isThrownBy(() -> CuGlobe.globeOf(Map.of("centre", List.of(1, 2))))
            .withMessageContaining("unknown key \"centre\"");
        assertThatIllegalArgumentException().isThrownBy(() -> CuGlobe.globeOf(Map.of("center", 5)))
            .withMessageContaining("[latitude, longitude]");
        assertThatIllegalArgumentException().isThrownBy(() -> CuGlobe.globeOf(Map.of("size", "big")))
            .withMessageContaining("must be a number");
    }

    @Test
    void wrongSettings() {
        CuGlobe globe = CuGlobe.globe();
        assertThatIllegalArgumentException().isThrownBy(() -> globe.center(91, 0));
        assertThatIllegalArgumentException().isThrownBy(() -> globe.center(0, 181));
        assertThatIllegalArgumentException().isThrownBy(() -> globe.grid(7));
        assertThatIllegalArgumentException().isThrownBy(() -> globe.transparent(1.1));
        assertThatIllegalArgumentException().isThrownBy(() -> globe.size(8));
        assertThatIllegalArgumentException().isThrownBy(() -> globe.style("neon")).withMessageContaining("atlas, paper, ink");
    }

    @Test
    void theNameSaysWhere() {
        assertThat(CuGlobe.globe().center(-33.9, 0)).hasToString("The Earth from above 33.9°S, 0°");
    }

    /** London and Sydney, and a tunnel between them */
    static CuGlobe tunnel() {
        return CuGlobe.globe().place("London", 51.5, -0.1).place("Sydney", -33.9, 151.2)
            .tunnel(new double[]{51.5, -0.1, 0}, new double[]{-33.9, 151.2, 0});
    }

    @Test
    void spinTurnsByCssAlone() throws Exception {
        String svg = tunnel().transparent(0.7).spin(24, 12);
        DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new ByteArrayInputStream(svg.getBytes(StandardCharsets.UTF_8)));
        assertThat(svg).contains("@keyframes").contains("prefers-reduced-motion").contains("class=\"f f23\"")
            .doesNotContain("class=\"f f24\"").doesNotContain("<script").doesNotContain("<animate").doesNotContain("NaN")
            .hasSizeLessThan(500 * 1024);
    }

    /** a turn of 45 degrees is three steps of the grid: the meridians of every frame are the same lines */
    @Test
    void theMeridiansAreDrawnOnce() {
        assertThat(CuGlobe.globe().spin(8, 8).split("<path id=")).hasSize(2);
        assertThat(CuGlobe.globe().spin(48, 24).split("<path id=")).hasSize(3);
    }

    @Test
    void theFirstFrameIsThePicture() throws Exception {
        // the frames after the first are hidden without CSS animations, so the PNG has the center in the middle: the Sahara
        BufferedImage picture = ImageIO.read(new ByteArrayInputStream(SvgRaster.png(CuGlobe.globe().center(23, 10).grid(0).spin(4, 4))));
        int rgb = picture.getRGB(480, 480);
        assertThat(rgb >> 8 & 0xff).as("green").isGreaterThan(rgb & 0xff);
    }

    @Test
    void aTunnelOnlyThroughGlass() {
        assertThat(tunnel().svg()).doesNotContain("class=\"tube");
        assertThat(tunnel().transparent(0.7).svg()).contains("class=\"tube").contains("class=\"name\"").contains("dot pale");
        assertThat(tunnel().size(120).transparent(0.7).svg()).contains("class=\"tube").doesNotContain("class=\"name\"");
    }

    @Test
    void aNameNeverCoversAnother() {
        String svg = CuGlobe.globe().center(50, 0).place("London", 51.5, -0.1).place("Greenwich", 51.5, 0).svg();
        assertThat(svg).contains("class=\"dot\"").containsOnlyOnce("class=\"name\"");
    }

    @Test
    void placesAndTunnelsFromJson() {
        assertThat(CuGlobe.globeOf(Map.of("transparent", 0.7,
            "places", List.of(Map.of("name", "London", "at", List.of(51.5, -0.1)), Map.of("name", "Sydney", "at", List.of(-33.9, 151.2))),
            "tunnels", List.of(List.of(List.of(51.5, -0.1, 0), List.of(-33.9, 151.2, 0))))).svg())
            .isEqualTo(tunnel().transparent(0.7).svg());
        assertThatIllegalArgumentException().isThrownBy(() -> CuGlobe.globeOf(Map.of("responsive", "yes")))
            .withMessageContaining("true or false");
        assertThatIllegalArgumentException().isThrownBy(() -> CuGlobe.globeOf(Map.of("tunnels", List.of(List.of(1)))))
            .withMessageContaining("two ends");
        assertThatIllegalArgumentException().isThrownBy(() -> CuGlobe.globe().spin(3, 1));
        assertThatIllegalArgumentException().isThrownBy(() -> tunnel().tunnel(new double[]{0, 0, 7000}, new double[]{0, 0, 0}))
            .withMessageContaining("depth");
    }

    @Test
    void theShadowOfATunnelOnTheSurface() throws Exception {
        CuGlobe globe = tunnel().transparent(0.7).shadows();
        assertThat(tunnel().transparent(0.7).svg()).doesNotContain("shadow").doesNotContain("lamp");
        assertThat(tunnel().shadows().svg()).as("nothing through a solid globe").doesNotContain("class=\"lamp\"");
        assertThat(globe.svg()).contains("class=\"shadow\"").contains("class=\"shaft\"").contains("class=\"lamp\"");
        assertThat(globe.spin(24, 12)).contains("class=\"shadow dim\"").doesNotContain("NaN");
        // the ends in the center, or a tunnel straight through it: there is no one shadow
        assertThat(CuGlobe.globe().transparent(0.7).shadows().tunnel(new double[]{0, 0, 6371}, new double[]{10, 10, 0})
            .tunnel(new double[]{0, 0, 0}, new double[]{0, 180, 0}).svg()).doesNotContain("NaN").doesNotContain("class=\"shaft");
        assertThat(CuGlobe.globeOf(Map.of("shadows", true)).svg()).isEqualTo(CuGlobe.globe().svg());
    }

    @Test
    void theShaftsAsDenseAsYouLike() {
        String none = tunnel().transparent(0.7).shadows(0).svg();
        assertThat(none).contains("class=\"shadow").doesNotContain("class=\"shaft");
        assertThat(tunnel().transparent(0.7).shadows(1).svg().length()).isGreaterThan(tunnel().transparent(0.7).shadows().svg().length());
        assertThat(CuGlobe.globeOf(Map.of("shadows", 5, "coast", 4, "transparent", 0.7)).spin(4, 1))
            .isEqualTo(CuGlobe.globe().shadows(5).coast(4).transparent(0.7).spin(4, 1));
        assertThatIllegalArgumentException().isThrownBy(() -> CuGlobe.globe().shadows(0.1));
        assertThatIllegalArgumentException().isThrownBy(() -> CuGlobe.globe().coast(0));
        assertThatIllegalArgumentException().isThrownBy(() -> CuGlobe.globeOf(Map.of("shadows", "yes")));
    }

    @Test
    void simplerCoastsMakeASmallerFile() {
        assertThat(CuGlobe.globe().coast(5).spin(12, 6)).hasSizeLessThan(CuGlobe.globe().coast(1).spin(12, 6).length() * 2 / 3);
    }

    @Test
    void theNetworkOfThePlaces() {
        CuGlobe globe = CuGlobe.globe().transparent(0.7).place("London", 51.5, -0.1).place("Rio", -22.9, -43.2).place("New York", 40.7, -74);
        assertThat(globe.svg()).doesNotContain("class=\"tube");
        List<Map<String, Object>> places = List.of(Map.of("name", "London", "at", List.of(51.5, -0.1)),
            Map.of("name", "Rio", "at", List.of(-22.9, -43.2)), Map.of("name", "New York", "at", List.of(40.7, -74)));
        assertThat(CuGlobe.globeOf(Map.of("network", true, "transparent", 0.7, "places", places)).svg())
            .isEqualTo(globe.network().svg()).contains("class=\"tube");
        assertThatIllegalArgumentException().isThrownBy(() -> CuGlobe.globe().network()).withMessageContaining("from 2 to 10");
    }

    @Test
    void theAxisLeansToTheRight() {
        CuGlobe globe = CuGlobe.globe().center(0, 0).tilt(23.4);
        double[] pole = globe.pixel(90, 0);
        assertThat(pole[0]).isCloseTo(240 + 234 * Math.sin(Math.toRadians(23.4)), org.assertj.core.api.Assertions.within(0.01));
        assertThat(pole[1]).isCloseTo(240 - 234 * Math.cos(Math.toRadians(23.4)), org.assertj.core.api.Assertions.within(0.01));
        assertThat(globe.pixel(0, 0)[0]).isCloseTo(240, org.assertj.core.api.Assertions.within(0.01));
        assertThat(CuGlobe.globeOf(Map.of("center", List.of(0, 0), "tilt", 23.4)).svg()).isEqualTo(globe.svg());
        assertThat(CuGlobe.globe().spin(8, 8)).isNotEqualTo(CuGlobe.globe().tilt(23.4).spin(8, 8));
        assertThatIllegalArgumentException().isThrownBy(() -> CuGlobe.globe().tilt(181));
    }

    /** the place where the Sun is overhead at noon UTC, by an independent program (PyEphem) */
    @ParameterizedTest
    @CsvSource({"2027-03-20, -0.1, 1.9", "2027-06-21, 23.4, 0.4", "2027-09-23, -0.1, -1.9", "2027-12-22, -23.4, -0.4",
        "2026-11-03, -15.2, -4.1", "2027-02-11, -14.0, 3.5"})
    void fromTheSun(String date, double latitude, double longitude) {
        double[] middle = CuGlobe.globe().fromSun(date + "T12:00").pixel(latitude, longitude);
        assertThat(middle[0]).isCloseTo(240, org.assertj.core.api.Assertions.within(0.6));
        assertThat(middle[1]).isCloseTo(240, org.assertj.core.api.Assertions.within(0.6));
    }

    @Test
    void theAxisShowsTheSeason() {
        java.util.function.Function<String, double[]> pole = date -> CuGlobe.globe().fromSun(date).pixel(90, 0);
        assertThat(pole.apply("2027-06-21")[2]).as("June: the north pole is turned to us").isGreaterThan(0.39);
        assertThat(pole.apply("2027-12-22")[2]).as("December: away").isLessThan(-0.39);
        assertThat(pole.apply("2027-03-20")[0]).as("March: it leans to the right").isGreaterThan(320);
        assertThat(pole.apply("2027-09-23")[0]).as("September: to the left").isLessThan(160);
    }

    /** from the orbit the place where the Sun is overhead is on the right edge, on the horizontal through the middle */
    @ParameterizedTest
    @CsvSource({"2027-03-20, -0.1, 1.9", "2027-06-21, 23.4, 0.4", "2027-09-23, -0.1, -1.9", "2027-12-22, -23.4, -0.4",
        "2026-11-03, -15.2, -4.1", "2027-02-11, -14.0, 3.5"})
    void fromTheOrbitTheSunIsToTheRight(String date, double latitude, double longitude) {
        double[] sun = CuGlobe.globe().fromOrbit(date + "T12:00").pixel(latitude, longitude);
        assertThat(sun[0]).as("the edge; a globe with a date is drawn smaller, to leave room for the clock").isCloseTo(240 + 234 / 1.1, org.assertj.core.api.Assertions.within(0.6));
        assertThat(sun[1]).isCloseTo(240, org.assertj.core.api.Assertions.within(0.6));
        assertThat(sun[2]).isCloseTo(0, org.assertj.core.api.Assertions.within(0.01));
    }

    @Test
    void fromTheOrbitTheAxisShowsTheSeason() {
        java.util.function.Function<String, double[]> pole = date -> CuGlobe.globe().fromOrbit(date).pixel(90, 0);
        assertThat(pole.apply("2027-06-21")[0]).as("June: the north pole leans to the right, to the Sun").isGreaterThan(320);
        assertThat(pole.apply("2027-12-22")[0]).as("December: to the left").isLessThan(160);
        assertThat(pole.apply("2027-03-20")[2]).as("March: away from the eye").isLessThan(-0.39);
        assertThat(pole.apply("2027-09-23")[2]).as("September: toward the eye").isGreaterThan(0.39);
        assertThat(CuGlobe.globeOf(Map.of("fromOrbit", "2027-06-21", "axis", true)).svg())
            .isEqualTo(CuGlobe.globe().fromOrbit("2027-06-21").axis().svg()).contains("class=\"night\"");
        assertThat(CuGlobe.globe().fromSun("2027-06-21").svg()).doesNotContain("class=\"night");
        String day = CuGlobe.globe().fromOrbit("2027-06-21").spin(24, 12);
        assertThat(day.split("class=\"night\"")).as("the terminator stays: drawn once, not in every frame").hasSize(10);
        assertThatIllegalArgumentException().isThrownBy(() -> CuGlobe.globe().fromOrbit("21 June")).withMessageContaining("fromOrbit");
    }

    @Test
    void aDayWithAClock() throws Exception {
        String svg = CuGlobe.globe().fromSun("2027-06-21").axis().spin(24, 12);
        DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new ByteArrayInputStream(svg.getBytes(StandardCharsets.UTF_8)));
        assertThat(svg.split("class=\"clock\"")).as("24 hours, the date and UTC").hasSize(27);
        assertThat(svg).contains("class=\"axis wall\"").doesNotContain("NaN").doesNotContain("<text");
        assertThat(CuGlobe.globeOf(Map.of("fromSun", "2027-06-21", "axis", true, "focal", 2)).svg())
            .isEqualTo(CuGlobe.globe().fromSun("2027-06-21").axis().focal(2).svg());
        assertThat(CuGlobe.globe().svg()).doesNotContain("class=\"clock").doesNotContain("class=\"axis");
        assertThatIllegalArgumentException().isThrownBy(() -> CuGlobe.globe().fromSun("21 June")).withMessageContaining("2027-06-21");
        assertThatIllegalArgumentException().isThrownBy(() -> CuGlobe.globe().focal(0));
    }

    /** June: the north end is in front of everything, the south end behind everything, the middle between the sea and the land */
    @Test
    void theAxisGoesThroughTheGlobe() {
        CuGlobe june = CuGlobe.globe().fromSun("2027-06-21").axis().transparent(0.7);
        for (String svg : List.of(june.svg(), june.spin(4, 1))) {
            assertThat(svg.split("class=\"axis hole\"")).as("the hole in front").hasSize(2);
            assertThat(svg.split("class=\"axis hole glass\"")).as("the hole on the far side").hasSize(2);
            assertThat(svg.lastIndexOf("<path class=\"axis wall\"")).as("the near end").isGreaterThan(svg.indexOf("class=\"edge\""))
                .isGreaterThan(svg.lastIndexOf("class=\"land\""));
            assertThat(svg.indexOf("class=\"axis hole glass\"")).as("the far end").isLessThan(svg.indexOf("class=\"land far\""));
            assertThat(svg.split("class=\"axis mouth\"")).as("we look into the near end only").hasSize(2);
        }
        String still = june.svg();
        assertThat(still.lastIndexOf("<use class=\"axis wall\"")).as("inside")
            .isBetween(still.indexOf("class=\"sea\""), still.indexOf("class=\"land\""));
        // the classes are on <use> itself: in a browser the rules "#cu-... .wall" do not reach what is inside it
        assertThat(june.spin(4, 1).split("<use class=\"axis wall\" href=\"#(cu-\\w+-)?w0\"/>")).as("the same tube in every frame").hasSize(5);
        assertThat(CuGlobe.globe().fromSun("2027-06-21").axis().svg()).as("nothing is seen through a solid globe")
            .contains("class=\"axis hole\"").doesNotContain("<use class=\"axis");
        assertThat(CuGlobe.globe().center(90, 0).axis().transparent(0.5).svg()).as("along the axis").doesNotContain("NaN");
    }

    /** the axis is in the plane of the picture: a tunnel in front of it is drawn after it, a tunnel behind it before it */
    @ParameterizedTest
    @CsvSource({"-40, 40, true", "-10, 150, true", "140, -140, false", "-100, 110, false"})
    void theAxisGoesBetweenTheTunnels(double from, double to, boolean inFront) {
        String svg = CuGlobe.globe().center(0, 0).axis().transparent(0.7).grid(0)
            .tunnel(new double[]{10, from, 1000}, new double[]{10, to, 3000}).svg();
        int tunnel = svg.indexOf("class=\"tube case");
        assertThat(tunnel).isPositive();
        assertThat(tunnel > svg.lastIndexOf("<use class=\"axis rim\"")).isEqualTo(inFront);
    }

    /** the points of the tube are on the side of the zero meridian: in front of it for a half of the turn, behind it for the other */
    @Test
    void theTubeRolls() {
        assertThat(CuGlobe.globe().axis().transparent(0.7).svg()).isEqualTo(CuGlobe.globe().rollingTube().transparent(0.7).svg());
        assertThat(CuGlobe.globe().center(0, 40).rollingTube().transparent(0.7).svg()).contains("class=\"axis point\"");
        assertThat(CuGlobe.globe().center(0, 140).rollingTube().transparent(0.7).svg()).doesNotContain("class=\"axis point\"");
        String svg = CuGlobe.globe().center(0, 0).rollingTube().transparent(0.7).spin(12, 1);
        assertThat(svg.split("class=\"axis point\"")).as("5 frames of 12: at 90 degrees they are on the very edge").hasSize(6);
        assertThat(svg).as("drawn once: one for each circle").contains("<g id=\"").satisfies(s -> assertThat(s.split("<ellipse ")).hasSize(6));
        // to the east, as the Earth: on the middle line at first, then to the right of it
        assertThat(CuGlobe.globe().center(0, 0).rollingTube().transparent(0.7).svg()).contains("rotate(0) translate(0 0) scale(1 1)");
        assertThat(CuGlobe.globe().center(0, -30).rollingTube().transparent(0.7).svg()).contains("rotate(0) translate(1.4 0) scale(0.87 1)");
    }

    @Test
    void theZeroMeridian() throws Exception {
        String svg = CuGlobe.globe().zeroMeridian().transparent(0.7).svg();
        assertThat(svg).contains("class=\"zero arc\"").contains("class=\"zero plane\"").doesNotContain("class=\"zero cable\"")
            .contains(".plane{fill:#8e24aa;fill-opacity:0.08}");
        assertThat(svg.split("class=\"zero knot")).as("the equator, the tropics and the polar circles").hasSize(6);
        assertThat(CuGlobe.globe().svg()).doesNotContain("class=\"zero").doesNotContain(".plane{");
        assertThat(CuGlobe.globe().zeroMeridian().svg()).as("only the line on a solid globe").contains("class=\"zero arc\"")
            .doesNotContain("class=\"zero plane\"").doesNotContain("behind\"");
        String both = CuGlobe.globe().rollingTube().zeroMeridian().transparent(0.7).svg();
        assertThat(both.split("class=\"zero cable\" d=\"")[1].split("\"")[0].split("l")).as("five cables").hasSize(6);
        assertThat(CuGlobe.globe().zeroMeridian("half", "dashed", 0).transparent(0.7).svg()).doesNotContain("class=\"zero plane\"");
        String circle = CuGlobe.globe().center(10, 60).zeroMeridian("circle", "solid", 0.2).transparent(0.7).svg();
        assertThat(circle.split("class=\"zero plane\"")).as("both halves").hasSize(3);
        assertThat(circle).contains("fill-opacity:0.2}").contains("class=\"zero arc behind\"");
        assertThat(CuGlobe.globe().size(48).zeroMeridian().svg()).as("not on an icon").doesNotContain("class=\"zero");
        for (String spin : List.of(CuGlobe.globe().rollingTube().zeroMeridian("circle", "dashed", 0.1).transparent(0.7).responsive().spin(12, 1),
            CuGlobe.globe().center(90, 0).rollingTube().zeroMeridian().transparent(0.7).spin(12, 1))) {
            DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new ByteArrayInputStream(spin.getBytes(StandardCharsets.UTF_8)));
            assertThat(spin).doesNotContain("NaN").doesNotContain("Infinity");
            assertThat(SvgRaster.png(spin)).isNotEmpty();
        }
    }

    @Test
    void theZeroMeridianFromJson() {
        CuGlobe globe = CuGlobe.globe().transparent(0.7).rollingTube().zeroMeridian();
        assertThat(CuGlobe.globeOf(Map.of("transparent", 0.7, "rollingTube", true, "zeroMeridian", true)).svg()).isEqualTo(globe.svg());
        assertThat(CuGlobe.globeOf(Map.of("transparent", 0.7, "axis", true, "rollingTube", false, "zeroMeridian", Map.of())).svg())
            .isEqualTo(globe.svg());
        assertThat(CuGlobe.globeOf(Map.of("zeroMeridian", false, "rollingTube", false)).svg()).isEqualTo(CuGlobe.globe().svg());
        assertThat(CuGlobe.globeOf(Map.of("transparent", 0.7, "zeroMeridian", Map.of("shape", "circle", "line", "solid", "fill", 0.2))).svg())
            .isEqualTo(CuGlobe.globe().transparent(0.7).zeroMeridian("circle", "solid", 0.2).svg());
        assertThatIllegalArgumentException().isThrownBy(() -> CuGlobe.globeOf(Map.of("rollingTube", "yes")))
            .withMessageContaining("\"rollingTube\" must be true or false");
        assertThatIllegalArgumentException().isThrownBy(() -> CuGlobe.globeOf(Map.of("zeroMeridian", "yes")))
            .withMessageContaining("\"zeroMeridian\" must be");
        assertThatIllegalArgumentException().isThrownBy(() -> CuGlobe.globeOf(Map.of("zeroMeridian", Map.of("color", "red"))))
            .withMessageContaining("shape, line, fill");
        assertThatIllegalArgumentException().isThrownBy(() -> CuGlobe.globe().zeroMeridian("oval", "solid", 0)).withMessageContaining("half, circle");
        assertThatIllegalArgumentException().isThrownBy(() -> CuGlobe.globe().zeroMeridian("half", "dotted", 0)).withMessageContaining("dashed, solid");
        assertThatIllegalArgumentException().isThrownBy(() -> CuGlobe.globe().zeroMeridian("half", "solid", 2)).withMessageContaining("from 0 to 1");
    }

    /**
     * The plane of the zero meridian cuts a tunnel: the far part is drawn before the plane, the near part after it. From above
     * 60° E the plane is on the left and turned to us with its eastern side, so what is east of it is nearer.
     */
    @ParameterizedTest
    @CsvSource({"20, 100, 0, 1", "-20, -100, 1, 0", "-60, 60, 1, 1"})
    void thePlaneCutsTheTunnels(double from, double to, int before, int after) {
        for (boolean tube : new boolean[]{false, true}) {
            CuGlobe globe = CuGlobe.globe().center(0, 60).transparent(0.7).grid(0).zeroMeridian()
                .tunnel(new double[]{40, from, 1000}, new double[]{40, to, 1000});
            String svg = (tube ? globe.rollingTube() : globe).svg();
            int plane = svg.indexOf("class=\"zero plane\"");
            assertThat(plane).isPositive();
            assertThat(svg.substring(0, plane).split("class=\"tube case")).as("behind the plane").hasSize(before + 1);
            assertThat(svg.substring(plane).split("class=\"tube case")).as("in front of it").hasSize(after + 1);
        }
    }

    @Test
    void theGridAndTheCirclesOfTheSun() {
        assertThat(CuGlobe.globe().grid(15, 1).svg()).isEqualTo(CuGlobe.globe().svg());
        assertThat(CuGlobe.globe().grid(15, 2).svg()).contains("stroke-opacity:.8");
        assertThat(CuGlobe.globe().svg()).doesNotContain("class=\"circle");
        assertThat(CuGlobe.globe().tropics().svg()).contains("class=\"circle\"").contains("class=\"circle dash\"").doesNotContain("beyond\"");
        assertThat(CuGlobe.globe().tropics().transparent(0.5).spin(4, 1)).contains("class=\"circle dash beyond\"").doesNotContain("NaN");
        assertThat(CuGlobe.globeOf(Map.of("tropics", true, "grid", 30, "gridStrength", 1.5)).svg())
            .isEqualTo(CuGlobe.globe().tropics().grid(30, 1.5).svg());
        assertThatIllegalArgumentException().isThrownBy(() -> CuGlobe.globe().grid(15, 3));
    }

    @Test
    void aTurningGlobeOfAnySize() throws Exception {
        String svg = tunnel().transparent(0.7).shadows().responsive().spin(12, 6);
        DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new ByteArrayInputStream(svg.getBytes(StandardCharsets.UTF_8)));
        assertThat(svg).contains("<g class=\"small\">").contains("<g class=\"big\">").contains("@media (max-width:319.98px)")
            .contains("@media (max-width:159.98px)").contains("@media (max-width:95.98px)");
        String icon = svg.substring(svg.indexOf("<g class=\"small\">"), svg.indexOf("<g class=\"big\">"));
        assertThat(icon).contains("tube thin").doesNotContain("class=\"f ").doesNotContain("class=\"grid").doesNotContain("shaft");
        assertThat(tunnel().transparent(0.7).spin(12, 6)).doesNotContain("class=\"small\"").doesNotContain("max-width:95");
        // a PNG has no viewport: the big picture
        assertThat(SvgRaster.png(svg)).isEqualTo(SvgRaster.png(tunnel().transparent(0.7).shadows().spin(12, 6)));
    }
}
