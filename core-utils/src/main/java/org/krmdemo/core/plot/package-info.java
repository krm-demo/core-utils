/**
 * Pictures and formulas as SVG that need no fonts and no JavaScript: every letter is a path (Latin Modern, the Computer
 * Modern of LaTeX), so a picture looks the same in every browser, on GitHub, in any SVG viewer and in a PDF.
 * <ul>
 *   <li>{@link org.krmdemo.core.plot.CuPlot} - plots with the look of matplotlib: functions written the way people
 *       write them ({@link org.krmdemo.core.plot.MathExpr}), data points, intercepts and extrema labelled; one file
 *       for every size, from a full plot to an icon ({@link org.krmdemo.core.plot.CuPlot#responsive()}), and a
 *       coordinate cross under the mouse pointer ({@link org.krmdemo.core.plot.CuPlot#crosshair(String...)}, the only
 *       picture here with a script, and only when asked);</li>
 *   <li>{@link org.krmdemo.core.plot.CuSurface} - a surface {@code z = f(x, y)} in 3D, shaded, hidden lines
 *       removed;</li>
 *   <li>{@link org.krmdemo.core.plot.CuGlobe} - the Earth as a globe: land, ocean and grid, solid or transparent, from
 *       a detailed picture to an icon;</li>
 *   <li>{@link org.krmdemo.core.plot.CuChain} - a hanging chain, a suspension or a cable-stayed bridge, drawn from
 *       its parameters over a gorge, a river or a valley, with the readings of the catenary and the parabola;</li>
 *   <li>{@link org.krmdemo.core.plot.CuSpace} - a body of glass in space, such as a cube, with lines inside, still or
 *       turning;</li>
 *   <li>{@link org.krmdemo.core.plot.LaTeX} - one formula, written once, for SVG, HTML, GitHub Markdown and plain
 *       text; {@link org.krmdemo.core.plot.LaTeXSvg} lays it out with the rules of LaTeX;</li>
 *   <li>{@link org.krmdemo.core.plot.SvgText} - plain and monospace text as paths;
 *       {@link org.krmdemo.core.plot.SvgScope} - an SVG that looks the same inline and as a file;</li>
 *   <li>{@link org.krmdemo.core.plot.SvgRaster} and {@link org.krmdemo.core.plot.Png} - the same pictures as PNG,
 *       with no AWT, so they work in a GraalVM native image.</li>
 * </ul>
 * In a th-tool template the same is one call away: {@code cu.plot()}, {@code cu.latex("x^2 - 1")}.
 * <p>More:
 * <a href="https://github.com/krm-demo/core-utils/blob/main/examples/README.md#plots-like-matplotlib-in-pure-java">plots</a>
 * and
 * <a href="https://github.com/krm-demo/core-utils/blob/main/examples/README.md#latex-written-once-the-same-in-every-output">LaTeX</a>
 * in the examples, <a href="https://krm-demo.github.io/core-utils/main/gallery/index.html#five-steps">a plot in five steps</a> (from
 * one command line to the coordinate cross), the <a href="https://krm-demo.github.io/core-utils/main/gallery/">gallery</a>,
 * the <a href="https://krm-demo.github.io/core-utils/main/th-tool/tests/#demo">demo tests</a> (each picture next to its
 * code), <a href="https://krm-demo.github.io/core-utils/main/viewport/">SVG and the viewport</a> (what a picture
 * measures, live),
 * <a href="https://github.com/krm-demo/core-utils/blob/main/docs/th-tool.md#latex-in-templates">LaTeX in
 * templates</a>.</p>
 */
package org.krmdemo.core.plot;
