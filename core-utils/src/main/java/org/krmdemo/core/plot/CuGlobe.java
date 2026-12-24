package org.krmdemo.core.plot;

import org.krmdemo.cu.CU;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The Earth as a globe, drawn as SVG with no fonts and no JavaScript: the ocean, the land and the grid of parallels
 * and meridians, seen from far away (the orthographic projection). A picture for a background or an icon, not a map
 * to find a street on.
 *
 * {@snippet :
 * CuGlobe globe = CuGlobe.globe().center(25, 15);  // the latitude and the longitude in the middle
 * globe.svg();                                     // 480 x 480 pixels
 * globe.transparent(0.4).svg();                    // of glass: the far side shines through
 * globe.style("paper").grid(10).svg();             // an old map, a line every 10 degrees
 * globe.responsive().svg();                        // one file: fine coasts when big, an icon when small
 * }
 * In templates: {@code cu.globe().center(25, 15).responsive().svg()}, or {@code cu.globeOf(data.globe)} for a
 * description in JSON (see {@link #globeOf(Map)}).
 * <p>
 * How it is drawn: every coastline is cut where it goes behind the horizon, and the pieces are closed along the edge
 * of the globe; the circles of the grid are Bézier curves, so they are short and smooth at any size. The coasts are
 * simplified to what a picture of that size can show.
 * <p>
 * The land is the 1:110m land of <a href="https://www.naturalearthdata.com">Natural Earth</a> (public domain): no
 * countries and no borders.
 * <p>Source: {@cu.src} &middot; tests: {@cu.tested}</p>
 */
@CU
public final class CuGlobe {

    /** the names for {@link #style(String)}, the first one is the default */
    public static final List<String> STYLES = List.of("atlas", "paper", "ink");

    /** how much a globe shows, by the width it is shown at */
    private enum Level {
        ICON(0, 5, 26), MINI(96, 2.4, 7), FULL(200, 0.5, 1), DETAILED(600, 0.2, 0.4);

        /** the smallest width in pixels */
        final int minWidth;
        /** how far a simplified coast may be from the real one, for a globe 480 units wide */
        final double tolerance;
        /** the smallest island drawn: the side of a square of its area, for a globe 480 units wide */
        final double island;

        Level(int minWidth, double tolerance, double island) {
            this.minWidth = minWidth;
            this.tolerance = tolerance;
            this.island = island;
        }

        static Level of(double width) {
            Level level = ICON;
            for (Level l : values()) {
                if (width >= l.minWidth) {
                    level = l;
                }
            }
            return level;
        }
    }

    /** the coordinates of the picture: scaled by the viewBox to {@link #size(int)} */
    private static final double BOX = 480;
    private static final double RADIUS = 234;

    private double latitude = 25;
    private double longitude = 15;
    private int grid = 15;
    private double transparency;
    private String style = STYLES.getFirst();
    private int size = 480;
    private boolean responsive;

    private CuGlobe() {
    }

    /**
     * @return a globe with Europe and Africa in front, 480 pixels wide, a grid line every 15 degrees
     */
    public static CuGlobe globe() {
        return new CuGlobe();
    }

    /**
     * A globe from a description, as a JSON file gives it; every key may be left out:
     * <pre>
     * {"center": [25, 15], "grid": 15, "transparent": 0.4, "style": "paper", "size": 480, "responsive": true}
     * </pre>
     *
     * @param spec the description
     * @return the globe
     */
    public static CuGlobe globeOf(Map<String, ?> spec) {
        CuGlobe globe = globe();
        for (Map.Entry<String, ?> e : spec.entrySet()) {
            Object value = e.getValue();
            switch (e.getKey()) {
                case "center" -> {
                    if (!(value instanceof List<?> c) || c.size() != 2) {
                        throw new IllegalArgumentException("\"center\" must be [latitude, longitude], not " + value);
                    }
                    globe.center(num(c.get(0), "center[0]"), num(c.get(1), "center[1]"));
                }
                case "grid" -> globe.grid((int) num(value, "grid"));
                case "transparent" -> globe.transparent(num(value, "transparent"));
                case "style" -> globe.style(String.valueOf(value));
                case "size" -> globe.size((int) num(value, "size"));
                case "responsive" -> globe.responsive = Boolean.parseBoolean(String.valueOf(value));
                default -> throw new IllegalArgumentException("unknown key \"" + e.getKey() + "\" of a globe: "
                    + "center, grid, transparent, style, size, responsive");
            }
        }
        return globe;
    }

    private static double num(Object value, String what) {
        if (value instanceof Number n) {
            return n.doubleValue();
        }
        throw new IllegalArgumentException("\"" + what + "\" must be a number, not '" + value + "'");
    }

    // ------------------------------------------------------------------------------------------- settings ---

    /**
     * @param latitude  the latitude in the middle of the picture, from -90 (south) to 90 (north)
     * @param longitude the longitude in the middle, from -180 (west) to 180 (east)
     * @return this globe
     */
    public CuGlobe center(double latitude, double longitude) {
        if (!(Math.abs(latitude) <= 90) || !(Math.abs(longitude) <= 180)) {
            throw new IllegalArgumentException("center(" + latitude + ", " + longitude
                + "): the latitude is from -90 to 90, the longitude from -180 to 180");
        }
        this.latitude = latitude;
        this.longitude = longitude;
        return this;
    }

    /**
     * @param degrees a parallel and a meridian every this many degrees, a divisor of 90; 0 for no grid (default 15)
     * @return this globe
     */
    public CuGlobe grid(int degrees) {
        if (degrees != 0 && (degrees < 5 || degrees > 90 || 90 % degrees != 0)) {
            throw new IllegalArgumentException("grid(" + degrees + "): a divisor of 90 from 5 to 90, or 0 for no grid");
        }
        this.grid = degrees;
        return this;
    }

    /**
     * @param transparency from 0 (solid, the default) to 1 (the ocean is not painted at all): the far side of the globe
     *                     shines through, and so does what is behind the picture
     * @return this globe
     */
    public CuGlobe transparent(double transparency) {
        if (!(transparency >= 0 && transparency <= 1)) {
            throw new IllegalArgumentException("transparent(" + transparency + "): from 0 to 1");
        }
        this.transparency = transparency;
        return this;
    }

    /**
     * @param style one of {@link #STYLES}: {@code atlas} (blue ocean, green land), {@code paper} (an old map),
     *              {@code ink} (one color on white, for a background)
     * @return this globe
     */
    public CuGlobe style(String style) {
        if (!STYLES.contains(style)) {
            throw new IllegalArgumentException("unknown style \"" + style + "\" of a globe: " + String.join(", ", STYLES));
        }
        this.style = style;
        return this;
    }

    /**
     * @param pixels the width and the height of the picture (default 480); a small one shows less
     * @return this globe
     */
    public CuGlobe size(int pixels) {
        if (pixels < 16 || pixels > 4000) {
            throw new IllegalArgumentException("size(" + pixels + "): from 16 to 4000 pixels");
        }
        this.size = pixels;
        return this;
    }

    /**
     * One file for every size. The picture shows as much as the width it is shown at allows: from 600 pixels the finest
     * coasts and faint lines between those of the grid; from 200 pixels the grid; from 96 pixels the land only; below that an
     * icon, the continents in a few strokes. Without this call a picture has only the level of its {@link #size(int)}.
     * <p>
     * As with {@link CuPlot#responsive()}, an {@code <img>} measures itself, and an {@code <svg>} inside a page
     * measures the window.
     *
     * @return this globe
     */
    public CuGlobe responsive() {
        this.responsive = true;
        return this;
    }

    // ------------------------------------------------------------------------------------------- outputs ---

    /**
     * @return the globe as a standalone SVG, nothing painted around it
     */
    public String svg() {
        List<Level> levels = responsive ? List.of(Level.values()) : List.of(Level.of(size));
        StringBuilder sb = new StringBuilder(64 * 1024);
        sb.append("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"").append(size).append("\" height=\"").append(size)
            .append("\" viewBox=\"0 0 480 480\" role=\"img\">\n<title>").append(this).append("</title>\n<style>")
            .append(css()).append("</style>\n");
        for (Level level : levels) {
            sb.append("<g class=\"level ").append(name(level)).append("\">\n").append(picture(level)).append("</g>\n");
        }
        return SvgScope.svgScope(sb.append("</svg>\n").toString());
    }

    /**
     * @return the globe as a PNG picture: {@link #svg()} drawn by {@link SvgRaster}, 2 pixels per unit
     */
    public byte[] png() {
        return SvgRaster.png(svg());
    }

    @Override
    public String toString() {
        return "The Earth from above " + degrees(latitude, "N", "S") + ", " + degrees(longitude, "E", "W");
    }

    private static String degrees(double value, String plus, String minus) {
        return n(Math.abs(value)) + "°" + (value == 0 ? "" : value > 0 ? plus : minus);
    }

    private static String name(Level level) {
        return level.name().toLowerCase(Locale.ROOT);
    }

    // ------------------------------------------------------------------------------------------- drawing ---

    /** for tests: where a place is on the picture, and how near it is (negative: on the far side) */
    double[] pixel(double lat, double lon) {
        double r = Math.cos(Math.toRadians(lat));
        double[] p = turn(r * Math.sin(Math.toRadians(lon)), Math.sin(Math.toRadians(lat)), r * Math.cos(Math.toRadians(lon)));
        return new double[]{(BOX / 2 + RADIUS * p[0]) * size / BOX, (BOX / 2 - RADIUS * p[1]) * size / BOX, p[2]};
    }

    private String css() {
        String[] c = switch (style) {   // ocean, land, coast, grid, edge
            case "paper" -> new String[]{"#f7f0df", "#dcc196", "#8a6a3b", "#8a6a3b", "#8a6a3b"};
            case "ink" -> new String[]{"#fff", "#5b7fb5", "#2f558f", "#2f558f", "#2f558f"};
            default -> new String[]{"#cbe3f6", "#a5cc95", "#5d8f55", "#3f739f", "#3f739f"};
        };
        StringBuilder sb = new StringBuilder();
        sb.append(".sea{fill:").append(c[0]).append(";fill-opacity:").append(n2(1 - transparency)).append('}')
            .append(".land{fill:").append(c[1]).append(";fill-rule:evenodd;fill-opacity:").append(n2(1 - transparency / 2))
            .append(";stroke:").append(c[2]).append(";stroke-width:.8;stroke-linejoin:round}")
            .append(".far{stroke:none;fill-opacity:.75}")
            .append(".grid{fill:none;stroke:").append(c[3]).append(";stroke-opacity:.4;stroke-width:.7}")
            .append(".back{stroke-opacity:.25}")
            .append(".shade{fill:").append(c[4]).append(";fill-opacity:.07}")
            .append(".edge{fill:none;stroke:").append(c[4]).append(";stroke-width:1.2}")
            .append(".land,.grid,.edge{vector-effect:non-scaling-stroke}")
            .append(".bare{stroke:none}.fine{stroke-opacity:.2}");
        if (responsive) {
            sb.append(".level{display:none}.").append(name(Level.of(size))).append("{display:inline}");
            for (Level level : Level.values()) {   // from narrow to wide: the last rule that matches wins
                sb.append("@media (min-width:").append(level.minWidth).append("px){.level{display:none}.")
                    .append(name(level)).append("{display:inline}}");
            }
        }
        return sb.toString();
    }

    private String picture(Level level) {
        boolean lines = grid > 0 && level.compareTo(Level.FULL) >= 0;
        boolean far = transparency > 0 && level != Level.ICON;
        StringBuilder sb = new StringBuilder();
        if (far) {
            path(sb, "land far", land(level, true));
            if (lines) {
                path(sb, "grid back", gridLines(grid, true));
            }
        }
        String circle = "<circle class=\"%s\" cx=\"240\" cy=\"240\" r=\"" + n(RADIUS) + "\"/>\n";
        sb.append(circle.formatted("sea"));
        path(sb, level == Level.ICON ? "land bare" : "land", land(level, false));
        if (lines) {
            int fine = grid % 3 == 0 ? grid / 3 : grid / 2;
            if (level == Level.DETAILED && fine >= 5) {
                path(sb, "grid fine", gridLines(fine, false));
            }
            path(sb, "grid", gridLines(grid, false));
        }
        for (double shift : level == Level.ICON ? new double[]{0.3} : new double[]{0.12, 0.26, 0.42}) {
            path(sb, "shade", crescent(shift));
        }
        return sb.append(circle.formatted("edge")).toString();
    }

    private static void path(StringBuilder sb, String cls, String d) {
        if (!d.isEmpty()) {
            sb.append("<path class=\"").append(cls).append("\" d=\"").append(d).append("\"/>\n");
        }
    }

    /** the shadow on the side away from the light, which comes from the upper left */
    private static String crescent(double shift) {
        double light = Math.toRadians(135);
        double phi = Math.acos(shift / 2);
        double[] none = {0, 0, 0};
        double[] a = {1, 0, 0};
        double[] b = {0, 1, 0};
        double[] moved = {shift * Math.cos(light), shift * Math.sin(light), 0};
        StringBuilder sb = new StringBuilder();
        arc(sb, none, a, b, light + phi, light + 2 * Math.PI - phi, true);
        arc(sb, moved, a, b, light + Math.PI + phi, light + Math.PI - phi, false);
        return sb.append('Z').toString();
    }

    // --------------------------------------------------------------------------------------------- the grid ---

    private String gridLines(int step, boolean far) {
        StringBuilder sb = new StringBuilder();
        for (int lat = -90 + step; lat < 90; lat += step) {
            double r = Math.cos(Math.toRadians(lat));
            double h = Math.sin(Math.toRadians(lat));
            circle(sb, turn(0, h, 0), turn(r, 0, 0), turn(0, 0, r), 0, 2 * Math.PI, far);
        }
        double end = Math.toRadians(90 - step);   // all the meridians meet at the poles: most of them stop before
        for (int lon = 0; lon < 360; lon += step) {
            double t = Math.toRadians(lon);
            double to = lon % 90 == 0 ? Math.PI / 2 : end;
            circle(sb, new double[3], turn(Math.sin(t), 0, Math.cos(t)), turn(0, 1, 0), -to, to, far);
        }
        return sb.toString();
    }

    /** the part of the circle {@code c + a cos t + b sin t}, t from {@code from} to {@code to}, on one side of the horizon */
    private static void circle(StringBuilder sb, double[] c, double[] a, double[] b, double from, double to, boolean far) {
        double sign = far ? -1 : 1;
        double amplitude = Math.hypot(a[2], b[2]);
        double level = -sign * c[2];
        if (amplitude < 1e-9 || Math.abs(level) >= amplitude) {   // it does not cross the horizon
            if (level <= 0) {
                arc(sb, c, a, b, from, to, true);
            }
            return;
        }
        double middle = Math.atan2(sign * b[2], sign * a[2]);
        double half = Math.acos(level / amplitude);
        for (int k = -1; k <= 1; k++) {
            double t0 = Math.max(from, middle - half + 2 * Math.PI * k);
            double t1 = Math.min(to, middle + half + 2 * Math.PI * k);
            if (t1 - t0 > 1e-6) {
                arc(sb, c, a, b, t0, t1, true);
            }
        }
    }

    /** an arc in space as cubic Bézier curves; their control points are projected like any other point */
    private static void arc(StringBuilder sb, double[] c, double[] a, double[] b, double from, double to, boolean move) {
        int n = Math.max(1, (int) Math.ceil(Math.abs(to - from) / (Math.PI / 4) - 1e-9));
        double dt = (to - from) / n;
        double k = 4.0 / 3 * Math.tan(dt / 4);
        if (move) {
            sb.append('M');
            point(sb, c, a, b, from, 0);
        }
        for (int i = 0; i < n; i++) {
            double t = from + i * dt;
            sb.append('C');
            point(sb, c, a, b, t, k);
            sb.append(' ');
            point(sb, c, a, b, t + dt, -k);
            sb.append(' ');
            point(sb, c, a, b, t + dt, 0);
        }
    }

    /** the point of the circle at t, moved by {@code k} along the tangent */
    private static void point(StringBuilder sb, double[] c, double[] a, double[] b, double t, double k) {
        double p = Math.cos(t) - k * Math.sin(t);
        double q = Math.sin(t) + k * Math.cos(t);
        xy(sb, c[0] + a[0] * p + b[0] * q, c[1] + a[1] * p + b[1] * q);
    }

    private static void xy(StringBuilder sb, double x, double y) {
        sb.append(n(BOX / 2 + RADIUS * x)).append(' ').append(n(BOX / 2 - RADIUS * y));
    }

    /** a point of the globe (x to 90° E, y to the north pole, z to 0° N 0° E), turned so that the center looks at us */
    private double[] turn(double x, double y, double z) {
        double lon = Math.toRadians(longitude);
        double lat = Math.toRadians(latitude);
        double x1 = x * Math.cos(lon) - z * Math.sin(lon);
        double z1 = x * Math.sin(lon) + z * Math.cos(lon);
        return new double[]{x1, y * Math.cos(lat) - z1 * Math.sin(lat), y * Math.sin(lat) + z1 * Math.cos(lat)};
    }

    // --------------------------------------------------------------------------------------------- the land ---

    /** a piece of a coast on one side of the horizon, from the edge of the globe to its edge */
    private record Piece(List<double[]> points, double start, double end) {
    }

    /**
     * The land on one side of the horizon. The coasts have the land on their right; so where one goes behind the horizon,
     * the land goes on clockwise along the edge of the globe, up to the next coast that comes out from behind it.
     */
    private String land(Level level, boolean far) {
        StringBuilder sb = new StringBuilder();
        List<Piece> pieces = new ArrayList<>();
        for (double[] ring : Land.RINGS) {
            int n = ring.length / 3;
            double[][] p = new double[n][];
            int hidden = -1;
            for (int i = 0; i < n; i++) {
                int k = far ? n - 1 - i : i;   // seen from inside, a coast runs the other way round
                p[i] = turn(ring[3 * k], ring[3 * k + 1], ring[3 * k + 2]);
                if (far) {
                    p[i][2] = -p[i][2];
                }
                if (p[i][2] < 0) {
                    hidden = i;
                }
            }
            if (hidden < 0) {
                closed(sb, List.of(p), level);
                continue;
            }
            List<double[]> run = null;
            for (int i = 1; i <= n; i++) {
                double[] a = p[(hidden + i - 1) % n];
                double[] b = p[(hidden + i) % n];
                if (a[2] < 0 && b[2] >= 0) {
                    run = new ArrayList<>(List.of(horizon(a, b)));
                }
                if (b[2] >= 0) {
                    run.add(b);
                } else if (a[2] >= 0) {
                    run.add(horizon(a, b));
                    pieces.add(new Piece(run, angle(run.getFirst()), angle(run.getLast())));
                }
            }
        }
        while (!pieces.isEmpty()) {
            Piece first = pieces.removeFirst();
            StringBuilder d = new StringBuilder("M");
            List<double[]> outline = new ArrayList<>();
            Piece piece = first;
            while (true) {
                List<double[]> line = simplify(piece.points(), level.tolerance / RADIUS);
                for (int i = 0; i < line.size(); i++) {
                    if (piece == first && i == 0) {
                        xy(d, line.get(i)[0], line.get(i)[1]);
                    } else if (i > 0) {
                        xy(d.append('L'), line.get(i)[0], line.get(i)[1]);
                    }
                }
                outline.addAll(piece.points());
                double end = piece.end();
                Piece next = pieces.stream().min(Comparator.comparingDouble(q -> clockwise(end, q.start()))).orElse(first);
                if (clockwise(end, first.start()) <= clockwise(end, next.start())) {
                    next = first;
                }
                double turn = clockwise(end, next.start());
                arc(d, new double[3], new double[]{1, 0, 0}, new double[]{0, 1, 0}, end, end - turn, false);
                for (int i = 1; i < 16; i++) {
                    double t = end - turn * i / 16;
                    outline.add(new double[]{Math.cos(t), Math.sin(t)});
                }
                if (next == first) {
                    break;
                }
                pieces.remove(next);
                piece = next;
            }
            if (bigEnough(outline, level)) {
                sb.append(d).append('Z');
            }
        }
        return sb.toString();
    }

    private static double clockwise(double from, double to) {
        double t = (from - to) % (2 * Math.PI);
        return t < 0 ? t + 2 * Math.PI : t;
    }

    private static double angle(double[] p) {
        return Math.atan2(p[1], p[0]);
    }

    /** where the way from a to b crosses the horizon */
    private static double[] horizon(double[] a, double[] b) {
        double t = a[2] / (a[2] - b[2]);
        double x = a[0] + t * (b[0] - a[0]);
        double y = a[1] + t * (b[1] - a[1]);
        double r = Math.hypot(x, y);
        return new double[]{x / r, y / r, 0};
    }

    /** a coast that is seen as a whole */
    private static void closed(StringBuilder sb, List<double[]> ring, Level level) {
        if (!bigEnough(ring, level)) {
            return;
        }
        int far = 0;   // two halves, from the first point to the one farthest from it and back
        for (int i = 1; i < ring.size(); i++) {
            if (distance(ring.get(i), ring.get(0)) > distance(ring.get(far), ring.get(0))) {
                far = i;
            }
        }
        List<double[]> back = new ArrayList<>(ring.subList(far, ring.size()));
        back.add(ring.get(0));
        List<double[]> points = new ArrayList<>(simplify(ring.subList(0, far + 1), level.tolerance / RADIUS));
        List<double[]> rest = simplify(back, level.tolerance / RADIUS);
        points.addAll(rest.subList(1, rest.size() - 1));
        if (points.size() < 3) {
            return;
        }
        for (int i = 0; i < points.size(); i++) {
            xy(sb.append(i == 0 ? 'M' : 'L'), points.get(i)[0], points.get(i)[1]);
        }
        sb.append('Z');
    }

    private static boolean bigEnough(List<double[]> ring, Level level) {
        double area = 0;
        for (int i = 0; i < ring.size(); i++) {
            double[] a = ring.get(i);
            double[] b = ring.get((i + 1) % ring.size());
            area += (a[0] * b[1] - b[0] * a[1]) / 2;
        }
        return Math.sqrt(Math.abs(area)) * RADIUS >= level.island;
    }

    private static double distance(double[] a, double[] b) {
        return Math.hypot(a[0] - b[0], a[1] - b[1]);
    }

    /** Douglas and Peucker: only the points without which the line would move by more than the tolerance */
    private static List<double[]> simplify(List<double[]> line, double tolerance) {
        double[] a = line.getFirst();
        double[] b = line.getLast();
        double length = distance(a, b);
        double most = 0;
        int at = 0;
        for (int i = 1; i < line.size() - 1; i++) {
            double[] p = line.get(i);
            double away = length < 1e-9 ? distance(p, a)
                : Math.abs((b[0] - a[0]) * (p[1] - a[1]) - (b[1] - a[1]) * (p[0] - a[0])) / length;
            if (away > most) {
                most = away;
                at = i;
            }
        }
        if (most <= tolerance) {
            return List.of(a, b);
        }
        List<double[]> result = new ArrayList<>(simplify(line.subList(0, at + 1), tolerance));
        result.removeLast();
        result.addAll(simplify(line.subList(at, line.size()), tolerance));
        return result;
    }

    /** the coasts, read once: a line for each, the steps of longitude and latitude in 1/100 of a degree */
    private static final class Land {

        static final String FILE = "globe/land-110m.txt";
        static final List<double[]> RINGS = read();

        private static List<double[]> read() {
            try (InputStream in = CuGlobe.class.getResourceAsStream(FILE)) {
                if (in == null) {
                    throw new IllegalStateException(FILE + " is not on the class path");
                }
                return new String(in.readAllBytes(), StandardCharsets.US_ASCII).lines().map(Land::ring).toList();
            } catch (IOException ex) {
                throw new UncheckedIOException(ex);
            }
        }

        /** the points on the sphere of radius 1: x to 90° E, y to the north pole, z to 0° N 0° E */
        private static double[] ring(String line) {
            String[] steps = line.strip().split(" ");
            double[] xyz = new double[steps.length / 2 * 3];
            int lon = 0;
            int lat = 0;
            for (int i = 0; i < steps.length / 2; i++) {
                lon += Integer.parseInt(steps[2 * i]);
                lat += Integer.parseInt(steps[2 * i + 1]);
                double l = Math.toRadians(lon / 100.0);
                double f = Math.toRadians(lat / 100.0);
                xyz[3 * i] = Math.cos(f) * Math.sin(l);
                xyz[3 * i + 1] = Math.sin(f);
                xyz[3 * i + 2] = Math.cos(f) * Math.cos(l);
            }
            return xyz;
        }
    }

    /** a number with one decimal at most: 12.3, 12, -0.5 */
    private static String n(double v) {
        return shortest(Math.round(v * 10) / 10.0);
    }

    private static String n2(double v) {
        return shortest(Math.round(v * 100) / 100.0);
    }

    private static String shortest(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v);
    }
}
