/**
 * Badges from build results: versions, Maven Central, test results (JUnit XML) and coverage (JaCoCo XML),
 * as <a href="https://shields.io">shields.io</a> links, Markdown, HTML, or SVG drawn locally.
 * <ul>
 *   <li>{@link org.krmdemo.badges.Badge} - one badge and its four forms;</li>
 *   <li>{@link org.krmdemo.badges.Badges} - ready-made badges for a project;</li>
 *   <li>{@link org.krmdemo.badges.Coverage}, {@link org.krmdemo.badges.TestSummary} - the numbers behind them;</li>
 *   <li>{@link org.krmdemo.badges.report} - the test and coverage reports themselves, each one HTML page.</li>
 * </ul>
 * In th-tool templates the same badges are available as {@code badges}, like {@code [(${badges.coverage().svg()})]}.
 */
package org.krmdemo.badges;
