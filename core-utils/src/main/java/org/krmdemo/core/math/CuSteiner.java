package org.krmdemo.core.math;

import org.krmdemo.cu.CU;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The shortest network that joins a few points: a Steiner tree. Besides the points it has <i>junctions</i>, where three
 * lines meet at 120 degrees, so it is shorter than any network of lines from point to point only.
 *
 * {@snippet :
 * CuSteiner square = CuSteiner.steiner(List.of(List.of(0, 0), List.of(1, 0), List.of(1, 1), List.of(0, 1)));
 * square.length();                                 // 2.732..., 1 + sqrt(3); three sides are 3
 * square.junctions();                              // two points
 *
 * CuSteiner earth = CuSteiner.tunnels(List.of(     // latitude, longitude
 *     List.of(51.51, -0.13), List.of(40.71, -74.01), List.of(-22.91, -43.17)));
 * earth.length();                                  // km of straight tunnels through the Earth
 * earth.junctions();                               // latitude, longitude, depth in km
 * }
 * In templates: {@code cu.steiner(data.points).length()}. {@link org.krmdemo.core.plot.CuGlobe#network()} and
 * {@link org.krmdemo.core.plot.CuSpace#network()} draw it.
 * <p>
 * How it is found (W. D. Smith, "How to find Steiner minimal trees in Euclidean d-space", Algorithmica, 1992): every
 * scheme of connections is grown one point at a time, by a new junction in the middle of a line. For one scheme the length
 * is a convex function of the junctions, so its minimum is found by iteration. A new point never makes the best network of
 * a scheme shorter, so a scheme that is already too long is dropped with everything that grows from it. The number of
 * schemes for n points is 1 &middot; 3 &middot; 5 &middot; ... &middot; (2n - 5), two millions for ten: that is why
 * {@link #MAX_POINTS} is so small. The answer is numerical: a computation, not a proof.
 * More, with times and other programs: <a href="https://github.com/krm-demo/core-utils/blob/main/docs/steiner.md">steiner.md</a>.
 * <p>Source: {@cu.src} &middot; tests: {@cu.tested}</p>
 */
@CU
public final class CuSteiner {

    /** the most points of one network */
    public static final int MAX_POINTS = 10;

    /** the mean radius of the Earth, km */
    private static final double EARTH = 6371;
    /** a scheme is dropped when it is this many times longer than the best one: its length is not exact yet */
    private static final double MARGIN = 1.01;
    /** two lengths nearer than this are equal: the first network found stays, on every computer the same */
    private static final double SAME = 1e-9;

    private final List<double[]> points;
    private final List<double[]> junctions;
    private final List<int[]> lines;
    private final double length;
    private final double direct;
    private final boolean earth;

    private CuSteiner(List<double[]> points, List<double[]> junctions, List<int[]> lines, double length, double direct,
                      boolean earth) {
        this.points = points;
        this.junctions = junctions;
        this.lines = lines;
        this.length = length;
        this.direct = direct;
        this.earth = earth;
    }

    /**
     * The shortest network of points in space or on a plane.
     *
     * @param points from 2 to {@value #MAX_POINTS} different points; each is a list or an array of two numbers x, y or of
     *               three x, y, z
     * @return the network
     */
    public static CuSteiner steiner(Collection<?> points) {
        List<double[]> xyz = points.stream().map(p -> {
            double[] v = numbers(p);
            if (v.length != 2 && v.length != 3) {
                throw new IllegalArgumentException("a point is x, y or x, y, z, not " + Arrays.toString(v));
            }
            return Arrays.copyOf(v, 3);
        }).toList();
        return new Search(xyz).network(false);
    }

    /**
     * The shortest network of straight tunnels between places on the Earth, a ball with the radius 6371 km.
     *
     * @param places from 2 to {@value #MAX_POINTS} different places; each is a list or an array of the latitude and the
     *               longitude in degrees, or a map with such a list under the key {@code at}
     * @return the network: its points and junctions are latitude, longitude, depth in km, its length is in km
     */
    public static CuSteiner tunnels(Collection<?> places) {
        List<double[]> xyz = places.stream().map(place -> {
            double[] v = numbers(place instanceof Map<?, ?> map ? map.get("at") : place);
            if (v.length != 2 || !(Math.abs(v[0]) <= 90) || !(Math.abs(v[1]) <= 180)) {
                throw new IllegalArgumentException("a place is the latitude from -90 to 90 and the longitude from -180 to 180, not "
                    + Arrays.toString(v));
            }
            double f = Math.toRadians(v[0]);
            double l = Math.toRadians(v[1]);
            return new double[]{EARTH * Math.cos(f) * Math.cos(l), EARTH * Math.cos(f) * Math.sin(l), EARTH * Math.sin(f)};
        }).toList();
        return new Search(xyz).network(true);
    }

    private static double[] numbers(Object point) {
        double[] v;
        if (point instanceof double[] array) {
            v = array.clone();
        } else if (point instanceof Collection<?> list && list.stream().allMatch(Number.class::isInstance)) {
            v = list.stream().mapToDouble(x -> ((Number) x).doubleValue()).toArray();
        } else {
            throw new IllegalArgumentException("a point is a list of numbers, not " + point);
        }
        if (!Arrays.stream(v).allMatch(Double::isFinite)) {
            throw new IllegalArgumentException("a point is finite numbers, not " + Arrays.toString(v));
        }
        return v;
    }

    // ------------------------------------------------------------------------------------------- the answer ---

    /**
     * @return the points that the network joins, in the order given: x, y, z, or latitude, longitude and depth 0
     */
    public List<double[]> points() {
        return points;
    }

    /**
     * @return the junctions: x, y, z, or latitude, longitude and depth in km; from none to two fewer than the points
     */
    public List<double[]> junctions() {
        return junctions;
    }

    /**
     * @return the lines, each two numbers of its ends: first the {@link #points()} from 0, then the {@link #junctions()}
     */
    public List<int[]> lines() {
        return lines;
    }

    /**
     * @param line a number of a line, from 0
     * @return its two ends, the same three numbers as in {@link #points()} and {@link #junctions()}
     */
    public double[][] ends(int line) {
        int[] ends = lines.get(line);
        return new double[][]{at(ends[0]), at(ends[1])};
    }

    private double[] at(int i) {
        return i < points.size() ? points.get(i) : junctions.get(i - points.size());
    }

    /**
     * @return the length of all the lines, in the units of the points, or in km
     */
    public double length() {
        return length;
    }

    /**
     * @return the length of the shortest network without junctions: the minimum spanning tree
     */
    public double direct() {
        return direct;
    }

    /**
     * @return the network in one line, such as {@code 4 points, 2 junctions: length 2.7321, without junctions 3.0000}
     */
    @Override
    public String toString() {
        return String.format(Locale.ROOT, earth ? "%d places, %d junctions: %,.0f km of tunnels, without junctions %,.0f km"
            : "%d points, %d junctions: length %.4f, without junctions %.4f", points.size(), junctions.size(), length, direct);
    }

    // ------------------------------------------------------------------------------------------- the search ---

    private record Scheme(double length, double[][] points, int[][] lines) {
    }

    private static final class Search {

        final int n;
        final List<double[]> given;
        final double scale;
        final int[] order;            // the place of each point in the search
        double best;
        Scheme shortest;

        Search(List<double[]> given) {
            this.n = given.size();
            this.given = given;
            if (n < 2 || n > MAX_POINTS) {
                throw new IllegalArgumentException("a network joins from 2 to " + MAX_POINTS + " points, not " + n
                    + ": each new one makes the search many times longer");
            }
            double widest = 0;
            for (int i = 0; i < n; i++) {
                for (int j = 0; j < i; j++) {
                    widest = Math.max(widest, distance(given.get(i), given.get(j)));
                }
            }
            for (int i = 0; i < n; i++) {
                for (int j = 0; j < i; j++) {
                    if (!(distance(given.get(i), given.get(j)) > 1e-3 * widest)) {
                        throw new IllegalArgumentException("the points " + (j + 1) + " and " + (i + 1) + " are the same, or too near");
                    }
                }
            }
            this.scale = widest;
            this.order = new int[n];  // the farthest point next: long schemes are dropped early
            for (int k = 1; k < n; k++) {
                double most = -1;
                for (int i = 1; i < n; i++) {
                    double near = Double.POSITIVE_INFINITY;
                    for (int j = 0; j < k; j++) {
                        near = Math.min(near, distance(given.get(i), given.get(order[j])));
                    }
                    if (near / scale > most + SAME) {
                        most = near / scale;
                        order[k] = i;
                    }
                }
            }
        }

        CuSteiner network(boolean earth) {
            double[][] p = new double[Math.max(n, 2 * n - 2)][];
            double[] middle = new double[3];
            for (double[] g : given) {
                for (int c = 0; c < 3; c++) {
                    middle[c] += g[c] / n;
                }
            }
            for (int i = 0; i < n; i++) {
                double[] g = given.get(order[i]);
                p[i] = new double[]{(g[0] - middle[0]) / scale, (g[1] - middle[1]) / scale, (g[2] - middle[2]) / scale};
            }
            double direct = spanningTree(Arrays.copyOf(p, n));
            if (n == 2) {
                shortest = new Scheme(direct, p, new int[][]{{0, 1}});
            } else {
                best = direct;
                p[n] = mean(p[0], p[1], p[2]);
                grow(3, p, new int[][]{{0, n}, {1, n}, {2, n}});
            }
            return answer(middle, direct * scale, earth);
        }

        /** the schemes with the points 0..k-1: puts the point k on every line in turn, the most promising first */
        void grow(int k, double[][] points, int[][] lines) {
            if (k == n) {
                double[][] p = points.clone();
                double length = relax(p, lines, n - 2, 1e-13);
                if (shortest == null || length < shortest.length() - SAME) {
                    shortest = new Scheme(length, p, lines);
                    best = Math.min(best, length);
                }
                return;
            }
            List<Scheme> next = new ArrayList<>();
            int s = n + k - 2;            // the new junction
            for (int i = 0; i < lines.length; i++) {
                int a = lines[i][0];
                int b = lines[i][1];
                int[][] more = Arrays.copyOf(lines, lines.length + 2);
                more[i] = new int[]{a, s};
                more[lines.length] = new int[]{b, s};
                more[lines.length + 1] = new int[]{k, s};
                double[][] p = points.clone();
                p[s] = mean(p[a], p[b], p[k]);
                double length = relax(p, more, k - 1, 1e-5);
                if (length < best * MARGIN) {
                    next.add(new Scheme(length, p, more));
                }
            }
            next.sort(Comparator.comparingLong(scheme -> Math.round(scheme.length() * 1e4)));
            for (Scheme scheme : next) {
                if (scheme.length() < best * MARGIN) {
                    grow(k + 1, scheme.points(), scheme.lines());
                }
            }
        }

        /**
         * Moves the m junctions of a scheme to their best places: each step solves the equations "every junction is the
         * weighted mean of its neighbours", the weight of a neighbour 1 / distance (Weiszfeld's method for a whole tree).
         */
        double relax(double[][] points, int[][] lines, int m, double tolerance) {
            double length = length(points, lines);
            double eps = 0.1;
            for (int step = 0; step < 3000; step++) {
                double[][] a = new double[m][m + 3];
                for (int[] line : lines) {
                    double d = distance(points[line[0]], points[line[1]]);
                    double w = 1 / Math.sqrt(d * d + eps * eps);
                    for (int side = 0; side < 2; side++) {
                        int i = line[side] - n;
                        int j = line[1 - side];
                        if (i < 0) {
                            continue;
                        }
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
                double now = length(points, lines);
                if (eps <= 1e-7 && Math.abs(length - now) < tolerance) {
                    return now;
                }
                length = now;
                eps = Math.max(1e-7, eps * 0.6);
            }
            return length;
        }

        /** the shortest scheme without its useless junctions: those that have come to a point */
        CuSteiner answer(double[] middle, double direct, boolean earth) {
            double[][] p = shortest.points();
            int all = n == 2 ? 2 : 2 * n - 2;
            int[] same = new int[all];
            for (int i = 0; i < all; i++) {
                same[i] = i;
            }
            for (int[] line : shortest.lines()) {
                int a = root(same, line[0]);
                int b = root(same, line[1]);
                if (a != b && distance(p[line[0]], p[line[1]]) < 1e-3 && !(a < n && b < n)) {
                    same[Math.max(a, b)] = Math.min(a, b);
                }
            }
            int[] number = new int[all];
            for (int i = 0; i < n; i++) {
                number[i] = order[i];
            }
            List<double[]> junctions = new ArrayList<>();
            for (int i = n; i < all; i++) {
                if (same[i] == i) {
                    number[i] = n + junctions.size();
                    junctions.add(new double[]{p[i][0] * scale + middle[0], p[i][1] * scale + middle[1], p[i][2] * scale + middle[2]});
                }
            }
            List<double[]> ends = new ArrayList<>(given);
            ends.addAll(junctions);
            List<int[]> lines = new ArrayList<>();
            double length = 0;
            for (int[] line : shortest.lines()) {
                int a = root(same, line[0]);
                int b = root(same, line[1]);
                if (a != b) {
                    lines.add(new int[]{Math.min(number[a], number[b]), Math.max(number[a], number[b])});
                    length += distance(ends.get(number[a]), ends.get(number[b]));
                }
            }
            lines.sort(Comparator.<int[]>comparingInt(line -> line[0]).thenComparingInt(line -> line[1]));
            return new CuSteiner(earth ? given.stream().map(Search::place).toList() : List.copyOf(given),
                earth ? junctions.stream().map(Search::place).toList() : List.copyOf(junctions), List.copyOf(lines), length, direct, earth);
        }

        static int root(int[] same, int i) {
            return same[i] == i ? i : root(same, same[i]);
        }

        /** latitude, longitude, depth in km */
        static double[] place(double[] p) {
            double r = Math.sqrt(p[0] * p[0] + p[1] * p[1] + p[2] * p[2]);
            double depth = EARTH - r;
            return new double[]{r == 0 ? 0 : Math.toDegrees(Math.asin(p[2] / r)), Math.toDegrees(Math.atan2(p[1], p[0])),
                depth < 1e-6 ? 0 : depth};
        }

        static double spanningTree(double[][] p) {          // Prim's method
            double[] near = new double[p.length];
            Arrays.fill(near, Double.POSITIVE_INFINITY);
            double sum = 0;
            int i = 0;
            for (int step = 1; step < p.length; step++) {
                near[i] = -1;                                // in the tree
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

        static double length(double[][] points, int[][] lines) {
            double sum = 0;
            for (int[] line : lines) {
                sum += distance(points[line[0]], points[line[1]]);
            }
            return sum;
        }

        static double distance(double[] a, double[] b) {
            double x = a[0] - b[0];
            double y = a[1] - b[1];
            double z = a[2] - b[2];
            return Math.sqrt(x * x + y * y + z * z);
        }

        static double[] mean(double[] a, double[] b, double[] c) {
            return new double[]{(a[0] + b[0] + c[0]) / 3, (a[1] + b[1] + c[1]) / 3, (a[2] + b[2] + c[2]) / 3};
        }
    }
}
