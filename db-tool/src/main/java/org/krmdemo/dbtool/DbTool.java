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
        "Runs SQL on any JDBC database and shows the result in the console, as HTML and as SVG."
    })
public class DbTool implements Runnable {

    @CommandLine.Spec
    CommandLine.Model.CommandSpec spec;

    /** db-tool or pg-tool */
    Profile profile = Profile.DB_TOOL;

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
        return commandLine(Profile.DB_TOOL);
    }

    /**
     * @param profile db-tool or pg-tool
     * @return the command line of that tool
     */
    public static CommandLine commandLine(Profile profile) {
        DbTool root = new DbTool();
        root.profile = profile;
        CommandLine cmd = new CommandLine(root);
        cmd.setCommandName(profile.name());
        cmd.getCommandSpec().usageMessage().description(profile.description());
        if (profile.postgresOnly()) {
            cmd.getSubcommands().get("query").getCommandSpec().usageMessage().footer(Profile.PG_FOOTER);
        }
        // a wrong command line: what is wrong, a suggestion, the synopsis and where the help is; never the whole help
        cmd.setParameterExceptionHandler((ex, args) -> {
            CommandLine sub = ex.getCommandLine();
            java.io.PrintWriter err = sub.getErr();
            err.println(ex.getMessage());
            CommandLine.UnmatchedArgumentException.printSuggestions(ex, err);
            err.print(sub.getHelp().synopsis(0));
            err.println("See '" + sub.getCommandSpec().qualifiedName() + " --help' for the options.");
            err.flush();
            return 2;
        });
        cmd.setExecutionExceptionHandler((ex, sub, parseResult) -> {
            sub.getErr().println(profile.name() + ": " + Errors.message(ex));
            String hint = Errors.hint(ex, profile.name());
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
        run(Profile.DB_TOOL, args);
    }

    /**
     * @param profile db-tool or pg-tool
     * @param args    the command line
     */
    public static void run(Profile profile, String... args) {
        // drivers that log through SLF4J: no notice about the missing logger in the middle of a table
        if (System.getProperty("slf4j.internal.verbosity") == null) {
            System.setProperty("slf4j.internal.verbosity", "ERROR");
        }
        System.exit(commandLine(profile).execute(args));
    }

    /**
     * The version for {@code --version}: from the build information in the jar
     * (see {@link org.krmdemo.core.buildinfo.MavenBuildInfo})
     */
    static class Version implements CommandLine.IVersionProvider {

        @CommandLine.Spec
        CommandLine.Model.CommandSpec spec;

        /** where the build writes the build information of db-tool */
        static final String BUILD_INFO = "/META-INF/maven/io.github.krm-demo/db-tool/maven-project.properties";

        @Override
        public String[] getVersion() {
            Map<String, String> props = CuProperties.propsMapResource(BUILD_INFO);
            return new String[] {
                (spec == null ? "db-tool" : spec.root().name()) + " " + props.getOrDefault("maven-project.version", "(unknown version)"),
                "built at " + props.getOrDefault("maven-project.build-date-time", "(unknown time)"),
                "Java " + Runtime.version() + " (" + System.getProperty("java.vendor") + ")"
            };
        }
    }
}
