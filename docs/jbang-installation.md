# JBang and th-tool, step by step

[core-utils](../README.md) › [Use it](../README.md#docs) › **JBang step by step** · [🗺️ Site map](https://krm-demo.github.io/core-utils/)\
[th-tool commands](../th-tool/README.md) · [Templates and `cu` in detail](th-tool.md) · [Gallery](../examples/th-tool/gallery/rendered)

[JBang](https://www.jbang.dev/) runs a Java program, a script or a tool from Maven Central with one command: no
project, no build, no `pom.xml`. It is new for most people, even for those who know Java. This page installs
everything that th-tool needs, one step at a time, and shows what each command prints, so that you can tell at once
whether a step worked. Version numbers change: yours may be newer than the ones shown here.

In a hurry? [th-tool/README.md, Install](../th-tool/README.md#install) has the same in three commands, each
with its check.

The commands are for a terminal on macOS or Linux (bash or zsh). On Windows, use WSL or Git Bash, or install JBang
without SDKMAN (see [Step 4](#step-4-jbang)).

## Step 1: SDKMAN

[SDKMAN](https://sdkman.io/) installs and switches versions of Java tools: JDKs, Maven, Gradle and JBang.

```console
$ curl -s "https://get.sdkman.io" | bash
...
All done!

Please open a new terminal, or run the following in the existing one:

    source "/home/ann/.sdkman/bin/sdkman-init.sh"

Then issue the following command:

    sdk help

Enjoy!!!
```

Open a new terminal (or run the `source` line it shows) and check:

```console
$ sdk version

SDKMAN!
script: 5.19.0
native: 0.7.4 (linux x86_64)
```

| If you see | It means | Do this |
|---|---|---|
| `sdk: command not found` | the terminal was open before the installation | open a new terminal, or run the `source` line above |
| `Looks like a previous installation of SDKMAN exists` | SDKMAN is already there | nothing: go on with `sdk version` |
| `curl: command not found` | no curl | install it: `sudo apt install curl` (Debian, Ubuntu) |

## Step 2: a JDK

th-tool needs Java 21 or newer. `sdk list java` shows the JDKs; the identifier is in the last column, like
`25.0.1-tem` (Eclipse Temurin).

```console
$ sdk install java 25.0.1-tem

Downloading: java 25.0.1-tem

In progress...

######################################################################## 100.0%

Repackaging Java 25.0.1-tem...

Done repackaging...

Installing: java 25.0.1-tem
Done installing!

Setting java 25.0.1-tem as default.
```

```console
$ java -version
openjdk version "25.0.1" 2025-10-21 LTS
OpenJDK Runtime Environment Temurin-25.0.1+8 (build 25.0.1+8-LTS)
OpenJDK 64-Bit Server VM Temurin-25.0.1+8 (build 25.0.1+8-LTS, mixed mode, sharing)
```

| If you see | It means | Do this |
|---|---|---|
| `Stop! java 25.0.1-tem is not available` | a newer version replaced it | `sdk list java` and pick one of 21 or newer |
| `java -version` shows 17 or older | another JDK comes first in `PATH` | `sdk default java 25.0.1-tem`, open a new terminal |
| `java: command not found` | the terminal was open before | open a new terminal |

You can skip this step: when JBang finds no JDK, it downloads one itself (into `~/.jbang/cache/jdks`).

## Step 3 (optional): Maven and Gradle

th-tool does not need them. You need one of them to build Java projects, like this repository (it has
`./gradlew`, which downloads its own Gradle).

```console
$ sdk install maven
...
Done installing!

$ mvn -v
Apache Maven 3.9.11 (3e54c93a704957b63ee3494413a2b544fd3d825b)
Maven home: /home/ann/.sdkman/candidates/maven/current
Java version: 25.0.1, vendor: Eclipse Adoptium, runtime: /home/ann/.sdkman/candidates/java/25.0.1-tem
...

$ sdk install gradle
...
Done installing!

$ gradle -v

------------------------------------------------------------
Gradle 8.14.2
------------------------------------------------------------
...
```

## Step 4: JBang

```console
$ sdk install jbang
...
Done installing!

$ jbang version
0.132.0
```

Without SDKMAN: `curl -Ls https://sh.jbang.dev | bash -s - app setup` (macOS, Linux), or in PowerShell on Windows
`iex "& { $(iwr -useb https://ps.jbang.dev) } app setup"`; then open a new terminal.

| If you see | It means | Do this |
|---|---|---|
| `jbang: command not found` | the terminal was open before | open a new terminal |
| `UnsupportedClassVersionError ... class file version 65.0` later | th-tool runs with Java 17 or older | Step 2, or `jbang --java 21+ ...` |

## Step 5: th-tool

The first run downloads th-tool and its libraries from Maven Central into `~/.m2/repository` (a few seconds,
only once). JBang reports this on the standard error, with `[jbang]` in front:

```console
$ jbang th-tool@krm-demo/core-utils --version
[jbang] Resolving dependencies...
[jbang]    io.github.krm-demo:th-tool:RELEASE
[jbang] Dependencies resolved
th-tool 21.31.0
built at 2026-12-04T10:00:00Z
Java 25.0.1+8-LTS (Eclipse Adoptium)
```

`th-tool@krm-demo/core-utils` is an alias in [jbang-catalog.json](../jbang-catalog.json) of the GitHub repository
`krm-demo/core-utils`: JBang reads it from there. The same, without the catalog: `jbang io.github.krm-demo:th-tool:RELEASE`.

### Where th-tool comes from

- **Maven Central only.** The alias says `io.github.krm-demo:th-tool:RELEASE`, with no other repository, so JBang
  asks Maven Central for the newest release and downloads it into `~/.m2/repository`. There is no fallback:
  [GitHub Pages](https://krm-demo.github.io/core-utils/) has only documentation and reports, and GitHub Packages
  (pre-releases for the CI) needs a GitHub token even to read.
- **The `[jbang]` lines show `RELEASE`, not the version.** `th-tool --version` tells which version runs.
- **JBang remembers the version it found the first time** and does not ask Maven Central again. After a
  [new release](https://github.com/krm-demo/core-utils/releases/latest), ask again once:
  `jbang --fresh th-tool@krm-demo/core-utils --version` (and `jbang app install --force th-tool@krm-demo/core-utils`
  for the installed command).
- **An exact version**, for scripts and CI that must not change by themselves:
  `jbang io.github.krm-demo:th-tool:21.32.1 --version`. The versions are on
  [Maven Central](https://central.sonatype.com/artifact/io.github.krm-demo/th-tool/versions).

Install it as a command, so that you can type `th-tool` instead of `jbang th-tool@krm-demo/core-utils`. The first
time, JBang adds its directory `~/.jbang/bin` to `PATH` in `~/.bashrc` or `~/.zshrc` and asks for a new terminal:

```console
$ jbang app install th-tool@krm-demo/core-utils
[jbang] Command installed: th-tool
[jbang] JBang environment setup completed...
Please start a new Shell for changes to take effect
```

In a new terminal:

```console
$ th-tool eval '1 + 2 * 3'
7
```

| If you see | It means | Do this |
|---|---|---|
| `th-tool: command not found` | the terminal was open before `app install` | open a new terminal |
| `[jbang] [ERROR] Could not resolve dependencies` | no access to Maven Central | check the network or the proxy (`JAVA_TOOL_OPTIONS=-Dhttps.proxyHost=...`) |
| an old version of th-tool (`--version` is older than the [latest release](https://github.com/krm-demo/core-utils/releases/latest)), or an old behavior, like no message at all | JBang remembers the version it found the first time | `jbang --fresh th-tool@krm-demo/core-utils --version`, and `jbang app install --force th-tool@krm-demo/core-utils` |
| `error: unknown command ...` and a hint | th-tool runs: the command line has a typo | the message says what to write; `th-tool --help` |

`th-tool` with no arguments prints its whole help, and every example below is in it. Remove the command with
`jbang app uninstall th-tool`.

## Step 6: examples

Each example works as written in bash and zsh, in an empty directory (a test runs all of them). Where the output
depends on the machine (a user name, a path), it is a sample.

<!-- generated:examples -->
A simple expression:

```console
$ th-tool eval '1 + 2 * 3'
7
```

Text with an environment variable ("world" when USER is not set):

```console
$ th-tool eval '"Hello, " + cu.env("USER", "world") + "."'
Hello, ann.
```

An environment variable:

```console
$ th-tool eval cu.env.HOME
/home/ann
```

The items of PATH, one per line:

```console
$ th-tool eval 'cu.env.PATH.split(cu.sys["path.separator"])'
/home/ann/.sdkman/candidates/jbang/current/bin
/usr/local/bin
/usr/bin
/bin
```

The items of PATH as a YAML sequence:

```console
$ th-tool eval --format yaml 'cu.env.PATH.split(cu.sys["path.separator"])'
- /home/ann/.sdkman/candidates/jbang/current/bin
- /usr/local/bin
- /usr/bin
- /bin
```

The items of PATH as a JSON array:

```console
$ th-tool eval --format json 'cu.env.PATH.split(cu.sys["path.separator"])'
[
  "/home/ann/.sdkman/candidates/jbang/current/bin",
  "/usr/local/bin",
  "/usr/bin",
  "/bin"
]
```

A few environment variables as YAML:

```console
$ th-tool eval --format yaml '#{"home": cu.env.HOME, "user": cu.env("USER", "nobody"), "shell": cu.env("SHELL", "none")}'
home: /home/ann
user: ann
shell: /bin/bash
```

System properties as JSON: path lists of cu.sys and cu.env are arrays (--no-split-paths: strings):

```console
$ th-tool eval --only '$["java.class.path"]' --only '$["os.name"]' cu.sys
{
  "java.class.path": [
    "/home/ann/.m2/repository/io/github/krm-demo/th-tool/21.48.1/th-tool-21.48.1.jar"
  ],
  "os.name": "Linux"
}
```

System properties of the JVM:

```console
$ th-tool eval 'cu.sys["java.version"] + " on " + cu.sys["os.name"]'
25.0.1 on Linux
```

A LaTeX formula as plain text:

```console
$ th-tool eval 'cu.latex("x^2 - 1")'
x² − 1
```

A LaTeX formula as plain text (a LaTeX backslash is written twice):

```console
$ th-tool eval 'cu.latex("e^{i\\pi} + 1 = 0")'
e^(iπ) + 1 = 0
```

A root with a real bar: a line of _ above (.ansi() lets the terminal draw it, .overline() the font):

```console
$ th-tool eval 'cu.latex("x = \\frac{-b \\pm \\sqrt{b^2 - 4ac}}{2a}").twoLine()'
           ________
x = (−b ± √b² − 4ac)/2a
```

A map and a list as JSON (colored on a terminal):

```console
$ th-tool eval --format json '#{"name": "Ann", "langs": {"Java", "Kotlin"}}'
{
  "name": "Ann",
  "langs": [
    "Java",
    "Kotlin"
  ]
}
```

The runtime (Java, OS, host, CI) as YAML:

```console
$ th-tool eval --format yaml cu.rt
hostName: my-laptop
userName: ann
osName: Linux (amd64)
javaVersion: 25.0.1+8-LTS
...
```

The same without colors (also when NO_COLOR is set, or the output is not a terminal):

```console
$ th-tool --color never eval --format yaml '#{"name": "Ann", "age": 7}'
name: Ann
age: 7
```

A YAML picture: SVG, the same in every browser and on GitHub:

```console
$ th-tool eval --format yaml-svg --output person.svg '#{"name": "Ann", "age": 7}'
wrote person.svg
```

Colored JSON as an HTML page:

```console
$ th-tool eval --format json-html --output person.html '#{"name": "Ann", "age": 7}'
wrote person.html
```

Only what JsonPaths select (--except leaves it out):

```console
$ th-tool eval --format json --only '$.name' --only '$.langs[0]' '#{"name": "Ann", "age": 7, "langs": {"Java", "Kotlin"}}'
{
  "name": "Ann",
  "langs": [
    "Java"
  ]
}
```

A picture with what a JsonPath selects highlighted:

```console
$ th-tool eval --format yaml-svg --output todo.svg --highlight '$.todo[?(@.done == false)].task' '#{"todo": {#{"task": "build", "done": true}, #{"task": "deploy", "done": false}}}'
wrote todo.svg
```

Where a name of cu comes from:

```console
$ th-tool eval 'cu.which("capitalize")'
cu.capitalize(...) picks by the arguments one of (earlier wins a tie):
  StringUtils.capitalize(String) : String
  WordUtils.capitalize(String, char[]) : String
...
```

Everything that cu has, with signatures:

```console
$ th-tool eval cu.help
cu: 635 function names from 41 utility classes
  cu.name(...) finds a method in any of them; cu.Namespace.name(...) picks one class;
...
```

Render a template to the standard output:

```console
$ echo 'Hello, [(${cu.env("USER", "world")})]!' > hello.txt && th-tool process hello.txt
Hello, ann!
```

Render a template into a file:

```console
$ echo '<h1>Hello, [(${cu.env("USER", "world")})]!</h1>' > page.html.th && th-tool process page.html.th --output page.html
wrote page.html
```

A JSON file as the variable person:

```console
$ echo '{"name": "Ann"}' > person.json && th-tool --var-file person=person.json eval person.name
Ann
```

A YAML file as the variable person:

```console
$ echo '{name: Ann, langs: [Java, Kotlin]}' > person.yaml && th-tool --var-file person=person.yaml eval 'person.langs[1]'
Kotlin
```

An XML file: attributes and elements are properties, repeated elements a list:

```console
$ echo '<person name="Ann"><lang>Java</lang><lang>Kotlin</lang></person>' > person.xml && th-tool --var-file person=person.xml eval 'person.name + ": " + person.lang[1]'
Ann: Kotlin
```

A template with a JSON variable, into a directory (without .th):

```console
$ echo '{"name": "Ann"}' > person.json && echo '<p>[(${person.name})]</p>' > card.html.th && th-tool process --var-file person=person.json --output public/ card.html.th
wrote public/card.html
```

Render a directory of templates into another one:

```console
$ mkdir -p site && echo '<h1>[(${cu.env("USER", "world")})]</h1>' > site/index.html && th-tool process-dir --input-dir site --output-dir public
rendered 1 and copied 0 files: site -> public
```

Reconcile two data files: YAML with JSON, as data (the order of the properties does not matter):

```console
$ echo '{name: Ann, langs: [Java]}' > a.yaml && echo '{"langs": ["Java", "Kotlin"], "name": "Anna"}' > b.json && th-tool diff a.yaml b.json
- name: Ann
+ name: Anna
  langs:
  - Java
+ - Kotlin
```

The changes with their JsonPaths, the items of the list matched by their id:

```console
$ echo '[{id: 1, name: Ann}, {id: 2, name: Bob}]' > a.yaml && echo '[{id: 2, name: Bob}, {id: 1, name: Anna}]' > b.yaml && th-tool diff --format changes --match-by '$=id' a.yaml b.yaml
~ $[?(@.id == 1)].name: "Ann" -> "Anna"
```

Colored output (ANSI escape sequences) without the colors:

```console
$ printf 'This is a \033[31mred fragment\033[39m of text\n' > out.txt && th-tool ansi out.txt
This is a red fragment of text
```

Colored output as a picture of a terminal window (SVG):

```console
$ printf 'This is a \033[31mred fragment\033[39m of text\n' > out.txt && th-tool ansi --title '$ ./demo.sh' --output out.svg out.txt
wrote out.svg
```

Colored output as an HTML page, on a dark background:

```console
$ printf '\033[1;32mPASS\033[0m 12  \033[1;31mFAIL\033[0m 1  \033[38;5;208mSKIP\033[0m 2\n' > tests.txt && th-tool ansi --theme dark --output tests.html tests.txt
wrote tests.html
```

A recording of asciinema (asciinema rec demo.cast) as an SVG that plays it back:

```console
$ printf '{"version": 2}\n[0.5, "o", "$ make\\r\\n"]\n[1.5, "o", "\\u001b[32mdone\\u001b[0m\\r\\n"]\n' > demo.cast && th-tool ansi --title '$ make' --output demo.svg demo.cast
wrote demo.svg
```

Colored output as an SVG whose lines appear one by one:

```console
$ printf '\033[32mPASS\033[0m 12\n\033[31mFAIL\033[0m 1\n' > tests.txt && th-tool ansi --typed 0.5 --output tests.svg tests.txt
wrote tests.svg
```

Record the output of a pipe: tests.cast, and its last screen as a picture of a terminal:

```console
$ printf '\033[32mPASS\033[0m 12\n\033[31mFAIL\033[0m 1\n' | th-tool record --here --name tests --no-tee
wrote tests.svg
```

A page that plays the recording back: pause, seek, speed, line by line:

```console
$ printf 'step 1\nstep 2\n\033[1;32mdone\033[0m\n' | th-tool record --here --name steps --no-tee --skin macos --title '$ ./steps.sh' -o steps.html
wrote steps.html
```

An animated GIF for a mail or a chat; each line of a task is a marker (a chapter of the player):

```console
$ printf '> Task :compile\nok\n> Task :test\n\033[32mPASS\033[0m\n' | th-tool record --here --name build --no-tee --mark '^> Task :' -o build.gif
wrote build.gif
```

Play a recording back in the terminal, twice as fast (a pipe gets it without colors):

```console
$ printf '{"version": 2}\n[0.2, "o", "one\\r\\n"]\n[0.4, "o", "\\u001b[32mtwo\\u001b[0m\\r\\n"]\n' > demo.cast && th-tool replay demo.cast --speed 2
one
two
```

One call of the MCP server by hand, the way a chat app calls it: a JSON-RPC message per line:

```console
$ echo '{"jsonrpc":"2.0","id":1,"method":"tools/call","params":{"name":"compare_data","arguments":{"before":"a: 1","after":"a: 2"}}}' | th-tool mcp
{"jsonrpc":"2.0","id":1,"result":{"content":[{"type":"text","text":"0 added, 0 removed, 1 changed:\n~ $.a: 1 -> 2"}],"isError":false}}
```

A word in big letters of a FIGlet font (on a terminal in colors with --gradient):

```console
$ th-tool banner --font small th-tool
 _   _       _            _
| |_| |_ ___| |_ ___  ___| |
|  _| ' \___|  _/ _ \/ _ \ |
 \__|_||_|   \__\___/\___/_|
```

A ready style (classic, wordmark, neon, compact): a wordmark as a picture:

```console
$ th-tool banner --style wordmark --theme dark --output core-utils.svg core-utils
wrote core-utils.svg
```

The same big letters in a template or an expression:

```console
$ th-tool eval 'cu.banner("ok", "small")'
     _
 ___| |__
/ _ \ / /
\___/_\_\
```

A built-in page: this JVM and its host:

```console
$ th-tool example runtime-info --output runtime-info.html
wrote runtime-info.html
```

Any SVG files, directories or http(s) URLs in one page: resizable boxes, the rules that match, panes:

```console
$ echo '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 40 20"><circle cx="10" cy="10" r="8"/></svg>' > dot.svg && th-tool example svg-viewport dot.svg --output dot.html
wrote dot.html
```

The version of th-tool and of Java:

```console
$ th-tool --version
th-tool 21.31.0
built at 2026-12-04T10:00:00Z
Java 25.0.1+8-LTS (Eclipse Adoptium)
```
<!-- /generated:examples -->

## What next

- [th-tool/README.md](../th-tool/README.md): the whole help of every command, errors, the Java API.
- [docs/th-tool.md](th-tool.md): templates and the variable `cu` in detail, pages from Markdown, data files and git,
  LaTeX in templates.
- [The gallery](../examples/th-tool/gallery/rendered): plots and formulas that th-tool renders from one JSON file into
  Markdown, HTML and SVG.
- [The demo tests](https://krm-demo.github.io/core-utils/main/th-tool/tests/#demo): templates and data next to the pictures
  they make.
- [examples/jbang](../examples/jbang): JBang scripts that use core-utils and th-tool from Java, like
  `jbang examples/jbang/PlotSvg.java "x^3 - 3x" cubic.svg`.
