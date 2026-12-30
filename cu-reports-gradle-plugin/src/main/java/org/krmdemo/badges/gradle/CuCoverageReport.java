package org.krmdemo.badges.gradle;

import org.gradle.api.DefaultTask;
import org.gradle.api.file.ConfigurableFileCollection;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.InputFile;
import org.gradle.api.tasks.InputFiles;
import org.gradle.api.tasks.Internal;
import org.gradle.api.tasks.Optional;
import org.gradle.api.tasks.OutputFile;
import org.gradle.api.tasks.PathSensitive;
import org.gradle.api.tasks.PathSensitivity;
import org.gradle.api.tasks.TaskAction;
import org.gradle.work.DisableCachingByDefault;
import org.krmdemo.badges.report.CoverageReport;
import org.krmdemo.badges.report.ConsoleSummary;
import org.krmdemo.badges.report.CoverageReportPage;

import java.io.File;
import java.nio.file.Path;
import java.util.List;

/**
 * The coverage report: the XML report of JaCoCo with every source as one HTML page. Skipped when there is no XML
 * report (no tests ran).
 */
@DisableCachingByDefault(because = "a page is written in milliseconds, and it refers to files of the build")
public abstract class CuCoverageReport extends DefaultTask {

    /** the task: skipped without the XML report of JaCoCo */
    public CuCoverageReport() {
        onlyIf("there is a JaCoCo XML report", task -> getJacocoXml().isPresent()
            && getJacocoXml().get().getAsFile().isFile());
    }

    /** @return the title of the page */
    @Input
    public abstract Property<String> getTitle();

    /** @return the XML report of JaCoCo */
    @InputFile
    @Optional
    @PathSensitive(PathSensitivity.NONE)
    public abstract RegularFileProperty getJacocoXml();

    /** @return the directories of the sources, shown line by line */
    @InputFiles
    @PathSensitive(PathSensitivity.RELATIVE)
    public abstract ConfigurableFileCollection getSourceDirs();

    /** @return whether the totals are printed on the console above the link to the page (default: yes) */
    @Input
    public abstract Property<Boolean> getSummary();

    /**
     * @return whether the summary has colors: the plugin sets it from {@code --console} ({@code plain}: none) and the
     *         environment ({@code NO_COLOR}, {@code CI}, {@code TERM=dumb}: none)
     */
    @Internal
    public abstract Property<Boolean> getSummaryColors();

    /** @return how many files the summary lists, those with the most missed lines first (default 5; 0: none) */
    @Input
    public abstract Property<Integer> getSummaryFiles();

    /** @return the page */
    @OutputFile
    public abstract RegularFileProperty getOutputFile();

    /** writes the page */
    @TaskAction
    public void write() {
        List<Path> sources = getSourceDirs().getFiles().stream().map(File::toPath).toList();
        Path out = getOutputFile().get().getAsFile().toPath();
        CoverageReport report = CoverageReport.read(getJacocoXml().get().getAsFile().toPath());
        CoverageReportPage.write(getTitle().get(), report, sources, out);
        if (getSummary().get()) {
            ConsoleSummary.coverage(report, getSummaryFiles().get(), CuTestReport.style(getSummaryColors().get()))
                .forEach(getLogger()::lifecycle);
        }
        getLogger().lifecycle("The coverage report: {}", out.toUri());
    }
}
