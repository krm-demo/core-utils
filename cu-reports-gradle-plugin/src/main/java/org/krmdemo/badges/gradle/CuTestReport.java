package org.krmdemo.badges.gradle;

import org.gradle.api.DefaultTask;
import org.gradle.api.file.ConfigurableFileCollection;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.MapProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.InputFiles;
import org.gradle.api.tasks.Internal;
import org.gradle.api.tasks.OutputFile;
import org.gradle.api.tasks.PathSensitive;
import org.gradle.api.tasks.PathSensitivity;
import org.gradle.api.tasks.TaskAction;
import org.gradle.work.DisableCachingByDefault;
import org.krmdemo.badges.report.ConsoleSummary;
import org.krmdemo.badges.report.TestReportPage;
import org.krmdemo.badges.report.TestRun;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The test report: the runs (a name and the JUnit XML of a test task, a {@code TEST-*.xml} file or a directory of
 * them, or an Open Test Reporting XML file) as one HTML page, with its stylesheet next to it. A run whose directory of
 * {@link #getOpenXmlDirs()} holds an {@code open-test-report*.xml} is read from that instead, with the files its tests
 * published. A run without results (the task did not run) is left out.
 */
@DisableCachingByDefault(because = "a page is written in milliseconds, and it refers to files of the build")
public abstract class CuTestReport extends DefaultTask {

    /** @return the title of the page */
    @Input
    public abstract Property<String> getTitle();

    /** @return whether every class and test is open (by default only those that failed) */
    @Input
    public abstract Property<Boolean> getExpand();

    /**
     * @return where the demo pages are, seen from the report: an {@code http(s)} or a relative address; the entry
     *         {@code demo page} that a test publishes becomes a link under it. Empty (the default): it stays text
     */
    @Input
    public abstract Property<String> getDemoBase();

    /**
     * @return by the names of runs: a run with a page of its own (an {@code http(s)} or a relative address), listed
     *         with its numbers and counted in the totals, but its tests not shown here
     */
    @Input
    public abstract MapProperty<String, String> getRunPages();

    /**
     * @return which JUnit tags get a button, in this order: {@code tag} or {@code tag=words on the button}; empty (the
     *         default): a button for each tag the tests have, the most used first (at most 8). {@code demo} and
     *         {@code regular} change the words of those buttons. The tags are in JUnit's Open Test Reporting XML only
     */
    @Input
    public abstract org.gradle.api.provider.ListProperty<String> getTagButtons();

    /** @return the runs by name, in the order they were put: a file or a directory of JUnit XML */
    @Internal
    public abstract MapProperty<String, File> getRuns();

    /**
     * @return by the names of {@link #getRuns()}: where the run may have left JUnit's Open Test Reporting XML
     *         ({@code junit.platform.reporting.output.dir}); preferred over the JUnit XML when it is there
     */
    @Internal
    public abstract MapProperty<String, File> getOpenXmlDirs();

    /** @return the files of the runs, for up-to-date checks */
    @InputFiles
    @PathSensitive(PathSensitivity.RELATIVE)
    public abstract ConfigurableFileCollection getRunFiles();

    /** @return whether the totals are printed on the console above the link to the page (default: yes) */
    @Input
    public abstract Property<Boolean> getSummary();

    /**
     * @return whether the summary has colors: the plugin sets it from {@code --console} ({@code plain}: none) and the
     *         environment ({@code NO_COLOR}, {@code CI}, {@code TERM=dumb}: none)
     */
    @Internal
    public abstract Property<Boolean> getSummaryColors();

    /** @return the page */
    @OutputFile
    public abstract RegularFileProperty getOutputFile();

    /** writes the page */
    @TaskAction
    public void write() {
        List<TestRun> runs = new ArrayList<>();
        Map<String, File> openXmlDirs = getOpenXmlDirs().getOrElse(Map.of());
        for (Map.Entry<String, File> run : getRuns().get().entrySet()) {
            java.util.Optional<Path> openXml = openXmlDirs.containsKey(run.getKey())
                ? TestRun.openXml(openXmlDirs.get(run.getKey()).toPath()) : java.util.Optional.empty();
            if (openXml.isPresent()) {
                runs.add(TestRun.read(run.getKey(), openXml.get()));
            } else if (run.getValue().exists()) {
                runs.add(TestRun.read(run.getKey(), run.getValue().toPath()));
            }
        }
        Path out = getOutputFile().get().getAsFile().toPath();
        TestReportPage.write(getTitle().get(), runs, out,
            new TestReportPage.Options(getExpand().get(), getDemoBase().get(), getRunPages().get(), getTagButtons().get()));
        if (getSummary().get()) {
            ConsoleSummary.tests(runs, style(getSummaryColors().get())).forEach(getLogger()::lifecycle);
        }
        getLogger().lifecycle("The test report: {}", out.toUri());
    }

    static ConsoleSummary.Style style(boolean colors) {
        return colors ? ConsoleSummary.Style.COLOR : ConsoleSummary.Style.PLAIN;
    }
}
