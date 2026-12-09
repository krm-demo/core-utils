# th-tool: the help of every command

<!-- generated: by ./gradlew :th-tool:updateDocs (SkillDocs), do not edit -->

Word for word what `th-tool --help` and `th-tool COMMAND --help` print.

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
  example          Render a built-in example page: runtime-info, build-info, jacoco-coverage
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
  ...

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
  ...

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

  # a built-in page: this JVM and its host
  $ th-tool example runtime-info --output runtime-info.html
  wrote runtime-info.html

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
text, numbers and other values as they are, the items of arrays and lists one per line,
or the whole value as JSON or YAML (--format).
In a shell, put the expression in single quotes and strings inside it in double quotes.
An expression that starts with '-' goes after '--': th-tool eval -- -1 + 2

Parameters:
      EXPRESSION...          the expression; several arguments are joined with spaces:
                             th-tool eval 1 + 2

Options:
  -f, --format=FORMAT        text (default), json, yaml (colored on a terminal),
                             json-html, yaml-html (an HTML page),
                             json-svg, yaml-svg (an SVG picture)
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
      --debug                errors with the chain of causes and the stack trace
                             (the same: TH_TOOL_DEBUG=1)

Examples:
  # a simple expression
  $ th-tool eval '1 + 2 * 3'
  7

  # text with an environment variable ("world" when USER is not set)
  $ th-tool eval '"Hello, " + cu.env("USER", "world") + "."'
  Hello, ann.

  # an environment variable
  $ th-tool eval cu.env.HOME
  /home/ann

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

  # the items of PATH as a JSON array
  $ th-tool eval --format json 'cu.env.PATH.split(cu.sys["path.separator"])'
  [
    "/home/ann/.sdkman/candidates/jbang/current/bin",
    "/usr/local/bin",
  ...

  # a few environment variables as YAML
  $ th-tool eval --format yaml '#{"home": cu.env.HOME, "user": cu.env("USER", "nobody"), "shell": cu.env("SHELL", "none")}'
  home: /home/ann
  user: ann
  shell: /bin/bash

  # system properties of the JVM
  $ th-tool eval 'cu.sys["java.version"] + " on " + cu.sys["os.name"]'
  25.0.1 on Linux

  # a LaTeX formula as plain text
  $ th-tool eval 'cu.latex("x^2 - 1")'
  x² − 1

  # a LaTeX formula as plain text (a LaTeX backslash is written twice)
  $ th-tool eval 'cu.latex("e^{i\\pi} + 1 = 0")'
  e^(iπ) + 1 = 0

  # a map and a list as JSON (colored on a terminal)
  $ th-tool eval --format json '#{"name": "Ann", "langs": {"Java", "Kotlin"}}'
  {
    "name": "Ann",
    "langs": [
  ...

  # the runtime (Java, OS, host, CI) as YAML
  $ th-tool eval --format yaml cu.rt
  hostName: my-laptop
  userName: ann
  osName: Linux (amd64)
  ...

  # the same without colors (also when NO_COLOR is set, or the output is not a terminal)
  $ th-tool --color never eval --format yaml '#{"name": "Ann", "age": 7}'
  name: Ann
  age: 7

  # a YAML picture: SVG, the same in every browser and on GitHub
  $ th-tool eval --format yaml-svg --output person.svg '#{"name": "Ann", "age": 7}'
  wrote person.svg

  # colored JSON as an HTML page
  $ th-tool eval --format json-html --output person.html '#{"name": "Ann", "age": 7}'
  wrote person.html

  # only what JsonPaths select (--except leaves it out)
  $ th-tool eval --format json --only '$.name' --only '$.langs[0]' '#{"name": "Ann", "age": 7, "langs": {"Java", "Kotlin"}}'
  {
    "name": "Ann",
    "langs": [
  ...

  # a picture with what a JsonPath selects highlighted
  $ th-tool eval --format yaml-svg --output todo.svg --highlight '$.todo[?(@.done == false)].task' '#{"todo": {#{"task": "build", "done": true}, #{"task": "deploy", "done": false}}}'
  wrote todo.svg

  # where a name of cu comes from
  $ th-tool eval 'cu.which("capitalize")'
  cu.capitalize(...) picks by the arguments one of (earlier wins a tie):
    StringUtils.capitalize(String) : String
    WordUtils.capitalize(String, char[]) : String
  ...

  # everything that cu has, with signatures
  $ th-tool eval cu.help
  cu: 635 function names from 41 utility classes
    cu.name(...) finds a method in any of them; cu.Namespace.name(...) picks one class;
  ...

  # a JSON file as the variable person
  $ echo '{"name": "Ann"}' > person.json && th-tool --var-file person=person.json eval person.name
  Ann

  # a YAML file as the variable person
  $ echo '{name: Ann, langs: [Java, Kotlin]}' > person.yaml && th-tool --var-file person=person.yaml eval 'person.langs[1]'
  Kotlin

  # an XML file: attributes and elements are properties, repeated elements a list
  $ echo '<person name="Ann"><lang>Java</lang><lang>Kotlin</lang></person>' > person.xml && th-tool --var-file person=person.xml eval 'person.name + ": " + person.lang[1]'
  Ann: Kotlin

More: th-tool --help (the variables of templates and all examples)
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
      --debug                errors with the chain of causes and the stack trace
                             (the same: TH_TOOL_DEBUG=1)

Examples:
  # render a template to the standard output
  $ echo 'Hello, [(${cu.env("USER", "world")})]!' > hello.txt && th-tool process hello.txt
  Hello, ann!

  # render a template into a file
  $ echo '<h1>Hello, [(${cu.env("USER", "world")})]!</h1>' > page.html.th && th-tool process page.html.th --output page.html
  wrote page.html

  # a template with a JSON variable, into a directory (without .th)
  $ echo '{"name": "Ann"}' > person.json && echo '<p>[(${person.name})]</p>' > card.html.th && th-tool process --var-file person=person.json --output public/ card.html.th
  wrote public/card.html

More: th-tool --help (the variables of templates and all examples)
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
      --debug                errors with the chain of causes and the stack trace
                             (the same: TH_TOOL_DEBUG=1)

Examples:
  # render a directory of templates into another one
  $ mkdir -p site && echo '<h1>[(${cu.env("USER", "world")})]</h1>' > site/index.html && th-tool process-dir --input-dir site --output-dir public
  rendered 1 and copied 0 files: site -> public

More: th-tool --help (the variables of templates and all examples)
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
      --debug                errors with the chain of causes and the stack trace
                             (the same: TH_TOOL_DEBUG=1)

Examples:
  # reconcile two data files: YAML with JSON, as data (the order of the properties does not matter)
  $ echo '{name: Ann, langs: [Java]}' > a.yaml && echo '{"langs": ["Java", "Kotlin"], "name": "Anna"}' > b.json && th-tool diff a.yaml b.json
  - name: Ann
  + name: Anna
    langs:
  ...

  # the changes with their JsonPaths, the items of the list matched by their id
  $ echo '[{id: 1, name: Ann}, {id: 2, name: Bob}]' > a.yaml && echo '[{id: 2, name: Bob}, {id: 1, name: Anna}]' > b.yaml && th-tool diff --format changes --match-by '$=id' a.yaml b.yaml
  ~ $[?(@.id == 1)].name: "Ann" -> "Anna"

Exit codes:
  0   done (the files may differ, unless --exit-code)
  1   an error while reading: a file, data
  2   a wrong command line
  3   the files differ (only with --exit-code)

More: th-tool --help (the variables of templates and all examples)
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
                             (like 0.4), then the whole text stays for 3 seconds, and again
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
      --debug                errors with the chain of causes and the stack trace
                             (the same: TH_TOOL_DEBUG=1)

Examples:
  # colored output (ANSI escape sequences) without the colors
  $ printf 'This is a \033[31mred fragment\033[39m of text\n' > out.txt && th-tool ansi out.txt
  This is a red fragment of text

  # colored output as a picture of a terminal window (SVG)
  $ printf 'This is a \033[31mred fragment\033[39m of text\n' > out.txt && th-tool ansi --title '$ ./demo.sh' --output out.svg out.txt
  wrote out.svg

  # colored output as an HTML page, on a dark background
  $ printf '\033[1;32mPASS\033[0m 12  \033[1;31mFAIL\033[0m 1  \033[38;5;208mSKIP\033[0m 2\n' > tests.txt && th-tool ansi --theme dark --output tests.html tests.txt
  wrote tests.html

  # a recording of asciinema (asciinema rec demo.cast) as an SVG that plays it back
  $ printf '{"version": 2}\n[0.5, "o", "$ make\\r\\n"]\n[1.5, "o", "\\u001b[32mdone\\u001b[0m\\r\\n"]\n' > demo.cast && th-tool ansi --title '$ make' --output demo.svg demo.cast
  wrote demo.svg

  # colored output as an SVG whose lines appear one by one
  $ printf '\033[32mPASS\033[0m 12\n\033[31mFAIL\033[0m 1\n' > tests.txt && th-tool ansi --typed 0.5 --output tests.svg tests.txt
  wrote tests.svg

Exit codes:
  0   done
  1   an error while reading or writing a file
  2   a wrong command line

More: th-tool --help (the variables of templates and all examples)
      https://github.com/krm-demo/core-utils/tree/main/th-tool
```

</details>

<details><summary><code>th-tool example --help</code></summary>

```text
$ th-tool example --help
Render a built-in example page: runtime-info, build-info, jacoco-coverage

Usage: th-tool example [OPTIONS] NAME

Renders one of the built-in example pages: a single HTML file without JavaScript.
The templates are in the jar of th-tool, and every variable and helper of th-tool is there too.

Parameters:
      NAME                   runtime-info: this JVM and its host;
                             build-info: the manifest and the Maven projects of a jar
                               (default: the jar of th-tool);
                             jacoco-coverage: a JaCoCo XML report with nested packages,
                               sortable without JavaScript (default: the report of a Gradle or
                               a Maven build in the current directory: build/reports/jacoco/test/
                               jacocoTestReport.xml or target/site/jacoco/jacoco.xml)

Options:
  -i, --input=FILE           what to render: a jar for build-info,
                             a JaCoCo XML report for jacoco-coverage
  -o, --output=FILE          the HTML file to write (directories are created)
                             (default: the standard output)
      --title=TEXT           the title of the page
                             (default: the name of the report, the jar or the host)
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
      --debug                errors with the chain of causes and the stack trace
                             (the same: TH_TOOL_DEBUG=1)

Examples:
  # a built-in page: this JVM and its host
  $ th-tool example runtime-info --output runtime-info.html
  wrote runtime-info.html

More: th-tool --help (the variables of templates and all examples)
      https://github.com/krm-demo/core-utils/tree/main/th-tool
```

</details>
