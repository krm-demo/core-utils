package org.krmdemo.core.plot;

import org.krmdemo.cu.CU;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.DoubleBinaryOperator;

/**
 * A surface {@code z = f(x, y)} in 3D, drawn as SVG with no fonts and no JavaScript: over a square (a cartesian grid)
 * or over a disc (rings and radii), shaded by a light, the grid lines on top with their hidden parts removed.
 *
 * {@snippet :
 * CuSurface bell = CuSurface.surface("e^(-(x^2 + y^2)/2)");
 * bell.svg();                          // the bell over the square [-3, 3]², a grid line every 5 of 40 cells
 * bell.disc(3.39).svg();               // over a disc of the same area: rings and radii
 * bell.spin();                         // an animated SVG: 24 frames of a full turn in 12 s, by CSS only
 * bell.png();                          // the still picture as PNG (SvgRaster)
 * }
 * In templates: {@code cu.surface('e^(-(x^2+y^2)/2)').disc(3.39).svg()}, or {@code cu.surfaceOf(data.bell)} for a
 * description in JSON (see {@link #surfaceOf(Map)}).
 * <p>
 * How it is drawn: the cells of the grid are painted from the farthest to the nearest (the painter's algorithm),
 * each shaded by the angle between its normal and the light (Lambert); the shade is one of {@value #LEVELS} levels,
 * the classes {@code .cu-s0 ... .cu-s11} of the {@code <style>} of the SVG, with a palette for the light and one for the dark
 * color scheme. The grid lines are cut where a depth buffer of the surface says that they are hidden.
 * <p>
 * The rotating SVG shows its frames one after another by CSS {@code @keyframes} (no SMIL, no script), so it turns in
 * an {@code <img>}, in a GitHub README and on any page; with {@code prefers-reduced-motion: reduce} it stands still.
 * A surface that is the same in every direction ({@code f} of {@code x^2 + y^2}) over a disc is drawn once: only its
 * radii turn.
 * <p>Source: {@cu.src} &middot; tests: {@cu.tested}</p>
 */
@CU
public final class CuSurface {

    /** the levels of shading, the classes {@code .cu-s0} (lit) to {@code .cu-s11} (in shadow) */
    public static final int LEVELS = 12;

    private enum Base { SQUARE, DISC }

    private final String source;
    private final DoubleBinaryOperator f;
    private Base base = Base.SQUARE;
    private double x0 = -3;
    private double x1 = 3;
    private double y0 = -3;
    private double y1 = 3;
    private int cells = 40;
    private int every = 5;
    private double radius = 3;
    private int rings = 7;
    private int radii = 8;
    private double azimuth = 35;
    private double elevation = 28;
    private double zScale = 3.2;
    private int width = 480;
    private int height = 400;
    private double pixels = Double.NaN;
    private String title;

    private CuSurface(String source) {
        this.source = source;
        this.f = MathExpr.parseXY(source);
    }

    /**
     * @param f a function of {@code x} and {@code y}, as people write it: {@code e^(-(x^2 + y^2)/2)}
     * @return the surface over the square [-3, 3]², seen from the azimuth 35° and the elevation 28°
     * @throws IllegalArgumentException when the function has a mistake (with its position)
     */
    public static CuSurface surface(String f) {
        return new CuSurface(f);
    }

    /**
     * A surface from a description, as a JSON file gives it:
     * <pre>
     * {"f": "e^(-(x^2+y^2)/2)", "base": "disc", "radius": 3.39, "polar": [7, 8],
     *  "x": [-3, 3], "y": [-3, 3], "grid": [40, 5], "view": [35, 28], "zScale": 3.2, "size": [480, 400], "scale": 55,
     *  "title": "z = e^{-(x^2+y^2)/2}"}
     * </pre>
     * Only {@code f} is needed.
     *
     * @param spec the description
     * @return the surface
     */
    public static CuSurface surfaceOf(Map<String, ?> spec) {
        if (spec == null || spec.get("f") == null) {
            throw new IllegalArgumentException("a surface needs \"f\", like {\"f\": \"e^(-(x^2+y^2)/2)\"}");
        }
        CuSurface s = surface(String.valueOf(spec.get("f")));
        if (spec.get("x") instanceof List<?> x && x.size() == 2) {
            double[] y = spec.get("y") instanceof List<?> l && l.size() == 2
                ? new double[]{num(l.get(0), "y[0]"), num(l.get(1), "y[1]")} : new double[]{s.y0, s.y1};
            s.rect(num(x.get(0), "x[0]"), num(x.get(1), "x[1]"), y[0], y[1]);
        }
        if (spec.get("grid") instanceof List<?> g && g.size() == 2) {
            s.grid((int) num(g.get(0), "grid[0]"), (int) num(g.get(1), "grid[1]"));
        }
        if ("disc".equals(spec.get("base")) || spec.get("radius") != null) {
            s.disc(spec.get("radius") == null ? s.radius : num(spec.get("radius"), "radius"));
        }
        if (spec.get("polar") instanceof List<?> p && p.size() == 2) {
            s.polar((int) num(p.get(0), "polar[0]"), (int) num(p.get(1), "polar[1]"));
        }
        if (spec.get("view") instanceof List<?> v && v.size() == 2) {
            s.view(num(v.get(0), "view[0]"), num(v.get(1), "view[1]"));
        }
        if (spec.get("zScale") != null) {
            s.zScale(num(spec.get("zScale"), "zScale"));
        }
        if (spec.get("size") instanceof List<?> z && z.size() == 2) {
            s.size((int) num(z.get(0), "size[0]"), (int) num(z.get(1), "size[1]"));
        }
        if (spec.get("scale") != null) {
            s.scale(num(spec.get("scale"), "scale"));
        }
        if (spec.get("title") != null) {
            s.title(String.valueOf(spec.get("title")));
        }
        return s;
    }

    private static double num(Object value, String what) {
        if (value instanceof Number n) {
            return n.doubleValue();
        }
        try {
            return Double.parseDouble(String.valueOf(value).strip());
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("\"" + what + "\" must be a number, not '" + value + "'");
        }
    }

    // ------------------------------------------------------------------------------------------- settings ---

    /**
     * @param min the lowest {@code x} and {@code y}
     * @param max the highest
     * @return this surface over the square [min, max]², with a cartesian grid
     */
    public CuSurface square(double min, double max) {
        return rect(min, max, min, max);
    }

    /**
     * @return this surface over the rectangle [xMin, xMax] × [yMin, yMax], with a cartesian grid
     */
    public CuSurface rect(double xMin, double xMax, double yMin, double yMax) {
        if (!(xMin < xMax) || !(yMin < yMax)) {
            throw new IllegalArgumentException("the rectangle [" + xMin + ", " + xMax + "] x [" + yMin + ", " + yMax
                + "] is empty");
        }
        base = Base.SQUARE;
        x0 = xMin;
        x1 = xMax;
        y0 = yMin;
        y1 = yMax;
        return this;
    }

    /**
     * @param cells the cells along each side (default 40)
     * @param every a grid line every this many cells (default 5)
     * @return this surface
     */
    public CuSurface grid(int cells, int every) {
        if (cells < 2 || cells > 200 || every < 1 || every > cells) {
            throw new IllegalArgumentException("grid(" + cells + ", " + every + "): from 2 to 200 cells, a line every"
                + " 1 to " + Math.max(cells, 1) + " cells");
        }
        this.cells = cells;
        this.every = every;
        return this;
    }

    /**
     * @param radius the radius of the disc, around the origin
     * @return this surface over the disc, with rings and radii
     */
    public CuSurface disc(double radius) {
        if (!(radius > 0)) {
            throw new IllegalArgumentException("the radius of the disc must be positive, not " + radius);
        }
        base = Base.DISC;
        this.radius = radius;
        return this;
    }

    /**
     * @param rings the rings drawn on a disc, the last one its edge (default 7)
     * @param radii the radii drawn from the center (default 8: four diameters)
     * @return this surface
     */
    public CuSurface polar(int rings, int radii) {
        if (rings < 1 || rings > 50 || radii < 0 || radii > 64) {
            throw new IllegalArgumentException("polar(" + rings + ", " + radii + "): 1 to 50 rings, 0 to 64 radii");
        }
        this.rings = rings;
        this.radii = radii;
        return this;
    }

    /**
     * @param azimuth   the turn around the vertical axis, in degrees (default 35)
     * @param elevation the height of the eye over the plane {@code z = 0}, in degrees (default 28)
     * @return this surface
     */
    public CuSurface view(double azimuth, double elevation) {
        if (!(elevation > 0 && elevation < 90)) {
            throw new IllegalArgumentException("the elevation must be between 0 and 90 degrees, not " + elevation);
        }
        this.azimuth = azimuth;
        this.elevation = elevation;
        return this;
    }

    /**
     * @param zScale how much taller {@code z} is drawn than {@code x} and {@code y} (default 3.2)
     * @return this surface
     */
    public CuSurface zScale(double zScale) {
        if (!(zScale > 0)) {
            throw new IllegalArgumentException("zScale must be positive, not " + zScale);
        }
        this.zScale = zScale;
        return this;
    }

    /**
     * @param width  the width of the picture in pixels (default 480)
     * @param height its height (default 400)
     * @return this surface
     */
    public CuSurface size(int width, int height) {
        if (width < 50 || height < 50 || width > 4000 || height > 4000) {
            throw new IllegalArgumentException("size(" + width + ", " + height + "): from 50 to 4000 pixels");
        }
        this.width = width;
        this.height = height;
        return this;
    }

    /**
     * @param pixels pixels per unit of {@code x} and {@code y}, the same for pictures to be compared (by default the
     *               surface fills the picture)
     * @return this surface
     */
    public CuSurface scale(double pixels) {
        if (!(pixels > 0)) {
            throw new IllegalArgumentException("the scale must be positive pixels per unit, not " + pixels);
        }
        this.pixels = pixels;
        return this;
    }

    /**
     * @param latex a title over the picture, in LaTeX
     * @return this surface
     */
    public CuSurface title(String latex) {
        this.title = latex == null || latex.isBlank() ? null : latex;
        return this;
    }

    /** @return the width of the picture in pixels */
    public int width() {
        return width;
    }

    /** @return the height of the picture in pixels */
    public int height() {
        return height;
    }

    @Override
    public String toString() {
        return "z = " + source;
    }

    // ------------------------------------------------------------------------------------------- outputs ---

    /**
     * @return the surface as a standalone SVG
     */
    public String svg() {
        Fit fit = fit(new double[]{azimuth});
        StringBuilder sb = open();
        sb.append("<style>").append(css()).append("</style>\n");
        sb.append(frame(fit, azimuth, Part.ALL));
        sb.append(titlePaths());
        return SvgScope.svgScope(sb.append("</svg>\n").toString());
    }

    /**
     * @return the surface as a PNG picture: {@link #svg()} drawn by {@link SvgRaster}, 2 pixels per unit
     */
    public byte[] png() {
        return SvgRaster.png(svg());
    }

    /**
     * @return a rotating SVG: 24 frames of a full turn in 12 seconds
     */
    public String spin() {
        return spin(24, 12);
    }

    /**
     * @param frames  the frames of one turn (from 4 to 120)
     * @param seconds how long one turn takes
     * @return a rotating SVG: each frame a {@code <g>}, shown in turn by CSS {@code @keyframes}
     */
    public String spin(int frames, double seconds) {
        StringBuilder sb = open();
        sb.append("<style>").append(css()).append(spinCss(frames, seconds)).append("</style>\n");
        sb.append(spinPaths(frames));
        sb.append(titlePaths());
        return SvgScope.svgScope(sb.append("</svg>\n").toString());
    }

    /**
     * @param x where the left of the picture goes
     * @param y where its top goes
     * @return the picture as a {@code <g>} for an SVG of your own, which has {@link #surfaceCss()} in its style
     */
    public String paths(double x, double y) {
        Fit fit = fit(new double[]{azimuth});
        return "<g transform=\"translate(" + n(x) + "," + n(y) + ")\">\n" + frame(fit, azimuth, Part.ALL) + titlePaths()
            + "</g>\n";
    }

    /**
     * @param x       where the left of the picture goes
     * @param y       where its top goes
     * @param frames  the frames of one turn
     * @return the rotating picture as a {@code <g>} for an SVG of your own, which has {@link #surfaceCss()} and
     *     {@link #surfaceSpinCss(int, double)} with the same frames in its style
     */
    public String spinPaths(double x, double y, int frames) {
        return "<g transform=\"translate(" + n(x) + "," + n(y) + ")\">\n" + spinPaths(frames) + titlePaths() + "</g>\n";
    }

    /**
     * @return the CSS of the shading and the grid lines, for the light and the dark color scheme; its names start
     *     with {@code cu-}. A picture of your own that may be inlined into a page: pass it through
     *     {@link SvgScope#svgScope(String)} ({@code cu.svgScope(...)}), which writes these rules under its id
     */
    public static String surfaceCss() {
        return css();
    }

    /**
     * @param frames  the frames of one turn
     * @param seconds how long one turn takes
     * @return the CSS that shows the frames {@code .cu-f0, .cu-f1, ...} in turn (and the first one only, when the reader
     *     asks for reduced motion)
     */
    public static String surfaceSpinCss(int frames, double seconds) {
        return spinCss(frames, seconds);
    }

    // ------------------------------------------------------------------------------------------- drawing ---

    /** for tests: where the point of the surface over (x, y) is on the still picture, and its depth */
    double[] pixel(double x, double y) {
        double[] q = new double[3];
        new View(azimuth, elevation, zScale, fit(new double[]{azimuth})).project(x, y, value(x, y), q);
        return q;
    }

    private enum Part { ALL, SURFACE, MOVING }

    /** the fewest samples of a grid line drawn as a visible piece */
    private static final int MIN_RUN = 4;

    private StringBuilder open() {
        StringBuilder sb = new StringBuilder(64 * 1024);
        sb.append("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"").append(width).append("\" height=\"")
            .append(height).append("\" viewBox=\"0 0 ").append(width).append(' ').append(height)
            .append("\" role=\"img\">\n<title>").append(escape(title == null ? toString() : title)).append("</title>\n");
        return sb;
    }

    private String titlePaths() {
        return title == null ? "" : "<g class=\"cu-ink\">" + LaTeX.of(title).size(18).paths(width / 2.0, 26, "middle")
            + "</g>\n";
    }

    private String spinPaths(int frames) {
        if (frames < 4 || frames > 120) {
            throw new IllegalArgumentException("spin: from 4 to 120 frames, not " + frames);
        }
        double[] angles = new double[frames];
        for (int i = 0; i < frames; i++) {
            angles[i] = azimuth + 360.0 * i / frames;
        }
        Fit fit = fit(angles);
        StringBuilder sb = new StringBuilder();
        boolean symmetric = base == Base.DISC && isRound();
        if (symmetric) {  // the same surface and rings in every frame: only the radii turn
            sb.append(frame(fit, azimuth, Part.SURFACE));
        }
        for (int i = 0; i < frames; i++) {
            sb.append("<g class=\"cu-f cu-f").append(i).append("\">\n")
                .append(frame(fit, angles[i], symmetric ? Part.MOVING : Part.ALL, spinCells())).append("</g>\n");
        }
        return sb.toString();
    }

    private static String spinCss(int frames, double seconds) {
        if (frames < 4 || frames > 120 || !(seconds > 0)) {
            throw new IllegalArgumentException("spin: from 4 to 120 frames and a positive time, not " + frames + ", "
                + seconds);
        }
        StringBuilder sb = new StringBuilder();
        // the first frame is seen where CSS animations are not (a PNG, a viewer without them)
        sb.append(".cu-f{opacity:0;animation:cu-spin ").append(n(seconds)).append("s step-end infinite}.cu-f0{opacity:1}")
            .append("@keyframes cu-spin{0%{opacity:1}").append(n2(100.0 / frames)).append("%{opacity:0}100%{opacity:0}}");
        for (int i = 1; i < frames; i++) {
            sb.append(".cu-f").append(i).append("{animation-delay:").append(n2(seconds * i / frames)).append("s}");
        }
        sb.append("@media (prefers-reduced-motion: reduce){.cu-f{animation:none}.cu-f0{opacity:1}}");
        return sb.toString();
    }

    /** whether f is the same in every direction, so that the surface over a disc looks the same from everywhere */
    private boolean isRound() {
        for (int i = 1; i <= 6; i++) {
            double r = radius * i / 6;
            double v = f.applyAsDouble(r, 0);
            for (int k = 1; k < 12; k++) {
                double t = 2 * Math.PI * k / 12 + 0.1;
                double w = f.applyAsDouble(r * Math.cos(t), r * Math.sin(t));
                if (Math.abs(w - v) > 1e-9 * Math.max(1, Math.abs(v))) {
                    return false;
                }
            }
        }
        return true;
    }

    /** the scale and the offset that fit the surface into the picture, for every azimuth given */
    private record Fit(double scale, double ox, double oy) {
    }

    private Fit fit(double[] angles) {
        double minX = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE;
        double minY = Double.MAX_VALUE;
        double maxY = -Double.MAX_VALUE;
        double[] q = new double[3];
        for (double az : angles) {
            View v = new View(az, elevation, zScale, new Fit(1, 0, 0));
            for (double[] p : outlinePoints()) {
                v.project(p[0], p[1], value(p[0], p[1]), q);
                minX = Math.min(minX, q[0]);
                maxX = Math.max(maxX, q[0]);
                minY = Math.min(minY, q[1]);
                maxY = Math.max(maxY, q[1]);
            }
        }
        double top = title == null ? 0 : 36;
        double margin = 12;
        double scale = Double.isNaN(pixels)
            ? Math.min((width - 2 * margin) / (maxX - minX), (height - top - 2 * margin) / (maxY - minY)) : pixels;
        double ox = (width - (maxX - minX) * scale) / 2 - minX * scale;
        double oy = top + (height - top - (maxY - minY) * scale) / 2 - minY * scale;
        return new Fit(scale, ox, oy);
    }

    /** points of the grid, enough to see how far the surface reaches */
    private List<double[]> outlinePoints() {
        List<double[]> points = new ArrayList<>();
        int n = 24;
        for (int i = 0; i <= n; i++) {
            for (int j = 0; j <= n; j++) {
                points.add(base == Base.SQUARE
                    ? new double[]{x0 + (x1 - x0) * i / n, y0 + (y1 - y0) * j / n}
                    : polarPoint(radius * i / n, 2 * Math.PI * j / n));
            }
        }
        return points;
    }

    private static double[] polarPoint(double r, double t) {
        return new double[]{r * Math.cos(t), r * Math.sin(t)};
    }

    /** f, with an infinity or NaN drawn as 0, so that one bad point does not spoil the picture */
    private double value(double x, double y) {
        double z = f.applyAsDouble(x, y);
        return Double.isFinite(z) ? z : 0;
    }

    /** the projection of one frame */
    private static final class View {
        final double c;
        final double s;
        final double sinEl;
        final double cosEl;
        final double zScale;
        final Fit fit;

        View(double azimuthDeg, double elevationDeg, double zScale, Fit fit) {
            double az = Math.toRadians(azimuthDeg);
            double el = Math.toRadians(elevationDeg);
            this.c = Math.cos(az);
            this.s = Math.sin(az);
            this.sinEl = Math.sin(el);
            this.cosEl = Math.cos(el);
            this.zScale = zScale;
            this.fit = fit;
        }

        /** {@code out}: the x and y on the picture, and the depth (larger is nearer) */
        void project(double x, double y, double z, double[] out) {
            double xr = c * x - s * y;
            double yr = s * x + c * y;
            out[0] = fit.ox() + fit.scale() * xr;
            out[1] = fit.oy() + fit.scale() * (yr * sinEl - zScale * z * cosEl);
            out[2] = yr * cosEl + zScale * z * sinEl;
        }
    }

    /** the light, fixed to the eye (so a turning surface is lit the same way in every frame) */
    private static final double[] LIGHT;

    static {
        double az = Math.toRadians(35);
        double lx = -0.5;
        double ly = 0.6;
        double[] l = {Math.cos(az) * lx - Math.sin(az) * ly, Math.sin(az) * lx + Math.cos(az) * ly, 0.75};
        double len = Math.sqrt(l[0] * l[0] + l[1] * l[1] + l[2] * l[2]);
        LIGHT = new double[]{l[0] / len, l[1] / len, l[2] / len};
    }

    /** the level of shading at a point, 0 (lit) to LEVELS - 1 */
    private int level(View v, double x, double y) {
        double h = 1e-4 * Math.max(1, Math.max(Math.abs(x1 - x0), radius));
        double fx = (value(x + h, y) - value(x - h, y)) / (2 * h);
        double fy = (value(x, y + h) - value(x, y - h)) / (2 * h);
        double nx = -zScale * fx;
        double ny = -zScale * fy;
        double nxr = v.c * nx - v.s * ny;   // the normal turned with the surface
        double nyr = v.s * nx + v.c * ny;
        double len = Math.sqrt(nxr * nxr + nyr * nyr + 1);
        double lambert = Math.max(0, (nxr * LIGHT[0] + nyr * LIGHT[1] + LIGHT[2]) / len);
        double dark = Math.pow(1 - lambert, 1.2);
        return (int) Math.max(0, Math.min(LEVELS - 1, Math.round(dark * (LEVELS - 1))));
    }

    /** a cell of the grid: its corners on the base */
    private record Cell(double[] xs, double[] ys) {
    }

    private List<Cell> cells(int cells) {
        List<Cell> list = new ArrayList<>();
        if (base == Base.SQUARE) {
            for (int i = 0; i < cells; i++) {
                for (int j = 0; j < cells; j++) {
                    double a = x0 + (x1 - x0) * i / cells;
                    double b = x0 + (x1 - x0) * (i + 1) / cells;
                    double c = y0 + (y1 - y0) * j / cells;
                    double d = y0 + (y1 - y0) * (j + 1) / cells;
                    list.add(new Cell(new double[]{a, b, b, a}, new double[]{c, c, d, d}));
                }
            }
        } else {
            int nr = rings * 2;
            int nt = Math.max(32, radii * 8);
            for (int i = 0; i < nr; i++) {
                double r0 = radius * i / nr;
                double r1 = radius * (i + 1) / nr;
                for (int j = 0; j < nt; j++) {
                    double t0 = 2 * Math.PI * j / nt;
                    double t1 = 2 * Math.PI * (j + 1) / nt;
                    list.add(new Cell(
                        new double[]{r0 * Math.cos(t0), r1 * Math.cos(t0), r1 * Math.cos(t1), r0 * Math.cos(t1)},
                        new double[]{r0 * Math.sin(t0), r1 * Math.sin(t0), r1 * Math.sin(t1), r0 * Math.sin(t1)}));
                }
            }
        }
        return list;
    }

    /** the lines of the grid on the base, each as points, and whether it moves when the surface turns */
    private record Line(double[] xs, double[] ys, boolean moving) {
    }

    private List<Line> lines() {
        List<Line> list = new ArrayList<>();
        if (base == Base.SQUARE) {
            int samples = Math.max(121, cells * 3 + 1);
            for (int i = 0; i <= cells; i += every) {
                double vx = x0 + (x1 - x0) * i / cells;
                double vy = y0 + (y1 - y0) * i / cells;
                double[] ax = new double[samples];
                double[] ay = new double[samples];
                double[] bx = new double[samples];
                double[] by = new double[samples];
                for (int k = 0; k < samples; k++) {
                    double t = (double) k / (samples - 1);
                    ax[k] = vx;
                    ay[k] = y0 + (y1 - y0) * t;
                    bx[k] = x0 + (x1 - x0) * t;
                    by[k] = vy;
                }
                list.add(new Line(ax, ay, true));
                list.add(new Line(bx, by, true));
            }
            if (cells % every != 0) {  // the far edges, when the lines do not end there
                for (double[] e : new double[][]{{x1, y0, x1, y1}, {x0, y1, x1, y1}}) {
                    list.add(segment(e[0], e[1], e[2], e[3], samples));
                }
            }
        } else {
            for (int i = 1; i <= rings; i++) {
                double r = radius * i / rings;
                int samples = 181;
                double[] xs = new double[samples];
                double[] ys = new double[samples];
                for (int k = 0; k < samples; k++) {
                    double t = 2 * Math.PI * k / (samples - 1);
                    xs[k] = r * Math.cos(t);
                    ys[k] = r * Math.sin(t);
                }
                list.add(new Line(xs, ys, false));
            }
            for (int j = 0; j < radii; j++) {
                double t = 2 * Math.PI * j / radii;
                list.add(segment(0, 0, radius * Math.cos(t), radius * Math.sin(t), 61));
            }
        }
        return list;
    }

    private static Line segment(double ax, double ay, double bx, double by, int samples) {
        double[] xs = new double[samples];
        double[] ys = new double[samples];
        for (int k = 0; k < samples; k++) {
            double t = (double) k / (samples - 1);
            xs[k] = ax + (bx - ax) * t;
            ys[k] = ay + (by - ay) * t;
        }
        return new Line(xs, ys, true);
    }

    /** one frame: the shaded cells from far to near, then the visible parts of the grid lines */
    private String frame(Fit fit, double az, Part part) {
        return frame(fit, az, part, cells);
    }

    /** the cells of a turning square: coarser, so that 24 frames stay small (the grid lines stay where they are) */
    private int spinCells() {
        return Math.min(cells, 20);
    }

    private String frame(Fit fit, double az, Part part, int paintCells) {
        View v = new View(az, elevation, zScale, fit);
        StringBuilder sb = new StringBuilder(32 * 1024);
        if (part != Part.MOVING) {
            record Painted(double depth, int level, double[] xy) {
            }
            List<Painted> painted = new ArrayList<>();
            double[] q = new double[3];
            for (Cell cell : cells(paintCells)) {
                double[] xy = new double[8];
                double depth = 0;
                for (int k = 0; k < 4; k++) {
                    v.project(cell.xs()[k], cell.ys()[k], value(cell.xs()[k], cell.ys()[k]), q);
                    xy[2 * k] = q[0];
                    xy[2 * k + 1] = q[1];
                    depth += q[2] / 4;
                }
                double cx = Arrays.stream(cell.xs()).average().orElse(0);
                double cy = Arrays.stream(cell.ys()).average().orElse(0);
                painted.add(new Painted(depth, level(v, cx, cy), xy));
            }
            painted.sort(Comparator.comparingDouble(Painted::depth));
            sb.append("<g class=\"cu-c\">");
            int current = -1;
            for (Painted p : painted) {   // neighbours in the order of painting with the same shade: one <path>
                if (p.level() != current) {
                    if (current >= 0) {
                        sb.append("\"/>");
                    }
                    sb.append("<path class=\"cu-s").append(p.level()).append("\" d=\"");
                    current = p.level();
                }
                double[] xy = p.xy();
                sb.append('M').append(n(xy[0])).append(' ').append(n(xy[1]));
                for (int k = 1; k < 4; k++) {
                    sb.append('L').append(n(xy[2 * k])).append(' ').append(n(xy[2 * k + 1]));
                }
                sb.append('Z');
            }
            if (current >= 0) {
                sb.append("\"/>");
            }
            sb.append("</g>\n");
        }
        List<Line> lines = lines().stream()
            .filter(line -> part == Part.ALL || line.moving() == (part == Part.MOVING)).toList();
        if (!lines.isEmpty()) {
            DepthBuffer zb = depthBuffer(v);
            StringBuilder d = new StringBuilder();
            double[] q = new double[3];
            for (Line line : lines) {
                // the visible runs of the line; a run of a few samples is the flicker of a line that grazes the
                // surface (the depths are nearly equal there), not a piece worth drawing
                List<double[]> run = new ArrayList<>();
                for (int k = 0; k <= line.xs().length; k++) {
                    boolean visible = false;
                    if (k < line.xs().length) {
                        double x = line.xs()[k];
                        double y = line.ys()[k];
                        v.project(x, y, value(x, y), q);
                        visible = zb.visible(q[0], q[1], q[2]);
                    }
                    if (visible) {
                        run.add(new double[]{q[0], q[1]});
                    } else {
                        if (run.size() >= MIN_RUN) {
                            d.append('M').append(n(run.getFirst()[0])).append(' ').append(n(run.getFirst()[1]));
                            for (double[] p : run.subList(1, run.size())) {
                                d.append('L').append(n(p[0])).append(' ').append(n(p[1]));
                            }
                        }
                        run.clear();
                    }
                }
            }
            if (!d.isEmpty()) {
                sb.append("<path class=\"cu-ln\" d=\"").append(d).append("\"/>\n");
            }
        }
        return sb.toString();
    }

    /** the nearest depth of the surface on a grid of half pixels, widened by 2 cells, like _bell3d of the site */
    private static final class DepthBuffer {
        static final int SC = 2;
        static final double EPSILON = 0.12;
        final int w;
        final int h;
        final double[] depth;

        DepthBuffer(int width, int height) {
            this.w = width * SC;
            this.h = height * SC;
            this.depth = new double[w * h];
            Arrays.fill(depth, -1e9);
        }

        void add(double x, double y, double d) {
            int i = (int) (x * SC);
            int j = (int) (y * SC);
            if (i >= 0 && j >= 0 && i < w && j < h && d > depth[j * w + i]) {
                depth[j * w + i] = d;
            }
        }

        void widen(int r) {
            double[] tmp = new double[depth.length];
            for (int j = 0; j < h; j++) {
                for (int i = 0; i < w; i++) {
                    double m = -1e9;
                    for (int k = Math.max(0, i - r); k <= Math.min(w - 1, i + r); k++) {
                        m = Math.max(m, depth[j * w + k]);
                    }
                    tmp[j * w + i] = m;
                }
            }
            for (int i = 0; i < w; i++) {
                for (int j = 0; j < h; j++) {
                    double m = -1e9;
                    for (int k = Math.max(0, j - r); k <= Math.min(h - 1, j + r); k++) {
                        m = Math.max(m, tmp[k * w + i]);
                    }
                    depth[j * w + i] = m;
                }
            }
        }

        boolean visible(double x, double y, double d) {
            int i = Math.max(0, Math.min(w - 1, (int) (x * SC)));
            int j = Math.max(0, Math.min(h - 1, (int) (y * SC)));
            return d >= depth[j * w + i] - EPSILON;
        }
    }

    private DepthBuffer depthBuffer(View v) {
        DepthBuffer zb = new DepthBuffer(width, height);
        double[] q = new double[3];
        if (base == Base.SQUARE) {
            int n = 360;
            for (int i = 0; i <= n; i++) {
                for (int j = 0; j <= n; j++) {
                    double x = x0 + (x1 - x0) * i / n;
                    double y = y0 + (y1 - y0) * j / n;
                    v.project(x, y, value(x, y), q);
                    zb.add(q[0], q[1], q[2]);
                }
            }
        } else {
            int nr = 220;
            int nt = 900;
            for (int i = 0; i <= nr; i++) {
                double r = radius * i / nr;
                for (int j = 0; j < nt; j++) {
                    double t = 2 * Math.PI * j / nt;
                    double x = r * Math.cos(t);
                    double y = r * Math.sin(t);
                    v.project(x, y, value(x, y), q);
                    zb.add(q[0], q[1], q[2]);
                }
            }
        }
        zb.widen(2);
        return zb;
    }

    // ------------------------------------------------------------------------------------------- style ---

    private static String css() {
        StringBuilder light = new StringBuilder();
        StringBuilder dark = new StringBuilder();
        for (int k = 0; k < LEVELS; k++) {
            double t = (double) k / (LEVELS - 1);
            String l = mix(0xffffff, 0x1456b8, 0.12 + 0.6 * t);
            String d = mix(0xa9c1e2, 0x0f2240, 0.08 + 0.85 * t);
            light.append(".cu-s").append(k).append("{fill:").append(l).append(";stroke:").append(l)
                .append(";stroke-width:.6;stroke-linejoin:round}");
            dark.append(".cu-s").append(k).append("{fill:").append(d).append(";stroke:").append(d).append('}');
        }
        light.append(".cu-ln{fill:none;stroke:#1d3a66;stroke-opacity:.85;stroke-width:1;stroke-linejoin:round;"
            + "stroke-linecap:round}.cu-ink{fill:#262626}");
        dark.append(".cu-ln{stroke:#0b1628}.cu-ink{fill:#e6e6e6}");
        return light + "@media (prefers-color-scheme: dark){" + dark + "}";
    }

    private static String mix(int a, int b, double t) {
        int r = (int) Math.round((a >> 16 & 0xff) * (1 - t) + (b >> 16 & 0xff) * t);
        int g = (int) Math.round((a >> 8 & 0xff) * (1 - t) + (b >> 8 & 0xff) * t);
        int bl = (int) Math.round((a & 0xff) * (1 - t) + (b & 0xff) * t);
        return String.format("#%02x%02x%02x", r, g, bl);
    }

    /** a number with one decimal at most: 12.3, 12, -0.5 */
    private static String n(double v) {
        long tenths = Math.round(v * 10);
        if (tenths % 10 == 0) {
            return Long.toString(tenths / 10);
        }
        return (tenths < 0 ? "-" : "") + Math.abs(tenths) / 10 + "." + Math.abs(tenths) % 10;
    }

    private static String n2(double v) {
        String s = String.format(Locale.ROOT, "%.3f", v);
        s = s.replaceAll("0+$", "");
        return s.endsWith(".") ? s.substring(0, s.length() - 1) : s;
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
