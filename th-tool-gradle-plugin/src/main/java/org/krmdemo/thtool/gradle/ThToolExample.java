package org.krmdemo.thtool.gradle;

import org.gradle.work.DisableCachingByDefault;

import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.InputFile;
import org.gradle.api.tasks.Optional;
import org.gradle.api.tasks.OutputFile;
import org.gradle.api.tasks.PathSensitive;
import org.gradle.api.tasks.PathSensitivity;
import org.gradle.api.tasks.TaskAction;

import java.util.ArrayList;
import java.util.List;

/**
 * Renders an example page of th-tool: {@code th-tool example <example> [--input <input>] [--title <title>] --output <output>}.
 * <pre>
 * tasks.register&lt;org.krmdemo.thtool.gradle.ThToolExample&gt;("coverageOfAll") {
 *     example = "jacoco-coverage"
 *     input = layout.buildDirectory.file("reports/jacoco/all/all.xml")
 *     output = layout.buildDirectory.file("pages/coverage.html")
 * }
 * </pre>
 */
@DisableCachingByDefault(because = "a template may read anything (files, the environment, git), which Gradle cannot see")
public abstract class ThToolExample extends ThToolTask {

    /** @return the example: {@code runtime-info}, {@code build-info} or {@code jacoco-coverage} */
    @Input
    public abstract Property<String> getExample();

    /** @return what to render: a jar for {@code build-info}, a JaCoCo XML report for {@code jacoco-coverage} */
    @Optional
    @InputFile
    @PathSensitive(PathSensitivity.NONE)
    public abstract RegularFileProperty getInput();

    /** @return the title of the page (default: chosen by the example) */
    @Optional
    @Input
    public abstract Property<String> getTitle();

    /** @return the HTML file to write */
    @OutputFile
    public abstract RegularFileProperty getOutput();

    @Override
    protected List<String> commandArgs() {
        List<String> args = new ArrayList<>(List.of("example", getExample().get()));
        if (getInput().isPresent()) {
            args.addAll(List.of("--input", getInput().get().getAsFile().getAbsolutePath()));
        }
        if (getTitle().isPresent()) {
            args.addAll(List.of("--title", getTitle().get()));
        }
        args.addAll(List.of("--output", getOutput().get().getAsFile().getAbsolutePath()));
        return args;
    }

    /** renders the page */
    @TaskAction
    public void render() {
        runThTool();
        getLogger().lifecycle("th-tool example {}: {}", getExample().get(), getOutput().get().getAsFile().toURI());
    }
}
