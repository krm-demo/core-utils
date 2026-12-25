///usr/bin/env jbang "$0" "$@" ; exit $?
//JAVA 21+
//DEPS io.github.krm-demo:core-utils:${cu.version:RELEASE}

import org.krmdemo.core.plot.CuSpace;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The shortest network that joins the eight corners of a cube, inside a turning cube of glass: an animated SVG, no
 * JavaScript; and a still picture of all the 12 networks of the same length.
 * <pre>
 *   jbang examples/jbang/CubeNetwork.java                    # cube-network.svg, cube-networks.svg
 *   jbang examples/jbang/CubeNetwork.java a.svg b.svg 5      # the turning one is the network number 5, from 1 to 12
 * </pre>
 * All the junctions by one formula, for a cube with the side a and its center in (0, 0, 0):
 * <pre>
 *   the ends of the bridge    P = s a (1/2 - 1/(2 sqrt 3)) e                    s = -1, +1
 *   the forks                 Q = s a (1/2 - 1/(4 sqrt 3)) e + t (a/4) u(s)     t = -1, +1
 * </pre>
 * e is the direction of the bridge, one of the three axes; u(s) is one of the two other axes, chosen for each end on its
 * own: 3 * 2 * 2 = 12 networks. Each has 6 junctions, 120 degrees between the lines, and the length a (1 + 3 sqrt 3).
 */
public class CubeNetwork {

    static final double A = 1;                                      // the side of the cube
    static final double BRIDGE = A * (0.5 - 1 / (2 * Math.sqrt(3)));
    static final double FORK = A * (0.5 - 1 / (4 * Math.sqrt(3)));

    record Line(double[] from, double[] to) {
        double length() {
            return Math.sqrt(Math.pow(from[0] - to[0], 2) + Math.pow(from[1] - to[1], 2) + Math.pow(from[2] - to[2], 2));
        }
    }

    record Network(CuSpace cube, List<Line> lines) {
        double length() {
            return lines.stream().mapToDouble(Line::length).sum();
        }
    }

    public static void main(String... args) throws Exception {
        Path turning = Path.of(args.length > 0 ? args[0] : "cube-network.svg");
        Path all = Path.of(args.length > 1 ? args[1] : "cube-networks.svg");
        int number = args.length > 2 ? Integer.parseInt(args[2]) : 1;
        if (number < 1 || number > 12) {
            System.err.println("the number of a network is from 1 to 12, not " + number);
            System.exit(2);
        }
        Files.writeString(turning, network(number - 1).cube().spin());

        int cell = 240;                                             // 4 x 3 still cubes, each an <svg> in the big one
        StringBuilder sheet = new StringBuilder("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"960\" height=\"720\" "
            + "viewBox=\"0 0 960 720\" role=\"img\">\n");
        for (int i = 0; i < 12; i++) {
            sheet.append(network(i).cube().size(cell).svg()
                .replaceFirst("<svg ", "<svg x=\"" + i % 4 * cell + "\" y=\"" + i / 4 * cell + "\" "));
        }
        Files.writeString(all, sheet.append("</svg>\n"));

        System.out.printf(Locale.ROOT, "network %d of 12: %.4f, 1 + 3 sqrt(3) = %.4f, seven edges 7%n",
            number, network(number - 1).length(), 1 + 3 * Math.sqrt(3));
        System.out.println(turning.toAbsolutePath());
        System.out.println(all.toAbsolutePath());
    }

    /** the networks 0..11: the axis of the bridge, then the direction of the forks at its two ends */
    static Network network(int i) {
        int e = i / 4;
        int[] u = {(e + 1 + i % 2) % 3, (e + 1 + i / 2 % 2) % 3};   // for s = -1 and s = +1
        CuSpace cube = CuSpace.space().cube().view(52, 24);
        List<Line> lines = new ArrayList<>();
        lines.add(new Line(at(e, -BRIDGE), at(e, BRIDGE)));
        for (int end = 0; end < 2; end++) {
            int s = 2 * end - 1;
            int v = 3 - e - u[end];                                 // the third axis: along the edge that a fork joins
            double[] bridge = at(e, s * BRIDGE);
            cube.point(bridge);
            for (int t = -1; t <= 1; t += 2) {
                double[] fork = plus(at(e, s * FORK), at(u[end], t * A / 4));
                double[] edge = plus(at(e, s * A / 2), at(u[end], t * A / 2));       // the middle of that edge
                lines.add(new Line(bridge, fork));
                cube.point(fork);
                for (int w = -1; w <= 1; w += 2) {
                    double[] corner = plus(edge, at(v, w * A / 2));
                    lines.add(new Line(fork, corner));
                    cube.hatch(corner, edge, corner, fork, 7);      // the plane between the edge and the network
                }
            }
        }
        lines.forEach(line -> cube.line(line.from(), line.to()));
        return new Network(cube, lines);
    }

    /** a point of an axis, from the center of the cube; CuSpace's cube has its corner, not its center, in (0, 0, 0) */
    static double[] at(int axis, double value) {
        double[] p = {A / 2, A / 2, A / 2};
        p[axis] += value;
        return p;
    }

    static double[] plus(double[] p, double[] q) {
        return new double[]{p[0] + q[0] - A / 2, p[1] + q[1] - A / 2, p[2] + q[2] - A / 2};
    }
}
