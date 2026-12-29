///usr/bin/env jbang "$0" "$@" ; exit $?
//JAVA 21+
//DEPS io.github.krm-demo:core-utils:${cu.version:RELEASE}

import org.krmdemo.core.math.CuSteiner;
import org.krmdemo.core.plot.CuGlobe;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * The shortest network of straight tunnels between cities, inside a turning transparent globe: one animated SVG,
 * no JavaScript, so it also turns in an {@code <img>} and in a README on GitHub.
 * <pre>
 *   jbang examples/jbang/GlobeTunnels.java                          # ten cities -> globe-tunnels.svg
 *   jbang examples/jbang/GlobeTunnels.java my.svg my-cities.csv     # your own: from 2 to 10 lines "name,latitude,longitude"
 * </pre>
 * The network is a Steiner tree, found by core-utils' CuSteiner; CuGlobe draws it. The dark arcs are the shadows of the
 * tunnels on the surface, from a light in the center of the Earth: each is the shortest way over the surface between the
 * ends of its tunnel. The axis of the Earth is a thin tube, and five cables join it to the zero meridian, so that it is
 * seen to roll. All of the arcs together are not the shortest network of roads: that is another problem.
 */
public class GlobeTunnels {

    record City(String name, double latitude, double longitude) {
    }

    static final List<City> CITIES = List.of(
        new City("Moscow", 55.76, 37.62), new City("New York", 40.71, -74.01), new City("Tokyo", 35.68, 139.69),
        new City("Delhi", 28.61, 77.21), new City("Johannesburg", -26.20, 28.05), new City("London", 51.51, -0.13),
        new City("Istanbul", 41.01, 28.98), new City("Rio de Janeiro", -22.91, -43.17), new City("Sydney", -33.87, 151.21),
        new City("Honolulu", 21.31, -157.86));

    public static void main(String... args) throws Exception {
        Path out = Path.of(args.length > 0 ? args[0] : "globe-tunnels.svg");
        List<City> cities = args.length > 1 ? read(Path.of(args[1])) : CITIES;

        // a day seen from the Sun, 144 frames of 10 minutes; the first one is over the Atlantic
        CuGlobe globe = CuGlobe.globe().fromSun("2027-04-12T14:00").rollingTube().zeroMeridian()
            .tropics().grid(15, 1.5).transparent(0.75);
        cities.forEach(city -> globe.place(city.name(), city.latitude(), city.longitude()));
        Files.writeString(out, globe.network().shadows().coast(3).responsive().spin(144, 14.4));

        System.out.println(CuSteiner.tunnels(cities.stream().map(c -> List.of(c.latitude(), c.longitude())).toList()));
        System.out.println(out.toAbsolutePath());
    }

    static List<City> read(Path csv) throws Exception {
        return Files.readAllLines(csv).stream().filter(line -> !line.isBlank()).map(line -> line.split(","))
            .map(v -> new City(v[0].strip(), Double.parseDouble(v[1].strip()), Double.parseDouble(v[2].strip()))).toList();
    }
}
