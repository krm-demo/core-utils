package org.krmdemo.badges.maven;

import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugins.annotations.LifecyclePhase;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;
import org.krmdemo.badges.report.ConsoleSummary;
import org.krmdemo.badges.report.TestReportPage;
import org.krmdemo.badges.report.TestRun;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * The test report: the JUnit XML of Surefire ({@code target/surefire-reports}) and of Failsafe
 * ({@code target/failsafe-reports}) as one HTML page without JavaScript, {@code target/reports/cu-tests/index.html},
 * with its stylesheet next to it. A directory that is not there (the plugin did not run) is left out. Runs in
 * {@code verify}; after a build whose tests failed, {@code mvn cu-reports:tests} shows what the tests left.
 * <p>
 * The JUnit XML has no files that the tests published (pictures, text). JUnit's Open Test Reporting XML has them: when
 * {@link #openTestReports} holds such files, they are the runs instead of the JUnit XML.
 */
@Mojo(name = "tests", defaultPhase = LifecyclePhase.VERIFY, threadSafe = true)
public class TestsMojo extends AbstractMojo {

    /** the JUnit XML of Surefire */
    @Parameter(property = "cu-reports.surefireReports", defaultValue = "${project.build.directory}/surefire-reports")
    File surefireReports;

    /** the JUnit XML of Failsafe */
    @Parameter(property = "cu-reports.failsafeReports", defaultValue = "${project.build.directory}/failsafe-reports")
    File failsafeReports;

    /**
     * JUnit's Open Test Reporting XML, preferred over the JUnit XML when it is there: a file, or a directory with
     * {@code open-test-report*.xml} (a run {@code test}) or with subdirectories that have one (a run for each,
     * named by it). Surefire and Failsafe write it with
     * {@code junit.platform.reporting.open.xml.enabled=true} and
     * {@code junit.platform.reporting.output.dir=${project.build.directory}/open-test-report/<run>}.
     */
    @Parameter(property = "cu-reports.openTestReports", defaultValue = "${project.build.directory}/open-test-report")
    File openTestReports;

    /** the title of the page */
    @Parameter(property = "cu-reports.testsTitle", defaultValue = "${project.artifactId} tests")
    String title;

    /** every class and test open (by default only those that failed) */
    @Parameter(property = "cu-reports.expand", defaultValue = "false")
    boolean expand;

    /**
     * where the demo pages are, seen from the report: an {@code http(s)} or a relative address; the entry
     * {@code demo page} that a test publishes becomes a link under it. Empty (the default): it stays text
     */
    @Parameter(property = "cu-reports.demoBase", defaultValue = "")
    String demoBase;

    /**
     * by the names of runs: a run with a page of its own (an {@code http(s)} or a relative address), listed with its
     * numbers and counted in the totals, but its tests not shown here; {@code <runPages><it>../it/index.html</it></runPages>}
     */
    @Parameter
    java.util.Map<String, String> runPages;

    /**
     * Which JUnit tags get a button, in this order: {@code tag} or {@code tag=words on the button}, like
     * {@code <tagButtons><tagButton>db=Database</tagButton><tagButton>web</tagButton></tagButtons>} or
     * {@code -Dcu-reports.tagButtons=db=Database,web}; empty: a button for each tag the tests have, the most used first
     * (at most 8). The tags are in JUnit's Open Test Reporting XML only.
     */
    @Parameter(property = "cu-reports.tagButtons")
    java.util.List<String> tagButtons;

    /** the page */
    @Parameter(property = "cu-reports.testsOutput", defaultValue = "${project.build.directory}/reports/cu-tests/index.html")
    File output;

    /** print the totals on the console, above the link to the page */
    @Parameter(property = "cu-reports.summary", defaultValue = "true")
    boolean summary = true;

    /** Maven's own switch of colors: {@code always}, {@code never} or {@code auto} */
    @Parameter(property = "style.color", defaultValue = "auto")
    String styleColor = "auto";

    /** false with {@code -B} (batch mode): then the summary is plain text */
    @Parameter(defaultValue = "${settings.interactiveMode}", readonly = true)
    boolean interactive = true;

    /** skip this goal */
    @Parameter(property = "cu-reports.skip", defaultValue = "false")
    boolean skip;

    @Override
    public void execute() {
        if (skip) {
            getLog().info("cu-reports: skipped");
            return;
        }
        List<TestRun> runs = openTestRuns();
        if (!runs.isEmpty()) {
            getLog().info("cu-reports: the Open Test Reporting XML in " + openTestReports);
        } else {
            if (surefireReports.isDirectory()) {
                runs.add(TestRun.read("test", surefireReports.toPath()));
            }
            if (failsafeReports.isDirectory()) {
                runs.add(TestRun.read("integration-test", failsafeReports.toPath()));
            }
        }
        if (runs.isEmpty()) {
            getLog().info("cu-reports: no test results in " + surefireReports + " or " + failsafeReports);
            return;
        }
        TestReportPage.write(title, runs, output.toPath(), new TestReportPage.Options(expand, demoBase, runPages,
            tagButtons == null ? java.util.List.of() : tagButtons));
        if (summary) {
            ConsoleSummary.tests(runs, SummaryStyle.of(styleColor, interactive)).forEach(getLog()::info);
        }
        getLog().info("The test report: " + output.toPath().toUri());
    }

    /** the runs of {@link #openTestReports}: none when it is not there */
    private List<TestRun> openTestRuns() {
        Path path = openTestReports.toPath();
        List<TestRun> runs = new ArrayList<>();
        if (Files.isRegularFile(path)) {
            runs.add(TestRun.read("test", path));
            return runs;
        }
        TestRun.openXml(path).ifPresent(xml -> runs.add(TestRun.read("test", xml)));
        if (Files.isDirectory(path)) {
            try (Stream<Path> dirs = Files.list(path)) {
                for (Path dir : dirs.filter(Files::isDirectory).sorted(
                    Comparator.comparing((Path d) -> !d.getFileName().toString().equals("test")).thenComparing(Path::toString)).toList()) {
                    TestRun.openXml(dir).ifPresent(xml -> runs.add(TestRun.read(dir.getFileName().toString(), xml)));
                }
            } catch (IOException ioEx) {
                throw new UncheckedIOException("could not read " + path, ioEx);
            }
        }
        return runs;
    }
}
