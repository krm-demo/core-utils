package org.krmdemo.core.plot;

import org.krmdemo.core.math.CuSteiner;
import org.krmdemo.cu.CU;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * A body of glass in space with lines inside, drawn as SVG with no fonts and no JavaScript, still or turning: a cube, a
 * tetrahedron or any other convex body given by its faces. The look is that of {@link CuGlobe}.
 *
 * {@snippet :
 * CuSpace cube = CuSpace.space().cube()                   // the corners are 0 or 1 in x, y and z; z goes up
 *     .line(new double[]{0, 0, 0}, new double[]{1, 1, 1});    // a diagonal inside
 * cube.svg();                                             // 480 x 480 pixels
 * cube.spin();                                            // an animated SVG: a full turn, by CSS only
 * }
 * In templates: {@code cu.space().cube().spin()}, or {@code cu.spaceOf(data.body)} for a description in JSON (see
 * {@link #spaceOf(Map)}).
 * <p>
 * How it is drawn: seen from far away (the orthographic projection), the back faces first, then the lines from the far
 * ones to the near ones, then the front faces. The edges behind the body are dashed.
 * <p>Source: {@cu.src} &middot; tests: {@cu.tested}</p>
 */
@CU
public final class CuSpace {

    private record Line(double[] from, double[] to) {
    }

    /** the coordinates of the picture: scaled by the viewBox to {@link #size(int)} */
    private static final double BOX = 480;
    private static final double MARGIN = 14;

    private final List<double[][]> faces = new ArrayList<>();
    private final List<Line> lines = new ArrayList<>();
    private final List<Line> strokes = new ArrayList<>();
    private final List<double[]> points = new ArrayList<>();
    private final List<double[]> dots = new ArrayList<>();
    private double azimuth = 25;
    private double elevation = 22;
    private int size = 480;

    private CuSpace() {
    }

    /**
     * @return an empty space, 480 pixels wide, seen a little from above
     */
    public static CuSpace space() {
        return new CuSpace();
    }

    /**
     * A body from a description, as a JSON file gives it; every key may be left out:
     * <pre>
     * {"cube": true, "faces": [[[0,0,0], [1,0,0], [0,1,0]]], "lines": [[[0,0,0], [1,1,1]]], "points": [[0.5,0.5,0.5]],
     *  "hatches": [{"from": [[0,0,0], [0,0,1]], "to": [[0,0,0], [1,1,1]], "lines": 8}],
     *  "dots": [[2,0,0]], "network": true, "view": [25, 22], "size": 480}
     * </pre>
     *
     * @param spec the description
     * @return the space with the body
     */
    public static CuSpace spaceOf(Map<String, ?> spec) {
        CuSpace space = space();
        for (Map.Entry<String, ?> e : spec.entrySet()) {
            Object value = e.getValue();
            switch (e.getKey()) {
                case "cube" -> {
                    if (!(value instanceof Boolean on)) {
                        throw new IllegalArgumentException("\"cube\" must be true or false, not '" + value + "'");
                    }
                    if (on) {
                        space.cube();
                    }
                }
                case "faces" -> list(value, "faces").forEach(face ->
                    space.face(list(face, "faces").stream().map(p -> numbers(p, "faces")).toArray(double[][]::new)));
                case "lines" -> {
                    for (Object item : list(value, "lines")) {
                        List<?> ends = list(item, "lines");
                        if (ends.size() != 2) {
                            throw new IllegalArgumentException("a line has two ends, not " + item);
                        }
                        space.line(numbers(ends.get(0), "lines"), numbers(ends.get(1), "lines"));
                    }
                }
                case "hatches" -> {
                    for (Object item : list(value, "hatches")) {
                        if (!(item instanceof Map<?, ?> hatch) || !(hatch.get("lines") instanceof Number count)
                            || list(hatch.get("from"), "from").size() != 2 || list(hatch.get("to"), "to").size() != 2) {
                            throw new IllegalArgumentException("a hatch is {\"from\": [a, b], \"to\": [c, d], \"lines\": 8}, not " + item);
                        }
                        List<?> from = list(hatch.get("from"), "from");
                        List<?> to = list(hatch.get("to"), "to");
                        space.hatch(numbers(from.get(0), "from"), numbers(from.get(1), "from"),
                            numbers(to.get(0), "to"), numbers(to.get(1), "to"), count.intValue());
                    }
                }
                case "points" -> list(value, "points").forEach(p -> space.point(numbers(p, "points")));
                case "dots" -> list(value, "dots").forEach(p -> space.dot(numbers(p, "dots")));
                case "network" -> {
                    if (!(value instanceof Boolean)) {
                        throw new IllegalArgumentException("\"network\" must be true or false, not '" + value + "'");
                    }
                }
                case "view" -> {
                    double[] view = numbers(value, "view");
                    if (view.length != 2) {
                        throw new IllegalArgumentException("\"view\" must be [azimuth, elevation], not " + value);
                    }
                    space.view(view[0], view[1]);
                }
                case "size" -> space.size((int) numbers(List.of(value), "size")[0]);
                default -> throw new IllegalArgumentException("unknown key \"" + e.getKey() + "\" of a space: "
                    + "cube, faces, lines, hatches, points, dots, network, view, size");
            }
        }
        return Boolean.TRUE.equals(spec.get("network")) ? space.network() : space;
    }

    private static List<?> list(Object value, String what) {
        if (value instanceof List<?> list) {
            return list;
        }
        throw new IllegalArgumentException("\"" + what + "\" must be a list, not '" + value + "'");
    }

    private static double[] numbers(Object value, String what) {
        return list(value, what).stream().mapToDouble(v -> {
            if (v instanceof Number n) {
                return n.doubleValue();
            }
            throw new IllegalArgumentException("\"" + what + "\" must be numbers, not '" + v + "'");
        }).toArray();
    }

    // ------------------------------------------------------------------------------------------- settings ---

    /**
     * Adds a cube with the side 1, from the corner (0, 0, 0) to (1, 1, 1).
     *
     * @return this space
     */
    public CuSpace cube() {
        for (int axis = 0; axis < 3; axis++) {
            for (int side = 0; side < 2; side++) {
                double[][] face = new double[4][3];
                for (int i = 0; i < 4; i++) {
                    face[i][axis] = side;
                    face[i][(axis + 1) % 3] = i == 1 || i == 2 ? 1 : 0;
                    face[i][(axis + 2) % 3] = i >= 2 ? 1 : 0;
                }
                face(face);
            }
        }
        return this;
    }

    /**
     * Adds a face of the body. All the faces together must be a convex body; its corners and edges are those of the faces.
     *
     * @param corners the corners in their order around the face, each x, y, z
     * @return this space
     */
    public CuSpace face(double[]... corners) {
        if (corners.length < 3) {
            throw new IllegalArgumentException("a face has at least 3 corners, not " + corners.length);
        }
        faces.add(Arrays.stream(corners).map(CuSpace::checked).toArray(double[][]::new));
        return this;
    }

    /**
     * Adds a line inside the body: the nearer, the thicker.
     *
     * @param from its beginning: x, y, z
     * @param to   its end
     * @return this space
     */
    public CuSpace line(double[] from, double[] to) {
        lines.add(new Line(checked(from), checked(to)));
        return this;
    }

    /**
     * Adds a dark dot like a corner of the body: a point that has to be joined.
     *
     * @param at x, y, z
     * @return this space
     */
    public CuSpace dot(double... at) {
        dots.add(checked(at));
        return this;
    }

    /**
     * Joins all the corners and dots added so far by the shortest network, from 2 to 10 of them:
     * {@link CuSteiner#steiner(java.util.Collection)}.
     *
     * @return this space
     */
    public CuSpace network() {
        List<double[]> ends = new ArrayList<>(dots);
        for (double[][] face : faces) {
            for (double[] corner : face) {
                if (ends.stream().noneMatch(p -> Arrays.equals(p, corner))) {
                    ends.add(corner);
                }
            }
        }
        CuSteiner network = CuSteiner.steiner(ends);
        for (int i = 0; i < network.lines().size(); i++) {
            double[][] line = network.ends(i);
            line(line[0], line[1]);
        }
        network.junctions().forEach(this::point);
        return this;
    }

    /**
     * Shows a plane inside the body by thin lines: each goes from a point of the segment a-b to the point of the segment
     * c-d that is as far along it. Two segments with a common end make a hatched triangle.
     *
     * @param a     the beginning of the first segment: x, y, z
     * @param b     its end
     * @param c     the beginning of the second segment
     * @param d     its end
     * @param count how many lines, from 1 to 200, at equal steps, none on the ends themselves
     * @return this space
     */
    public CuSpace hatch(double[] a, double[] b, double[] c, double[] d, int count) {
        if (count < 1 || count > 200) {
            throw new IllegalArgumentException("hatch: from 1 to 200 lines, not " + count);
        }
        for (int i = 1; i <= count; i++) {
            double t = (double) i / (count + 1);
            strokes.add(new Line(between(checked(a), checked(b), t), between(checked(c), checked(d), t)));
        }
        return this;
    }

    private static double[] between(double[] a, double[] b, double t) {
        return new double[]{a[0] + t * (b[0] - a[0]), a[1] + t * (b[1] - a[1]), a[2] + t * (b[2] - a[2])};
    }

    /**
     * Adds a small dot inside the body, such as a junction of lines.
     *
     * @param at x, y, z
     * @return this space
     */
    public CuSpace point(double... at) {
        points.add(checked(at));
        return this;
    }

    private static double[] checked(double[] p) {
        if (p.length != 3 || !Arrays.stream(p).allMatch(Double::isFinite)) {
            throw new IllegalArgumentException("a point in space is three numbers, not " + Arrays.toString(p));
        }
        return p.clone();
    }

    /**
     * @param azimuth   how far the body is turned around the vertical axis, degrees (default 25)
     * @param elevation how high the eye is, from -90 (straight from below) to 90 (from above); default 22
     * @return this space
     */
    public CuSpace view(double azimuth, double elevation) {
        if (!Double.isFinite(azimuth) || !(Math.abs(elevation) <= 90)) {
            throw new IllegalArgumentException("view(" + azimuth + ", " + elevation + "): the elevation is from -90 to 90");
        }
        this.azimuth = azimuth;
        this.elevation = elevation;
        return this;
    }

    /**
     * @param pixels the width and the height of the picture (default 480)
     * @return this space
     */
    public CuSpace size(int pixels) {
        if (pixels < 16 || pixels > 4000) {
            throw new IllegalArgumentException("size(" + pixels + "): from 16 to 4000 pixels");
        }
        this.size = pixels;
        return this;
    }

    // ------------------------------------------------------------------------------------------- outputs ---

    /**
     * @return the body as a standalone SVG, nothing painted around it
     */
    public String svg() {
        return SvgScope.svgScope(open("") + frame(azimuth) + "</svg>\n");
    }

    /**
     * @return a turning body: 180 frames of a full turn in 18 seconds
     */
    public String spin() {
        return spin(180, 18);
    }

    /**
     * @param frames  the frames of one turn (from 4 to 360); a frame of a cube is about 2 KB
     * @param seconds how long one turn takes
     * @return an animated SVG: each frame a {@code <g>}, shown in turn by CSS {@code @keyframes}; it stands still with
     *         {@code prefers-reduced-motion: reduce}
     */
    public String spin(int frames, double seconds) {
        if (frames < 4 || frames > 360 || !(seconds > 0)) {
            throw new IllegalArgumentException("spin: from 4 to 360 frames and a positive time, not " + frames + ", " + seconds);
        }
        StringBuilder css = new StringBuilder();
        // the first frame is seen where CSS animations are not (a PNG, a viewer without them)
        css.append(".f{visibility:hidden;animation:space-spin ").append(n(seconds)).append("s step-end infinite}")
            .append(".f0{visibility:visible}@keyframes space-spin{0%{visibility:visible}")
            .append(String.format(Locale.ROOT, "%.4f", 100.0 / frames)).append("%{visibility:hidden}100%{visibility:hidden}}");
        for (int i = 1; i < frames; i++) {
            css.append(".f").append(i).append("{animation-delay:").append(Math.round(1000 * seconds * i / frames)).append("ms}");
        }
        css.append("@media (prefers-reduced-motion:reduce){.f{animation:none}.f0{visibility:visible}}");
        StringBuilder sb = new StringBuilder(open(css.toString()));
        for (int i = 0; i < frames; i++) {
            sb.append("<g class=\"f f").append(i).append("\">\n").append(frame(azimuth + 360.0 * i / frames)).append("</g>\n");
        }
        return SvgScope.svgScope(sb.append("</svg>\n").toString());
    }

    /**
     * @return the body as a PNG picture: {@link #svg()} drawn by {@link SvgRaster}, 2 pixels per unit
     */
    public byte[] png() {
        return SvgRaster.png(svg());
    }

    // ------------------------------------------------------------------------------------------- drawing ---

    private String open(String css) {
        return "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"" + size + "\" height=\"" + size
            + "\" viewBox=\"0 0 480 480\" role=\"img\">\n<style>"
            + ".glass{stroke:none}.g0{fill:#cbe3f6;fill-opacity:.22}.g1{fill:#8fbfe6;fill-opacity:.26}.g2{fill:#5b93c4;fill-opacity:.3}"
            + ".rib{fill:none;stroke:#3f739f;stroke-width:2;stroke-linecap:round;stroke-linejoin:round}"
            + ".hid{stroke-width:1.4;stroke-opacity:.6;stroke-dasharray:5 5}"
            + ".hatch{fill:none;stroke:#e08a00;stroke-width:1.6;stroke-opacity:.95}.deep{stroke-width:1;stroke-opacity:.5}"
            + ".tube{fill:none;stroke:#d1490b;stroke-linecap:round;stroke-linejoin:round}.case{stroke:#fff}"
            + ".t0{stroke-width:2.8}.t1{stroke-width:3.8}.t2{stroke-width:4.8}"
            + ".c0{stroke-width:5}.c1{stroke-width:6.2}.c2{stroke-width:7.4}"
            + ".knot{fill:#fff;stroke:#d1490b;stroke-width:2.2}"
            + ".dot{fill:#12304a;stroke:#fff;stroke-width:1.5}.pale{fill-opacity:.5}" + css + "</style>\n";
    }

    private String frame(double turn) {
        List<double[]> all = new ArrayList<>(points);
        all.addAll(dots);
        faces.forEach(face -> Collections.addAll(all, face));
        lines.forEach(line -> Collections.addAll(all, line.from(), line.to()));
        strokes.forEach(line -> Collections.addAll(all, line.from(), line.to()));
        if (all.isEmpty()) {
            return "";
        }
        double[] center = new double[3];     // of the box around everything
        for (int i = 0; i < 3; i++) {
            int axis = i;
            center[i] = (all.stream().mapToDouble(p -> p[axis]).min().orElseThrow()
                + all.stream().mapToDouble(p -> p[axis]).max().orElseThrow()) / 2;
        }
        double radius = all.stream().mapToDouble(p -> Math.sqrt(square(p[0] - center[0]) + square(p[1] - center[1])
            + square(p[2] - center[2]))).max().orElseThrow();
        View view = new View(center, (BOX / 2 - MARGIN) / Math.max(radius, 1e-9), Math.toRadians(turn), Math.toRadians(elevation));

        StringBuilder behind = new StringBuilder();
        StringBuilder front = new StringBuilder();
        List<String> seen = new ArrayList<>();                    // the corners and edges of the front faces
        List<double[][]> toUs = new ArrayList<>();
        List<double[][]> away = new ArrayList<>();
        for (double[][] face : faces) {
            double[][] p = Arrays.stream(face).map(view::see).toArray(double[][]::new);
            (outward(p)[2] > 1e-9 ? toUs : away).add(p);
        }
        for (double[][] p : away) {
            path(behind, "glass g0", outline(p));
        }
        for (double[][] p : toUs) {
            double[] out = outward(p);              // the light comes from the upper left, over our shoulder
            double light = -0.45 * out[0] + 0.75 * out[1] + 0.48 * out[2];
            path(front, light > 0.6 ? "glass g0" : light > 0.3 ? "glass g1" : "glass g2", outline(p));
        }
        StringBuilder ribs = new StringBuilder();
        StringBuilder corners = new StringBuilder();
        edges(toUs, seen, ribs, corners, "dot");
        path(front, "rib", ribs.toString());
        front.append(corners);
        ribs.setLength(0);
        corners.setLength(0);
        edges(away, seen, ribs, corners, "dot pale");
        path(behind, "rib hid", ribs.toString());
        behind.append(corners);

        StringBuilder deep = new StringBuilder();
        StringBuilder close = new StringBuilder();
        for (Line line : strokes) {
            double[] a = view.see(line.from());
            double[] b = view.see(line.to());
            (a[2] + b[2] < 0 ? deep : close).append('M').append(xy(a)).append('L').append(xy(b));
        }
        path(behind, "hatch deep", deep.toString());
        path(behind, "hatch", close.toString());
        List<StringBuilder> layers = List.of(new StringBuilder(), new StringBuilder(), new StringBuilder());
        for (Line line : lines) {
            double[] a = view.see(line.from());
            double[] b = view.see(line.to());
            double z = (a[2] + b[2]) / 2 / (BOX / 2);
            layers.get(z < -0.15 ? 0 : z < 0.15 ? 1 : 2).append('M').append(xy(a)).append('L').append(xy(b));
        }
        for (int i = 0; i < 3; i++) {
            path(behind, "tube case c" + i, layers.get(i).toString());
            path(behind, "tube t" + i, layers.get(i).toString());
        }
        points.stream().map(view::see).sorted(Comparator.comparingDouble(p -> p[2]))
            .forEach(p -> dot(behind, "knot", p, 3.6));
        dots.stream().map(view::see).sorted(Comparator.comparingDouble(p -> p[2]))
            .forEach(p -> dot(behind, "dot", p, 5));
        return behind.append(front).toString();
    }

    /** the edges and corners of the faces that are not drawn yet: an edge belongs to two faces */
    private static void edges(List<double[][]> faces, List<String> seen, StringBuilder ribs, StringBuilder corners, String cls) {
        for (double[][] p : faces) {
            for (int i = 0; i < p.length; i++) {
                String a = xy(p[i]) + " " + n(p[i][2]);
                double[] q = p[(i + 1) % p.length];
                String b = xy(q) + " " + n(q[2]);
                String edge = a.compareTo(b) < 0 ? a + "-" + b : b + "-" + a;
                if (!seen.contains(edge)) {
                    seen.add(edge);
                    ribs.append('M').append(xy(p[i])).append('L').append(xy(q));
                }
                if (!seen.contains(a)) {
                    seen.add(a);
                    dot(corners, cls, p[i], 5);
                }
            }
        }
    }

    /** the normal of a face, of length 1, away from the middle of the body: a face with z > 0 looks at us */
    private static double[] outward(double[][] p) {
        double[] normal = new double[3];         // Newell's method: right for any number of corners
        double[] middle = new double[3];
        for (int i = 0; i < p.length; i++) {
            double[] a = p[i];
            double[] b = p[(i + 1) % p.length];
            for (int k = 0; k < 3; k++) {
                int u = (k + 1) % 3;
                int v = (k + 2) % 3;
                normal[k] += (a[u] - b[u]) * (a[v] + b[v]);
                middle[k] += a[k] / p.length;
            }
        }
        double side = Math.signum(normal[0] * middle[0] + normal[1] * middle[1] + normal[2] * middle[2]);
        double length = Math.sqrt(square(normal[0]) + square(normal[1]) + square(normal[2]));
        return Arrays.stream(normal).map(v -> length == 0 ? 0 : v * side / length).toArray();
    }

    private static String outline(double[][] p) {
        StringBuilder d = new StringBuilder();
        for (int i = 0; i < p.length; i++) {
            d.append(i == 0 ? 'M' : 'L').append(xy(p[i]));
        }
        return d.append('Z').toString();
    }

    private static void dot(StringBuilder sb, String cls, double[] p, double r) {
        sb.append("<circle class=\"").append(cls).append("\" cx=\"").append(n(BOX / 2 + p[0])).append("\" cy=\"")
            .append(n(BOX / 2 - p[1])).append("\" r=\"").append(n(r)).append("\"/>\n");
    }

    private static void path(StringBuilder sb, String cls, String d) {
        if (!d.isEmpty()) {
            sb.append("<path class=\"").append(cls).append("\" d=\"").append(d).append("\"/>\n");
        }
    }

    private static String xy(double[] p) {
        return n(BOX / 2 + p[0]) + " " + n(BOX / 2 - p[1]);
    }

    /** from space to the picture: x to the right, y up, z towards us, all from the center of the picture */
    private record View(double[] center, double scale, double turn, double elevation) {

        double[] see(double[] p) {
            double x = (p[0] - center[0]) * scale;
            double y = (p[1] - center[1]) * scale;
            double z = (p[2] - center[2]) * scale;
            double away = x * Math.sin(turn) + y * Math.cos(turn);
            return new double[]{x * Math.cos(turn) - y * Math.sin(turn),
                z * Math.cos(elevation) + away * Math.sin(elevation),
                z * Math.sin(elevation) - away * Math.cos(elevation)};
        }
    }

    private static double square(double v) {
        return v * v;
    }

    /** a number with one decimal at most: 12.3, 12, -0.5 */
    private static String n(double v) {
        double r = Math.round(v * 10) / 10.0;
        return r == Math.rint(r) ? String.valueOf((long) r) : String.valueOf(r);
    }
}
