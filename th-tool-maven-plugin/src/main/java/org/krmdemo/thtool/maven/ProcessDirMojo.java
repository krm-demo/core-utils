package org.krmdemo.thtool.maven;

import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugins.annotations.LifecyclePhase;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Copies a directory and renders its templates on the way, as th-tool process-dir --input-dir INPUT --output-dir
 * OUTPUT --clean-output does: the parameters inputDir, outputDir (default target/th-tool), cleanOutput, threads and
 * patterns.
 * Runs in generate-resources.
 * Examples: https://github.com/krm-demo/core-utils/blob/main/docs/th-tool-everywhere.md#maven
 */
@Mojo(name = "process-dir", defaultPhase = LifecyclePhase.GENERATE_RESOURCES, threadSafe = true)
public class ProcessDirMojo extends AbstractThToolMojo {

    /** the directory to copy and render */
    @Parameter(property = "th-tool.inputDir", required = true)
    protected File inputDir;

    /** where to write it */
    @Parameter(property = "th-tool.outputDir", defaultValue = "${project.build.directory}/th-tool", required = true)
    protected File outputDir;

    /** whether to empty the output directory first */
    @Parameter(property = "th-tool.cleanOutput", defaultValue = "true")
    protected boolean cleanOutput;

    /** how many files are rendered at once (default: the number of processors; 1: one after another) */
    @Parameter(property = "th-tool.threads")
    protected Integer threads;

    /** file-matcher patterns of the files to render (default: all of them) */
    @Parameter
    protected List<String> patterns;

    @Override
    protected List<String> commandArgs() throws MojoExecutionException {
        List<String> args = new ArrayList<>(List.of("process-dir",
            "--input-dir", inputDir.getAbsolutePath(), "--output-dir", outputDir.getAbsolutePath()));
        if (cleanOutput) {
            args.add("--clean-output");
        }
        if (threads != null) {
            args.add("--threads");
            args.add(String.valueOf(threads));
        }
        if (patterns != null) {
            args.addAll(patterns);
        }
        return args;
    }
}
