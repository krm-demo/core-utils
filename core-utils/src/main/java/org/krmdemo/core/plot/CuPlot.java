package org.krmdemo.core.plot;

import org.krmdemo.cu.CU;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.DoubleUnaryOperator;

/**
 * Simple math plots as SVG, with the look of matplotlib's defaults, from Java or from a th-tool template:
 * {@snippet :
 * String svg = CuPlot.plot()
 *     .title("y = x^2 - 2x - 3")
 *     .function("x^2 - 2x - 3")
 *     .markIntercepts().markExtrema()
 *     .svg();
 * }
 * In a template: {@code [(${ cu.plot().function('x^2 - 2x - 3').markIntercepts().svg() })]}.
 * <ul>
 *     <li>functions as text ({@link MathExpr}), data points from JSON ({@code [[x, y], ...]} or
 *         {@code [{"x": .., "y": ..}, ...]}), single marks with labels;</li>
 *     <li>intercepts with the axes and extrema are found and labelled, like {@code (−1, 0)};</li>
 *     <li>labels and titles take LaTeX math ({@link LaTeXSvg}): {@code y = x^2 - 2x - 3}, {@code \alpha_1};</li>
 *     <li>ranges, ticks and the legend corner are chosen automatically, and can be set;</li>
 *     <li>axes through the origin when it is visible (like a math textbook), a box otherwise;</li>
 *     <li>{@link #theme(String) theme} {@code auto} (default) follows the light or dark mode of the viewer,
 *         GitHub included; {@code light} and {@code dark} fix it;</li>
 *     <li>{@link #responsive()}: one file, five levels of detail (a finer grid when big), chosen by the size the picture is shown at, down
 *         to an icon;</li>
 *     <li>{@link #crosshair(String...)}: a coordinate cross under the mouse pointer, with the values on the axes,
 *         on the curves and where the curves are crossed.</li>
 * </ul>
 * <p>See them drawn: <a href="https://krm-demo.github.io/core-utils/main/gallery/index.html#five-steps">a plot in five
 * steps</a> (from one command line to the cross), the <a href="https://krm-demo.github.io/core-utils/main/gallery/">gallery</a>
 * and the <a href="https://krm-demo.github.io/core-utils/main/th-tool/tests/#demo">demo tests</a> (each picture next to the
 * code that made it). The plot of the example above, with {@link #responsive()}:
 * {@cu.img examples/th-tool/gallery/rendered/steps/parabola-responsive.svg the parabola y = x^2 - 2x - 3, responsive}</p>
 * <p>Source: {@cu.src} &middot; tests: {@cu.tested}</p>
 */
@CU
public final class CuPlot {

    /** matplotlib's default color cycle ("tab10") */
    static final List<String> COLORS = List.of("#1f77b4", "#ff7f0e", "#2ca02c", "#d62728", "#9467bd",
        "#8c564b", "#e377c2", "#7f7f7f", "#bcbd22", "#17becf");


    private final int width;
    private final int height;
    private String title;
    private String xLabel = "x";
    private String yLabel = "y";
    private Double xMin, xMax, yMin, yMax;
    private boolean grid = true;
    private String theme = "auto";
    private boolean markIntercepts;
    private boolean markExtrema;
    private boolean responsive;
    private Set<String> crosshair;
    private final List<Series> series = new ArrayList<>();
    private final List<Mark> marks = new ArrayList<>();

    private record Series(String label, MathExpr f, List<double[]> points, boolean line, String color, boolean dashed) {
        Series with(String newColor, boolean newDashed) {
            return new Series(label, f, points, line, newColor, newDashed);
        }
    }

    private record Mark(double x, double y, String label, String color, int anchor) {
        // anchor: 0 above-right, 1 below-left, 2 below-right, 3 below, 4 above
    }

    private CuPlot(int width, int height) {
        this.width = width;
        this.height = height;
    }

    /**
     * @return a plot of 640 x 480 pixels (matplotlib's default figure size)
     */
    public static CuPlot plot() {
        return new CuPlot(640, 480);
    }

    /**
     * @param width  the width in pixels
     * @param height the height in pixels
     * @return an empty plot of that size
     */
    public static CuPlot plot(int width, int height) {
        return new CuPlot(width, height);
    }

    /**
     * @param latex the title, LaTeX math allowed: {@code y = x^2 - 2x - 3}
     * @return this plot
     */
    public CuPlot title(String latex) {
        this.title = latex;
        return this;
    }

    /**
     * @param xLatex the label of the horizontal axis (default {@code x})
     * @param yLatex the label of the vertical axis (default {@code y})
     * @return this plot
     */
    public CuPlot labels(String xLatex, String yLatex) {
        this.xLabel = xLatex;
        this.yLabel = yLatex;
        return this;
    }

    /**
     * @param min the left end of the horizontal axis
     * @param max the right end
     * @return this plot
     */
    public CuPlot x(double min, double max) {
        this.xMin = Math.min(min, max);
        this.xMax = Math.max(min, max);
        return this;
    }

    /**
     * @param min the bottom of the vertical axis
     * @param max the top
     * @return this plot
     */
    public CuPlot y(double min, double max) {
        this.yMin = Math.min(min, max);
        this.yMax = Math.max(min, max);
        return this;
    }

    /**
     * @param on whether to draw the grid (default: on)
     * @return this plot
     */
    public CuPlot grid(boolean on) {
        this.grid = on;
        return this;
    }

    /**
     * The picture shows as much as its size allows, by how much it is scaled, since its text scales with it:
     * from 5/4 of its width (800 pixels for 640 x 480) with a grid and ticks at half the step;
     * in full from 3/4 of its width (480 pixels); without the numbers of the ticks, the names of the
     * axes, the labels of the marks and the legend below that; with only the axes, the curves and the marks below
     * half of its width (320 pixels); and as an icon (thick curves on a tile) below 120 pixels (for 640 x 480).
     * Lines keep their width on the screen however the picture is scaled.
     * <p>
     * The sizes are those of the picture itself when it is shown as an image: {@code <img>}, Markdown
     * {@code ![](plot.svg)} on GitHub, an output of a Jupyter cell. A picture pasted into an HTML page as
     * {@code <svg>} measures the window instead. The five levels in a frame to resize:
     * <a href="https://krm-demo.github.io/core-utils/main/gallery/index.html#responsive">a plot in five steps</a>, step 3.
     *
     * @return this plot
     */
    public CuPlot responsive() {
        this.responsive = true;
        return this;
    }

    /** The parts of {@link #crosshair(String...)}, in the order they are drawn. */
    public static final List<String> CROSSHAIR_PARTS = List.of("axes", "edges", "curves", "crossings");

    /**
     * A coordinate cross under the mouse pointer, with every part of {@link #CROSSHAIR_PARTS}.
     *
     * @return this plot
     * @see #crosshair(String...)
     */
    public CuPlot crosshair() {
        return crosshair(CROSSHAIR_PARTS.toArray(String[]::new));
    }

    /**
     * A coordinate cross under the mouse pointer: two dashed lines through the pointer, and the parts asked for:
     * <ul>
     *     <li>{@code axes}: where the lines cross the axes, with {@code x = …} and {@code y = …};</li>
     *     <li>{@code edges}: the same values at the bottom and the left edge of the plot area, for when an axis is far
     *         from the pointer or outside the area;</li>
     *     <li>{@code curves}: the point of every function at the {@code x} of the pointer, with its value, in the color
     *         of its curve (values close to each other are pushed apart);</li>
     *     <li>{@code crossings}: the points where the horizontal line meets the curves, with their {@code x}: the
     *         roots of {@code f(x) = y} for the {@code y} of the pointer.</li>
     * </ul>
     * A small script inside the picture draws it (a touch works too: the cross follows the finger), so it works where
     * the picture is a document of its own: {@code <svg>} pasted into an HTML page, the file opened in a browser,
     * {@code <object>} or {@code <iframe>}. An {@code <img>} runs no scripts and shows the plain plot, as does
     * {@link #png()}. Dashed curves (asymptotes, envelopes) take no part.
     * <p>
     * The step-by-step guide shows every part: <a href="https://krm-demo.github.io/core-utils/main/gallery/index.html#crosshair">
     * a plot in five steps</a>, steps 4 and 5.
     *
     * @param parts some of {@link #CROSSHAIR_PARTS}; none means the lines alone
     * @return this plot
     * @throws IllegalArgumentException for a part that is not one of {@link #CROSSHAIR_PARTS}
     */
    public CuPlot crosshair(String... parts) {
        Set<String> set = new LinkedHashSet<>();
        for (String part : parts) {
            String p = part.strip().toLowerCase(Locale.ROOT);
            if (!CROSSHAIR_PARTS.contains(p)) {
                throw new IllegalArgumentException("crosshair: unknown part '" + part + "', expected some of " + CROSSHAIR_PARTS);
            }
            set.add(p);
        }
        this.crosshair = set;
        return this;
    }

    /**
     * @param name {@code auto} (follows the viewer's light or dark mode), {@code light} or {@code dark}
     * @return this plot
     */
    public CuPlot theme(String name) {
        String n = name == null ? "auto" : name.toLowerCase(Locale.ROOT);
        if (!List.of("auto", "light", "dark").contains(n)) {
            throw new IllegalArgumentException("theme '" + name + "': use 'auto', 'light' or 'dark'");
        }
        this.theme = n;
        return this;
    }

    /**
     * @param expr a function of {@code x}, like {@code x^2 - 2x - 3}; its legend label is {@code y = <expr>}
     * @return this plot
     */
    public CuPlot function(String expr) {
        return function(expr, "y = " + expr);
    }

    /**
     * @param expr    a function of {@code x}
     * @param latexLabel its label in the legend (LaTeX math allowed); empty for none
     * @return this plot
     */
    public CuPlot function(String expr, String latexLabel) {
        series.add(new Series(latexLabel, MathExpr.parse(expr), null, true, nextColor(), false));
        return this;
    }

    /**
     * @param points   data points: {@code [[x, y], ...]} or {@code [{"x": .., "y": ..}, ...]} (as JSON gives them)
     * @param latexLabel the label in the legend
     * @return this plot
     */
    public CuPlot points(Collection<?> points, String latexLabel) {
        series.add(new Series(latexLabel, null, toPoints(points), false, nextColor(), false));
        return this;
    }

    /**
     * @param points   data points, connected by a line
     * @param latexLabel the label in the legend
     * @return this plot
     */
    public CuPlot line(Collection<?> points, String latexLabel) {
        series.add(new Series(latexLabel, null, toPoints(points), true, nextColor(), false));
        return this;
    }

    /**
     * @param color the color of the last function or data series: a CSS color, {@code #hex} or {@code C0 ... C9}
     * @return this plot
     */
    public CuPlot color(String color) {
        Series last = last();
        series.set(series.size() - 1, last.with(LaTeXSvg.cssColor(color), last.dashed));
        return this;
    }

    /**
     * @return this plot, with the last function or line dashed (an envelope, an asymptote, a guide)
     */
    public CuPlot dashed() {
        Series last = last();
        series.set(series.size() - 1, last.with(last.color, true));
        return this;
    }

    private Series last() {
        if (series.isEmpty()) {
            throw new IllegalStateException("color(...) and dashed() apply to the last function(...), points(...) or line(...)");
        }
        return series.get(series.size() - 1);
    }

    /**
     * A plot from a description, as a JSON file gives it, so the same data feeds Markdown, HTML and SVG:
     * <pre>
     * {"title": "y = x^2 - 2x - 3", "x": [-2, 4], "y": [-5, 6], "labels": ["x", "y"], "theme": "auto",
     *  "width": 640, "height": 480, "grid": true, "markIntercepts": true, "markExtrema": true,
     *  "functions": [{"f": "x^2 - 2x - 3", "label": "y = x^2 - 2x - 3", "color": "C0", "dashed": false}],
     *  "points": [{"data": [[0, 1], [1, 2]], "label": "measured", "line": false}],
     *  "marks": [{"x": 1, "y": -4, "label": "vertex"}],
     *  "responsive": true, "crosshair": ["axes", "curves"]}
     * </pre>
     * Every key is optional. {@code "crosshair"} is {@code true} (every part), a list of parts or a string of them
     * ({@code "axes,curves"}); see {@link #crosshair(String...)}.
     *
     * @param spec the description
     * @return the plot
     */
    public static CuPlot plotOf(Map<String, ?> spec) {
        CuPlot plot = plot(intOf(spec, "width", 640), intOf(spec, "height", 480));
        if (spec.get("title") != null) {
            plot.title(String.valueOf(spec.get("title")));
        }
        if (spec.get("labels") instanceof List<?> l && l.size() == 2) {
            plot.labels(String.valueOf(l.get(0)), String.valueOf(l.get(1)));
        }
        if (spec.get("x") instanceof List<?> l && l.size() == 2) {
            plot.x(numberOf(l.get(0), "x[0]"), numberOf(l.get(1), "x[1]"));
        }
        if (spec.get("y") instanceof List<?> l && l.size() == 2) {
            plot.y(numberOf(l.get(0), "y[0]"), numberOf(l.get(1), "y[1]"));
        }
        if (spec.get("grid") instanceof Boolean b) {
            plot.grid(b);
        }
        if (spec.get("theme") != null) {
            plot.theme(String.valueOf(spec.get("theme")));
        }
        if (spec.get("functions") instanceof List<?> functions) {
            for (Object o : functions) {
                Map<?, ?> f = (Map<?, ?>) o;
                String expr = String.valueOf(f.get("f"));
                plot.function(expr, f.containsKey("label") ? String.valueOf(f.get("label")) : "y = " + expr);
                plot.style(f);
            }
        }
        if (spec.get("points") instanceof List<?> points) {
            for (Object o : points) {
                Map<?, ?> p = (Map<?, ?>) o;
                List<?> data = (List<?>) p.get("data");
                String label = p.get("label") == null ? "" : String.valueOf(p.get("label"));
                if (Boolean.TRUE.equals(p.get("line"))) {
                    plot.line(data, label);
                } else {
                    plot.points(data, label);
                }
                plot.style(p);
            }
        }
        if (spec.get("marks") instanceof List<?> marks) {
            for (Object o : marks) {
                Map<?, ?> m = (Map<?, ?>) o;
                plot.mark(numberOf(m.get("x"), "mark x"), numberOf(m.get("y"), "mark y"),
                    m.get("label") == null ? null : String.valueOf(m.get("label")));
            }
        }
        if (Boolean.TRUE.equals(spec.get("markIntercepts"))) {
            plot.markIntercepts();
        }
        if (Boolean.TRUE.equals(spec.get("markExtrema"))) {
            plot.markExtrema();
        }
        if (Boolean.TRUE.equals(spec.get("responsive"))) {
            plot.responsive();
        }
        switch (spec.get("crosshair")) {
            case null -> { }
            case Boolean b -> {
                if (b) {
                    plot.crosshair();
                }
            }
            case String parts -> plot.crosshair(parts.isBlank() ? new String[0] : parts.split("[,\\s]+"));
            case List<?> parts -> plot.crosshair(parts.stream().map(String::valueOf).toArray(String[]::new));
            default -> throw new IllegalArgumentException("crosshair: true, false, \"axes,curves\" or a list, not " + spec.get("crosshair"));
        }
        return plot;
    }

    private void style(Map<?, ?> item) {
        if (item.get("color") != null) {
            color(String.valueOf(item.get("color")));
        }
        if (Boolean.TRUE.equals(item.get("dashed"))) {
            dashed();
        }
    }

    private static int intOf(Map<String, ?> spec, String key, int dflt) {
        return spec.get(key) == null ? dflt : (int) numberOf(spec.get(key), key);
    }

    private static double numberOf(Object value, String what) {
        if (value instanceof Number n) {
            return n.doubleValue();
        }
        throw new IllegalArgumentException(what + " must be a number, got " + value);
    }

    /**
     * @param x        the x of the mark
     * @param y        the y of the mark
     * @param latexLabel its label; {@code null} for the coordinates, like {@code (1, −4)}
     * @return this plot
     */
    public CuPlot mark(double x, double y, String latexLabel) {
        marks.add(new Mark(x, y, latexLabel == null ? coordinates(x, y) : latexLabel, COLORS.get(0), 0));
        return this;
    }

    /**
     * @return this plot, with the points where each function crosses the axes marked and labelled
     */
    public CuPlot markIntercepts() {
        this.markIntercepts = true;
        return this;
    }

    /**
     * @return this plot, with the minima and maxima of each function marked and labelled
     */
    public CuPlot markExtrema() {
        this.markExtrema = true;
        return this;
    }

    @Override
    public String toString() {
        return svg();
    }

    // ------------------------------------------------------------------------------- analysis ---

    /**
     * @param f a function
     * @param a the left end of the interval
     * @param b the right end
     * @return the zeros of {@code f} in {@code [a, b]}, also where it only touches zero
     */
    public static List<Double> roots(DoubleUnaryOperator f, double a, double b) {
        List<Double> roots = new ArrayList<>();
        int n = 4000;
        double h = (b - a) / n;
        double prevX = a;
        double prevY = f.applyAsDouble(a);
        for (int i = 1; i <= n; i++) {
            double x = a + i * h;
            double y = f.applyAsDouble(x);
            if (prevY == 0) {
                addRoot(roots, prevX);
            } else if (Double.isFinite(prevY) && Double.isFinite(y) && prevY * y < 0) {
                addRoot(roots, bisect(f, prevX, x));
            }
            prevX = x;
            prevY = y;
        }
        if (prevY == 0) {
            addRoot(roots, prevX);
        }
        // a double root touches zero without a sign change: it is an extremum at zero
        for (double e : extrema(f, a, b)) {
            if (Math.abs(f.applyAsDouble(e)) < 1e-9) {
                addRoot(roots, e);
            }
        }
        roots.sort(Double::compare);
        return roots;
    }

    /**
     * @param f a function
     * @param a the left end of the interval
     * @param b the right end
     * @return the x of every local minimum and maximum of {@code f} in {@code (a, b)}
     */
    public static List<Double> extrema(DoubleUnaryOperator f, double a, double b) {
        double eps = Math.max(1e-7, (b - a) * 1e-9);
        DoubleUnaryOperator df = x -> f.applyAsDouble(x + eps) - f.applyAsDouble(x - eps);
        List<Double> result = new ArrayList<>();
        int n = 4000;
        double h = (b - a) / n;
        double lastX = a + h;
        double last = df.applyAsDouble(lastX);          // the last non-zero slope: a grid point can hit 0 exactly
        for (int i = 2; i < n; i++) {
            double x = a + i * h;
            double d = df.applyAsDouble(x);
            if (!Double.isFinite(d) || d == 0) {
                continue;
            }
            if (Double.isFinite(last) && last != 0 && last * d < 0) {
                addRoot(result, bisect(df, lastX, x));
            }
            lastX = x;
            last = d;
        }
        return result;
    }

    private static double bisect(DoubleUnaryOperator f, double lo, double hi) {
        double flo = f.applyAsDouble(lo);
        if (flo == 0) {
            return snap(lo);
        }
        for (int i = 0; i < 200 && hi - lo > 1e-13; i++) {
            double mid = (lo + hi) / 2;
            double fm = f.applyAsDouble(mid);
            if (fm == 0) {
                return snap(mid);
            }
            if (flo * fm < 0) {
                hi = mid;
            } else {
                lo = mid;
                flo = fm;
            }
        }
        return snap((lo + hi) / 2);
    }

    /** 2.9999999999 is 3: the nice points of a nice function are exact */
    private static double snap(double v) {
        double r = Math.rint(v * 1e6) / 1e6;
        return Math.abs(r - v) < 1e-7 ? r : v;
    }

    private static void addRoot(List<Double> roots, double x) {
        double s = snap(x);
        if (roots.stream().noneMatch(r -> Math.abs(r - s) < 1e-6)) {
            roots.add(s == 0 ? 0.0 : s);
        }
    }

    // -------------------------------------------------------------------------------- drawing ---

    /**
     * @return the plot as a PNG picture (the {@link #svg()} drawn by {@link SvgRaster}, 2 pixels per unit, the light
     * theme)
     */
    public byte[] png() {
        return SvgRaster.png(svg());
    }

    /**
     * @return the plot as a standalone SVG document
     */
    public String svg() {
        double[] xr = xRange();
        double[] yr = yRange(xr);
        List<Mark> allMarks = new ArrayList<>(marks);
        addAutoMarks(allMarks, xr, yr);

        int left = 48;
        int right = 24;
        int top = title == null ? 24 : 52;
        int bottom = 36;
        Frame fr = new Frame(left, top, width - left - right, height - top - bottom, xr, yr);

        StringBuilder svg = new StringBuilder();
        svg.append("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"").append(width).append("\" height=\"")
            .append(height).append("\" viewBox=\"0 0 ").append(width).append(' ').append(height)
            .append("\">\n");
        if (title != null) {
            svg.append("  <title>").append(LaTeXSvg.escape(LaTeXSvg.toPlain(title))).append("</title>\n");
        }
        svg.append("  <style>").append(css()).append("</style>\n");
        svg.append("  <defs><clipPath id=\"area\"><rect x=\"").append(left).append("\" y=\"").append(top)
            .append("\" width=\"").append(fr.w).append("\" height=\"").append(fr.h).append("\"/></clipPath></defs>\n");
        svg.append("  <rect class=\"bg\" width=\"100%\" height=\"100%\"/>\n");

        Set<Long> skipXTicks = new HashSet<>();
        Set<Long> skipYTicks = new HashSet<>();
        for (Mark m : allMarks) {
            if (Math.abs(m.y) < 1e-9) {
                skipXTicks.add(Math.round(m.x * 1e6));
            }
            if (Math.abs(m.x) < 1e-9) {
                skipYTicks.add(Math.round(m.y * 1e6));
            }
        }
        boolean markAtOrigin = allMarks.stream().anyMatch(m -> Math.abs(m.x) < 1e-9 && Math.abs(m.y) < 1e-9);
        List<double[]> taken = new ArrayList<>();          // boxes of labels already placed: ticks first
        double[] axisLines = axes(svg, fr, skipXTicks, skipYTicks, markAtOrigin, taken);

        svg.append("  <g clip-path=\"url(#area)\">\n");
        for (Series s : series) {
            if (s.f != null) {
                svg.append("    <path class=\"curve").append(s.dashed ? " dashed" : "").append("\" stroke=\"").append(s.color)
                    .append("\" d=\"").append(curvePath(s.f, fr)).append("\"/>\n");
            } else {
                if (s.line && s.points.size() > 1) {
                    StringBuilder d = new StringBuilder();
                    for (double[] p : s.points) {
                        d.append(d.length() == 0 ? "M" : " L").append(n(fr.px(p[0]))).append(',').append(n(fr.py(p[1])));
                    }
                    svg.append("    <path class=\"curve\" stroke=\"").append(s.color).append("\" d=\"").append(d)
                        .append("\"/>\n");
                }
                for (double[] p : s.points) {
                    svg.append("    <circle class=\"dot\" cx=\"").append(n(fr.px(p[0]))).append("\" cy=\"")
                        .append(n(fr.py(p[1]))).append("\" r=\"3.5\" fill=\"").append(s.color).append("\"/>\n");
                }
            }
        }
        svg.append("  </g>\n");

        List<double[]> curvePoints = new ArrayList<>();    // a label covers as little of the curves as it can
        series.forEach(s -> curvePoints.addAll(samples(s, fr, 600)));
        for (Mark m : allMarks) {
            double px = fr.px(m.x);
            double py = fr.py(m.y);
            if (px < fr.x0 - 1 || px > fr.x0 + fr.w + 1 || py < fr.y0 - 1 || py > fr.y0 + fr.h + 1) {
                continue;
            }
            svg.append("  <circle class=\"mark\" cx=\"").append(n(px)).append("\" cy=\"").append(n(py))
                .append("\" r=\"4.5\" fill=\"").append(m.color).append("\"/>\n");
            double textW = LaTeXSvg.width(m.label, 13);
            // 0 above right, 1 below left, 2 below right, 3 below, 4 above, 5 above left: the free place that
            // covers the fewest points of the curves and crosses no axis; the preferred one when they are equal
            List<Integer> anchors = new ArrayList<>(List.of(m.anchor, 0, 2, 1, 5, 4, 3));
            double[] best = null;
            int bestAnchor = -1;
            double bestScore = Double.MAX_VALUE;
            for (int a : anchors.stream().distinct().toList()) {
                boolean toLeft = a == 1 || a == 5;
                boolean middle = a == 3 || a == 4;
                double tx = px + (toLeft ? -8 : middle ? 0 : 8);
                double ty = py + ((a == 0 || a == 4 || a == 5) ? -9 : 19);
                double boxLeft = toLeft ? tx - textW : middle ? tx - textW / 2 : tx;
                double[] box = {boxLeft, ty - 12, boxLeft + textW, ty + 3, tx, ty};
                boolean inside = box[0] >= 0 && box[2] <= width && box[1] >= 0 && box[3] <= height;
                if (!inside || taken.stream().anyMatch(t -> box[0] < t[2] && t[0] < box[2] && box[1] < t[3] && t[1] < box[3])) {
                    continue;
                }
                double score = curvePoints.stream()
                    .filter(p -> p[0] >= box[0] - 2 && p[0] <= box[2] + 2 && p[1] >= box[1] - 2 && p[1] <= box[3] + 2).count();
                if (box[0] < axisLines[0] && axisLines[0] < box[2]) {
                    score += 30;                                   // across the y axis
                }
                if (box[1] < axisLines[1] && axisLines[1] < box[3]) {
                    score += 30;                                   // across the x axis
                }
                if (score < bestScore) {
                    bestScore = score;
                    best = box;
                    bestAnchor = a;
                }
            }
            if (best != null) {
                taken.add(best);
                String anchor = bestAnchor == 1 || bestAnchor == 5 ? "end" : bestAnchor == 3 || bestAnchor == 4 ? "middle" : "start";
                svg.append("  ").append(label("ml", m.label, best[4], best[5], 13, anchor));
            }
        }

        if (title != null) {
            svg.append("  ").append(label("title", title, width / 2.0, 30, 17, "middle"));
        }
        legend(svg, fr);
        if (crosshair != null) {
            crosshair(svg, fr, axisLines);
        }
        svg.append("</svg>\n");
        return SvgScope.svgScope(svg.toString());
    }

    private void addAutoMarks(List<Mark> allMarks, double[] xr, double[] yr) {
        for (Series s : series) {
            if (s.f == null) {
                continue;
            }
            List<Mark> own = new ArrayList<>();
            addAutoMarks(own, s, xr, yr);
            own.sort(java.util.Comparator.comparingDouble(m -> Math.hypot(m.x, m.y)));
            own.stream().limit(8).forEach(m -> addMark(allMarks, m));
        }
    }

    private void addAutoMarks(List<Mark> allMarks, Series s, double[] xr, double[] yr) {
        {
            double eps = 1e-5;
            if (markIntercepts) {
                for (double r : roots(s.f, xr[0], xr[1])) {
                    double slope = s.f.at(r + eps) - s.f.at(r - eps);
                    boolean extremum = Math.abs(slope) < 1e-9;
                    addMark(allMarks, new Mark(r, 0, coordinates(r, 0), s.color, extremum ? 3 : slope < 0 ? 1 : 2));
                }
                if (xr[0] < 0 && xr[1] > 0) {
                    double y0 = s.f.at(0);
                    if (Double.isFinite(y0) && y0 >= yr[0] && y0 <= yr[1]) {
                        double slope = s.f.at(eps) - s.f.at(-eps);
                        addMark(allMarks, new Mark(0, snap(y0), coordinates(0, snap(y0)), s.color, slope < 0 ? 1 : 2));
                    }
                }
            }
            if (markExtrema) {
                for (double e : extrema(s.f, xr[0], xr[1])) {
                    double y = snap(s.f.at(e));
                    boolean min = s.f.at(e - 1e-3) > y;
                    addMark(allMarks, new Mark(e, y, coordinates(e, y), s.color, min ? 3 : 4));
                }
            }
        }
    }

    private static void addMark(List<Mark> marks, Mark mark) {
        if (marks.stream().noneMatch(m -> Math.abs(m.x - mark.x) < 1e-6 && Math.abs(m.y - mark.y) < 1e-6)) {
            marks.add(mark);
        }
    }

    /** @return where the axes are: {x of the y axis, y of the x axis}; the boxes of the tick labels go to {@code taken} */
    private double[] axes(StringBuilder svg, Frame fr, Set<Long> skipXTicks, Set<Long> skipYTicks, boolean markAtOrigin,
                          List<double[]> taken) {
        double xStep = niceStep(fr.xr[1] - fr.xr[0], fr.w / 64.0);
        double yStep = niceStep(fr.yr[1] - fr.yr[0], fr.h / 48.0);
        double common = Math.min(xStep, yStep);              // square grid cells look calmer, when they fit
        if (xStep != yStep && Math.max(xStep, yStep) / common <= 2.5
            && fr.w / ((fr.xr[1] - fr.xr[0]) / common) >= 44 && fr.h / ((fr.yr[1] - fr.yr[0]) / common) >= 26) {
            xStep = common;
            yStep = common;
        }
        boolean originX = fr.xr[0] < 0 && fr.xr[1] > 0;
        boolean originY = fr.yr[0] < 0 && fr.yr[1] > 0;
        double axisY = originY ? fr.py(0) : fr.y0 + fr.h;      // where the x axis is drawn
        double axisX = originX ? fr.px(0) : fr.x0;             // where the y axis is drawn

        StringBuilder gridLines = new StringBuilder();
        StringBuilder ticks = new StringBuilder();
        StringBuilder labels = new StringBuilder();
        for (double v = Math.ceil(fr.xr[0] / xStep) * xStep; v <= fr.xr[1] + 1e-9; v += xStep) {
            double t = snap(v);
            double px = fr.px(t);
            gridLines.append(" M").append(n(px)).append(',').append(fr.y0).append(" V").append(fr.y0 + fr.h);
            if (t == 0 && originX && originY) {
                continue;
            }
            ticks.append(" M").append(n(px)).append(',').append(n(axisY - 3)).append(" v6");
            if (!skipXTicks.contains(Math.round(t * 1e6))) {
                labels.append("    ").append(LaTeXSvg.toPaths(number(t), px, axisY + 18, 12, "middle")).append('\n');
                double w = LaTeXSvg.width(number(t), 12);
                taken.add(new double[]{px - w / 2, axisY + 8, px + w / 2, axisY + 21});
            }
        }
        for (double v = Math.ceil(fr.yr[0] / yStep) * yStep; v <= fr.yr[1] + 1e-9; v += yStep) {
            double t = snap(v);
            double py = fr.py(t);
            gridLines.append(" M").append(fr.x0).append(',').append(n(py)).append(" H").append(fr.x0 + fr.w);
            if (t == 0 && originX && originY) {
                continue;
            }
            ticks.append(" M").append(n(axisX - 3)).append(',').append(n(py)).append(" h6");
            if (!skipYTicks.contains(Math.round(t * 1e6))) {
                labels.append("    ").append(LaTeXSvg.toPaths(number(t), axisX - 7, py + 4, 12, "end")).append('\n');
                double w = LaTeXSvg.width(number(t), 12);
                taken.add(new double[]{axisX - 7 - w, py - 6, axisX - 7, py + 7});
            }
        }
        if (originX && originY && !markAtOrigin) {             // a mark at (0, 0) says it already
            labels.append("    ").append(LaTeXSvg.toPaths("0", axisX - 7, axisY + 18, 12, "end")).append('\n');
            taken.add(new double[]{axisX - 15, axisY + 8, axisX - 7, axisY + 21});
        }
        if (grid) {
            svg.append("  <path class=\"grid\" d=\"").append(gridLines.toString().strip()).append("\"/>\n");
        }
        StringBuilder fineTicks = new StringBuilder();
        if (responsive) {                                      // the detailed level: a grid and ticks at half the step
            StringBuilder fineLines = new StringBuilder();
            for (double v = (Math.floor(fr.xr[0] / xStep) + 0.5) * xStep; v <= fr.xr[1] + 1e-9; v += xStep) {
                if (v >= fr.xr[0] - 1e-9) {
                    double px = fr.px(snap(v));
                    fineLines.append(" M").append(n(px)).append(',').append(fr.y0).append(" V").append(fr.y0 + fr.h);
                    fineTicks.append(" M").append(n(px)).append(',').append(n(axisY - 2)).append(" v4");
                }
            }
            for (double v = (Math.floor(fr.yr[0] / yStep) + 0.5) * yStep; v <= fr.yr[1] + 1e-9; v += yStep) {
                if (v >= fr.yr[0] - 1e-9) {
                    double py = fr.py(snap(v));
                    fineLines.append(" M").append(fr.x0).append(',').append(n(py)).append(" H").append(fr.x0 + fr.w);
                    fineTicks.append(" M").append(n(axisX - 2)).append(',').append(n(py)).append(" h4");
                }
            }
            if (grid && !fineLines.isEmpty()) {
                svg.append("  <path class=\"grid fine\" d=\"").append(fineLines.toString().strip()).append("\"/>\n");
            }
        }
        double xEnd = fr.x0 + fr.w + 10;
        double yEnd = fr.y0 - 10;
        svg.append("  <path class=\"axis\" d=\"M").append(fr.x0).append(',').append(n(axisY)).append(" H").append(n(xEnd))
            .append(" M").append(n(axisX)).append(',').append(fr.y0 + fr.h).append(" V").append(n(yEnd)).append("\"/>\n");
        svg.append("  <path class=\"arrow\" d=\"M").append(n(xEnd + 2)).append(',').append(n(axisY)).append(" l-9,-4 v8 z M")
            .append(n(axisX)).append(',').append(n(yEnd - 2)).append(" l-4,9 h8 z\"/>\n");
        svg.append("  <path class=\"tick\" d=\"").append(ticks.toString().strip()).append("\"/>\n");
        if (!fineTicks.isEmpty()) {
            svg.append("  <path class=\"tick fine\" d=\"").append(fineTicks.toString().strip()).append("\"/>\n");
        }
        svg.append("  <g class=\"tl\">\n").append(labels).append("  </g>\n");
        svg.append("  ").append(label("al", xLabel, xEnd + 2, axisY - 9, 15, "end"));
        svg.append("  ").append(label("al", yLabel, axisX + 9, yEnd + 8, 15, "start"));
        return new double[]{axisX, axisY};
    }

    private void legend(StringBuilder svg, Frame fr) {
        List<Series> shown = series.stream().filter(s -> s.label != null && !s.label.isBlank()).toList();
        if (shown.isEmpty()) {
            return;
        }
        int lineH = shown.stream().anyMatch(s -> s.label.contains("\\frac")) ? 30 : 22;   // a stacked fraction is taller
        double textW = shown.stream().mapToDouble(s -> LaTeXSvg.width(s.label, 14)).max().orElse(40);
        double w = textW + 50;
        double h = shown.size() * lineH + 10;
        double[][] corners = {
            {fr.x0 + fr.w - w - 10, fr.y0 + 10}, {fr.x0 + 10, fr.y0 + 10},
            {fr.x0 + fr.w - w - 10, fr.y0 + fr.h - h - 10}, {fr.x0 + 10, fr.y0 + fr.h - h - 10}};
        double[] best = corners[0];
        int bestCount = Integer.MAX_VALUE;
        for (double[] c : corners) {                       // matplotlib's loc="best": the emptiest corner
            int count = 0;
            for (Series s : series) {
                for (double[] p : samples(s, fr, 300)) {
                    if (p[0] >= c[0] && p[0] <= c[0] + w && p[1] >= c[1] && p[1] <= c[1] + h) {
                        count++;
                    }
                }
            }
            if (count < bestCount) {
                bestCount = count;
                best = c;
            }
        }
        svg.append("  <g class=\"legend\" transform=\"translate(").append(n(best[0])).append(',').append(n(best[1])).append(")\">\n");
        svg.append("    <rect class=\"lbox\" width=\"").append(n(w)).append("\" height=\"").append(n(h)).append("\" rx=\"4\"/>\n");
        for (int i = 0; i < shown.size(); i++) {
            Series s = shown.get(i);
            double y = 5 + lineH * i + lineH / 2.0;
            if (s.line) {
                svg.append("    <path class=\"curve").append(s.dashed ? " dashed" : "").append("\" stroke=\"").append(s.color)
                    .append("\" d=\"M10,").append(n(y)).append(" h26\"/>\n");
            }
            if (s.f == null) {
                svg.append("    <circle cx=\"23\" cy=\"").append(n(y)).append("\" r=\"3.5\" fill=\"").append(s.color).append("\"/>\n");
            }
            svg.append("    ").append(label("lt", s.label, 44, y + 5, 14, "start"));
        }
        svg.append("  </g>\n");
    }

    /** a label: LaTeX laid out as paths, in a group that gives it its color */
    private static String label(String cls, String latex, double x, double y, double size, String anchor) {
        return "<g class=\"" + cls + "\" aria-label=\"" + LaTeXSvg.escape(LaTeXSvg.toPlain(latex)) + "\">"
            + LaTeXSvg.toPaths(latex, x, y, size, anchor) + "</g>\n";
    }

    private String css() {
        String light = ".bg{fill:#fff}.grid{fill:none;stroke:#b0b0b0;stroke-opacity:.4;stroke-width:.8}"
            + ".axis{fill:none;stroke:#262626;stroke-width:1.2}.arrow{fill:#262626}.tick{stroke:#262626;stroke-width:1}"
            + ".tl,.al,.title,.lt,.ml{fill:#262626}"
            + ".lbox{fill:#fff;fill-opacity:.85;stroke:#ccc}.curve{fill:none;stroke-width:2;stroke-linejoin:round;stroke-linecap:round}"
            + ".dashed{stroke-dasharray:6 4;stroke-width:1.5}.mark{stroke:#fff;stroke-width:1.5}.dot{stroke:none}"
            + ".tl,.ml{paint-order:stroke;stroke:#fff;stroke-width:3px;stroke-linejoin:round}";
        String dark = ".bg{fill:#0d1117}.grid{stroke:#8b949e;stroke-opacity:.25}.axis,.tick{stroke:#c9d1d9}.arrow{fill:#c9d1d9}"
            + ".tl,.al,.title,.lt,.ml{fill:#c9d1d9}.lbox{fill:#161b22;stroke:#30363d}.mark{stroke:#0d1117}"
            + ".tl,.ml{stroke:#0d1117}";
        String themed = switch (theme) {
            case "light" -> light;
            case "dark" -> light + dark;
            default -> light + "@media (prefers-color-scheme: dark){" + dark + "}";
        };
        if (crosshair != null) {
            themed += ".xh-line{fill:none;stroke:#262626;stroke-opacity:.55;stroke-width:1;stroke-dasharray:4 3}"
                + ".xh-dot{stroke:#fff;stroke-width:1.5}.xh-axis,.xh-edge{fill:#262626;stroke:#fff;stroke-width:1.5}"
                + ".xh-text{font:12px sans-serif;fill:#262626;paint-order:stroke;stroke:#fff;stroke-width:3px;stroke-linejoin:round}"
                + "@media (prefers-color-scheme: dark){.xh-line{stroke:#c9d1d9}.xh-axis,.xh-edge{fill:#c9d1d9;stroke:#0d1117}"
                + ".xh-dot{stroke:#0d1117}.xh-text{fill:#c9d1d9;stroke:#0d1117}}";
        }
        if (!responsive) {
            return themed;
        }
        return themed
            + ".grid,.axis,.tick,.curve,.mark,.arrow,.lbox{vector-effect:non-scaling-stroke}"
            + ".fine{display:none}.grid.fine{stroke-dasharray:3 3}"
            + "@media (min-width:" + levelWidth(DETAILED) + "px){.fine{display:inline}}"
            + "@media (max-width:" + (levelWidth(COMPACT) - 1) + "px){.tl,.ml,.al,.legend{display:none}.mark{r:7px}}"
            + "@media (max-width:" + (levelWidth(MINI) - 1) + "px){.grid,.tick,.title{display:none}"
            + ".curve{stroke-width:2.5px}.mark{r:11px}}"
            + "@media (max-width:" + (levelWidth(ICON) - 1) + "px){.mark,.arrow{display:none}.bg{rx:22%;ry:22%}"
            + ".axis{stroke-opacity:.35}.curve{stroke-width:4px}.dashed{stroke-width:2.5px}}"
            + (crosshair == null ? "" : crosshairLevels());
    }

    /** the cross follows the levels: bigger text when compact, lines and points only when mini, none on an icon */
    private String crosshairLevels() {
        return "@media (max-width:" + (levelWidth(COMPACT) - 1) + "px){.xh-text{font-size:17px}.xh-dot{r:7px}}"
            + "@media (max-width:" + (levelWidth(MINI) - 1) + "px){.xh-text,.xh-axis,.xh-edge{display:none}.xh-dot{r:11px}}"
            + "@media (max-width:" + (levelWidth(ICON) - 1) + "px){.cu-xh{display:none}}";
    }

    // The text of a plot is drawn in the units of the plot, so it shrinks with the picture: the tick numbers (12 units)
    // stay readable (9 px) down to 3/4 of the width, the title (17 units) down to 1/2. The levels follow the scale,
    // not fixed pixels, so a plot of any size switches at the same look; for 640 x 480 at 480, 320 and 120 px.
    // Above 5/4 of the width the cells of the grid are big enough to be halved: 800 px for 640 x 480.
    private static final double DETAILED = 1.25;
    private static final double COMPACT = 0.75;
    private static final double MINI = 0.5;
    private static final double ICON = 0.1875;

    /** the width of the picture on the screen, in pixels, below which the level of {@code scale} is left */
    private int levelWidth(double scale) {
        return (int) Math.round(width * scale);
    }

    /** the overlay of {@link #crosshair()}: hidden groups, the data of the functions and the script that moves them */
    private void crosshair(StringBuilder svg, Frame fr, double[] axisLines) {
        int n = 400;
        StringBuilder fs = new StringBuilder();
        for (Series s : series) {
            if (s.f == null || s.dashed) {
                continue;
            }
            fs.append(fs.isEmpty() ? "" : ";").append(s.color).append('|');
            for (int i = 0; i <= n; i++) {
                double y = s.f.at(fr.xr[0] + (fr.xr[1] - fr.xr[0]) * i / n);
                fs.append(i == 0 ? "" : ",").append(Double.isFinite(y) ? g6(y) : "");
            }
        }
        svg.append("  <g class=\"cu-xh\" display=\"none\" data-frame=\"")
            .append(String.join(" ", n(fr.x0), n(fr.y0), n(fr.w), n(fr.h), String.valueOf(fr.xr[0]), String.valueOf(fr.xr[1]),
                String.valueOf(fr.yr[0]), String.valueOf(fr.yr[1]), n(axisLines[0]), n(axisLines[1])))
            .append("\" data-parts=\"").append(String.join(" ", crosshair))
            .append("\" data-fs=\"").append(fs).append("\"></g>\n");
        svg.append("  <script><![CDATA[").append(CROSSHAIR_JS).append("]]></script>\n");
    }

    /** six significant digits, without trailing zeros: {@code 5}, {@code 0.333333}, {@code 1.23457e+06} */
    static String g6(double v) {
        String s = String.format(Locale.ROOT, "%.6g", v);
        int e = s.indexOf('e');
        String mantissa = e < 0 ? s : s.substring(0, e);
        if (mantissa.contains(".")) {
            mantissa = mantissa.replaceAll("0+$", "").replaceAll("\\.$", "");
        }
        return e < 0 ? mantissa : mantissa + s.substring(e);
    }

    /**
     * The script of {@link #crosshair()}: it starts every overlay of the page that has not started yet, so one picture
     * or ten pasted into a page work the same; no {@code <} followed by a letter, for {@link SvgScope}.
     */
    static final String CROSSHAIR_JS = """
        (function () {
          var NS = "http://www.w3.org/2000/svg";
          var all = document.querySelectorAll("g.cu-xh");
          for (var k = 0; k !== all.length; k++) { start(all[k]); }
          function el(name, cls, parent) {
            var e = document.createElementNS(NS, name); e.setAttribute("class", cls); parent.appendChild(e); return e;
          }
          function num(v) {
            var a = Math.abs(v);
            return (a !== 0 && (a >= 1e4 || a < 1e-3)) ? v.toExponential(2) : String(+v.toFixed(3)).replace("-", "\\u2212");
          }
          function start(g) {
            if (g.getAttribute("data-on")) { return; }
            g.setAttribute("data-on", "1");
            var svg = g.ownerSVGElement, f = g.getAttribute("data-frame").split(" ").map(Number);
            var x0 = f[0], y0 = f[1], w = f[2], h = f[3], xa = f[4], xb = f[5], ya = f[6], yb = f[7], ax = f[8], ay = f[9];
            var parts = " " + g.getAttribute("data-parts") + " ";
            var has = function (p) { return parts.indexOf(" " + p + " ") !== -1; };
            var fs = g.getAttribute("data-fs") ? g.getAttribute("data-fs").split(";").map(function (s) {
              var p = s.split("|");
              return { color: p[0], ys: p[1].split(",").map(function (v) { return v === "" ? NaN : +v; }) };
            }) : [];
            var px = function (x) { return x0 + (x - xa) / (xb - xa) * w; };
            var py = function (y) { return y0 + h - (y - ya) / (yb - ya) * h; };
            var vx = function (p) { return xa + (p - x0) / w * (xb - xa); };
            var vy = function (p) { return ya + (y0 + h - p) / h * (yb - ya); };
            var lines = el("path", "xh-line", g), dots = el("g", "xh-dots", g), texts = el("g", "xh-texts", g);
            svg.style.touchAction = "pan-y";
            function at(F, x) {
              var n = F.ys.length - 1, t = (x - xa) / (xb - xa) * n, i = Math.floor(t);
              if (i === n) { return F.ys[n]; }
              return F.ys[i] + (F.ys[i + 1] - F.ys[i]) * (t - i);
            }
            function dot(cls, x, y, color) {
              var c = el("circle", cls, dots); c.setAttribute("cx", x); c.setAttribute("cy", y);
              c.setAttribute("r", cls === "xh-dot" ? 5 : 3.5); if (color) { c.style.fill = color; }
            }
            function text(s, x, y, anchor, color) {
              var t = el("text", "xh-text", texts); t.textContent = s;
              t.setAttribute("x", x); t.setAttribute("y", y); t.setAttribute("text-anchor", anchor);
              if (color) { t.style.fill = color; }
              return t;
            }
            function hide() { g.setAttribute("display", "none"); }
            function move(ev) {
              var m = svg.getScreenCTM(); if (!m) { return; }
              var p = svg.createSVGPoint(); p.x = ev.clientX; p.y = ev.clientY; p = p.matrixTransform(m.inverse());
              if (p.x < x0 || p.x > x0 + w || p.y < y0 || p.y > y0 + h) { hide(); return; }
              g.removeAttribute("display");
              dots.textContent = ""; texts.textContent = "";
              lines.setAttribute("d", "M" + p.x + "," + y0 + " V" + (y0 + h) + " M" + x0 + "," + p.y + " H" + (x0 + w));
              var x = vx(p.x), y = vy(p.y), right = p.x > x0 + w - 80, side = right ? "end" : "start", dx = right ? -8 : 8;
              if (has("axes")) {
                dot("xh-axis", p.x, ay); dot("xh-axis", ax, p.y);
                text("x = " + num(x), p.x + dx, ay - 7, side);
                text("y = " + num(y), ax + 7, p.y - 7, "start");
              }
              if (has("edges") && !(has("axes") && Math.abs(ay - y0 - h) < 2)) {
                dot("xh-edge", p.x, y0 + h); text(num(x), p.x + dx, y0 + h - 6, side);
              }
              if (has("edges") && !(has("axes") && Math.abs(ax - x0) < 2)) {
                dot("xh-edge", x0, p.y); text(num(y), x0 + 6, p.y - 7, "start");
              }
              var values = [], crossings = [];
              fs.forEach(function (F) {
                var fy = at(F, x);
                if (has("curves") && isFinite(fy) && fy >= ya && fy <= yb) {
                  dot("xh-dot", p.x, py(fy), F.color);
                  values.push({ y: py(fy), s: num(fy), color: F.color });
                }
                if (!has("crossings")) { return; }
                var n = F.ys.length - 1;
                for (var i = 0; i !== n; i++) {
                  var a = F.ys[i] - y, b = F.ys[i + 1] - y;
                  if (isFinite(a) && isFinite(b) && a * b <= 0 && a !== b && Math.abs(F.ys[i + 1] - F.ys[i]) * 2 < (yb - ya)) {
                    var cx = px(xa + (i + a / (a - b)) * (xb - xa) / n);
                    if (Math.abs(cx - p.x) > 3) {
                      dot("xh-dot", cx, p.y, F.color);
                      crossings.push({ x: cx, s: num(vx(cx)), color: F.color });
                    }
                  }
                }
              });
              crossings.sort(function (a, b) { return a.x - b.x; });
              var left = -1e9;
              crossings.forEach(function (c) {
                if (c.x - left >= 44) { text(c.s, c.x, p.y + 18, "middle", c.color); left = c.x; }
              });
              values.sort(function (a, b) { return a.y - b.y; });
              var last = -1e9;
              values.forEach(function (v) {
                var ty = Math.max(v.y + 4, last + 14); last = ty;
                text(v.s, p.x + dx, ty, side, v.color);
              });
            }
            svg.addEventListener("pointermove", move);
            svg.addEventListener("pointerdown", move);
            svg.addEventListener("pointerleave", function (ev) { if (ev.pointerType === "mouse") { hide(); } });
          }
        })();
        """;

    // -------------------------------------------------------------------------------- helpers ---

    private record Frame(double x0, double y0, double w, double h, double[] xr, double[] yr) {
        double px(double x) {
            return x0 + (x - xr[0]) / (xr[1] - xr[0]) * w;
        }

        double py(double y) {
            return y0 + h - (y - yr[0]) / (yr[1] - yr[0]) * h;
        }
    }

    private static List<double[]> samples(Series s, Frame fr, int n) {
        List<double[]> result = new ArrayList<>();
        if (s.f != null) {
            for (int i = 0; i <= n; i++) {
                double x = fr.xr[0] + (fr.xr[1] - fr.xr[0]) * i / n;
                double y = s.f.at(x);
                if (Double.isFinite(y)) {
                    result.add(new double[]{fr.px(x), fr.py(y)});
                }
            }
        } else {
            s.points.forEach(p -> result.add(new double[]{fr.px(p[0]), fr.py(p[1])}));
        }
        return result;
    }

    private static String curvePath(MathExpr f, Frame fr) {
        StringBuilder d = new StringBuilder();
        int n = 800;
        boolean pen = false;
        double span = fr.yr[1] - fr.yr[0];
        double limit = span * 20;
        double prev = Double.NaN;
        for (int i = 0; i <= n; i++) {
            double x = fr.xr[0] + (fr.xr[1] - fr.xr[0]) * i / n;
            double y = f.at(x);
            if (!Double.isFinite(y) || Math.abs(y) > limit) {
                pen = false;
                continue;
            }
            // a jump across most of the plot between two samples is a pole (tan x, 1/x): no line across it
            if (pen && Math.abs(y - prev) > span * 0.9 && Math.signum(y - fr.yr[0] - span / 2) != Math.signum(prev - fr.yr[0] - span / 2)) {
                pen = false;
            }
            d.append(pen ? " L" : (d.length() == 0 ? "M" : " M")).append(n(fr.px(x))).append(',').append(n(fr.py(y)));
            pen = true;
            prev = y;
        }
        return d.toString();
    }

    private double[] xRange() {
        if (xMin != null) {
            return new double[]{xMin, xMax};
        }
        double lo = Double.POSITIVE_INFINITY;
        double hi = Double.NEGATIVE_INFINITY;
        boolean data = false;
        for (Series s : series) {
            if (s.points != null) {
                for (double[] p : s.points) {
                    lo = Math.min(lo, p[0]);
                    hi = Math.max(hi, p[0]);
                    data = true;
                }
            }
        }
        for (Mark m : marks) {
            lo = Math.min(lo, m.x);
            hi = Math.max(hi, m.x);
            data = true;
        }
        if (!data) {
            // only functions: the range that shows their special points (near the origin)
            for (Series s : series) {
                List<Double> special = new ArrayList<>(roots(s.f, -10, 10));
                special.addAll(extrema(s.f, -10, 10));
                if (special.size() > 8) {
                    continue;                               // periodic or wiggly: the default range is better
                }
                for (double v : special) {
                    lo = Math.min(lo, v);
                    hi = Math.max(hi, v);
                }
            }
        }
        if (!Double.isFinite(lo)) {
            return new double[]{-5, 5};
        }
        lo = Math.min(lo, 0);
        hi = Math.max(hi, 0);
        double pad = Math.max(1, (hi - lo) * (data ? 0.08 : 0.25));
        return new double[]{Math.floor(lo - pad), Math.ceil(hi + pad)};
    }

    private double[] yRange(double[] xr) {
        if (yMin != null) {
            return new double[]{yMin, yMax};
        }
        double lo = 0;
        double hi = 0;
        for (Series s : series) {
            if (s.points != null) {
                for (double[] p : s.points) {
                    lo = Math.min(lo, p[1]);
                    hi = Math.max(hi, p[1]);
                }
            } else {
                // the interesting part: the values at the special points, and the curve near them
                List<Double> xs = new ArrayList<>(roots(s.f, xr[0], xr[1]));
                xs.addAll(extrema(s.f, xr[0], xr[1]));
                xs.add(0.0);
                double specialLo = 0;
                double specialHi = 0;
                for (double x : xs) {
                    double y = s.f.at(x);
                    if (Double.isFinite(y)) {
                        specialLo = Math.min(specialLo, y);
                        specialHi = Math.max(specialHi, y);
                    }
                }
                lo = Math.min(lo, specialLo);
                hi = Math.max(hi, specialHi);
                // the arms of the curve at the ends of the axis, unless they run far away
                double reach = 2 * (specialHi - specialLo + 1);
                for (double x : new double[]{xr[0], xr[1]}) {
                    double y = s.f.at(x);
                    if (Double.isFinite(y) && y <= specialHi + reach && y >= specialLo - reach) {
                        lo = Math.min(lo, y);
                        hi = Math.max(hi, y);
                    }
                }
            }
        }
        for (Mark m : marks) {
            lo = Math.min(lo, m.y);
            hi = Math.max(hi, m.y);
        }
        double pad = Math.max(1, (hi - lo) * 0.08);
        return new double[]{Math.floor(lo - pad), Math.ceil(hi + pad)};
    }

    private static double niceStep(double range, double maxTicks) {
        double raw = range / Math.max(2, maxTicks);
        double mag = Math.pow(10, Math.floor(Math.log10(raw)));
        for (double m : new double[]{1, 2, 5, 10}) {
            if (raw <= m * mag) {
                return m * mag;
            }
        }
        return 10 * mag;
    }

    private static List<double[]> toPoints(Collection<?> points) {
        List<double[]> result = new ArrayList<>();
        int i = 0;
        for (Object p : points) {
            if (p instanceof Map<?, ?> m && m.get("x") instanceof Number x && m.get("y") instanceof Number y) {
                result.add(new double[]{x.doubleValue(), y.doubleValue()});
            } else if (p instanceof List<?> l && l.size() >= 2 && l.get(0) instanceof Number x && l.get(1) instanceof Number y) {
                result.add(new double[]{x.doubleValue(), y.doubleValue()});
            } else if (p instanceof double[] a && a.length >= 2) {
                result.add(new double[]{a[0], a[1]});
            } else {
                throw new IllegalArgumentException("point #" + i + " is " + p
                    + ": expected [x, y] or {\"x\": .., \"y\": ..}");
            }
            i++;
        }
        return result;
    }

    private String nextColor() {
        return COLORS.get(series.size() % COLORS.size());
    }

    /** {@code (−1, 0)} as LaTeX: integers stay integers */
    static String coordinates(double x, double y) {
        return "(" + number(x) + ", " + number(y) + ")";
    }

    static String number(double v) {
        if (Math.abs(v - Math.rint(v)) < 1e-9) {
            return String.valueOf((long) Math.rint(v));
        }
        String s = String.format(Locale.ROOT, "%.3f", v).replaceAll("0+$", "").replaceAll("\\.$", "");
        return s.equals("-0") ? "0" : s;
    }

    private static String n(double v) {
        return String.format(Locale.ROOT, "%.2f", v).replaceAll("\\.?0+$", "");
    }
}
