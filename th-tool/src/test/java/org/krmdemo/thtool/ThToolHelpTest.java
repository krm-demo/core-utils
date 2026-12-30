package org.krmdemo.thtool;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.krmdemo.core.dump.CuAnsi;
import org.krmdemo.core.dump.StringBuilderOut;
import picocli.CommandLine;
import picocli.CommandLine.Help.Ansi;
import picocli.CommandLine.Model.ArgSpec;
import picocli.CommandLine.Model.CommandSpec;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The help and the errors of the command line (th-tool/CLAUDE.md): complete help without arguments, with
 * {@code --help} and with {@code help}; one clear message for every mistake; every command and option documented.
 */
class ThToolHelpTest {

    @Test
    void withoutArgumentsTheHelp() {
        assertThat(run()).isZero();
        assertThat(err()).isEmpty();
        assertThat(out()).isEqualTo(ThToolHelp.plainHelp())
            .startsWith("th-tool - Thymeleaf templates and expressions on the command line\n")
            .contains("\nCommands:\n", "\nOptions (before or after the command):\n",
                "\nVariables in expressions and templates:\n", "\nExamples:\n", "\nExit codes:\n",
                "New to JBang? " + ThToolHelp.JBANG_URL);
        for (String args : List.of("--help", "-h", "help", "--color never", "--debug")) {
            assertThat(run(args.split(" "))).as(args).isZero();
            assertThat(out()).as(args).isEqualTo(ThToolHelp.plainHelp());
        }
    }

    @Test
    void theHelpOfEveryCommand() {
        for (String command : ThToolDocs.COMMANDS) {
            assertThat(run("help", command)).isZero();
            assertThat(out()).as("help " + command).isEqualTo(ThToolHelp.plainHelp(command))
                .contains("Usage: th-tool " + command + " [OPTIONS]", "\nOptions:\n",
                    "\nOptions of th-tool (before or after the command):\n",
                    "\nMore: th-tool " + command + " --help-ex (help with ")
                .doesNotContain("\nExamples:\n");
            assertThat(run(command, "--help")).isZero();
            assertThat(out()).isEqualTo(ThToolHelp.plainHelp(command));
            assertThat(run(command, "-h")).isZero();
            assertThat(out()).isEqualTo(ThToolHelp.plainHelp(command));
        }
    }

    @Test
    void threeLevels_theShortHelpPointsToTheExamples() {
        String help = ThToolHelp.plainHelp();
        assertThat(help.lines().count()).as("th-tool --help").isLessThan(90);
        assertThat(ThToolHelp.plainHelp("eval").lines().count()).as("th-tool eval --help").isLessThan(80);
        // the starters, command lines only, and where the others are, counted
        assertThat(help).contains("""
            Examples:
              $ th-tool eval '1 + 2 * 3'
              $ th-tool process page.html.th --output page.html
              $ th-tool --var-file person=person.json eval person.name

              More: th-tool --help-ex (help with %d examples), th-tool eval --help-ex (%d), process (%d),
            """.formatted(ThToolExamples.of(ThToolExamples.MAIN).size(), ThToolExamples.of("eval").size(),
                ThToolExamples.of("process").size()))
            .doesNotContain("\n  7\n");
    }

    @Test
    void threeLevels_helpExWithEveryExampleAndItsWholeOutput() {
        for (String command : ThToolDocs.COMMANDS) {
            String expected = ThToolHelp.plainHelpEx(command);
            for (String[] args : List.of(new String[] {command, "--help-ex"}, new String[] {command, "--help-examples"},
                new String[] {"--help-ex", command}, new String[] {command, "--help", "--help-ex"},
                new String[] {"help", command, "--help-ex"}, new String[] {"--color", "never", command, "--help-ex"})) {
                assertThat(run(args)).as(String.join(" ", args)).isZero();
                assertThat(out()).as(String.join(" ", args)).isEqualTo(expected);
            }
            String help = ThToolHelp.plainHelp(command);
            assertThat(expected).as(command).contains("\nExamples:\n")
                .startsWith(help.substring(0, help.contains("\nExit codes:") ? help.indexOf("\nExit codes:")
                    : help.indexOf("\nMore: ")));
            for (ThToolExamples.Example ex : ThToolExamples.of(command)) {
                // the whole output, every line of it (--help showed 4 at most)
                String shown = ex.output().isEmpty() ? "" : "\n" + ex.output().replaceAll("(?m)^", "  ");
                assertThat(expected).as(command).contains("  $ " + ex.command() + shown + "\n");
            }
        }
        assertThat(run("--help-ex")).isZero();
        assertThat(out()).isEqualTo(ThToolHelp.plainHelpEx())
            .contains("\nMore in the help of each command: th-tool eval --help-ex (");
        // no EXPRESSION is needed, as with --help
        assertThat(run("eval", "--help-ex")).isZero();
        assertThat(err()).isEmpty();
        // every example is in some --help-ex, apart from --version, which is in the README only
        String all = ThToolHelp.plainHelpEx() + String.join("", ThToolDocs.COMMANDS.stream().map(ThToolHelp::plainHelpEx).toList());
        assertThat(ThToolExamples.ALL).filteredOn(ex -> !ex.commands().isEmpty())
            .allSatisfy(ex -> assertThat(all).contains("$ " + ex.command()));
        // --help-ex after -- is a part of the expression
        assertThat(ThymeleafTool.helpExPath("eval", "--", "--help-ex")).isNull();
        assertThat(ThymeleafTool.helpExPath("--var-file", "x=y.json", "eval", "--help-ex")).containsExactly("eval");
        assertThat(run("--color", "always", "eval", "--help-ex")).isZero();
        assertThat(out()).contains("\u001B[");
        assertThat(CuAnsi.strip(out()).stripTrailing()).isEqualTo(ThToolHelp.plainHelpEx("eval").stripTrailing());
    }

    @Test
    void colorsOnlyWhenAsked() {
        assertThat(run("--color", "always", "--help")).isZero();
        assertThat(out()).contains("\u001B[1mth-tool\u001B[0m", "\u001B[");
        assertThat(run("--color=always", "evl")).isEqualTo(2);
        assertThat(err()).startsWith("\u001B[1;31merror:\u001B[0m unknown command 'evl'");
        assertThat(run("--help")).as("not a terminal").isZero();
        assertThat(out()).doesNotContain("\u001B[");
        assertThat(ThToolHelp.ansi("--color", "never")).isEqualTo(Ansi.OFF);
        assertThat(ThToolHelp.ansi("--color=always")).isEqualTo(Ansi.ON);
        assertThat(ThToolHelp.ansi("eval", "--", "--color=always")).as("after --: the expression").isNotEqualTo(Ansi.ON);
        assertThat(run("--color", "sometimes", "--help")).isEqualTo(2);
        assertThat(err()).startsWith("error: invalid value for option '--color': expected one of [auto, always, never]");
    }

    @Test
    void theVersion() {
        assertThat(run("--version")).isZero();
        assertThat(out()).startsWith("th-tool ").contains("\nbuilt at ", "\nJava ");
        assertThat(run("-V")).isZero();
        assertThat(out()).startsWith("th-tool ");
    }

    @Test
    void anUnknownCommand() {
        assertThat(run("evl", "1 + 2")).isEqualTo(2);
        assertThat(out()).isEmpty();
        assertThat(err()).isEqualTo("""
            error: unknown command 'evl'
              did you mean: th-tool eval?
              usage: th-tool [OPTIONS] COMMAND [ARGS]...
                 or: jbang th-tool@krm-demo/core-utils [OPTIONS] COMMAND [ARGS]...
              help:  th-tool --help
            """);
        assertThat(run("proces-dir")).isEqualTo(2);
        assertThat(err()).contains("did you mean: th-tool process-dir?");
        assertThat(run("help", "evl")).isEqualTo(2);
        assertThat(err()).startsWith("error: unknown subcommand 'evl'.");
    }

    @Test
    void anUnknownOption() {
        assertThat(run("eval", "--outptu", "x.txt", "1")).isEqualTo(2);
        assertThat(err()).isEqualTo("""
            error: unknown option '--outptu' of th-tool eval
              did you mean: --output?
              usage: th-tool eval [OPTIONS] EXPRESSION...
              help:  th-tool eval --help
            """);
        assertThat(run("--var-flie", "x=y.json", "eval", "1")).isEqualTo(2);
        assertThat(err()).startsWith("error: unknown option '--var-flie' of th-tool\n  did you mean: --var-file?\n");
        assertThat(run("eval", "-1 + 2")).as("an expression that starts with '-'").isEqualTo(2);
        assertThat(err()).isEqualTo("""
            error: missing required parameter: 'EXPRESSION'
              hint: '-1 + 2' is taken for an option; put -- before it: th-tool eval -- '-1 + 2'
              usage: th-tool eval [OPTIONS] EXPRESSION...
              help:  th-tool eval --help
            """);
        assertThat(run("eval", "--", "-1 + 2")).as("after --").isZero();
        assertThat(out()).isEqualTo("1\n");
    }

    @Test
    void aMissingOrWrongValue() {
        assertThat(run("eval")).isEqualTo(2);
        assertThat(err()).isEqualTo("""
            error: missing required parameter: 'EXPRESSION'
              usage: th-tool eval [OPTIONS] EXPRESSION...
              help:  th-tool eval --help
            """);
        assertThat(run("eval", "--output")).isEqualTo(2);
        assertThat(err()).startsWith("error: missing required parameter for option '--output' (FILE)");
        assertThat(run("example", "runtime-info", "b")).isEqualTo(2);
        assertThat(err()).startsWith("error: unexpected argument 'b' of th-tool example runtime-info\n");
        assertThat(run("example", "runtme-info")).isEqualTo(2);
        assertThat(err()).isEqualTo("""
            error: unknown example 'runtme-info' - did you mean 'runtime-info'?
              hint: the examples: runtime-info, build-info, svg-viewport
              help:  th-tool example --help
            """);
    }

    @Test
    void everyCommandAndOptionIsDocumented() {
        CommandLine cmd = ThymeleafTool.commandLine(ThymeleafTool.newWithHelpers(), Ansi.OFF);
        List<CommandSpec> specs = new ArrayList<>(List.of(cmd.getCommandSpec()));
        cmd.getSubcommands().values().forEach(sub -> specs.add(sub.getCommandSpec()));
        for (CommandSpec spec : specs) {
            String name = spec.qualifiedName();
            assertThat(spec.usageMessage().description()).as("the description of %s", name).isNotEmpty();
            if (spec.parent() != null) {
                assertThat(spec.usageMessage().header()).as("the header of %s (the list of commands)", name).isNotEmpty();
            }
            List<ArgSpec> args = new ArrayList<>(spec.options());
            args.addAll(spec.positionalParameters());
            for (ArgSpec arg : args) {
                assertThat(String.join("", arg.description()).strip()).as("the description of %s in %s", arg, name)
                    .isNotEmpty();
            }
            if (spec.parent() != null && !(spec.userObject() instanceof CommandLine.HelpCommand)) {
                assertThat(ThToolExamples.of(spec.name())).as("the examples of %s", name).isNotEmpty();
            }
        }
        assertThat(ThToolExamples.of(ThToolExamples.MAIN)).hasSizeGreaterThanOrEqualTo(5);
    }

    // ------------------------------------------------------------------------------------------------

    private int run(String... args) {
        sbOut.clear();
        sbErr.clear();
        return ThymeleafTool.executeMain(args);
    }

    private String out() {
        return sbOut.toString().replace("\r\n", "\n");  // th-tool prints \r\n on Windows
    }

    private String err() {
        return sbErr.toString().replace("\r\n", "\n");
    }

    final static StringBuilderOut sbOut = StringBuilderOut.create();
    final static StringBuilderOut sbErr = StringBuilderOut.create();
    final static PrintStream stdOut = System.out;
    final static PrintStream stdErr = System.err;

    @BeforeEach
    void captureOutput() {
        System.setOut(sbOut);
        System.setErr(sbErr);
    }

    @AfterEach
    void restoreOutput() {
        System.setOut(stdOut);
        System.setErr(stdErr);
    }

    /**
     * Every option with a fixed list of values (offered for completion in a shell) takes each value of its list,
     * and the list says nothing that the option refuses.
     */
    @Test
    void everyOfferedValueIsAccepted() throws Exception {
        CommandLine root = ThymeleafTool.commandLine(ThymeleafTool.newWithHelpers(), Ansi.OFF);
        List<CommandLine> commands = new java.util.ArrayList<>(List.of(root));
        for (int i = 0; i < commands.size(); i++) {
            commands.addAll(commands.get(i).getSubcommands().values());
        }
        int checked = 0;
        for (CommandLine command : new java.util.LinkedHashSet<>(commands)) {
            for (CommandLine.Model.OptionSpec option : command.getCommandSpec().options()) {
                Iterable<String> candidates = option.completionCandidates();
                if (candidates == null || option.converters().length == 0) {
                    continue;
                }
                List<String> values = new java.util.ArrayList<>();
                candidates.forEach(values::add);
                assertThat(values).as(command.getCommandName() + " " + option.longestName()).isNotEmpty();
                for (String value : values) {
                    assertThat(option.converters()[0].convert(value))
                        .as(command.getCommandName() + " " + option.longestName() + " " + value).isNotNull();
                }
                checked++;
            }
        }
        assertThat(checked).as("options with a list of values and a converter of their own").isGreaterThanOrEqualTo(6);
    }
}
