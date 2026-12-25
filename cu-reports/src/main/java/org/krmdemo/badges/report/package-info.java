/**
 * The reports of a build as HTML pages without JavaScript, from the XML that JUnit and JaCoCo write:
 * <ul>
 *   <li>{@link org.krmdemo.badges.report.TestRun} and {@link org.krmdemo.badges.report.TestReportPage} - the tests
 *   from the <a href="https://github.com/ota4j-team/open-test-reporting">Open Test Reporting</a> XML of JUnit (with
 *   what the tests published), or from the ordinary JUnit XML that Maven Surefire and Gradle write ({@code TEST-*.xml}
 *   in {@code target/surefire-reports} or {@code build/test-results/test}, nothing to configure): each
 *   run (Gradle task), each class a section that opens, failures open with their stack traces, the files and values
 *   the tests published (pictures shown, text inline), and buttons for all, failed and skipped tests;</li>
 *   <li>{@link org.krmdemo.badges.report.CoverageReport} and {@link org.krmdemo.badges.report.CoverageReportPage} -
 *   the coverage from the JaCoCo XML report with every source in the same page: the lines colored, the missed
 *   branches written at the end of their line, the methods that miss something linked to their lines;</li>
 *   <li>{@link org.krmdemo.badges.report.Reports} - the command line for a build tool.</li>
 * </ul>
 * The build of core-utils publishes them for every module on
 * <a href="https://krm-demo.github.io/core-utils/main/">the GitHub Pages of main</a> (Gradle tasks
 * {@code testReport} and {@code coverageReport}). They need the JDK only. A page links its stylesheet, a file next
 * to it, and has no {@code <style>}, no {@code style="…"} and no script: it keeps its look behind the
 * Content-Security-Policy of Jenkins. Publish the folder, not only {@code index.html}. One look, light.
 */
package org.krmdemo.badges.report;
