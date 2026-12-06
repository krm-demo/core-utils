package org.krmdemo.thtool.gradle;

import org.gradle.work.DisableCachingByDefault;

import org.gradle.api.DefaultTask;
import org.gradle.api.file.ConfigurableFileCollection;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.tasks.Classpath;
import org.gradle.api.tasks.Internal;
import org.gradle.api.tasks.InputDirectory;
import org.gradle.api.tasks.Optional;
import org.gradle.api.tasks.PathSensitive;
import org.gradle.api.tasks.PathSensitivity;
import org.gradle.process.ExecOperations;

import javax.inject.Inject;
import java.util.ArrayList;
import java.util.List;

/**
 * A task that runs <b>{@code th-tool}</b> in a separate JVM, with the classpath of the configuration
 * {@value ThToolPlugin#CONFIGURATION}. Its subclasses give the command and its arguments.
 */
@DisableCachingByDefault(because = "a template may read anything (files, the environment, git), which Gradle cannot see")
public abstract class ThToolTask extends DefaultTask {

    /** the main class of th-tool */
    public static final String MAIN_CLASS = "org.krmdemo.thtool.ThymeleafTool";

    /** @return th-tool with its dependencies */
    @Classpath
    public abstract ConfigurableFileCollection getThToolClasspath();

    /** @return a directory of variables ({@code var-*.json}, {@code var-*.properties}) for the templates */
    @Optional
    @InputDirectory
    @PathSensitive(PathSensitivity.RELATIVE)
    public abstract DirectoryProperty getVarsDir();

    /**
     * @return the directory th-tool runs in, where relative paths of its arguments start
     * (default: the directory of the project)
     */
    @Internal
    public abstract DirectoryProperty getWorkingDir();

    /** @return runs the JVM of th-tool */
    @Inject
    protected abstract ExecOperations getExecOperations();

    /** @return the command of th-tool with its arguments, like {@code [example, runtime-info, --output, ...]} */
    protected abstract List<String> commandArgs();

    /** @return all arguments of th-tool: the variables, then the command */
    List<String> thToolArgs() {
        List<String> args = new ArrayList<>();
        if (getVarsDir().isPresent()) {
            args.add("--vars-dir");
            args.add(getVarsDir().get().getAsFile().getAbsolutePath());
        }
        args.addAll(commandArgs());
        return args;
    }

    /** runs th-tool; a non-zero exit code fails the task */
    protected void runThTool() {
        List<String> args = thToolArgs();
        getLogger().info("th-tool {}", args);
        getExecOperations().javaexec(spec -> {
            spec.setClasspath(getThToolClasspath());
            spec.getMainClass().set(MAIN_CLASS);
            spec.setArgs(args);
            spec.setWorkingDir(getWorkingDir().get().getAsFile());
        }).assertNormalExitValue();
    }
}
