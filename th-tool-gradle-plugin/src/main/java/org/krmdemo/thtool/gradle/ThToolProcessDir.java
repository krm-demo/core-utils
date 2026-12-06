package org.krmdemo.thtool.gradle;

import org.gradle.work.DisableCachingByDefault;

import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.provider.ListProperty;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.InputDirectory;
import org.gradle.api.tasks.OutputDirectory;
import org.gradle.api.tasks.PathSensitive;
import org.gradle.api.tasks.PathSensitivity;
import org.gradle.api.tasks.TaskAction;

import java.util.ArrayList;
import java.util.List;

/**
 * Copies a directory and processes its templates on the way:
 * {@code th-tool process-dir --input-dir <inputDir> --output-dir <outputDir> --clean-output [patterns...]}.
 * <pre>
 * tasks.register&lt;org.krmdemo.thtool.gradle.ThToolProcessDir&gt;("site") {
 *     inputDir = layout.projectDirectory.dir("src/site")
 *     outputDir = layout.buildDirectory.dir("site")
 *     varsDir = layout.projectDirectory.dir("src/site-vars")
 * }
 * </pre>
 */
@DisableCachingByDefault(because = "a template may read anything (files, the environment, git), which Gradle cannot see")
public abstract class ThToolProcessDir extends ThToolTask {

    /** @return the directory to copy and process */
    @InputDirectory
    @PathSensitive(PathSensitivity.RELATIVE)
    public abstract DirectoryProperty getInputDir();

    /** @return where to write it (cleaned first) */
    @OutputDirectory
    public abstract DirectoryProperty getOutputDir();

    /** @return the file-matcher patterns of the files to process (default: all of them) */
    @Input
    public abstract ListProperty<String> getPatterns();

    @Override
    protected List<String> commandArgs() {
        List<String> args = new ArrayList<>(List.of("process-dir",
            "--input-dir", getInputDir().get().getAsFile().getAbsolutePath(),
            "--output-dir", getOutputDir().get().getAsFile().getAbsolutePath(),
            "--clean-output"));
        args.addAll(getPatterns().get());
        return args;
    }

    /** copies and processes the directory */
    @TaskAction
    public void process() {
        runThTool();
    }
}
