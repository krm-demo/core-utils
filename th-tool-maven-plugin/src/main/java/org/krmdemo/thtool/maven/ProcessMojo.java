package org.krmdemo.thtool.maven;

import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugins.annotations.LifecyclePhase;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Renders templates: {@code th-tool process [--output OUTPUT] TEMPLATE...}.
 * <pre>
 * &lt;execution&gt;
 *   &lt;id&gt;readme&lt;/id&gt;
 *   &lt;goals&gt;&lt;goal&gt;process&lt;/goal&gt;&lt;/goals&gt;
 *   &lt;configuration&gt;
 *     &lt;templates&gt;&lt;template&gt;README.md.th&lt;/template&gt;&lt;/templates&gt;
 *     &lt;output&gt;README.md&lt;/output&gt;
 *   &lt;/configuration&gt;
 * &lt;/execution&gt;
 * </pre>
 */
@Mojo(name = "process", defaultPhase = LifecyclePhase.GENERATE_RESOURCES, threadSafe = true)
public class ProcessMojo extends AbstractThToolMojo {

    /** the templates ({@code *.th}) */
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
