package org.krmdemo.thtool.maven;

import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugins.annotations.LifecyclePhase;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Renders templates, as th-tool process --output OUTPUT TEMPLATE... does: the parameters templates (one template
 * element each) and output (a file or a directory). Runs in generate-resources.
 * Examples: https://github.com/krm-demo/core-utils/blob/main/docs/th-tool-everywhere.md#maven
 */
@Mojo(name = "process", defaultPhase = LifecyclePhase.GENERATE_RESOURCES, threadSafe = true)
public class ProcessMojo extends AbstractThToolMojo {

    /** the templates (*.th) */
    @Parameter(required = true)
    protected List<File> templates;

    /** the file (one template) or the directory (several) to write; without it the result goes to the build output */
    @Parameter(property = "th-tool.output")
    protected File output;

    @Override
    protected List<String> commandArgs() throws MojoExecutionException {
        List<String> args = new ArrayList<>(List.of("process"));
        if (output != null) {
            args.add("--output");
            args.add(output.getAbsolutePath());
        }
        for (File template : templates) {
            args.add(template.getAbsolutePath());
        }
        return args;
    }
}
