package org.krmdemo.thtool.gradle;

import org.gradle.work.DisableCachingByDefault;

import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.Optional;
import org.gradle.api.tasks.TaskAction;
import org.gradle.api.tasks.options.Option;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Runs any command line of <b>{@code th-tool}</b>: the arguments are exactly what follows {@code th-tool} in a shell,
 * one string per argument (no quotes for a shell are needed). So every example of {@code th-tool --help} works here:
 * <pre>
 * // th-tool eval '1 + 2 * 3'
 * tasks.register&lt;org.krmdemo.thtool.gradle.ThTool&gt;("calc") {
 *     args("eval", "1 + 2 * 3")
 * }
 * // th-tool process README.md.th --output README.md
 * tasks.register&lt;org.krmdemo.thtool.gradle.ThTool&gt;("readme") {
 *     args("process", "README.md.th", "--output", "README.md")
 *     inputs.file("README.md.th")
 *     outputs.file("README.md")
 * }
 * </pre>
 * What th-tool prints goes to the output of the build. Relative paths start in the directory of the project
 * ({@code workingDir} changes it). Gradle cannot know which files a command line reads and writes: declare them with
 * {@code inputs} and {@code outputs}, as above, and the task is up to date when they have not changed.
 * <p>From the shell, without a line in the build: the task {@code thTool} of the plugin takes the command line as
 * typed after {@code th-tool}, with the quotes of a shell:</p>
 * <pre>
 * gradle -q thTool --args="eval '1 + 2 * 3'"
 * gradle -q thTool --args=--version
 * </pre>
 */
@DisableCachingByDefault(because = "a template may read anything (files, the environment, git), which Gradle cannot see")
public abstract class ThTool extends ThToolTask {

    /** @return the command line of th-tool, like {@code [eval, 1 + 2 * 3]} */
    @Input
    public abstract ListProperty<String> getArgs();

    /**
     * @param args more arguments of th-tool
     * @return this task
     */
    public ThTool args(String... args) {
        getArgs().addAll(Arrays.asList(args));
        return this;
    }

    /**
     * @return a command line as typed after {@code th-tool} in a shell (quotes included), after {@link #getArgs()};
     *         the option {@code --args} of the task: {@code gradle thTool --args="eval '1 + 2 * 3'"}
     */
    @Input
    @Optional
    @Option(option = "args", description = "the arguments of th-tool, as typed after th-tool in a shell")
    public abstract Property<String> getCommandLine();

    @Override
    protected List<String> commandArgs() {
        List<String> all = new ArrayList<>(getArgs().get());
        if (getCommandLine().isPresent()) {
            all.addAll(ShellWords.split(getCommandLine().get()));
        }
        return all;
    }

    /** runs th-tool */
    @TaskAction
    public void run() {
        runThTool();
    }
}
