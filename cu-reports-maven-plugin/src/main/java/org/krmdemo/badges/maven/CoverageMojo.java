package org.krmdemo.badges.maven;

import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugins.annotations.LifecyclePhase;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;
import org.krmdemo.badges.report.CoverageReport;
import org.krmdemo.badges.report.CoverageReportPage;

import java.io.File;
import java.nio.file.Path;
import java.util.List;

/**
 * The coverage report: the XML report of JaCoCo ({@code jacoco:report}, {@code target/site/jacoco/jacoco.xml}) with
 * every source of the module as one HTML page without JavaScript, {@code target/reports/cu-coverage/index.html}.
 * Without the XML report (no tests ran, or no JaCoCo) it does nothing. Runs in {@code verify}, after
 * {@code jacoco:report} when that is bound to {@code test} or to {@code verify} before it.
 */
@Mojo(name = "coverage", defaultPhase = LifecyclePhase.VERIFY, threadSafe = true)
public class CoverageMojo extends AbstractMojo {

    /** the XML report of JaCoCo */
    @Parameter(property = "cu-reports.jacocoXml", defaultValue = "${project.build.directory}/site/jacoco/jacoco.xml")
    File jacocoXml;

    /** the directories of the sources, shown line by line */
    @Parameter(defaultValue = "${project.compileSourceRoots}", readonly = true)
    List<String> sourceRoots;

    /** the title of the page */
    @Parameter(property = "cu-reports.coverageTitle", defaultValue = "${project.artifactId} coverage")
    String title;

    /** the page */
    @Parameter(property = "cu-reports.coverageOutput", defaultValue = "${project.build.directory}/reports/cu-coverage/index.html")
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
        if (!jacocoXml.isFile()) {
            getLog().info("cu-reports: no JaCoCo XML report " + jacocoXml + " (run jacoco:report first)");
            return;
        }
        List<Path> sources = sourceRoots.stream().map(Path::of).toList();
        CoverageReportPage.write(title, CoverageReport.read(jacocoXml.toPath()), sources, output.toPath());
        getLog().info("The coverage report: " + output.toPath().toUri());
    }
}
