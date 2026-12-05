# th-tool: rules for the command line and the Java API

th-tool is a small command-line utility (Picocli + Thymeleaf), run mostly through JBang. Its users are people,
so help and error handling must be done at a professional level. No smart or AI-like behavior: predictable
output, clear messages.

## Help

- `th-tool` with no arguments, `th-tool --help` (`-h`), `th-tool help <command>` and `th-tool <command> --help`
  print complete help: every command, option and parameter, in ANSI colors on a terminal
  (`--color=auto|always|never`, and the `NO_COLOR` environment variable is respected).
- Every example in the help is a **working** example: it runs as written in bash/zsh, in any directory, with no
  files of this repository. Examples are defined once, in `ThToolExamples`, and the integration test
  `ThToolExamplesIT` runs each of them through a real shell and checks its output.
- The examples run on Linux, macOS and Windows: the workflow `os-matrix` runs them through JBang on Ubuntu, Red Hat
  (UBI 9), macOS and Windows (Git Bash, and `cmd.exe` for `ThToolEnvironmentIT`). Checks of output must hold on all of
  them: `\r\n` line ends and `\` in paths on Windows (see `Shells`).
- The examples show useful things: environment variables, the items of `PATH`, simple expressions, and output
  as ANSI colors, plain text, JSON, YAML, HTML and SVG.
- The help is repeated word for word in [README.md](README.md) (what GitHub shows at
  `https://github.com/krm-demo/core-utils/tree/main/th-tool`). The README sections between
  `<!-- generated:... -->` markers are generated from the help, and `ThToolDocsTest` fails when they differ:
  `./gradlew :th-tool:updateDocs` regenerates them.

## Errors

- Any error or typo in a command, an option or its value gives a clear message: what is wrong, the closest correct
  spelling (`did you mean ...?`), the synopsis of the command and how to get its help. Never a stack trace, never
  the whole help text in place of an error, never a silent non-zero exit.
- Errors go to the standard error, results to the standard output, so results can be piped and captured.
- Pipes and files get UTF-8 and no colors on every system; a terminal gets colors and its own encoding
  (`ThToolTerminal`; UTF-8 when the terminal claims ASCII only, as without `LANG`). Line ends are those of the
  system (`\r\n` on Windows): tests compare text whatever its line ends.
- Exit codes: `0` success, `1` an error while running (a template, a file, data), `2` a wrong command line.
- Template errors are reported like a compiler does (file:line:col, the line, a caret, a hint): see `ThToolErrors`.

## Java API

- The Java API raises the same errors as the command line, with the same messages: `ThToolException`, a
  `RuntimeException` with the exit code and a hint. No checked exceptions in the public API: they are outdated.
  Avoid exceptions where a plain result works.

## Documentation for people new to JBang

JBang is new for most people, even for Java developers. [docs/jbang-installation.md](../docs/jbang-installation.md)
explains step by step how to install a JDK (and optionally Maven and Gradle) with SDKMAN and then JBang, with the
expected output of every step, so a reader can tell success from failure. It then repeats all examples of the help
(generated, as in the README) and links to the other pages (gallery of plots and formulas, `docs/th-tool.md`).
