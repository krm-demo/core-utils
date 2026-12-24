///usr/bin/env jbang "$0" "$@" ; exit $?
//JAVA 21+
//DEPS io.github.krm-demo:core-utils:${cu.version:RELEASE}

import org.krmdemo.core.plot.CuSpace;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/**
 * The shortest network that joins the eight corners of a cube, inside a turning cube of glass: one animated SVG, no
 * JavaScript.
 * <pre>
 *   jbang examples/jbang/CubeNetwork.java                    # cube-network.svg
 * </pre>
 * Six junctions, all at half the height, three lines at 120 degrees in each: the length is 1 + 3 sqrt(3) = 6.196, and
 * seven edges of the cube are 7. The drawing is core-utils' CuSpace; the same for the Earth: GlobeTunnels.java.
 */
public class CubeNetwork {

    record Line(double[] from, double[] to) {
        double length() {
            return Math.sqrt(Math.pow(from[0] - to[0], 2) + Math.pow(from[1] - to[1], 2) + Math.pow(from[2] - to[2], 2));
        }
    }

    static double[] p(double x, double y, double z) {
        return new double[]{x, y, z};
    }

    public static void main(String... args) throws Exception {
        Path out = Path.of(args.length > 0 ? args[0] : "cube-network.svg");
        double h = 1 / (2 * Math.sqrt(3));               // from the side of the cube to the bridge
        List<Line> lines = new java.util.ArrayList<>();
        CuSpace cube = CuSpace.space().cube();

        double[] left = p(h, 0.5, 0.5), right = p(1 - h, 0.5, 0.5);
        lines.add(new Line(left, right));                // the bridge in the middle
        cube.point(left).point(right);
        for (int x = 0; x <= 1; x++) {
            for (int y = 0; y <= 1; y++) {               // from an end of the bridge towards a vertical edge ...
                double[] fork = p(x == 0 ? h / 2 : 1 - h / 2, y == 0 ? 0.25 : 0.75, 0.5);
                lines.add(new Line(x == 0 ? left : right, fork));
                lines.add(new Line(fork, p(x, y, 0)));   // ... and halfway there down and up to its two corners
                lines.add(new Line(fork, p(x, y, 1)));
                cube.point(fork);
            }
        }
        lines.forEach(line -> cube.line(line.from(), line.to()));
        Files.writeString(out, cube.spin());

        System.out.printf(Locale.ROOT, "network %.4f, 1 + 3 sqrt(3) = %.4f, seven edges 7%n",
            lines.stream().mapToDouble(Line::length).sum(), 1 + 3 * Math.sqrt(3));
        System.out.println(out.toAbsolutePath());
    }
}
