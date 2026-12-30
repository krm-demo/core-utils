/**
 * <b>core-utils</b>: Java utilities that draw, dump and document. Plots like matplotlib in pure Java, LaTeX written
 * once for SVG, HTML and Markdown, any object as colored JSON or YAML, and the small helpers around core Java that
 * they are built on. Java 21 or newer; one dependency brings Jackson, Apache Commons and Project Reactor on the
 * versions it is tested with.
 *
 * <h2>Draw and dump</h2>
 * <ul>
 *   <li>{@link org.krmdemo.core.plot} - plots ({@link org.krmdemo.core.plot.CuPlot}), 3D surfaces, LaTeX formulas
 *       ({@link org.krmdemo.core.plot.LaTeX}) and text as SVG with no fonts, PNG with no AWT;</li>
 *   <li>{@link org.krmdemo.core.dump} - any object as JSON or YAML ({@link org.krmdemo.core.dump.CuDump}) in plain
 *       text, ANSI colors, HTML or SVG; colored output of a command ({@link org.krmdemo.core.dump.CuAnsi}), recorded
 *       and played back; the difference of two values ({@link org.krmdemo.core.dump.CuReconcile}).</li>
 * </ul>
 *
 * <h2>Helpers around core Java</h2>
 * <ul>
 *   <li>{@link org.krmdemo.core.collect} - collectors and stream helpers for sorted and linked collections;</li>
 *   <li>{@link org.krmdemo.core.text} - strings, words and characters;</li>
 *   <li>{@link org.krmdemo.core.lang} - properties of any object;</li>
 *   <li>{@link org.krmdemo.core.io} - files, classpath resources and properties;</li>
 *   <li>{@link org.krmdemo.core.json} - JSON with Jackson, read-only properties;</li>
 *   <li>{@link org.krmdemo.core.reactive} - Mono and Flux: JSON files as a Flux, replays in time, values later;</li>
 *   <li>{@link org.krmdemo.core.time} - date-time parts for chronological lists and tables;</li>
 *   <li>{@link org.krmdemo.core.buildinfo} and {@link org.krmdemo.core.sysinfo} - build and runtime information.</li>
 * </ul>
 *
 * <h2>More</h2>
 * <ul>
 *   <li><a href="https://github.com/krm-demo/core-utils#readme">README</a> and
 *       <a href="https://github.com/krm-demo/core-utils/blob/main/examples/README.md">examples</a>
 *       with the code and what it makes;</li>
 *   <li><a href="https://krm-demo.github.io/core-utils/">the site map</a> of every page, and the
 *       <a href="https://krm-demo.github.io/core-utils/releases/index.html">releases</a>: the gallery, demo tests, tests,
 *       coverage and JavaDoc of every release (<a href="https://krm-demo.github.io/core-utils/latest/core-utils/index.html">the
 *       JavaDoc of the latest public release</a>);</li>
 *   <li><a href="https://krm-demo.github.io/core-utils/main/gallery/">gallery</a> of plots, formulas and terminals,
 *       and <a href="https://krm-demo.github.io/core-utils/main/th-tool/tests/#demo">demo tests</a>, each next to its
 *       source; <a href="https://krm-demo.github.io/core-utils/main/gallery/index.html#five-steps">a plot in five steps</a>, from one
 *       command line to a responsive SVG with a coordinate cross.</li>
 * </ul>
 * Every class page ends with a link to its source on GitHub and the results of its tests in the same build.
 */
package org.krmdemo.core;
