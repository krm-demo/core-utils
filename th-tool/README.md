# th-tool

[core-utils](../README.md) › [Use it](../README.md#docs) › **th-tool commands** · [🗺️ Site map](https://krm-demo.github.io/core-utils/)\
[Install JBang step by step](../docs/jbang-installation.md) · [Templates and `cu` in detail](../docs/th-tool.md) ·
[Gradle, Maven, GitHub workflow](../docs/th-tool-everywhere.md) · [Native binaries](https://github.com/krm-demo/th-tool-native) ·
[Gallery](../examples/th-tool/gallery/rendered) · [Notebook](../examples/th-tool/notebooks/README.md) ·
[Demo tests](https://krm-demo.github.io/core-utils/main/th-tool/tests/#demo)

th-tool renders [Thymeleaf](https://www.thymeleaf.org/) templates (Markdown, HTML, SVG, any text) and evaluates
expressions from the command line. Variables come from JSON and `.properties` files, and helpers cover text, files,
git and LaTeX. It is a small Java program: [JBang](https://www.jbang.dev/) runs it with one command, with nothing
else to install.

![th-tool --help in colors: the commands and the options](docs/th-tool-help.svg)

The picture is the beginning of `th-tool --color always --help`, drawn by `th-tool ansi` (the whole help, as
text, is [below](#help)). `./gradlew :th-tool:updateDocs` draws it again.

## Install

Three ways to get the command `th-tool`. Pick one; they can also live side by side:

| Way | What you get | What it needs |
|---|---|---|
| [**native binary**](#native-binary) (recommended) | `th-tool` starts in ~40 ms | nothing: no Java, no JBang |
| [**a JBang alias**](#a-jbang-alias) | `th-tool` runs the newest release through JBang | JBang and one line in the startup file of your shell |
| [**JBang app install**](#jbang-app-install) | `th-tool` runs through JBang | JBang; `jbang app setup` edits the startup files of your shell |

Each prints what it is: `th-tool --version` says `(native binary, ...)` on its first line for the native binary, and
nothing like it for the JVM.

### Native binary

**Native binary**: one file, no Java, starts in ~40 ms instead of ~570 ms. It is built from the jars of each release
on Maven Central by [krm-demo/th-tool-native](https://github.com/krm-demo/th-tool-native), which also explains how
and has the archives for unpacking by hand:

| System | Install |
|---|---|
| macOS, Linux with [Homebrew](https://brew.sh) | `brew install krm-demo/native/th-tool` ([krm-demo/homebrew-native](https://github.com/krm-demo/homebrew-native)) |
| Windows with [Scoop](https://scoop.sh) | `scoop bucket add krm-demo-native https://github.com/krm-demo/scoop-native`, then `scoop install krm-demo-native/th-tool` ([krm-demo/scoop-native](https://github.com/krm-demo/scoop-native)) |
| Ubuntu 22.04+, Debian 12+, RHEL 9, Amazon Linux 2023 | `apt` or `dnf` from [krm-demo/linux-native](https://github.com/krm-demo/linux-native) |
| any Linux or macOS | `curl -fsSL https://raw.githubusercontent.com/krm-demo/th-tool-native/main/install.sh \| sh` (another folder: `TH_TOOL_BIN=<folder>` before `sh`) |
| Python, with the native binary for this system | `pip install th-tool` ([From Python and Jupyter](#from-python-and-jupyter)) |
| Node.js, with the native binary for this system | `npm install th-tool` ([From Node.js](#from-nodejs)) |

### JBang app install

**On the JVM with JBang**: three steps. Each ends with a check, so you can tell at once whether it worked. Skip a step if its check already
passes.

**1. JBang.** Check with `jbang version`: it prints a version number. If it says `command not found`, install it:

```bash
curl -Ls https://sh.jbang.dev | bash -s - app setup                  # macOS, Linux, WSL, Git Bash
```
```powershell
iex "& { $(iwr -useb https://ps.jbang.dev) } app setup"              # Windows PowerShell
```

This installs JBang into `~/.jbang`, and `app setup` adds `~/.jbang/bin` to the `PATH` in your shell's startup files
(`~/.zshrc`, `~/.bash_profile` and similar: a block starting with `# Add JBang to environment`). Then **open a new
terminal**, so that it sees the new `PATH`. You don't need to install a JDK first: JBang downloads one when no
Java 21 or newer is found.

**2. th-tool as a command.**

```bash
jbang app install th-tool@krm-demo/core-utils
```

JBang downloads the newest release of th-tool from Maven Central and puts the command `th-tool` into `~/.jbang/bin`.

**3. Check.**

```console
$ th-tool --version
th-tool 21.35.1
built at 2026-12-05T21:49:00Z
Java 25.0.1+8-LTS (Amazon.com Inc.)

$ th-tool eval '1 + 2 * 3'
7
```

If you see `th-tool: command not found`, `~/.jbang/bin` is not on the `PATH` yet: open a new terminal, or run
`jbang app setup` once.

| You want to | Run |
|---|---|
| try it without installing anything but JBang | `jbang th-tool@krm-demo/core-utils --help` |
| update to the newest release | `jbang --fresh th-tool@krm-demo/core-utils --version`, then `jbang app install --force th-tool@krm-demo/core-utils` ([why](#where-th-tool-comes-from)) |
| an exact version (scripts, CI) | `jbang io.github.krm-demo:th-tool:21.35.1 --version` |
| remove the command | `jbang app uninstall th-tool` |
| use it in a GitHub workflow | the action, see [In a GitHub workflow](#in-a-github-workflow) |
| see every step, with what each command prints | [docs/jbang-installation.md](../docs/jbang-installation.md) |

For scripts and AI agents: do the steps in order and run each check. `jbang version` and `th-tool --version` exit
with 0 only when the command works, so stop at the first check that fails.

### A JBang alias

Nothing to install but JBang (step 1 above): one line in the startup file of your shell makes `th-tool` mean
`jbang th-tool@krm-demo/core-utils`. Add the line of your shell, then **open a new terminal**:

| Shell | The line | Where it goes |
|---|---|---|
| bash, zsh: Linux, macOS, WSL, Git Bash on Windows | `alias th-tool='jbang th-tool@krm-demo/core-utils'` | `~/.bashrc`, or `~/.zshrc` on macOS |
| PowerShell: Windows (and `pwsh` on Linux or macOS) | `function th-tool { jbang th-tool@krm-demo/core-utils @args }` | the file that `$PROFILE` names (`notepad $PROFILE`) |
| cmd.exe | `doskey th-tool=jbang th-tool@krm-demo/core-utils $*` | typed in the window: it lasts until the window closes |

- **Next to the native binary**, give the alias another name, like `th-tool-jvm`: then `th-tool` stays the native
  binary and both are at hand (to compare them, or to try a release before its native binary is built).
- **A newer release**: JBang keeps the version it found first; `th-tool --version` after `jbang --fresh
  th-tool@krm-demo/core-utils --version` shows the newest one. The alias itself never changes.
- **Remove it**: delete the line, and open a new terminal.

### From Python and Jupyter

The package [th-tool](../th-tool-python/README.md) (`import th_tool as th`) runs th-tool from Python:
`th.eval("1 + 2 * 3")`, `th.process("page.html.th", vars={...})`, `th.run(...)` for any command line; in Jupyter
an SVG result shows as a picture.

```bash
pip install th-tool
```

Its wheels bring the native binary of th-tool along (macOS, Linux with glibc 2.34+, Windows x64). Elsewhere, it runs
a th-tool installed in one of the ways above, or `TH_TOOL_BIN` set to the path of any executable of th-tool. A shell
alias is not a command that Python can see. `TH_TOOL_BIN` here is the path of the program itself, like `/usr/local/bin/th-tool`; for `install.sh` of th-tool-native it is the folder to install into, like `/usr/local/bin`. The alternative, a release from this repository:
`pip install "git+https://github.com/krm-demo/core-utils@<version>#subdirectory=th-tool-python"`.

### From Node.js

The npm package [th-tool](../th-tool-node/README.md) does the same for Node.js 18+ (ES module or `require`, with
TypeScript types): `await evaluate("1 + 2 * 3")`, `await processTemplate("page.html.th", { vars })`, `runSync([...])`
for any command line.

```bash
npm install th-tool
```

It brings the native binary along for this system, as the optional dependency `@krm-demo/th-tool-<platform>`.
Elsewhere, it runs a th-tool installed in one of the ways above, or `TH_TOOL_BIN`, like the Python package. The
alternative, from a checkout of a release tag:

```bash
git clone --depth 1 --branch <version> https://github.com/krm-demo/core-utils.git
npm install ./core-utils/th-tool-node
```

## Where th-tool comes from

- **Maven Central only.** The alias says `io.github.krm-demo:th-tool:RELEASE`, with no other repository, so JBang
  asks Maven Central for the newest release and downloads it into `~/.m2/repository`. There is no fallback:
  [GitHub Pages](https://krm-demo.github.io/core-utils/) has only documentation and reports, and GitHub Packages
  (pre-releases for the CI) needs a GitHub token even to read.
- **The `[jbang]` lines show `RELEASE`, not the version.** `th-tool --version` tells which version runs.
- **JBang remembers the version it found the first time** and does not ask Maven Central again. After a
  [new release](https://github.com/krm-demo/core-utils/releases/latest), ask again once:
  `jbang --fresh th-tool@krm-demo/core-utils --version` (and `jbang app install --force th-tool@krm-demo/core-utils`
  for the installed command).
- **Upgrading** every way of installing (JBang, the native binary, `pip`, `npm`, notebooks, the GitHub Action):
  [docs/upgrading.md](../docs/upgrading.md).
- **An exact version**, for scripts and CI that must not change by themselves:
  `jbang io.github.krm-demo:th-tool:21.32.1 --version`. The versions are on
  [Maven Central](https://central.sonatype.com/artifact/io.github.krm-demo/th-tool/versions).

th-tool is tested on Ubuntu, Red Hat (UBI 9), macOS and Windows: the workflow
[os-matrix](https://github.com/krm-demo/core-utils/actions/workflows/os-matrix.yml) runs every example below through
JBang on each of them, and [the page of the four systems](https://krm-demo.github.io/core-utils/os-matrix/) shows
what th-tool sees there (system, Java, encoding, `PATH`) after every push to `main`. More uses of th-tool and
core-utils, each with its code: [examples/README.md](../examples/README.md).

New to JBang? [docs/jbang-installation.md](../docs/jbang-installation.md) shows every step, from installing a JDK
with SDKMAN to the first template, with what each command prints.

### In a GitHub workflow

```yaml
- uses: krm-demo/core-utils/.github/actions/th-tool@main
  with:
    args: process docs/README.md.th --output README.md
```

### In a Gradle or a Maven build

```kotlin
plugins { id("io.github.krm-demo.th-tool") version "<version>" }      // build.gradle.kts
repositories { mavenCentral() }                                       // where th-tool itself comes from

tasks.register<org.krmdemo.thtool.gradle.ThTool>("readme") {
    args("process", "README.md.th", "--output", "README.md")
}
```

```bash
mvn io.github.krm-demo:th-tool-maven-plugin:<version>:run -Dth-tool.args="process README.md.th --output README.md"
```

The same command line everywhere: every example below in all five forms (command line, JBang, a GitHub workflow,
Gradle, Maven), each of them tested, and the setup of the plugins: [docs/th-tool-everywhere.md](../docs/th-tool-everywhere.md).

## To the clipboard

`--clip` puts the result on the clipboard instead of the standard output, so the next Ctrl+V (Cmd+V on a Mac) pastes
it into an email, a messenger or an editor, with no file in between:

```console
$ th-tool process --clip report.html.th
copied to the clipboard as HTML and plain text (3.2 KB)
$ th-tool eval --clip '"Hello, " + "world"'
copied to the clipboard as text (12 bytes)
$ th-tool process --clip card.svg.th
copied to the clipboard as a PNG image, an SVG image and plain text (161.3 KB)
```

What the result goes as is chosen by the name of the template (`.html`, `.svg`, anything else is text), by the
`--format` of `eval`, or by `--clip-as=auto|text|html|svg|png`. The clipboard holds several formats at once and the
application that pastes takes the one it understands: HTML pastes as formatted content into Gmail or Outlook and as its
source into an editor; SVG goes as a PNG picture (for email clients and messengers: Gmail, Outlook, Slack, Telegram,
WhatsApp do not show SVG), as an SVG image (for an SVG editor) and as its source.

| System | Tool | Formats |
|---|---|---|
| macOS | `pbcopy`, `osascript` (built in) | HTML with plain text; SVG as PNG, SVG and plain text |
| Windows, WSL | `powershell.exe` (built in) | HTML with plain text; SVG as PNG, SVG and plain text |
| Linux, Wayland | `wl-copy` (package `wl-clipboard`) | one: HTML, PNG for SVG, or text (`--clip-as=svg` for the SVG, `--clip-as=text` for the source) |
| Linux, X11 | `xclip` | one, as with Wayland |

The tools of the system are used (no AWT), so the content stays on the clipboard after th-tool exits and `--clip`
works the same in a native binary. Where there is no clipboard (SSH, a container, CI) or no tool for it, th-tool says
so and exits with 1: write the result into a file with `--output` instead. The result can be up to 16 MB.

The PNG is drawn by th-tool itself (`SvgRaster` of core-utils: no AWT, the same in the native binary), at 2 pixels per
unit for retina screens, on white. `--output card.png` writes the same picture into a file, and `--clip-as=png` puts the
PNG alone on the clipboard. It draws the SVG that th-tool and core-utils make (formulas, plots, cards, dumps); for
anything else (`<text>`, gradients, filters) it says what it cannot draw, and `--clip` then puts the SVG and its source
without a PNG.

## Any SVG in a page of its own

`th-tool example svg-viewport` puts SVG pictures into one HTML page for testing them: each in a box you resize by its
edges (or by a preset size), as an `<img>` or as an inline `<svg>`. Next to the box, measured live in the browser: the
size the picture sees (the box for an `<img>`, the window for an inline `<svg>`), every `@media` and `@container` rule
inside it, whether it matches now and **why**, a ruler with the breakpoints, and the scale of its `viewBox` for
`meet`, `slice` and `none`. At the end all the pictures go into workspaces of three and four panes with splitters,
each pane choosing its picture. Full screen buttons (the Fullscreen API, from `file://` too) give the whole screen to
the page, to a box, to a workspace or to one pane. It is the page of [SVG and the viewport](../examples/th-tool/viewport) made for any
pictures.

```console
$ th-tool example svg-viewport logo.svg icons/ https://example.org/chart.svg --output page.html
wrote page.html
$ th-tool example svg-viewport icons/ --output site/        # a directory gets index.html
wrote site/index.html
$ th-tool example svg-viewport logo.svg icons/ --format text  # what is in them: size, viewBox, rules
```

The arguments are SVG files, directories (their `*.svg` files, by name) and `http://` or `https://` URLs; a URL is
read through the proxy of Java (`-Dhttps.proxyHost=... -Dhttps.proxyPort=...`, in `JAVA_TOOL_OPTIONS` for JBang).
Every picture is in the page as it is, so the page is **one self-contained file**: send it, or open it from the disk
(`file://`), with no server. "open it alone" shows a picture by itself in a new tab, where its `@media` rules see the
window. An inline copy drops the `<script>` elements of a picture; the `<img>` shows the file exactly as it is.

## MCP: for desktop chat apps

`th-tool mcp` is a small local [MCP](https://modelcontextprotocol.io) server over the standard input and output. A chat
app that cannot run commands starts it and gets five tools that take data only: `draw_formula` (LaTeX to a picture),
`draw_plot` (the JSON of `cu.plotOf` to a picture), `draw_chain` (the JSON of `cu.chainOf`: a hanging chain, a suspension
or a cable-stayed bridge, with its readings), `draw_globe` (the JSON of `cu.globeOf`: the Earth with named places) and
`compare_data` (what changed between two JSON or YAML texts).
There is no `eval` and no template: a chat cannot run code on the machine through it. Pictures go back as PNG; with
`--output-dir DIR` the SVG is saved there too and the answer names the file. `draw_chain` and `draw_globe` also return
the SVG text when the call asks for it with `"svg": true`. "Draw a chain of length 130 hanging between two posts 100
apart" is enough for the chat to call it with `{"chain": {"span": 100, "length": 130}}`.

"Show Paris, Tokyo and New York on a globe" is enough for `draw_globe`: the chat knows the coordinates and sends
`{"globe": {"places": [{"name": "Paris", "at": [48.86, 2.35]}, ...]}}`. Without `"center"` the globe is turned to the
places; `"fromSun": "2026-12-30T18:00"` shows the day side at that time (UTC) instead, `"fromOrbit"` the Earth from the side
with day and night, and the answer names the places on
the far side. A turning globe is too big for a chat, so the answer gives the command that saves it:
`th-tool eval --output globe.svg "cu.globe().center(81.3, -35.5).place('Paris', 48.86, 2.35)...spin(144, 14.4)"`, about 1 MB: fewer frames for a phone, 360 for a smooth turn on a large screen, and th-tool says the size of a file over 1 MB.

| Where | Does `th-tool mcp` work there? |
|---|---|
| Claude desktop app, on macOS and Windows | yes |
| ChatGPT desktop app, Codex | yes |
| agents that run commands, like Claude Code | yes, but [the skill](../skills/th-tool/SKILL.md) costs fewer tokens |
| Claude on the web or a phone, ChatGPT on the web | no: they need a server on the internet |

A desktop app may not see the `PATH` of your shell, so give the full path of th-tool: `which th-tool` on macOS and
Linux (like `/opt/homebrew/bin/th-tool`), `where th-tool` on Windows.

**Claude desktop app**: Settings, Developer, Edit Config opens `claude_desktop_config.json`
(`~/Library/Application Support/Claude/` on macOS, `%APPDATA%\Claude\` on Windows). Add the server and restart the app:

```json
{
  "mcpServers": {
    "th-tool": {
      "command": "/opt/homebrew/bin/th-tool",
      "args": ["mcp", "--output-dir", "/Users/me/Pictures/th-tool"]
    }
  }
}
```

**Codex** (`~/.codex/config.toml`); the ChatGPT desktop app takes the same command and arguments where it offers
local MCP servers:

```toml
[mcp_servers.th-tool]
command = "/opt/homebrew/bin/th-tool"
args = ["mcp"]
```

Without an installed th-tool, JBang works too: `"command": "jbang"` (its full path) and
`"args": ["th-tool@krm-demo/core-utils", "mcp"]`; it starts slower. The log goes to the log file of th-tool, never to
the standard output, which carries only MCP messages.

## Examples

Each example works as written in bash and zsh, in an empty directory: the test `ThToolExamplesIT` runs every one of
them and checks what it prints (`./gradlew :th-tool:cliExamplesTest`). Where the output depends on the machine (a
user name, a path), it is a sample.

They show one feature at a time. [The recipes](../examples/th-tool/recipes/README.md) start from a task instead: a table
of open pull requests from the JSON of `gh`, the drift between the configs of staging and production.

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

## Help

`th-tool`, `th-tool --help` and `th-tool help` print the same help, in colors on a terminal; `th-tool COMMAND --help`
(or `th-tool help COMMAND`) prints the help of a command. Here it is word for word: these sections are generated from
the help itself (`./gradlew :th-tool:updateDocs`, and `ThToolDocsTest` fails when they differ).

<!-- generated:help -->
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
<!-- /generated:help -->

## Errors

A mistake on the command line is one short message on the standard error: what is wrong, the closest right spelling,
the synopsis of the command and how to get its help. The exit code is `2`.

```console
$ th-tool evl '1 + 2'
error: unknown command 'evl'
  did you mean: th-tool eval?
  usage: th-tool [OPTIONS] COMMAND [ARGS]...
     or: jbang th-tool@krm-demo/core-utils [OPTIONS] COMMAND [ARGS]...
  help:  th-tool --help

$ th-tool eval --outptu result.txt '1 + 2'
error: unknown option '--outptu' of th-tool eval
  did you mean: --output?
  usage: th-tool eval [OPTIONS] EXPRESSION...
  help:  th-tool eval --help
```

A mistake in an expression or a template is reported like a compiler does: the file, the line and the column, the
line itself with a caret under the mistake, and a hint. The exit code is `1`. `--debug` (or `TH_TOOL_DEBUG=1`) adds
the chain of causes and the stack trace.

```console
$ th-tool eval 'cu.capitalise("text")'
error: cu has no 'capitalise' - did you mean cu.capitalize(...)?
     | cu.capitalise("text")
     |    ^^^^^^^^^^
  (--debug or TH_TOOL_DEBUG=1 for details)
```

Results go to the standard output and everything else to the standard error, so a result can be piped or captured:
`VERSION=$(th-tool eval 'cu.sys["java.version"]')`. th-tool writes its log into `$TH_TOOL_LOG_DIR`, or else into
`th-tool-logs` in the temporary directory, never into the current directory.

## Java API

```kotlin
implementation("io.github.krm-demo:th-tool:<version>")
```

```java
import org.krmdemo.thtool.ThymeleafTool;
import org.krmdemo.thtool.helpers.CoreUtilsHelper;

ThymeleafTool tt = new ThymeleafTool(CoreUtilsHelper::register, ctx -> ctx.setVariable("name", "Ann"));
Object value = tt.evaluate("'Hello, ' + name");                 // "Hello, Ann": the value itself, not text
String html = tt.processTemplateContent("<p>[(${name})]</p>");  // "<p>Ann</p>"
```

The Java API throws the same errors as the command line prints: `ThToolException`, a `RuntimeException` whose
`getMessage()` is the first line of the error, `getHint()` the advice and `report()` the whole report with the caret.
Nothing throws checked exceptions. [examples/jbang/PlotSvg.java](../examples/jbang/PlotSvg.java) is a whole script.
