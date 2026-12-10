package org.krmdemo.badges.maven;

import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugins.annotations.LifecyclePhase;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;
import org.krmdemo.badges.report.TestReportPage;
import org.krmdemo.badges.report.TestRun;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * The test report: the JUnit XML of Surefire ({@code target/surefire-reports}) and of Failsafe
 * ({@code target/failsafe-reports}) as one HTML page without JavaScript, {@code target/reports/cu-tests/index.html}.
 * A directory that is not there (the plugin did not run) is left out. Runs in {@code verify}; after a build whose
 * tests failed, {@code mvn cu-reports:tests} shows what the tests left.
 */
@Mojo(name = "tests", defaultPhase = LifecyclePhase.VERIFY, threadSafe = true)
public class TestsMojo extends AbstractMojo {

    /** the JUnit XML of Surefire */
    @Parameter(property = "cu-reports.surefireReports", defaultValue = "${project.build.directory}/surefire-reports")
    File surefireReports;

    /** the JUnit XML of Failsafe */
    @Parameter(property = "cu-reports.failsafeReports", defaultValue = "${project.build.directory}/failsafe-reports")
    File failsafeReports;

    /** the title of the page */
    @Parameter(property = "cu-reports.testsTitle", defaultValue = "${project.artifactId} tests")
    String title;

    /** every class and test open (by default only those that failed) */
    @Parameter(property = "cu-reports.expand", defaultValue = "false")
    boolean expand;

    /** the page */
    @Parameter(property = "cu-reports.testsOutput", defaultValue = "${project.build.directory}/reports/cu-tests/index.html")
    File output;

    /** skip this goal */
    @Parameter(property = "cu-reports.skip", defaultValue = "false")
    boolean skip;

    @Override
    public void execute() {
        if (skip) {
            getLog().info("cu-reports: skipped");
            return;
        }
        List<TestRun> runs = new ArrayList<>();
        if (surefireReports.isDirectory()) {
            runs.add(TestRun.read("test", surefireReports.toPath()));
        }
        if (failsafeReports.isDirectory()) {
            runs.add(TestRun.read("integration-test", failsafeReports.toPath()));
        }
        if (runs.isEmpty()) {
            getLog().info("cu-reports: no test results in " + surefireReports + " or " + failsafeReports);
            return;
        }
        TestReportPage.write(title, runs, output.toPath(), expand);
        getLog().info("The test report: " + output.toPath().toUri());
    }
}
