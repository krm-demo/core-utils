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
import org.krmdemo.badges.report.TestReportPage;
import org.krmdemo.badges.report.TestRun;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The test report: the runs (a name and the JUnit XML of a test task, a {@code TEST-*.xml} file or a directory of
 * them, or an Open Test Reporting XML file) as one HTML page. A run without results (the task did not run) is left out.
 */
@DisableCachingByDefault(because = "a page is written in milliseconds, and it refers to files of the build")
public abstract class CuTestReport extends DefaultTask {

    /** @return the title of the page */
    @Input
    public abstract Property<String> getTitle();

    /** @return whether every class and test is open (by default only those that failed) */
    @Input
    public abstract Property<Boolean> getExpand();

    /** @return the runs by name, in the order they were put: a file or a directory of JUnit XML */
    @Internal
    public abstract MapProperty<String, File> getRuns();

    /** @return the files of the runs, for up-to-date checks */
    @InputFiles
    @PathSensitive(PathSensitivity.RELATIVE)
    public abstract ConfigurableFileCollection getRunFiles();

    /** @return the page */
    @OutputFile
    public abstract RegularFileProperty getOutputFile();

    /** writes the page */
    @TaskAction
    public void write() {
        List<TestRun> runs = new ArrayList<>();
        for (Map.Entry<String, File> run : getRuns().get().entrySet()) {
            if (run.getValue().exists()) {
                runs.add(TestRun.read(run.getKey(), run.getValue().toPath()));
            }
        }
        Path out = getOutputFile().get().getAsFile().toPath();
        TestReportPage.write(getTitle().get(), runs, out, getExpand().get());
        getLogger().lifecycle("The test report: {}", out.toUri());
    }
}
