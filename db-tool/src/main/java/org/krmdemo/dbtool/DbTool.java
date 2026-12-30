package org.krmdemo.dbtool;

import org.krmdemo.core.io.CuProperties;
import picocli.CommandLine;
import picocli.CommandLine.Command;

import java.util.Map;

/**
 * {@code db-tool}, a sibling of {@code th-tool}: runs SQL on any JDBC database and shows the result in the console,
 * as HTML and as SVG. This is its first step (#303): it builds, answers {@code --help} and {@code --version},
 * and has no commands yet. The plan is in #301.
 */
@Command(name = "db-tool", mixinStandardHelpOptions = true, versionProvider = DbTool.Version.class,
    description = {
        "Runs SQL on any JDBC database and shows the result in the console, as HTML and as SVG.",
        "Not ready yet: the commands come with the next steps of https://github.com/krm-demo/core-utils/issues/301"
    })
public class DbTool implements Runnable {

    @CommandLine.Spec
    CommandLine.Model.CommandSpec spec;

    /**
     * Without a command: the help.
     */
    @Override
    public void run() {
        spec.commandLine().usage(spec.commandLine().getOut());
    }

    /**
     * @param args the command line
     * @return the exit code: 0 when all went well, 2 for wrong options
     */
    static int execute(String... args) {
        return new CommandLine(new DbTool()).execute(args);
    }

    /**
     * @param args the command line
     */
    public static void main(String... args) {
        System.exit(execute(args));
    }

    /**
     * The version for {@code --version}: from the build information in the jar
     * (see {@link org.krmdemo.core.buildinfo.MavenBuildInfo})
     */
    static class Version implements CommandLine.IVersionProvider {

        /** where the build writes the build information of db-tool */
        static final String BUILD_INFO = "/META-INF/maven/io.github.krm-demo/db-tool/maven-project.properties";

        @Override
        public String[] getVersion() {
            Map<String, String> props = CuProperties.propsMapResource(BUILD_INFO);
            return new String[] {
                "db-tool " + props.getOrDefault("maven-project.version", "(unknown version)"),
                "built at " + props.getOrDefault("maven-project.build-date-time", "(unknown time)"),
                "Java " + Runtime.version() + " (" + System.getProperty("java.vendor") + ")"
            };
        }
    }
}
