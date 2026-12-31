# th-tool: the help of every command

<!-- generated: by ./gradlew :th-tool:updateDocs (SkillDocs), do not edit -->

Word for word what `th-tool --help` and `th-tool COMMAND --help` print. From Python the same command lines
go through the package th-tool (`import th_tool as th`): `th.run("eval", "1 + 2")`, `th.eval(expr, vars=...)`,
`th.process(template, output=...)`; from Node.js the npm package th-tool: `runSync(["eval", "1 + 2"])`,
`await evaluate(expr, { vars })`, `await processTemplate(template, { output })`.

<details open><summary><code>th-tool --help</code></summary>

```text
$ th-tool --help
th-tool - Thymeleaf templates and expressions on the command line

Usage: th-tool [OPTIONS] COMMAND [ARGS]...
   or: jbang th-tool@krm-demo/core-utils [OPTIONS] COMMAND [ARGS]...

Renders Thymeleaf templates (Markdown, HTML, SVG, any text) and evaluates expressions,
with variables from JSON and .properties files and helpers for text, files, git and LaTeX.

Commands:
  eval             Evaluate an expression and print it as text, JSON, YAML, HTML or SVG
  process          Render template files to the standard output, a file or a directory
  process-dir      Render a directory of templates into another directory
  diff, reconcile  Reconcile two data files: what was added, removed and changed
  ansi             Turn colored output of a command into a picture (SVG), HTML or plain text
  record           Record the output of a pipe and render it as the terminal showed it
  replay           Play a recording back in the terminal, with its timing
  banner           Write a word in big letters (FIGlet fonts), in one color or a gradient
  example          Render a built-in example page: runtime-info, build-info, svg-viewport
  mcp              A small MCP server for desktop chat apps: draw formulas, plots and chains,
                     compare data
  help             Show the help of th-tool or of a command, like: th-tool help eval

Options (before or after the command):
      --var-file=NAME=FILE   a variable from a JSON, YAML or XML file (an object or an array) or a .
                               properties file:
                             person=data/person.json, conf=app.yaml, pom=pom.xml,
                             conf=app.properties; data=- reads the standard input (XML when it
                             starts with <, else YAML or JSON); can be repeated
      --var-res=NAME=RES     a variable from a resource on the class path, like
                             build=META-INF/build.properties (can be repeated)
      --vars-dir=DIR         a directory of variables: var-person.json (or .yaml, .yml, .xml) is the
                             variable person, var-conf.properties is conf (default: site/th-vars,
                             read only when it exists)
      --cu=[NAME=]CLASS      a class whose public static methods join cu: com.acme.TextUtils
                             gives cu.slug(...) and cu.TextUtils.slug(...), text=com.acme.TextUtils
                             gives only cu.text.slug(...) (classes with @CU need no option)
      --color=WHEN           colors: auto (on a terminal, unless NO_COLOR is set),
                             always or never
      --png-background=BG    what a .png or .ico output is drawn on: white (default) or
                             transparent (an icon: the edges of the shapes become alpha)
      --help-ex, --help-examples
                             the help with its examples and their whole output: th-tool --help-ex,
                             th-tool eval --help-ex
      --debug                errors with the chain of causes and the stack trace
                             (the same: TH_TOOL_DEBUG=1)
  -h, --help                 Show this help message and exit.
  -V, --version              Print version information and exit.

Variables in expressions and templates:
  cu     utility methods: cu.capitalize("text"), cu.latex("x^2"), cu.splitWordsList("a b"),
         the environment: cu.env.HOME, system properties: cu.sys["java.version"], the runtime: cu.rt;
         all of it, with signatures: th-tool eval cu.help
  files  files and globs: files.list("docs/**/*.md"), files.json("data.json"), files.yaml("a.yaml"), files.xml("pom.xml"), files.text("a.txt")
  md     Markdown as HTML: md.file("README.md"), md.html("**bold**")
  git    the history of files in git: git.pathHistory("docs/*.md").last
  tth    the template being rendered: tth.inputFile, tth.inputLang
  NAME   your own variables: --var-file, --var-res, --vars-dir
An expression is the inside of ${...} in a template (Thymeleaf, OGNL); strings are "..." or '...'.
In a shell, put it in single quotes, with double quotes inside: th-tool eval 'cu.env("HOME")'

Examples:
  $ th-tool eval '1 + 2 * 3'
  $ th-tool process page.html.th --output page.html
  $ th-tool --var-file person=person.json eval person.name

  More: th-tool --help-ex (help with 19 examples), th-tool eval --help-ex (25), process (3),
        process-dir (1), diff (2), ansi (5), record (3), replay (1), banner (3), example (2),
        mcp (1)

Exit codes:
  0   success
  1   an error while running: a template, a file, data
  2   a wrong command line: an unknown command or option, a wrong value
  3   diff --exit-code: the files differ

More: https://github.com/krm-demo/core-utils/tree/main/th-tool
New to JBang? https://github.com/krm-demo/core-utils/blob/main/docs/jbang-installation.md
```

</details>

<details><summary><code>th-tool eval --help</code></summary>

```text
$ th-tool eval --help
Evaluate an expression and print it as text, JSON, YAML, HTML or SVG

Usage: th-tool eval [OPTIONS] EXPRESSION...

Evaluates an expression, the inside of ${...} in a template, and prints its value:
text, numbers and other values as they are, the items of arrays and lists one per line;
maps and objects with fields (like cu.env, cu.sys) as JSON. --format picks another way.
In a shell, put the expression in single quotes and strings inside it in double quotes.
An expression that starts with '-' goes after '--': th-tool eval -- -1 + 2

Parameters:
      EXPRESSION...          the expression; several arguments are joined with spaces:
                             th-tool eval 1 + 2

Options:
  -f, --format=FORMAT        text, json, yaml (colored on a terminal); by default text for simple
                             values, their lists and objects that print themselves; json for maps,
                             json-html, yaml-html (an HTML page),
                             json-svg, yaml-svg (an SVG picture)
      --[no-]split-paths     in th-tool eval cu.env and th-tool eval cu.sys, path lists (PATH,
                               CLASSPATH,
                             java.class.path ...) are arrays of their items (default);
                               --no-split-paths keeps them
                             as they are; th-tool eval cu.env.PATH is always the string
      --read-only=HOW        how the read-only properties of objects look in json and yaml (what
                               Jackson writes
                             but cannot read back, like a derived getDurationText()): key (default,
                               the name in
                             another color and italic), key-and-value, plain
      --only=JSONPATH        show only what this JsonPath selects (with the way to it), like $.tasks
                               [*].name;
                             can be repeated
      --except=JSONPATH      leave out what this JsonPath selects, like $..password; can be repeated
      --highlight=JSONPATH   highlight the names and values this JsonPath selects,
                             like $.tasks[?(@.done == false)]; can be repeated
  -o, --output=FILE          write the value into this file (directories are created)
                             instead of the standard output; a .png file gets an SVG value
                             drawn as a picture, a .ico file an icon (16, 32, 48 px)
      --clip                 put the value on the clipboard instead of the standard output,
                             ready to paste (Ctrl+V, Cmd+V) into an email, a messenger or an editor
      --clip-as=AS           what the value goes on the clipboard as (implies --clip):
                             auto (default: by the format and the value; SVG goes as PNG too),
                             text, html (pastes as formatted content into an email),
                             svg, png (an SVG value drawn as a picture)
  -h, --help                 Show this help message and exit.

Options of th-tool (before or after the command):
      --var-file=NAME=FILE   a variable from a JSON, YAML or XML file (an object or an array) or a .
                               properties file:
                             person=data/person.json, conf=app.yaml, pom=pom.xml,
                             conf=app.properties; data=- reads the standard input (XML when it
                             starts with <, else YAML or JSON); can be repeated
      --var-res=NAME=RES     a variable from a resource on the class path, like
                             build=META-INF/build.properties (can be repeated)
      --vars-dir=DIR         a directory of variables: var-person.json (or .yaml, .yml, .xml) is the
                             variable person, var-conf.properties is conf (default: site/th-vars,
                             read only when it exists)
      --cu=[NAME=]CLASS      a class whose public static methods join cu: com.acme.TextUtils
                             gives cu.slug(...) and cu.TextUtils.slug(...), text=com.acme.TextUtils
                             gives only cu.text.slug(...) (classes with @CU need no option)
      --color=WHEN           colors: auto (on a terminal, unless NO_COLOR is set),
                             always or never
      --png-background=BG    what a .png or .ico output is drawn on: white (default) or
                             transparent (an icon: the edges of the shapes become alpha)
      --help-ex, --help-examples
                             the help with its examples and their whole output: th-tool --help-ex,
                             th-tool eval --help-ex
      --debug                errors with the chain of causes and the stack trace
                             (the same: TH_TOOL_DEBUG=1)

More: th-tool eval --help-ex (help with 25 examples and their output)
      https://github.com/krm-demo/core-utils/tree/main/th-tool
```

</details>

<details><summary><code>th-tool process --help</code></summary>

```text
$ th-tool process --help
Render template files to the standard output, a file or a directory

Usage: th-tool process [OPTIONS] TEMPLATE...

Renders Thymeleaf templates: to the standard output, into a file, or into a directory.
A template is any text file with Thymeleaf in it: [(${...})] for a value as it is, [[${...}]] for
a value escaped for HTML, and th:* attributes in HTML and XML (https://www.thymeleaf.org/).
Fragments of other templates are found by their paths, relative to the current directory.

Parameters:
      TEMPLATE...            the template files to render

Options:
  -o, --output=PATH          a file for one template; a directory for several, for an existing
                             directory or for a PATH that ends with /: there page.html.th
                             becomes page.html (default: the standard output); a .png file
                             gets an SVG result drawn as a picture, a .ico file an icon (16, 32, 48
                               px)
      --clip                 put the result on the clipboard instead of the standard output,
                             ready to paste (Ctrl+V, Cmd+V) into an email, a messenger or an editor
      --clip-as=AS           what the result goes on the clipboard as (implies --clip):
                             auto (default: by the name of the template; SVG goes as PNG too),
                             text, html (pastes as formatted content into an email),
                             svg, png (an SVG result drawn as a picture)
  -h, --help                 Show this help message and exit.

Options of th-tool (before or after the command):
      --var-file=NAME=FILE   a variable from a JSON, YAML or XML file (an object or an array) or a .
                               properties file:
                             person=data/person.json, conf=app.yaml, pom=pom.xml,
                             conf=app.properties; data=- reads the standard input (XML when it
                             starts with <, else YAML or JSON); can be repeated
      --var-res=NAME=RES     a variable from a resource on the class path, like
                             build=META-INF/build.properties (can be repeated)
      --vars-dir=DIR         a directory of variables: var-person.json (or .yaml, .yml, .xml) is the
                             variable person, var-conf.properties is conf (default: site/th-vars,
                             read only when it exists)
      --cu=[NAME=]CLASS      a class whose public static methods join cu: com.acme.TextUtils
                             gives cu.slug(...) and cu.TextUtils.slug(...), text=com.acme.TextUtils
                             gives only cu.text.slug(...) (classes with @CU need no option)
      --color=WHEN           colors: auto (on a terminal, unless NO_COLOR is set),
                             always or never
      --png-background=BG    what a .png or .ico output is drawn on: white (default) or
                             transparent (an icon: the edges of the shapes become alpha)
      --help-ex, --help-examples
                             the help with its examples and their whole output: th-tool --help-ex,
                             th-tool eval --help-ex
      --debug                errors with the chain of causes and the stack trace
                             (the same: TH_TOOL_DEBUG=1)

More: th-tool process --help-ex (help with 3 examples and their output)
      https://github.com/krm-demo/core-utils/tree/main/th-tool
```

</details>

<details><summary><code>th-tool process-dir --help</code></summary>

```text
$ th-tool process-dir --help
Render a directory of templates into another directory

Usage: th-tool process-dir [OPTIONS] [PATTERN...]

Renders a directory of templates into another directory, keeping the relative paths:
every file is a template, or only those that match the PATTERNs (the rest are copied as they are).
The result is the same as th-tool process of each file, and the files are rendered in
parallel (--threads). Every broken template is reported, not only the first, in the order of the
files. Without --output-dir, it only lists what it would do.

Parameters:
      [PATTERN...]           the files to render, like *.html or /docs/*.md (globs relative to
                             --input-dir), or glob:... and regex:... of FileSystem#getPathMatcher;
                             !PATTERN: the matching files are copied as they are
                             (default: every file is rendered)

Options:
  -i, --input-dir=DIR        the directory of templates
  -o, --output-dir=DIR       the directory to write into (created when missing)
      --clean-output         delete everything in --output-dir first
                             (only when there is something to write)
      --threads=N            how many files are rendered at once (default: the number of
                               processors);
                             1: one after another
  -h, --help                 Show this help message and exit.

Options of th-tool (before or after the command):
      --var-file=NAME=FILE   a variable from a JSON, YAML or XML file (an object or an array) or a .
                               properties file:
                             person=data/person.json, conf=app.yaml, pom=pom.xml,
                             conf=app.properties; data=- reads the standard input (XML when it
                             starts with <, else YAML or JSON); can be repeated
      --var-res=NAME=RES     a variable from a resource on the class path, like
                             build=META-INF/build.properties (can be repeated)
      --vars-dir=DIR         a directory of variables: var-person.json (or .yaml, .yml, .xml) is the
                             variable person, var-conf.properties is conf (default: site/th-vars,
                             read only when it exists)
      --cu=[NAME=]CLASS      a class whose public static methods join cu: com.acme.TextUtils
                             gives cu.slug(...) and cu.TextUtils.slug(...), text=com.acme.TextUtils
                             gives only cu.text.slug(...) (classes with @CU need no option)
      --color=WHEN           colors: auto (on a terminal, unless NO_COLOR is set),
                             always or never
      --png-background=BG    what a .png or .ico output is drawn on: white (default) or
                             transparent (an icon: the edges of the shapes become alpha)
      --help-ex, --help-examples
                             the help with its examples and their whole output: th-tool --help-ex,
                             th-tool eval --help-ex
      --debug                errors with the chain of causes and the stack trace
                             (the same: TH_TOOL_DEBUG=1)

More: th-tool process-dir --help-ex (help with 1 example and their output)
      https://github.com/krm-demo/core-utils/tree/main/th-tool
```

</details>

<details><summary><code>th-tool diff --help</code></summary>

```text
$ th-tool diff --help
Reconcile two data files: what was added, removed and changed

Usage: th-tool diff [OPTIONS] BEFORE AFTER

Compares two data files as data, not as text: the order of the properties, the way of
writing (JSON or YAML, 1 or 1.0) and the format (a .yaml with a .json) do not matter.
Prints both as YAML or JSON, lines only in BEFORE with '-', only in AFTER with '+'
(and on a terminal a summary: 1 added, 0 removed, 2 changed);
or the list of changes with the JsonPath of each: ~ $.users[?(@.id == 7)].name: "Ann" -> "Anna".
The items of a list are matched by their positions, or by a key (--match-by),
or by their values (--unordered).

Parameters:
      BEFORE                 the first file: .json, .yaml, .yml, .xml or .properties;
                             - is the standard input
      AFTER                  the second file, of the same format or another one

Options:
  -f, --format=FORMAT        yaml (default), json: both, lines marked with - and + (colored on a
                               terminal);
                             changes: one change per line; changes-json: the changes as JSON;
                             yaml-html, json-html: an HTML page
      --ignore=JSONPATH      do not compare (and do not show) what this JsonPath selects in either
                               file,
                             like $..updatedAt; can be repeated
      --match-by=JSONPATH=KEY
                             match the items of these lists by a key, not by their positions:
                             $.users=id, $..items=group,name (several keys); can be repeated
      --unordered=JSONPATH   the order of the items of these lists does not matter, like $.tags;
                             can be repeated
  -C, --context=LINES        show only so many unchanged lines around each change (default: all)
      --exit-code            exit with 3 when the files differ (like git diff --exit-code), for
                               scripts
  -o, --output=FILE          write the result into this file (directories are created)
                             instead of the standard output
  -h, --help                 Show this help message and exit.

Options of th-tool (before or after the command):
      --var-file=NAME=FILE   a variable from a JSON, YAML or XML file (an object or an array) or a .
                               properties file:
                             person=data/person.json, conf=app.yaml, pom=pom.xml,
                             conf=app.properties; data=- reads the standard input (XML when it
                             starts with <, else YAML or JSON); can be repeated
      --var-res=NAME=RES     a variable from a resource on the class path, like
                             build=META-INF/build.properties (can be repeated)
      --vars-dir=DIR         a directory of variables: var-person.json (or .yaml, .yml, .xml) is the
                             variable person, var-conf.properties is conf (default: site/th-vars,
                             read only when it exists)
      --cu=[NAME=]CLASS      a class whose public static methods join cu: com.acme.TextUtils
                             gives cu.slug(...) and cu.TextUtils.slug(...), text=com.acme.TextUtils
                             gives only cu.text.slug(...) (classes with @CU need no option)
      --color=WHEN           colors: auto (on a terminal, unless NO_COLOR is set),
                             always or never
      --png-background=BG    what a .png or .ico output is drawn on: white (default) or
                             transparent (an icon: the edges of the shapes become alpha)
      --help-ex, --help-examples
                             the help with its examples and their whole output: th-tool --help-ex,
                             th-tool eval --help-ex
      --debug                errors with the chain of causes and the stack trace
                             (the same: TH_TOOL_DEBUG=1)

Exit codes:
  0   done (the files may differ, unless --exit-code)
  1   an error while reading: a file, data
  2   a wrong command line
  3   the files differ (only with --exit-code)

More: th-tool diff --help-ex (help with 2 examples and their output)
      https://github.com/krm-demo/core-utils/tree/main/th-tool
```

</details>

<details><summary><code>th-tool ansi --help</code></summary>

```text
$ th-tool ansi --help
Turn colored output of a command into a picture (SVG), HTML or plain text

Usage: th-tool ansi [OPTIONS] [FILE]

Reads text with ANSI escape sequences, like the output of ls --color=always or
git -c color.ui=always status, the way a terminal shows it: colors (16, 256 and 24-bit),
bold, dim, italic, underline, inverse; other sequences (cursor moves, titles) are skipped.
Writes it as plain text, an HTML page or an SVG picture of a terminal window,
the same in every browser and on GitHub. Many tools print colors only to a terminal:
ask them for colors (--color=always, FORCE_COLOR=1) when piping.
An animated SVG (CSS only, it plays in an <img> and on GitHub): from a recording of
asciinema rec demo.cast (recognized by its content), or with --typed for lines that
appear one by one. Where animations do not run, the last screen is shown.

Parameters:
      [FILE]                 a file with the colored text; - (the default) is the standard input

Options:
  -f, --format=FORMAT        svg: a picture; html: an HTML page; text: without the escape sequences
                             (default: by the extension of --output, else text)
  -t, --title=TITLE          draw the SVG as a terminal window with this title, like "$ ls -l"
      --theme=THEME          light (default) or dark: the background and the 16 colors
                             (a recording of th-tool record keeps its own unless this is given)
      --skin=SKIN            draw the SVG in the window of a terminal, with its colors: macos,
                             windows-cmd, windows-terminal, ubuntu-web, rhel-web (a web console
                             in a browser); plain (a simple frame), none (no frame),
                             auto (the system th-tool runs on)
      --typed=SECONDS        an animated SVG: the lines appear one after another, SECONDS apart
                             (like 0.4); it stops on the whole text
      --loop                 start the animation again after its last screen, forever (rarely
                               wanted: by default it
                             plays once and stops on the last screen, where the command ended)
      --font-size=PX         the font size of HTML and SVG in pixels (default: 14)
  -o, --output=FILE          write the result into this file (directories are created)
                             instead of the standard output; its extension picks the format:
                             .svg, .png (the SVG drawn as a picture), .gif (animated: a recording,
                             --typed), .html, else text
  -h, --help                 Show this help message and exit.

Options of th-tool (before or after the command):
      --var-file=NAME=FILE   a variable from a JSON, YAML or XML file (an object or an array) or a .
                               properties file:
                             person=data/person.json, conf=app.yaml, pom=pom.xml,
                             conf=app.properties; data=- reads the standard input (XML when it
                             starts with <, else YAML or JSON); can be repeated
      --var-res=NAME=RES     a variable from a resource on the class path, like
                             build=META-INF/build.properties (can be repeated)
      --vars-dir=DIR         a directory of variables: var-person.json (or .yaml, .yml, .xml) is the
                             variable person, var-conf.properties is conf (default: site/th-vars,
                             read only when it exists)
      --cu=[NAME=]CLASS      a class whose public static methods join cu: com.acme.TextUtils
                             gives cu.slug(...) and cu.TextUtils.slug(...), text=com.acme.TextUtils
                             gives only cu.text.slug(...) (classes with @CU need no option)
      --color=WHEN           colors: auto (on a terminal, unless NO_COLOR is set),
                             always or never
      --png-background=BG    what a .png or .ico output is drawn on: white (default) or
                             transparent (an icon: the edges of the shapes become alpha)
      --help-ex, --help-examples
                             the help with its examples and their whole output: th-tool --help-ex,
                             th-tool eval --help-ex
      --debug                errors with the chain of causes and the stack trace
                             (the same: TH_TOOL_DEBUG=1)

Exit codes:
  0   done
  1   an error while reading or writing a file
  2   a wrong command line

More: th-tool ansi --help-ex (help with 5 examples and their output)
      https://github.com/krm-demo/core-utils/tree/main/th-tool
```

</details>

<details><summary><code>th-tool record --help</code></summary>

```text
$ th-tool record --help
Record the output of a pipe and render it as the terminal showed it

Usage: th-tool record [OPTIONS]

The last link of a pipe: records what comes on the standard input, with its timing,
and passes it on to the standard output at once, so the command is still watched.
The recording (a .cast file of asciinema, written as it comes: Ctrl+C keeps it) is saved in
~/.th-tool/records (TH_TOOL_HOME moves ~/.th-tool), and at the end it is rendered
the way the terminal showed it, colors, progress bars and all: by default the last
screen as an SVG picture next to it; with -o any of these, by their extension:
  .svg   the last screen (with --play: animated, it plays in an <img> and on GitHub)
  .png   the last screen as a picture
  .gif   the playback as an animated GIF, for mail and chats (the last screen first, 1.5 s)
  .html  one page with a player: pause, seek, speed, real time or line by line
  .txt   the last screen as plain text
  .ansi  the last screen with its colors as escape sequences (cat shows it)
  .cast  the recording itself (any player of asciinema plays it)
Many tools print colors only to a terminal: ask them for colors when piping
(--color=always, -c color.ui=always for git, --console=rich for Gradle).
The input passes on unchanged, colors too (--no-tee: not at all); what was written
goes to the standard error, one wrote FILE per file.

Options:
  -o, --output=FILE          render the recording into this file too (repeat for several);
                             its extension picks what: .svg, .png, .gif, .html, .txt,
                             .ansi, .cast
      --here                 save the recording in the current directory, not in ~/.th-tool/records
      --dir=DIR              save the recording in this directory
      --name=NAME            the name of the recording (default: the time, like 2026-12-08_13-58-04)
      --play                 an animated SVG instead of the last screen (.html always plays)
      --gif-poster=last|none the first frame of a GIF: last (default: the last screen for 1.5 s, so
                               a mail program
                             that shows one frame shows the result) or none (the playback from the
                               start)
      --skin=SKIN            the window of a terminal, with its colors: macos, windows-cmd,
                             windows-terminal, ubuntu-web, rhel-web (a web console in a browser);
                             plain (a simple frame), none (no frame),
                             auto (default: the system th-tool runs on)
      --theme=THEME          light (default) or dark
  -t, --title=TITLE          the title of the window, like "$ ./gradlew build" (default: --command)
      --command=CMD          the command that printed the output, kept in the recording
      --cols=N               the width of the terminal, kept in the recording (default: COLUMNS,
                               else 80)
      --font-size=PX         the font size of the pictures in pixels (default: 14)
      --rows=N               the height of the terminal, kept in the recording (default: 40)
      --idle-limit=SEC       pauses longer than SEC seconds are shortened to it on playback
                               (default: 2);
                             kept in the recording, so players of asciinema do the same
      --speed=X              play the pictures X times faster (2) or slower (0.5): the animated SVG,
                             the GIF and the player; the recording keeps the real timing
      --typed=SEC            play the pictures line by line, SEC seconds apart (like 0.4), whatever
                               the real timing
      --loop                 start the animation again after its last screen, forever (rarely
                               wanted: by default it
                             plays once and stops on the last screen, where the command ended)
      --mark=REGEX           a line that REGEX finds (like '^> Task :') gets a marker: a chapter of
                               the player
                             (repeat for several)
      --email                also write NAME-email.html (the last screen, for a mail: inline styles)
                             and NAME.gif (the playback) next to the recording
      --clip                 put the last screen on the clipboard too, as a picture that pastes into
                             a mail or a chat (and as SVG where the system keeps several formats)
      --clip-as=AS           what --clip puts there: png (default), svg, html (the last screen
                             with its colors) or text
      --max-duration=SEC     stop recording after SEC seconds (default: 3600); the input still
                               passes on
      --no-tee               do not pass the input on to the standard output
  -h, --help                 Show this help message and exit.

Options of th-tool (before or after the command):
      --var-file=NAME=FILE   a variable from a JSON, YAML or XML file (an object or an array) or a .
                               properties file:
                             person=data/person.json, conf=app.yaml, pom=pom.xml,
                             conf=app.properties; data=- reads the standard input (XML when it
                             starts with <, else YAML or JSON); can be repeated
      --var-res=NAME=RES     a variable from a resource on the class path, like
                             build=META-INF/build.properties (can be repeated)
      --vars-dir=DIR         a directory of variables: var-person.json (or .yaml, .yml, .xml) is the
                             variable person, var-conf.properties is conf (default: site/th-vars,
                             read only when it exists)
      --cu=[NAME=]CLASS      a class whose public static methods join cu: com.acme.TextUtils
                             gives cu.slug(...) and cu.TextUtils.slug(...), text=com.acme.TextUtils
                             gives only cu.text.slug(...) (classes with @CU need no option)
      --color=WHEN           colors: auto (on a terminal, unless NO_COLOR is set),
                             always or never
      --png-background=BG    what a .png or .ico output is drawn on: white (default) or
                             transparent (an icon: the edges of the shapes become alpha)
      --help-ex, --help-examples
                             the help with its examples and their whole output: th-tool --help-ex,
                             th-tool eval --help-ex
      --debug                errors with the chain of causes and the stack trace
                             (the same: TH_TOOL_DEBUG=1)

Exit codes:
  0   done
  1   an error while reading, writing or rendering (the path of the .cast is printed)
  2   a wrong command line

More: th-tool record --help-ex (help with 3 examples and their output)
      https://github.com/krm-demo/core-utils/tree/main/th-tool
```

</details>

<details><summary><code>th-tool replay --help</code></summary>

```text
$ th-tool replay --help
Play a recording back in the terminal, with its timing

Usage: th-tool replay [OPTIONS] REC.cast

Writes the output of a recording (a .cast file of th-tool record or of asciinema) to the standard
output again, with the pauses it had: colors, progress bars and redrawn lines as the terminal
showed them. Pauses longer than the idle limit of the recording (2 seconds when it has none)
are shortened. A terminal gets the colors; a pipe or a file gets the text without escape
sequences (--color=always keeps them). Ctrl+C stops.
      REC.cast               the recording

Options:
      --speed=X              play X times faster (2) or slower (0.5) (default: 1)
      --idle-limit=SEC       shorten pauses longer than SEC seconds to it (default: the limit of
                               the recording, else 2)
      --typed=SEC            line by line, SEC seconds apart (like 0.2), whatever the real timing
      --last                 only the last screen, at once (as th-tool ansi REC.cast shows it)
  -h, --help                 Show this help message and exit.

Options of th-tool (before or after the command):
      --var-file=NAME=FILE   a variable from a JSON, YAML or XML file (an object or an array) or a .
                               properties file:
                             person=data/person.json, conf=app.yaml, pom=pom.xml,
                             conf=app.properties; data=- reads the standard input (XML when it
                             starts with <, else YAML or JSON); can be repeated
      --var-res=NAME=RES     a variable from a resource on the class path, like
                             build=META-INF/build.properties (can be repeated)
      --vars-dir=DIR         a directory of variables: var-person.json (or .yaml, .yml, .xml) is the
                             variable person, var-conf.properties is conf (default: site/th-vars,
                             read only when it exists)
      --cu=[NAME=]CLASS      a class whose public static methods join cu: com.acme.TextUtils
                             gives cu.slug(...) and cu.TextUtils.slug(...), text=com.acme.TextUtils
                             gives only cu.text.slug(...) (classes with @CU need no option)
      --color=WHEN           colors: auto (on a terminal, unless NO_COLOR is set),
                             always or never
      --png-background=BG    what a .png or .ico output is drawn on: white (default) or
                             transparent (an icon: the edges of the shapes become alpha)
      --help-ex, --help-examples
                             the help with its examples and their whole output: th-tool --help-ex,
                             th-tool eval --help-ex
      --debug                errors with the chain of causes and the stack trace
                             (the same: TH_TOOL_DEBUG=1)

Exit codes:
  0   done
  1   the file cannot be read, or it is not a recording
  2   a wrong command line

More: th-tool replay --help-ex (help with 1 example and their output)
      https://github.com/krm-demo/core-utils/tree/main/th-tool
```

</details>

<details><summary><code>th-tool banner --help</code></summary>

```text
$ th-tool banner --help
Write a word in big letters (FIGlet fonts), in one color or a gradient

Usage: th-tool banner [OPTIONS] TEXT...

Sets a short text in big letters made of characters, the way figlet does, with one of the
FIGlet fonts that come with th-tool: standard (the default), small, slant, big.
The quickest way: pick a ready style, --style wordmark (or classic, neon, compact).
Colors (on a terminal, see --color): one color for all letters, or a gradient from
left to right. For a wordmark, the title of a script or the banner of a tool: short words
look best. With --output it is a picture (SVG, PNG), an HTML page or plain text.

Parameters:
      TEXT...                the text; several words are joined with spaces, \n starts a new line

Options:
  -s, --style=STYLE          a ready look, a font with its colors: classic (standard, no colors),
                             wordmark (slant, navy to purple), neon (big, rainbow), compact (small,
                               ocean);
                             --font and --gradient change one part of it
  -f, --font=FONT            standard (default), small, slant or big
  -g, --gradient=COLORS      one color, or several from left to right, separated by commas:
                             '#2b6cb0,#38b2ac', red,yellow, orange; or a gradient by name:
                             rainbow, sunset, ocean, forest, fire, krm
  -w, --width=COLUMNS        the widest line: words that do not fit go on the next line
                             (default: 80; 0: no limit)
      --theme=THEME          the background of a picture or a page: light (default) or dark
  -o, --output=FILE          write it into this file instead of the standard output;
                             its extension picks the format: .svg, .png, .html, else text
  -h, --help                 Show this help message and exit.

Options of th-tool (before or after the command):
      --var-file=NAME=FILE   a variable from a JSON, YAML or XML file (an object or an array) or a .
                               properties file:
                             person=data/person.json, conf=app.yaml, pom=pom.xml,
                             conf=app.properties; data=- reads the standard input (XML when it
                             starts with <, else YAML or JSON); can be repeated
      --var-res=NAME=RES     a variable from a resource on the class path, like
                             build=META-INF/build.properties (can be repeated)
      --vars-dir=DIR         a directory of variables: var-person.json (or .yaml, .yml, .xml) is the
                             variable person, var-conf.properties is conf (default: site/th-vars,
                             read only when it exists)
      --cu=[NAME=]CLASS      a class whose public static methods join cu: com.acme.TextUtils
                             gives cu.slug(...) and cu.TextUtils.slug(...), text=com.acme.TextUtils
                             gives only cu.text.slug(...) (classes with @CU need no option)
      --color=WHEN           colors: auto (on a terminal, unless NO_COLOR is set),
                             always or never
      --png-background=BG    what a .png or .ico output is drawn on: white (default) or
                             transparent (an icon: the edges of the shapes become alpha)
      --help-ex, --help-examples
                             the help with its examples and their whole output: th-tool --help-ex,
                             th-tool eval --help-ex
      --debug                errors with the chain of causes and the stack trace
                             (the same: TH_TOOL_DEBUG=1)

Exit codes:
  0   done
  1   an error while writing a file
  2   a wrong command line

More: th-tool banner --help-ex (help with 3 examples and their output)
      https://github.com/krm-demo/core-utils/tree/main/th-tool
```

</details>

<details><summary><code>th-tool example --help</code></summary>

```text
$ th-tool example --help
Render a built-in example page: runtime-info, build-info, svg-viewport

Usage: th-tool example [OPTIONS] NAME [SVG...]

Renders one of the built-in example pages: a single self-contained HTML file that also works
opened from the disk (file://). runtime-info and build-info have no JavaScript; svg-viewport has
a small script that resizes the pictures and measures them in the browser.
The templates are in the jar of th-tool, and every variable and helper of th-tool is there too.

Parameters:
      NAME                   runtime-info: this JVM and its host;
                             build-info: the manifest and the Maven projects of a jar
                               (default: the jar of th-tool);
                             svg-viewport: SVG pictures in resizable boxes and panes, with what
                               each one sees, which of its @media and @container rules match and why
      [SVG...]               for svg-viewport: an SVG file, a directory (its *.svg files) or an
                               http:// or https:// URL; one or more

Options:
  -i, --input=FILE           what to render: a jar for build-info
  -o, --output=FILE          the HTML file to write (directories are created); a directory
                             (an existing one, or ending with /) gets index.html
                             (default: the standard output)
      --title=TEXT           the title of the page
                             (default: the name of the report, the jar or the host)
  -f, --format=FORMAT        text: the same content as sections of names and values, in colors
                               on a terminal (see --color); html: the page; for svg-viewport
                               the text is a list of the pictures: size, viewBox, rules
                             (default: text on a terminal, html in a pipe, a file and with --output)
  -h, --help                 Show this help message and exit.

Options of th-tool (before or after the command):
      --var-file=NAME=FILE   a variable from a JSON, YAML or XML file (an object or an array) or a .
                               properties file:
                             person=data/person.json, conf=app.yaml, pom=pom.xml,
                             conf=app.properties; data=- reads the standard input (XML when it
                             starts with <, else YAML or JSON); can be repeated
      --var-res=NAME=RES     a variable from a resource on the class path, like
                             build=META-INF/build.properties (can be repeated)
      --vars-dir=DIR         a directory of variables: var-person.json (or .yaml, .yml, .xml) is the
                             variable person, var-conf.properties is conf (default: site/th-vars,
                             read only when it exists)
      --cu=[NAME=]CLASS      a class whose public static methods join cu: com.acme.TextUtils
                             gives cu.slug(...) and cu.TextUtils.slug(...), text=com.acme.TextUtils
                             gives only cu.text.slug(...) (classes with @CU need no option)
      --color=WHEN           colors: auto (on a terminal, unless NO_COLOR is set),
                             always or never
      --png-background=BG    what a .png or .ico output is drawn on: white (default) or
                             transparent (an icon: the edges of the shapes become alpha)
      --help-ex, --help-examples
                             the help with its examples and their whole output: th-tool --help-ex,
                             th-tool eval --help-ex
      --debug                errors with the chain of causes and the stack trace
                             (the same: TH_TOOL_DEBUG=1)

More: th-tool example --help-ex (help with 2 examples and their output)
      https://github.com/krm-demo/core-utils/tree/main/th-tool
```

</details>

<details><summary><code>th-tool mcp --help</code></summary>

```text
$ th-tool mcp --help
A small MCP server for desktop chat apps: draw formulas, plots and chains, compare data

Usage: th-tool mcp [OPTIONS]

Runs a local MCP server (Model Context Protocol) over the standard input and output, for chat
apps that start one, like the Claude and ChatGPT desktop apps. Its five tools take data only:
draw_formula (LaTeX to a picture), draw_plot (the JSON of cu.plotOf to a picture),
draw_chain (the JSON of cu.chainOf: a hanging chain or a bridge), draw_globe (the
JSON of cu.globeOf: the Earth with places) and compare_data (what changed between two
JSON or YAML texts). No expressions and no templates: a chat cannot run code through it. Pictures
go back as PNG; with --output-dir the SVG is saved too, and draw_chain and draw_globe
return the SVG text when asked ("svg": true). Nothing but MCP messages
goes to the standard output; the log goes to its file.
It ends when the input ends. The settings for the desktop apps: th-tool/README.md, MCP.

Options:
  -o, --output-dir=DIR       save the SVG of every picture in this directory too (it is created);
                             the answer names the file
  -h, --help                 Show this help message and exit.

Options of th-tool (before or after the command):
      --var-file=NAME=FILE   a variable from a JSON, YAML or XML file (an object or an array) or a .
                               properties file:
                             person=data/person.json, conf=app.yaml, pom=pom.xml,
                             conf=app.properties; data=- reads the standard input (XML when it
                             starts with <, else YAML or JSON); can be repeated
      --var-res=NAME=RES     a variable from a resource on the class path, like
                             build=META-INF/build.properties (can be repeated)
      --vars-dir=DIR         a directory of variables: var-person.json (or .yaml, .yml, .xml) is the
                             variable person, var-conf.properties is conf (default: site/th-vars,
                             read only when it exists)
      --cu=[NAME=]CLASS      a class whose public static methods join cu: com.acme.TextUtils
                             gives cu.slug(...) and cu.TextUtils.slug(...), text=com.acme.TextUtils
                             gives only cu.text.slug(...) (classes with @CU need no option)
      --color=WHEN           colors: auto (on a terminal, unless NO_COLOR is set),
                             always or never
      --png-background=BG    what a .png or .ico output is drawn on: white (default) or
                             transparent (an icon: the edges of the shapes become alpha)
      --help-ex, --help-examples
                             the help with its examples and their whole output: th-tool --help-ex,
                             th-tool eval --help-ex
      --debug                errors with the chain of causes and the stack trace
                             (the same: TH_TOOL_DEBUG=1)

Exit codes:
  0   the input ended
  1   an error while reading the input
  2   a wrong command line

More: th-tool mcp --help-ex (help with 1 example and their output)
      https://github.com/krm-demo/core-utils/tree/main/th-tool
```

</details>

<details><summary><code>th-tool --help-ex</code></summary>

```text
$ th-tool --help-ex
th-tool - Thymeleaf templates and expressions on the command line

Usage: th-tool [OPTIONS] COMMAND [ARGS]...
   or: jbang th-tool@krm-demo/core-utils [OPTIONS] COMMAND [ARGS]...

Renders Thymeleaf templates (Markdown, HTML, SVG, any text) and evaluates expressions,
with variables from JSON and .properties files and helpers for text, files, git and LaTeX.

Commands:
  eval             Evaluate an expression and print it as text, JSON, YAML, HTML or SVG
  process          Render template files to the standard output, a file or a directory
  process-dir      Render a directory of templates into another directory
  diff, reconcile  Reconcile two data files: what was added, removed and changed
  ansi             Turn colored output of a command into a picture (SVG), HTML or plain text
  record           Record the output of a pipe and render it as the terminal showed it
  replay           Play a recording back in the terminal, with its timing
  banner           Write a word in big letters (FIGlet fonts), in one color or a gradient
  example          Render a built-in example page: runtime-info, build-info, svg-viewport
  mcp              A small MCP server for desktop chat apps: draw formulas, plots and chains,
                     compare data
  help             Show the help of th-tool or of a command, like: th-tool help eval

Options (before or after the command):
      --var-file=NAME=FILE   a variable from a JSON, YAML or XML file (an object or an array) or a .
                               properties file:
                             person=data/person.json, conf=app.yaml, pom=pom.xml,
                             conf=app.properties; data=- reads the standard input (XML when it
                             starts with <, else YAML or JSON); can be repeated
      --var-res=NAME=RES     a variable from a resource on the class path, like
                             build=META-INF/build.properties (can be repeated)
      --vars-dir=DIR         a directory of variables: var-person.json (or .yaml, .yml, .xml) is the
                             variable person, var-conf.properties is conf (default: site/th-vars,
                             read only when it exists)
      --cu=[NAME=]CLASS      a class whose public static methods join cu: com.acme.TextUtils
                             gives cu.slug(...) and cu.TextUtils.slug(...), text=com.acme.TextUtils
                             gives only cu.text.slug(...) (classes with @CU need no option)
      --color=WHEN           colors: auto (on a terminal, unless NO_COLOR is set),
                             always or never
      --png-background=BG    what a .png or .ico output is drawn on: white (default) or
                             transparent (an icon: the edges of the shapes become alpha)
      --help-ex, --help-examples
                             the help with its examples and their whole output: th-tool --help-ex,
                             th-tool eval --help-ex
      --debug                errors with the chain of causes and the stack trace
                             (the same: TH_TOOL_DEBUG=1)
  -h, --help                 Show this help message and exit.
  -V, --version              Print version information and exit.

Variables in expressions and templates:
  cu     utility methods: cu.capitalize("text"), cu.latex("x^2"), cu.splitWordsList("a b"),
         the environment: cu.env.HOME, system properties: cu.sys["java.version"], the runtime: cu.rt;
         all of it, with signatures: th-tool eval cu.help
  files  files and globs: files.list("docs/**/*.md"), files.json("data.json"), files.yaml("a.yaml"), files.xml("pom.xml"), files.text("a.txt")
  md     Markdown as HTML: md.file("README.md"), md.html("**bold**")
  git    the history of files in git: git.pathHistory("docs/*.md").last
  tth    the template being rendered: tth.inputFile, tth.inputLang
  NAME   your own variables: --var-file, --var-res, --vars-dir
An expression is the inside of ${...} in a template (Thymeleaf, OGNL); strings are "..." or '...'.
In a shell, put it in single quotes, with double quotes inside: th-tool eval 'cu.env("HOME")'

Examples:
  # a simple expression
  $ th-tool eval '1 + 2 * 3'
  7

  # text with an environment variable ("world" when USER is not set)
  $ th-tool eval '"Hello, " + cu.env("USER", "world") + "."'
  Hello, ann.

  # the items of PATH, one per line
  $ th-tool eval 'cu.env.PATH.split(cu.sys["path.separator"])'
  /home/ann/.sdkman/candidates/jbang/current/bin
  /usr/local/bin
  /usr/bin
  /bin

  # the items of PATH as a YAML sequence
  $ th-tool eval --format yaml 'cu.env.PATH.split(cu.sys["path.separator"])'
  - /home/ann/.sdkman/candidates/jbang/current/bin
  - /usr/local/bin
  - /usr/bin
  - /bin

  # a few environment variables as YAML
  $ th-tool eval --format yaml '#{"home": cu.env.HOME, "user": cu.env("USER", "nobody"), "shell": cu.env("SHELL", "none")}'
  home: /home/ann
  user: ann
  shell: /bin/bash

  # a LaTeX formula as plain text (a LaTeX backslash is written twice)
  $ th-tool eval 'cu.latex("e^{i\\pi} + 1 = 0")'
  e^(iπ) + 1 = 0

  # a map and a list as JSON (colored on a terminal)
  $ th-tool eval --format json '#{"name": "Ann", "langs": {"Java", "Kotlin"}}'
  {
    "name": "Ann",
    "langs": [
      "Java",
      "Kotlin"
    ]
  }

  # a YAML picture: SVG, the same in every browser and on GitHub
  $ th-tool eval --format yaml-svg --output person.svg '#{"name": "Ann", "age": 7}'
  wrote person.svg

  # everything that cu has, with signatures
  $ th-tool eval cu.help
  cu: 635 function names from 41 utility classes
    cu.name(...) finds a method in any of them; cu.Namespace.name(...) picks one class;
  ...

  # render a template to the standard output
  $ echo 'Hello, [(${cu.env("USER", "world")})]!' > hello.txt && th-tool process hello.txt
  Hello, ann!

  # render a template into a file
  $ echo '<h1>Hello, [(${cu.env("USER", "world")})]!</h1>' > page.html.th && th-tool process page.html.th --output page.html
  wrote page.html

  # a JSON file as the variable person
  $ echo '{"name": "Ann"}' > person.json && th-tool --var-file person=person.json eval person.name
  Ann

  # an XML file: attributes and elements are properties, repeated elements a list
  $ echo '<person name="Ann"><lang>Java</lang><lang>Kotlin</lang></person>' > person.xml && th-tool --var-file person=person.xml eval 'person.name + ": " + person.lang[1]'
  Ann: Kotlin

  # reconcile two data files: YAML with JSON, as data (the order of the properties does not matter)
  $ echo '{name: Ann, langs: [Java]}' > a.yaml && echo '{"langs": ["Java", "Kotlin"], "name": "Anna"}' > b.json && th-tool diff a.yaml b.json
  - name: Ann
  + name: Anna
    langs:
    - Java
  + - Kotlin

  # colored output as a picture of a terminal window (SVG)
  $ printf 'This is a \033[31mred fragment\033[39m of text\n' > out.txt && th-tool ansi --title '$ ./demo.sh' --output out.svg out.txt
  wrote out.svg

  # record the output of a pipe: tests.cast, and its last screen as a picture of a terminal
  $ printf '\033[32mPASS\033[0m 12\n\033[31mFAIL\033[0m 1\n' | th-tool record --here --name tests --no-tee
  wrote tests.svg

  # play a recording back in the terminal, twice as fast (a pipe gets it without colors)
  $ printf '{"version": 2}\n[0.2, "o", "one\\r\\n"]\n[0.4, "o", "\\u001b[32mtwo\\u001b[0m\\r\\n"]\n' > demo.cast && th-tool replay demo.cast --speed 2
  one
  two

  # a word in big letters of a FIGlet font (on a terminal in colors with --gradient)
  $ th-tool banner --font small th-tool
   _   _       _            _
  | |_| |_ ___| |_ ___  ___| |
  |  _| ' \___|  _/ _ \/ _ \ |
   \__|_||_|   \__\___/\___/_|

  # a built-in page: this JVM and its host
  $ th-tool example runtime-info --output runtime-info.html
  wrote runtime-info.html

More in the help of each command: th-tool eval --help-ex (25), process (3), process-dir (1),
  diff (2), ansi (5), record (3), replay (1), banner (3), example (2), mcp (1)

Exit codes:
  0   success
  1   an error while running: a template, a file, data
  2   a wrong command line: an unknown command or option, a wrong value
  3   diff --exit-code: the files differ

More: https://github.com/krm-demo/core-utils/tree/main/th-tool
New to JBang? https://github.com/krm-demo/core-utils/blob/main/docs/jbang-installation.md
```

</details>
