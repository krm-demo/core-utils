package org.krmdemo.thtool;

import org.krmdemo.thtool.cu.CuRegistry;
import picocli.CommandLine;
import picocli.CommandLine.Help.Ansi;
import picocli.CommandLine.Model.OptionSpec;
import picocli.CommandLine.ParameterException;
import picocli.CommandLine.UnmatchedArgumentException;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static picocli.CommandLine.Model.UsageMessageSpec.*;

/**
 * The help and the errors of the command line: the same look for every command.
 * <ul>
 *     <li>the help of {@code th-tool} adds the variables of templates, the examples ({@link ThToolExamples}),
 *     the exit codes and links; the help of a command adds its examples;</li>
 *     <li>a wrong command line is one short message, {@code did you mean ...?}, the synopsis and how to get help
 *     (never the whole help instead of an error);</li>
 *     <li>an error while running is the report of {@link ThToolException}.</li>
 * </ul>
 * Colors are on for a terminal, unless {@code --color=never} or the environment variable {@code NO_COLOR}.
 */
public final class ThToolHelp {

    /** the width of the help when the terminal does not tell its own (and of the help in the README) */
    public static final int WIDTH = 100;

    /** where the README of th-tool is */
    public static final String README_URL = "https://github.com/krm-demo/core-utils/tree/main/th-tool";

    /** the guide for people new to JBang */
    public static final String JBANG_URL = "https://github.com/krm-demo/core-utils/blob/main/docs/jbang-installation.md";

    static final String SECTION_TITLE = "thTitle";
    static final String SECTION_VARIABLES = "thVariables";
    static final String SECTION_EXAMPLES = "thExamples";
    static final String SECTION_LINKS = "thLinks";

    private ThToolHelp() {
    }

    // ------------------------------------------- colors -------------------------------------------

    /**
     * @param args the command line
     * @return the colors that it asks for: {@code --color=always|never}, else on for a terminal without {@code NO_COLOR}
     */
    public static Ansi ansi(String... args) {
        String when = "auto";
        for (int i = 0; i < args.length && !"--".equals(args[i]); i++) {
            if (args[i].startsWith("--color=")) {
                when = args[i].substring("--color=".length());
            } else if ("--color".equals(args[i]) && i + 1 < args.length) {
                when = args[i + 1];
            }
        }
        return switch (when) {
            case "always" -> Ansi.ON;
            case "never" -> Ansi.OFF;
            default -> {
                String noColor = System.getenv("NO_COLOR");
                yield noColor != null && !noColor.isEmpty() ? Ansi.OFF : ThToolTerminal.colorsShow() ? Ansi.ON : Ansi.OFF;
            }
        };
    }

    static String style(Ansi ansi, String text, int... codes) {
        if (!ansi.enabled() || codes.length == 0 || text.isEmpty()) {
            return text;
        }
        StringBuilder sb = new StringBuilder("\u001B[");
        for (int i = 0; i < codes.length; i++) {
            sb.append(i == 0 ? "" : ";").append(codes[i]);
        }
        return sb.append('m').append(text).append("\u001B[0m").toString();
    }

    private static final int BOLD = 1;
    private static final int FAINT = 2;
    private static final int RED = 31;
    private static final int GREEN = 32;
    private static final int YELLOW = 33;
    private static final int BLUE = 34;

    // ------------------------------------------- help ---------------------------------------------

    /**
     * @param cmd  the command line of th-tool
     * @param ansi its colors
     */
    static void configure(CommandLine cmd, Ansi ansi) {
        configure(cmd, ansi, false);
    }

    /**
     * @param cmd      the command line of th-tool
     * @param ansi     its colors
     * @param examples the help with every example and its whole output ({@code --help-ex}), not only a pointer to it
     */
    static void configure(CommandLine cmd, Ansi ansi, boolean examples) {
        cmd.setColorScheme(CommandLine.Help.defaultColorScheme(ansi));
        cmd.setUsageHelpWidth(WIDTH);
        cmd.setUsageHelpAutoWidth(true);
        configureHelp(cmd, true, examples);
        cmd.getSubcommands().values().forEach(sub -> configureHelp(sub, false, examples));
    }

    private static void configureHelp(CommandLine cmd, boolean main, boolean withExamples) {
        String name = main ? ThToolExamples.MAIN : cmd.getCommandName();
        Map<String, CommandLine.IHelpSectionRenderer> sections = cmd.getHelpSectionMap();
        List<String> keys = new ArrayList<>();
        if (main) {
            // no version here: the help is repeated word for word in the README (th-tool --version tells it)
            sections.put(SECTION_TITLE, help -> style(help.colorScheme().ansi(), "th-tool", BOLD)
                + " - Thymeleaf templates and expressions on the command line\n");
            keys.add(SECTION_TITLE);
        }
        keys.addAll(List.of(SECTION_KEY_HEADER_HEADING, SECTION_KEY_HEADER, SECTION_KEY_SYNOPSIS_HEADING,
            SECTION_KEY_SYNOPSIS, SECTION_KEY_DESCRIPTION_HEADING, SECTION_KEY_DESCRIPTION));
        if (main) {
            keys.addAll(List.of(SECTION_KEY_COMMAND_LIST_HEADING, SECTION_KEY_COMMAND_LIST));
        }
        keys.addAll(List.of(SECTION_KEY_PARAMETER_LIST_HEADING, SECTION_KEY_PARAMETER_LIST,
            SECTION_KEY_OPTION_LIST_HEADING, SECTION_KEY_OPTION_LIST));
        if (!main) {
            // a command: [OPTIONS] in the synopsis, and its own options apart from those of th-tool
            cmd.getCommandSpec().usageMessage().abbreviateSynopsis(true);
            boolean helpCommand = cmd.getCommandSpec().userObject() instanceof CommandLine.HelpCommand;
            sections.put(SECTION_KEY_OPTION_LIST, help -> optionsOfCommand(help, !helpCommand));
            if (helpCommand) {
                cmd.getCommandSpec().usageMessage()
                    .header("Show the help of th-tool or of a command, like: th-tool help eval");
            }
        }
        if (main) {
            sections.put(SECTION_VARIABLES, help -> variables(help.colorScheme().ansi()));
            keys.add(SECTION_VARIABLES);
        }
        if (withExamples && !ThToolExamples.of(name).isEmpty()) {
            sections.put(SECTION_EXAMPLES, help -> examples(help.colorScheme().ansi(), name)
                + (main ? moreExamples(help.colorScheme().ansi(), help.commandSpec()) : ""));
            keys.add(SECTION_EXAMPLES);
        } else if (main) {
            sections.put(SECTION_EXAMPLES, help -> starters(help.colorScheme().ansi(), help.commandSpec()));
            keys.add(SECTION_EXAMPLES);
        }
        keys.addAll(List.of(SECTION_KEY_EXIT_CODE_LIST_HEADING, SECTION_KEY_EXIT_CODE_LIST,
            SECTION_KEY_FOOTER_HEADING, SECTION_KEY_FOOTER));
        sections.put(SECTION_LINKS, help -> links(help.colorScheme().ansi(), main, withExamples, name));
        keys.add(SECTION_LINKS);
        cmd.setHelpSectionKeys(keys);
    }

    private static String optionsOfCommand(CommandLine.Help help, boolean withInherited) {
        List<OptionSpec> options = help.commandSpec().options();
        List<OptionSpec> own = options.stream().filter(o -> !o.inherited() && !o.hidden()).toList();
        List<OptionSpec> inherited = options.stream().filter(o -> o.inherited() && !o.hidden()).toList();
        StringBuilder sb = new StringBuilder(
            help.optionListExcludingGroups(own, help.createDefaultLayout(), null, help.createDefaultParamLabelRenderer()));
        if (withInherited && !inherited.isEmpty()) {
            sb.append(heading(help.colorScheme().ansi(), "Options of th-tool (before or after the command):"));
            sb.append(help.optionListExcludingGroups(inherited, help.createDefaultLayout(), null,
                help.createDefaultParamLabelRenderer()));
        }
        return sb.toString();
    }

    private static String heading(Ansi ansi, String text) {
        return "\n" + style(ansi, text, BOLD) + "\n";
    }

    static String variables(Ansi ansi) {
        String[][] rows = {
            {"cu", "utility methods: cu.capitalize(\"text\"), cu.latex(\"x^2\"), cu.splitWordsList(\"a b\"),"},
            {"", "the environment: cu.env.HOME, system properties: cu.sys[\"java.version\"], the runtime: cu.rt;"},
            {"", "all of it, with signatures: th-tool eval cu.help"},
            {"files", "files and globs: files.list(\"docs/**/*.md\"), files.json(\"data.json\"), files.yaml(\"a.yaml\"), files.xml(\"pom.xml\"), files.text(\"a.txt\")"},
            {"md", "Markdown as HTML: md.file(\"README.md\"), md.html(\"**bold**\")"},
            {"git", "the history of files in git: git.pathHistory(\"docs/*.md\").last"},
            {"tth", "the template being rendered: tth.inputFile, tth.inputLang"},
            {"NAME", "your own variables: --var-file, --var-res, --vars-dir"},
        };
        StringBuilder sb = new StringBuilder(heading(ansi, "Variables in expressions and templates:"));
        for (String[] row : rows) {
            sb.append("  ").append(style(ansi, String.format("%-6s", row[0]), BLUE)).append(' ').append(row[1]).append('\n');
        }
        sb.append("An expression is the inside of ${...} in a template (Thymeleaf, OGNL); strings are \"...\" or '...'.\n");
        sb.append("In a shell, put it in single quotes, with double quotes inside: ")
            .append(style(ansi, "th-tool eval 'cu.env(\"HOME\")'", BOLD)).append('\n');
        return sb.toString();
    }

    /**
     * @param ansi        the colors
     * @param commandName {@code th-tool} or the name of a command
     * @return the section of the examples in its help
     */
    static String examples(Ansi ansi, String commandName) {
        StringBuilder sb = new StringBuilder(heading(ansi, "Examples:"));
        String sep = "";
        for (ThToolExamples.Example ex : ThToolExamples.of(commandName)) {
            sb.append(sep);
            sep = "\n";
            sb.append("  ").append(style(ansi, "# " + ex.comment(), FAINT)).append('\n');
            sb.append("  ").append(style(ansi, "$ " + ex.command(), BOLD)).append('\n');
            if (!ex.output().isEmpty()) {
                for (String line : ex.output().split("\n", -1)) {
                    sb.append("  ").append(style(ansi, line, GREEN)).append('\n');
                }
            }
            if (ex.file() != null && ex.output().isEmpty()) {
                sb.append("  ").append(style(ansi, "wrote " + ex.file(), FAINT)).append('\n');
            }
        }
        return sb.toString();
    }

    /**
     * The few examples of {@code th-tool --help}: command lines only, then where the others are.
     */
    private static String starters(Ansi ansi, CommandLine.Model.CommandSpec spec) {
        StringBuilder sb = new StringBuilder(heading(ansi, "Examples:"));
        for (ThToolExamples.Example ex : ThToolExamples.of(ThToolExamples.STARTER)) {
            sb.append("  ").append(style(ansi, "$ " + MAIN + " " + ex.argsLine(), BOLD)).append('\n');
        }
        String more = MAIN + " --help-ex";
        String count = " (help with " + ThToolExamples.of(ThToolExamples.MAIN).size() + " examples), ";
        sb.append("\n  More: ").append(style(ansi, more, BOLD)).append(count);
        int indent = "  More: ".length();
        return sb.append(commandCounts(ansi, spec, indent, indent + more.length() + count.length() - 1))
            .append('\n').toString();
    }

    /** after the examples of {@code th-tool --help-ex}: how many more each command has */
    private static String moreExamples(Ansi ansi, CommandLine.Model.CommandSpec spec) {
        String start = "\nMore in the help of each command: ";
        return start + commandCounts(ansi, spec, 2, start.length() - 1) + "\n";
    }

    /**
     * @return {@code th-tool eval --help-ex (22), process (3), ...}, wrapped at the width of the help
     */
    private static String commandCounts(Ansi ansi, CommandLine.Model.CommandSpec spec, int indent, int column) {
        StringBuilder sb = new StringBuilder();
        int width = column;
        boolean first = true;
        for (String command : commandsWithExamples(spec)) {
            String item = first ? MAIN + " " + command + " --help-ex" : command;
            String count = " (" + ThToolExamples.of(command).size() + ")";
            if (!first) {
                sb.append(',');
                width++;
                if (width + 1 + item.length() + count.length() > WIDTH - 2) {
                    sb.append('\n').append(" ".repeat(indent));
                    width = indent;
                } else {
                    sb.append(' ');
                    width++;
                }
            }
            sb.append(style(ansi, item, BOLD)).append(count);
            width += item.length() + count.length();
            first = false;
        }
        return sb.toString();
    }

    private static List<String> commandsWithExamples(CommandLine.Model.CommandSpec spec) {
        return spec.subcommands().keySet().stream().filter(c -> !ThToolExamples.of(c).isEmpty()).toList();
    }

    private static final String MAIN = ThToolExamples.MAIN;

    private static String links(Ansi ansi, boolean main, boolean withExamples, String name) {
        if (!main) {
            int n = ThToolExamples.of(name).size();
            String more = withExamples || n == 0
                ? style(ansi, MAIN + " --help", BOLD) + " (the variables of templates and every command)"
                : style(ansi, MAIN + " " + name + " --help-ex", BOLD) + " (help with " + n
                    + (n == 1 ? " example" : " examples") + " and their output)";
            return "\nMore: " + more + "\n      " + README_URL + "\n";
        }
        return "\nMore: " + README_URL + "\n" + "New to JBang? " + JBANG_URL + "\n";
    }

    /**
     * @param commandPath empty for th-tool, or the name of a command
     * @return the help without colors, at the width of the README, exactly as {@code --help} prints it
     */
    public static String plainHelp(String... commandPath) {
        return help(Ansi.OFF, false, commandPath);
    }

    /**
     * @param commandPath empty for th-tool, or the name of a command
     * @return the help with every example and its output, without colors, as {@code --help-ex} prints it
     */
    public static String plainHelpEx(String... commandPath) {
        return help(Ansi.OFF, true, commandPath);
    }

    /**
     * @param commandPath empty for th-tool, or the name of a command
     * @return the help with every example and its output, with ANSI colors
     */
    public static String coloredHelpEx(String... commandPath) {
        return help(Ansi.ON, true, commandPath);
    }

    /**
     * @param commandPath empty for th-tool, or the name of a command
     * @return the help with ANSI colors, at the width of the README, as {@code --color always --help} prints it
     */
    public static String coloredHelp(String... commandPath) {
        return help(Ansi.ON, false, commandPath);
    }

    private static String help(Ansi ansi, boolean examples, String... commandPath) {
        CommandLine cmd = ThymeleafTool.commandLine(ThymeleafTool.newWithHelpers(), ansi, examples);
        cmd.setUsageHelpAutoWidth(false);
        cmd.setUsageHelpWidth(WIDTH);
        for (String name : commandPath) {
            cmd = cmd.getSubcommands().get(name);
        }
        StringWriter sw = new StringWriter();
        cmd.usage(new PrintWriter(sw), ansi);
        return sw.toString().replace("\r\n", "\n");  // for the docs: the same on every system
    }

    // ------------------------------------------- errors -------------------------------------------

    /**
     * A wrong command line: an unknown command or option, a missing or a wrong value.
     *
     * @param ex   what picocli found
     * @param args the command line
     * @return {@value ThToolException#EXIT_USAGE}
     */
    static int onWrongCommandLine(ParameterException ex, String[] args) {
        CommandLine cmd = ex.getCommandLine();
        Ansi ansi = cmd.getColorScheme().ansi();
        PrintWriter err = cmd.getErr();
        err.println(style(ansi, "error:", BOLD, RED) + " " + message(ex));
        List<String> suggestions = suggestions(ex);
        if (!suggestions.isEmpty()) {
            err.println("  " + style(ansi, "did you mean:", BOLD) + " " + style(ansi, String.join(" or ", suggestions), YELLOW) + "?");
        }
        String dashed = dashedArgument(ex, args);
        if (dashed != null) {
            err.println("  " + style(ansi, "hint:", BOLD, YELLOW) + " '" + dashed + "' is taken for an option; put -- before it: "
                + style(ansi, cmd.getCommandSpec().qualifiedName() + " -- '" + dashed + "'", BOLD));
        }
        if (!cmd.getSubcommands().isEmpty() && ex.getMessage().startsWith("Missing required subcommand")) {
            err.println("  commands: " + String.join(", ", cmd.getSubcommands().keySet()));
        }
        String synopsis = cmd.getHelp().synopsis(0).stripTrailing().replaceFirst("^Usage: ", "");
        err.println("  usage: " + synopsis.replace("\n", "\n  "));
        err.println("  help:  " + style(ansi, cmd.getCommandSpec().qualifiedName() + " --help", BOLD));
        err.flush();
        return ThToolException.EXIT_USAGE;
    }

    /**
     * @param ex what picocli found
     * @return the closest commands or options to an unknown one, best first (none when nothing is close)
     */
    static List<String> suggestions(ParameterException ex) {
        if (!(ex instanceof UnmatchedArgumentException unmatched) || unmatched.getUnmatched().isEmpty()) {
            return List.of();
        }
        CommandLine cmd = ex.getCommandLine();
        String first = unmatched.getUnmatched().getFirst();
        if (first.startsWith("-")) {
            List<String> names = cmd.getCommandSpec().options().stream().flatMap(o -> Arrays.stream(o.names())).toList();
            return CuRegistry.suggest(first.replaceFirst("=.*", ""), names);
        }
        if (cmd.getSubcommands().isEmpty()) {
            return List.of();
        }
        return CuRegistry.suggest(first, cmd.getSubcommands().keySet()).stream()
            .map(name -> cmd.getCommandSpec().qualifiedName() + " " + name).toList();
    }

    /**
     * @param ex   a missing parameter
     * @param args the command line
     * @return an argument that starts with '-' but is not an option (like the expression {@code -1 + 2}), or {@code null}
     */
    private static String dashedArgument(ParameterException ex, String[] args) {
        if (!(ex instanceof CommandLine.MissingParameterException)) {
            return null;
        }
        CommandLine cmd = ex.getCommandLine();
        for (String arg : args) {
            if (arg.startsWith("-") && arg.length() > 1 && !"--".equals(arg)
                    && cmd.getCommandSpec().findOption(arg.replaceFirst("=.*", "")) == null) {
                return arg;
            }
        }
        return null;
    }

    static String message(ParameterException ex) {
        CommandLine cmd = ex.getCommandLine();
        String name = cmd.getCommandSpec().qualifiedName();
        if (ex instanceof UnmatchedArgumentException unmatched && !unmatched.getUnmatched().isEmpty()) {
            String first = unmatched.getUnmatched().getFirst();
            if (unmatched.isUnknownOption() || first.startsWith("-")) {
                return "unknown option '" + first + "' of " + name;
            }
            if (!cmd.getSubcommands().isEmpty()) {
                return "unknown command '" + first + "'";
            }
            return "unexpected argument" + (unmatched.getUnmatched().size() > 1 ? "s " : " ")
                + String.join(" ", unmatched.getUnmatched().stream().map(a -> "'" + a + "'").toList()) + " of " + name;
        }
        if (ex.getMessage().startsWith("Missing required subcommand")) {
            return "a command is missing";
        }
        String message = ex.getMessage();
        return Character.toLowerCase(message.charAt(0)) + message.substring(1);
    }

    /**
     * An error while running a command.
     *
     * @param tt  the th-tool that ran it
     * @param cmd the command
     * @param ex  what was thrown
     * @return the exit code of the error
     */
    static int onError(ThymeleafTool tt, CommandLine cmd, Exception ex) {
        ThToolException error = ex instanceof ThToolException tte ? tte : tt.failure(ex, null);
        Ansi ansi = cmd.getColorScheme().ansi();
        PrintWriter err = cmd.getErr();
        err.print(colored(ansi, error.report()));
        if (error.getExitCode() == ThToolException.EXIT_USAGE) {
            err.println("  help:  " + style(ansi, cmd.getCommandSpec().qualifiedName() + " --help", BOLD));
        }
        err.flush();
        return error.getExitCode();
    }

    /**
     * @param ansi   the colors
     * @param report the report of an error
     * @return the report with {@code error:} in red and {@code hint:} in bold
     */
    static String colored(Ansi ansi, String report) {
        if (!ansi.enabled()) {
            return report;
        }
        return report.replaceFirst("^error:", style(ansi, "error:", BOLD, RED))
            .replace("\n  hint:", "\n  " + style(ansi, "hint:", BOLD, YELLOW));
    }

    /**
     * @param ansi the colors
     * @param text a note for the standard error, like {@code (the value is null)}
     * @return the note, faint
     */
    static String note(Ansi ansi, String text) {
        return style(ansi, text, FAINT);
    }
}
