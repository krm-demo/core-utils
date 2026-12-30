/**
 * th-tool: a command line for <a href="https://www.thymeleaf.org/">Thymeleaf</a> templates (Markdown, HTML, SVG, any
 * text) and expressions, with every utility of core-utils one variable away: {@code cu}.
 * {@snippet lang = "shell" :
 * th-tool eval "cu.plot().function('x^2 - 2x - 3').markIntercepts().responsive().crosshair().svg()" > parabola.svg
 * th-tool --vars-dir vars process-dir --input-dir src --output-dir site
 * }
 * {@link org.krmdemo.thtool.ThymeleafTool} is the command line and its Java API.
 * <p>See what it makes, each picture next to the template or the code that made it:</p>
 * <ul>
 *   <li><a href="https://krm-demo.github.io/core-utils/main/gallery/index.html#five-steps">a plot in five steps</a>: one command line,
 *       a template, a responsive SVG, a coordinate cross;</li>
 *   <li>the <a href="https://krm-demo.github.io/core-utils/main/gallery/">gallery</a> of plots, formulas and
 *       terminals, and the <a href="https://krm-demo.github.io/core-utils/main/th-tool/tests/#demo">demo tests</a>;</li>
 *   <li><a href="https://krm-demo.github.io/core-utils/main/viewport/">SVG and the viewport</a>, live;</li>
 *   <li>the <a href="https://github.com/krm-demo/core-utils/blob/main/th-tool/README.md">README</a> with every command
 *       and its help, and <a href="https://github.com/krm-demo/core-utils/blob/main/docs/th-tool.md">the guide</a>.</li>
 * </ul>
 */
package org.krmdemo.thtool;
