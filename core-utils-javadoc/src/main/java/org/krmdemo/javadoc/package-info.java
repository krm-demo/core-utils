/**
 * Inline JavaDoc tags that make the API documentation self-contained:
 * <ul>
 *   <li>{@code {@cu.src}} - {@link org.krmdemo.javadoc.SrcTaglet a link to the source on GitHub};</li>
 *   <li>{@code {@cu.tested}} - {@link org.krmdemo.javadoc.TestedTaglet test results of the same build};</li>
 *   <li>{@code {@cu.img path}} - {@link org.krmdemo.javadoc.ImgTaglet an image inside the page};</li>
 *   <li>{@code {@cu.latex formula}}, {@code {@cu.latex.block formula}} - {@link org.krmdemo.javadoc.LaTeXTaglet LaTeX};</li>
 *   <li>{@code {@cu.dot graph}} - {@link org.krmdemo.javadoc.DotTaglet a Graphviz graph}.</li>
 * </ul>
 * Use with Gradle:
 * {@snippet lang = "kotlin" :
 * val taglets by configurations.creating
 * dependencies { taglets("io.github.krm-demo:core-utils-javadoc:<version>") }
 * tasks.javadoc {
 *     (options as StandardJavadocDocletOptions).apply {
 *         tagletPath = taglets.files.toList()
 *         taglets("org.krmdemo.javadoc.SrcTaglet", "org.krmdemo.javadoc.TestedTaglet",
 *             "org.krmdemo.javadoc.ImgTaglet", "org.krmdemo.javadoc.LaTeXTaglet",
 *             "org.krmdemo.javadoc.LaTeXTaglet$Block", "org.krmdemo.javadoc.DotTaglet")
 *         jFlags("-Dcu.repo.url=https://github.com/owner/repo", "-Dcu.repo.ref=v1.0",
 *             "-Dcu.repo.root=" + rootDir, "-Dcu.test.results=" + file("build/test-results/test"))
 *     }
 * }
 * }
 * The pages also need {@code cu-javadoc.js} and {@code cu-javadoc.css} from this jar
 * ({@code --add-script}, {@code --add-stylesheet}) to draw formulas and graphs.
 */
package org.krmdemo.javadoc;
