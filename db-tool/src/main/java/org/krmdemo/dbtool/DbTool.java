package org.krmdemo.dbtool;

import org.krmdemo.core.io.CuProperties;
import picocli.CommandLine;
import picocli.CommandLine.Command;

import java.util.Map;

/**
 * {@code db-tool}, a sibling of {@code th-tool}: runs SQL on any JDBC database and shows the result in the console,
 * as HTML and as SVG. The plan and its steps are in #301; today it has the command {@code query} (#304).
 */
@Command(name = "db-tool", mixinStandardHelpOptions = true, versionProvider = DbTool.Version.class,
    subcommands = QueryCommand.class,
    description = {
        "Runs SQL on any JDBC database and shows the result in the console, as HTML and as SVG.",
        "Being built: the plan and its steps are in https://github.com/krm-demo/core-utils/issues/301"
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
        return commandLine().execute(args);
    }

    /**
     * @return the command line of db-tool, with the error handler that prints what went wrong and a hint,
     *         never a stack trace
     */
    static CommandLine commandLine() {
        CommandLine cmd = new CommandLine(new DbTool());
        cmd.setExecutionExceptionHandler((ex, sub, parseResult) -> {
            sub.getErr().println("db-tool: " + Errors.message(ex));
            String hint = Errors.hint(ex);
            if (hint != null) {
                sub.getErr().println("hint: " + hint);
            }
            sub.getErr().flush();
            return 1;
        });
        return cmd;
    }

    /**
     * @param args the command line
     */
    public static void main(String... args) {
        // drivers that log through SLF4J: no notice about the missing logger in the middle of a table
        if (System.getProperty("slf4j.internal.verbosity") == null) {
            System.setProperty("slf4j.internal.verbosity", "ERROR");
        }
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
