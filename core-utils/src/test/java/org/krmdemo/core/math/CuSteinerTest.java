package org.krmdemo.core.math;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.within;

class CuSteinerTest {

    static final List<List<Double>> CITIES = List.of(List.of(55.76, 37.62), List.of(40.71, -74.01), List.of(39.90, 116.41),
        List.of(28.61, 77.21), List.of(-26.20, 28.05), List.of(51.51, -0.13), List.of(41.01, 28.98), List.of(-22.91, -43.17),
        List.of(-33.87, 151.21), List.of(21.31, -157.86));

    private static List<double[]> cube() {
        List<double[]> corners = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            corners.add(new double[]{i & 1, i >> 1 & 1, i >> 2});
        }
        return corners;
    }

    private static void length(Collection<?> points, double length, int junctions) {
        CuSteiner network = CuSteiner.steiner(points);
        assertThat(network.length()).as("%s", network).isCloseTo(length, within(1e-6));
        assertThat(network.junctions()).hasSize(junctions);
        assertThat(network.lines()).as("a tree").hasSize(points.size() + junctions - 1);
    }

    @Test
    void knownNetworks() {
        double r3 = Math.sqrt(3);
        length(List.of(List.of(0, 0), List.of(3, 4)), 5, 0);
        length(List.of(List.of(0, 0), List.of(1, 0), List.of(0.5, r3 / 2)), r3, 1);          // an equilateral triangle
        length(List.of(List.of(0, 0), List.of(10, 0), List.of(5, 1)), 2 * Math.sqrt(26), 0);  // an angle over 120 degrees
        length(List.of(List.of(0, 0), List.of(1, 0), List.of(1, 1), List.of(0, 1)), 1 + r3, 2);
        length(cube(), 1 + 3 * r3, 6);
        List<double[]> decagon = new ArrayList<>();                                          // nine sides, no junctions
        for (int i = 0; i < 10; i++) {
            decagon.add(new double[]{Math.cos(i * Math.PI / 5), Math.sin(i * Math.PI / 5)});
        }
        length(decagon, 18 * Math.sin(Math.PI / 10), 0);
    }

    @Test
    void threeLinesMeetAt120Degrees() {
        CuSteiner network = CuSteiner.steiner(cube());
        for (int j = 0; j < network.junctions().size(); j++) {
            double[] at = network.junctions().get(j);
            double[] sum = new double[3];             // of the unit vectors along the lines: zero
            int lines = 0;
            for (int i = 0; i < network.lines().size(); i++) {
                int side = network.lines().get(i)[0] == 8 + j ? 1 : network.lines().get(i)[1] == 8 + j ? 0 : -1;
                if (side >= 0) {
                    double[] end = network.ends(i)[side];
                    double length = Math.sqrt(Math.pow(end[0] - at[0], 2) + Math.pow(end[1] - at[1], 2) + Math.pow(end[2] - at[2], 2));
                    for (int k = 0; k < 3; k++) {
                        sum[k] += (end[k] - at[k]) / length;
                    }
                    lines++;
                }
            }
            assertThat(lines).isEqualTo(3);
            assertThat(sum).containsExactly(new double[3], within(1e-4));
        }
    }

    @Test
    void theUnitsAndThePlaceDoNotMatter() {
        List<double[]> far = cube().stream().map(p -> new double[]{500 + 40 * p[0], -300 + 40 * p[1], 40 * p[2]}).toList();
        assertThat(CuSteiner.steiner(far).length()).isCloseTo(40 * (1 + 3 * Math.sqrt(3)), within(1e-4));
    }

    @Test
    void tunnelsBetweenTenCities() {
        CuSteiner earth = CuSteiner.tunnels(CITIES);
        assertThat(earth).hasToString("10 places, 6 junctions: 43,093 km of tunnels, without junctions 46,511 km");
        assertThat(earth.points().getFirst()).containsExactly(new double[]{55.76, 37.62, 0}, within(1e-6));
        assertThat(earth.junctions()).allSatisfy(j -> assertThat(j[2]).as("km deep").isBetween(100.0, 2000.0));
        assertThat(CuSteiner.tunnels(CITIES.subList(0, 9))).hasToString(
            "9 places, 6 junctions: 37,667 km of tunnels, without junctions 39,653 km");
        assertThat(CuSteiner.tunnels(CITIES.stream().map(at -> Map.of("name", "a city", "at", at)).toList()))
            .hasToString(earth.toString());
    }

    @Test
    void wrongPoints() {
        assertThatIllegalArgumentException().isThrownBy(() -> CuSteiner.steiner(List.of(List.of(0, 0)))).withMessageContaining("from 2 to 10");
        assertThatIllegalArgumentException().isThrownBy(() -> CuSteiner.steiner(List.of(List.of(0, 0), List.of(0, 0)))).withMessageContaining("the same");
        assertThatIllegalArgumentException().isThrownBy(() -> CuSteiner.steiner(List.of(List.of(0), List.of(1))));
        assertThatIllegalArgumentException().isThrownBy(() -> CuSteiner.steiner(List.of("a", "b"))).withMessageContaining("list of numbers");
        assertThatIllegalArgumentException().isThrownBy(() -> CuSteiner.steiner(List.of(List.of(0, 0), List.of(Double.NaN, 0))));
        assertThatIllegalArgumentException().isThrownBy(() -> CuSteiner.tunnels(List.of(List.of(0, 0), List.of(91, 0))));
    }
}
