package org.krmdemo.thtool.maven;

import org.apache.maven.artifact.Artifact;
import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugins.annotations.Parameter;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Runs <b>{@code th-tool}</b> in a separate JVM: the Java that runs Maven, the jars of this plugin's dependencies
 * (th-tool of the version of the plugin), the directory of the Maven module as the current directory. What th-tool
 * prints goes to the output of the build; a non-zero exit code fails the build.
 */
public abstract class AbstractThToolMojo extends AbstractMojo {

    /** the main class of th-tool */
    public static final String MAIN_CLASS = "org.krmdemo.thtool.ThymeleafTool";

    /** the jars of this plugin and its dependencies */
    @Parameter(defaultValue = "${plugin.artifacts}", readonly = true, required = true)
    protected List<Artifact> pluginArtifacts;

    /**
     * where th-tool runs and relative paths start: the directory of the Maven module, or the current directory
     * when there is no {@code pom.xml} ({@code mvn io.github.krm-demo:th-tool-maven-plugin:<version>:run ...})
     */
    @Parameter(defaultValue = "${project.basedir}")
    protected File workingDirectory;

    /** a directory of variables ({@code var-person.json} is the variable {@code person}) */
    @Parameter(property = "th-tool.varsDir")
    protected File varsDir;

    /** skips the goal */
    @Parameter(property = "th-tool.skip", defaultValue = "false")
    protected boolean skip;

    /**
     * @return the command of th-tool with its arguments, like {@code [eval, 1 + 2]}
     * @throws MojoExecutionException when the configuration is wrong
     */
    protected abstract List<String> commandArgs() throws MojoExecutionException;

    @Override
    public void execute() throws MojoExecutionException, MojoFailureException {
        if (skip) {
            getLog().info("th-tool is skipped");
            return;
        }
        List<String> args = new ArrayList<>();
        if (varsDir != null) {
            args.add("--vars-dir");
            args.add(varsDir.getAbsolutePath());
        }
        args.addAll(commandArgs());
        int exitCode = runThTool(args);
        if (exitCode != 0) {
            throw new MojoFailureException("th-tool " + String.join(" ", args) + " failed with exit code " + exitCode
                + (exitCode == 2 ? " (a wrong command line: see the error above)" : " (see the error above)"));
        }
    }

    /**
     * @param args the arguments of th-tool
     * @return the exit code of th-tool
     * @throws MojoExecutionException when the JVM cannot be started
     */
    protected int runThTool(List<String> args) throws MojoExecutionException {
        List<String> command = new ArrayList<>();
        command.add(Path.of(System.getProperty("java.home"), "bin", "java").toString());
        command.add("-cp");
        command.add(pluginArtifacts.stream().map(Artifact::getFile).filter(f -> f != null && f.getName().endsWith(".jar"))
            .map(File::getAbsolutePath).collect(Collectors.joining(File.pathSeparator)));
        command.add(MAIN_CLASS);
        command.addAll(args);
        getLog().debug("th-tool: " + command);
        try {
            File dir = workingDirectory != null ? workingDirectory : new File(System.getProperty("user.dir"));
            Process process = new ProcessBuilder(command).directory(dir).inheritIO().start();
            return process.waitFor();
        } catch (IOException ex) {
            throw new MojoExecutionException("cannot start the JVM of th-tool: " + ex.getMessage(), ex);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new MojoExecutionException("th-tool is interrupted", ex);
        }
    }
}
