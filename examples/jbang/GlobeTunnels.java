///usr/bin/env jbang "$0" "$@" ; exit $?
//JAVA 21+
//DEPS io.github.krm-demo:core-utils:${cu.version:RELEASE}

import org.krmdemo.core.plot.CuGlobe;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * The shortest network of straight tunnels between cities, inside a turning transparent globe: one animated SVG,
 * no JavaScript, so it also turns in an {@code <img>} and in a README on GitHub.
 * <pre>
 *   jbang examples/jbang/GlobeTunnels.java                          # ten cities -> globe-tunnels.svg
 *   jbang examples/jbang/GlobeTunnels.java my.svg my-cities.csv     # your own: from 3 to 10 lines "name,latitude,longitude"
 * </pre>
 * The network is a Steiner tree: besides the cities it has junctions, where three tunnels meet at 120 degrees. Every way
 * to connect the cities is grown one city at a time, by a new junction in the middle of a tunnel (W. D. Smith, 1992).
 * A new city never makes the best network of a scheme shorter, so a scheme that is already too long is dropped with
 * everything that grows from it.
 * <p>
 * The drawing is core-utils' CuGlobe. The dark arcs are the shadows of the tunnels on the surface, from a light in the
 * center of the Earth: each is the shortest way over the surface between the ends of its tunnel. All of them together are
 * not the shortest network of roads: that is another problem.
 */
public class GlobeTunnels {

    static final double EARTH = 6371;     // km, the Earth as a ball
    static final double MARGIN = 1.01;    // drop a scheme when it is 1% too long: its length is approximate

    record City(String name, double latitude, double longitude) {
        double[] point() {
            double f = Math.toRadians(latitude), l = Math.toRadians(longitude);
            return new double[]{Math.cos(f) * Math.cos(l), Math.cos(f) * Math.sin(l), Math.sin(f)};
        }
    }

    static final List<City> CITIES = List.of(
        new City("Moscow", 55.76, 37.62), new City("New York", 40.71, -74.01), new City("Beijing", 39.90, 116.41),
        new City("Delhi", 28.61, 77.21), new City("Johannesburg", -26.20, 28.05), new City("London", 51.51, -0.13),
        new City("Istanbul", 41.01, 28.98), new City("Rio de Janeiro", -22.91, -43.17), new City("Sydney", -33.87, 151.21),
        new City("Honolulu", 21.31, -157.86));

    /** a network: the cities and then the junctions, and the tunnels as pairs of their numbers */
    record Network(double length, double[][] points, int[][] tunnels) {
    }

    public static void main(String... args) throws Exception {
        Path out = Path.of(args.length > 0 ? args[0] : "globe-tunnels.svg");
        List<City> cities = args.length > 1 ? read(Path.of(args[1])) : CITIES;
        if (cities.size() < 3 || cities.size() > 10) {
            System.err.println("from 3 to 10 cities, not " + cities.size() + ": every new one makes the search many times longer");
            System.exit(2);
        }
        Network network = shortest(cities);

        CuGlobe globe = CuGlobe.globe().center(20, 40).transparent(0.75).shadows();
        cities.forEach(city -> globe.place(city.name(), city.latitude(), city.longitude()));
        for (int[] t : network.tunnels()) {
            globe.tunnel(place(network.points()[t[0]]), place(network.points()[t[1]]));
        }
        Files.writeString(out, globe.coast(3).spin(150, 15));

        double direct = spanningTree(cities.stream().map(City::point).toArray(double[][]::new));
        System.out.printf(Locale.ROOT, "%d cities: %,.0f km of tunnels; %,.0f km without junctions%n",
            cities.size(), network.length() * EARTH, direct * EARTH);
        System.out.println(out.toAbsolutePath());
    }

    static List<City> read(Path csv) throws Exception {
        return Files.readAllLines(csv).stream().filter(line -> !line.isBlank()).map(line -> line.split(","))
            .map(v -> new City(v[0].strip(), Double.parseDouble(v[1].strip()), Double.parseDouble(v[2].strip()))).toList();
    }

    /** latitude, longitude and depth in km, as CuGlobe wants them */
    static double[] place(double[] p) {
        double r = Math.sqrt(p[0] * p[0] + p[1] * p[1] + p[2] * p[2]);
        return new double[]{Math.toDegrees(Math.asin(p[2] / r)), Math.toDegrees(Math.atan2(p[1], p[0])),
            Math.max(0, (1 - r) * EARTH)};
    }

    // ------------------------------------------------------------------------------------- the network ---

    static double best;
    static Network shortest;

    static Network shortest(List<City> cities) {
        int n = cities.size();
        List<double[]> left = new ArrayList<>(cities.stream().map(City::point).toList());
        List<double[]> order = new ArrayList<>(List.of(left.removeFirst()));
        while (!left.isEmpty()) {     // the farthest city next: long schemes are dropped early
            double[] next = left.stream().max(Comparator.comparingDouble(
                p -> order.stream().mapToDouble(q -> distance(p, q)).min().orElseThrow())).orElseThrow();
            left.remove(next);
            order.add(next);
        }
        double[][] points = new double[2 * n - 2][];
        for (int i = 0; i < n; i++) {
            points[i] = order.get(i);
        }
        points[n] = middle(points[0], points[1], points[2]);
        best = spanningTree(order.toArray(double[][]::new));
        shortest = null;
        grow(n, 3, points, new int[][]{{0, n}, {1, n}, {2, n}});
        return shortest;
    }

    /** the schemes with the cities 0..k-1: puts the city k on every tunnel in turn, the most promising first */
    static void grow(int n, int k, double[][] points, int[][] tunnels) {
        if (k == n) {
            double[][] p = points.clone();
            double length = relax(p, tunnels, n, n - 2, 1e-11);
            if (shortest == null || length < best) {
                best = Math.min(best, length);
                shortest = new Network(length, p, tunnels);
            }
            return;
        }
        List<Network> next = new ArrayList<>();
        int s = n + k - 2;            // the new junction
        for (int i = 0; i < tunnels.length; i++) {
            int a = tunnels[i][0], b = tunnels[i][1];
            int[][] t = Arrays.copyOf(tunnels, tunnels.length + 2);
            t[i] = new int[]{a, s};
            t[tunnels.length] = new int[]{b, s};
            t[tunnels.length + 1] = new int[]{k, s};
            double[][] p = points.clone();
            p[s] = middle(p[a], p[b], p[k]);
            double length = relax(p, t, n, k - 1, 1e-5);
            if (length < best * MARGIN) {
                next.add(new Network(length, p, t));
            }
        }
        next.sort(Comparator.comparingDouble(Network::length));
        for (Network scheme : next) {
            if (scheme.length() < best * MARGIN) {
                grow(n, k + 1, scheme.points(), scheme.tunnels());
            }
        }
    }

    /**
     * Moves the m junctions of a scheme to their best places. The length is a convex function of them, so there is one
     * minimum; each step solves the equations "every junction is the weighted mean of its neighbours", the weight of a
     * neighbour 1 / distance (Weiszfeld's method for a whole tree).
     */
    static double relax(double[][] points, int[][] tunnels, int n, int m, double tolerance) {
        double length = length(points, tunnels), eps = 0.1;
        for (int step = 0; step < 3000; step++) {
            double[][] a = new double[m][m + 3];
            for (int[] t : tunnels) {
                double d = distance(points[t[0]], points[t[1]]), w = 1 / Math.sqrt(d * d + eps * eps);
                for (int side = 0; side < 2; side++) {
                    int i = t[side] - n, j = t[1 - side];
                    if (i >= 0) {
                        a[i][i] += w;
                        if (j >= n) {
                            a[i][j - n] -= w;
                        } else {
                            for (int c = 0; c < 3; c++) {
                                a[i][m + c] += w * points[j][c];
                            }
                        }
                    }
                }
            }
            for (int i = 0; i < m; i++) {        // Gauss and Jordan
                for (int r = 0; r < m; r++) {
                    double f = r == i ? 0 : a[r][i] / a[i][i];
                    for (int c = i; f != 0 && c < m + 3; c++) {
                        a[r][c] -= f * a[i][c];
                    }
                }
            }
            for (int i = 0; i < m; i++) {
                points[n + i] = new double[]{a[i][m] / a[i][i], a[i][m + 1] / a[i][i], a[i][m + 2] / a[i][i]};
            }
            double now = length(points, tunnels);
            if (eps <= 1e-7 && Math.abs(length - now) < tolerance) {
                return now;
            }
            length = now;
            eps = Math.max(1e-7, eps * 0.6);
        }
        return length;
    }

    /** the best length without junctions: the minimum spanning tree (Prim) */
    static double spanningTree(double[][] p) {
        double[] near = new double[p.length];
        Arrays.fill(near, Double.POSITIVE_INFINITY);
        double sum = 0;
        for (int i = 0, step = 1; step < p.length; step++) {
            near[i] = -1;                         // in the tree
            int next = -1;
            for (int j = 0; j < p.length; j++) {
                if (near[j] >= 0) {
                    near[j] = Math.min(near[j], distance(p[i], p[j]));
                    next = next < 0 || near[j] < near[next] ? j : next;
                }
            }
            sum += near[next];
            i = next;
        }
        return sum;
    }

    static double length(double[][] points, int[][] tunnels) {
        return Arrays.stream(tunnels).mapToDouble(t -> distance(points[t[0]], points[t[1]])).sum();
    }

    static double distance(double[] a, double[] b) {
        double x = a[0] - b[0], y = a[1] - b[1], z = a[2] - b[2];
        return Math.sqrt(x * x + y * y + z * z);
    }

    static double[] middle(double[] a, double[] b, double[] c) {
        return new double[]{(a[0] + b[0] + c[0]) / 3, (a[1] + b[1] + c[1]) / 3, (a[2] + b[2] + c[2]) / 3};
    }
}
