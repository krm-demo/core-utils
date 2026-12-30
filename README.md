# core-utils

<a href="https://krm-demo.github.io/core-utils/"><img src="docs/images/nav/site-map.svg" height="44" alt="Site map: every page of core-utils on one map"></a>

**Java utilities that draw, dump and document**, and **th-tool**, a template tool built on them: plots like
matplotlib in pure Java, LaTeX written once for SVG, HTML and Markdown, any object as colored JSON or YAML, and
templates that call any utility through one variable, `cu`, with no Java code. Java 21 or newer.

| | Every page of the site is also on the [site map](https://krm-demo.github.io/core-utils/) |
|---|---|
| **See it**<br>pictures and examples | [Gallery](https://krm-demo.github.io/core-utils/main/gallery/) · [Demo tests](https://krm-demo.github.io/core-utils/main/th-tool/tests/#demo): every picture next to its source (of main; those of each release are in the [release catalog](https://krm-demo.github.io/core-utils/releases/index.html)) · [A plot in five steps](https://krm-demo.github.io/core-utils/main/gallery/index.html#five-steps) · [Examples of every use](examples/README.md) · [Notebook: Python, Jupyter, Colab](examples/th-tool/notebooks/README.md) |
| **Use it**<br>install and usage | [Get it](#get-it): the dependency, th-tool through JBang · [Install th-tool](#install-th-tool): native binary, JBang · [JBang step by step](docs/jbang-installation.md) · [th-tool commands](th-tool/README.md) · [Templates and `cu`](docs/th-tool.md) · [In Gradle, Maven, a workflow, Python, Node.js](docs/th-tool-everywhere.md) · [From an AI agent](#use-th-tool-from-an-ai-agent) · [Upgrading](docs/upgrading.md) |
| **Project**<br>releases and quality | [Releases](https://krm-demo.github.io/core-utils/releases/): **public** on Maven Central, for users of the library; **internal**, built and tested first, promoted to public when good; **main**, the latest push, not a release · JavaDoc of the [latest public release](https://krm-demo.github.io/core-utils/latest/core-utils/index.html), the [latest internal one](https://krm-demo.github.io/core-utils/latest-internal/core-utils/index.html), [main](https://krm-demo.github.io/core-utils/main/core-utils/index.html) · [Maven Central](https://central.sonatype.com/artifact/io.github.krm-demo/core-utils) · [Sources](https://github.com/krm-demo/core-utils) · [Structure](docs/structure.md) · [Build](docs/build.md) · [Security](#security) · [How it is built](docs/how-it-is-built.md) |
| **Status**<br>of main, live | [![build](https://github.com/krm-demo/core-utils/actions/workflows/build.yml/badge.svg)](https://github.com/krm-demo/core-utils/actions/workflows/build.yml) [![tested on Ubuntu, Red Hat, macOS, Windows](https://img.shields.io/endpoint?url=https://krm-demo.github.io/core-utils/os-matrix/badge.json)](https://krm-demo.github.io/core-utils/os-matrix/) [![core-utils tests](https://img.shields.io/endpoint?url=https://krm-demo.github.io/core-utils/main/core-utils/badges/tests.json&label=tests)](https://krm-demo.github.io/core-utils/main/core-utils/tests/) [![core-utils coverage](https://img.shields.io/endpoint?url=https://krm-demo.github.io/core-utils/main/core-utils/badges/coverage.json&label=coverage)](https://krm-demo.github.io/core-utils/main/core-utils/coverage/) [![Maven Central](https://img.shields.io/maven-central/v/io.github.krm-demo/core-utils?logo=apachemaven)](https://central.sonatype.com/artifact/io.github.krm-demo/core-utils) [![OpenSSF Scorecard](https://api.scorecard.dev/projects/github.com/krm-demo/core-utils/badge)](https://scorecard.dev/viewer/?uri=github.com/krm-demo/core-utils) |

<a href="examples/th-tool/gallery/rendered/parabola.svg"><img src="examples/th-tool/gallery/rendered/parabola.svg" width="49%" alt="The most beautiful parabola: y = x² − 2x − 3"></a>
<a href="examples/th-tool/gallery/rendered/euler.svg"><img src="examples/th-tool/gallery/rendered/euler.svg" width="49%" alt="Euler's identity, every constant in its color"></a>

No fonts in any picture: every letter is a path (Latin Modern, the Computer Modern of LaTeX), laid out with LaTeX's own
rules, so a formula looks like LaTeX in every browser, on GitHub and in any SVG viewer or editor. Words in any
language, from one template: the same card [in Russian](examples/th-tool/gallery/rendered/euler.ru.svg)
(Тождество Эйлера). Every picture is made by the code shown next to it.

## Get it

```kotlin
dependencies {
    implementation("io.github.krm-demo:core-utils:<version>")      // plots, LaTeX, dumps, utilities
}
```

It brings Jackson and Project Reactor on the versions it is tested with (and Apache Commons at run time). th-tool needs nothing installed but
[JBang](https://www.jbang.dev/) (or a JDK); new to JBang? [step by step, with what each command prints](docs/jbang-installation.md):

```bash
# the whole help of th-tool, with examples
jbang th-tool@krm-demo/core-utils --help

# x² − 1
jbang th-tool@krm-demo/core-utils eval 'cu.latex("x^2 - 1")'
```

> [!IMPORTANT]
> **To get a newer release, add `--fresh` once.** JBang remembers the version it found the first time and keeps
> running it; `--fresh` makes it look at Maven Central again:
> ```bash
> jbang --fresh th-tool@krm-demo/core-utils --version   # now the newest release; later runs use it without --fresh
> ```

More one-liners (environment variables, `PATH` as YAML, a template into a file):
[examples/README.md](examples/README.md#th-tool-in-one-line).
To have `th-tool` as a command, see [Install th-tool](#install-th-tool) at the end.

## What it can do

Each item links to its example in **[examples/README.md](examples/README.md)**, with the code and what it makes:

- [**Plots like matplotlib, in pure Java**](examples/README.md#plots-like-matplotlib-in-pure-java): a function
  written the way people write it, its intercepts and extrema found and labelled, no fonts.
- [**LaTeX written once, the same in every output**](examples/README.md#latex-written-once-the-same-in-every-output):
  SVG, HTML, GitHub Markdown and plain text from one formula, without KaTeX.
- [**Any object as colored JSON or YAML**](examples/README.md#any-object-as-colored-json-or-yaml): in a terminal,
  in HTML, or as an SVG picture for a README.
- [**A command recorded, as the terminal showed it**](docs/th-tool.md#recording-a-command-th-tool-record-and-th-tool-replay):
  `cmd | th-tool record`, then an SVG, a PNG, a GIF for a mail, a page with a player, or `th-tool replay` in the
  terminal; in the window of macOS, Windows or a Linux web console ([real recordings](examples/th-tool/record)).

  ![a Gradle build recorded by th-tool record, played back](examples/th-tool/record/gradle-build-play.svg)
- [**Big letters for a wordmark**](docs/th-tool.md#big-letters-th-tool-banner): `th-tool banner --style wordmark '[( th-tool )]'`
  in a FIGlet font; pick a ready style (`classic`, `wordmark`, `neon`, `compact`) or your own font and gradient,
  on a terminal or as a picture; `cu.banner(...)` in templates.
- [**Templates with no Java code**](examples/README.md#templates-with-no-java-code-one-variable-cu): one variable,
  `cu`, with every utility, the environment and the system properties; whole sites from Markdown, data files and git.
- [**A typo is easy to find**](examples/README.md#a-typo-is-easy-to-find): every error at its line and column,
  with a "did you mean".
- [**Badges and JavaDoc that documents itself**](examples/README.md#badges-and-javadoc-that-documents-itself):
  coverage and Maven Central badges, formulas and test counts in JavaDoc.
- [**Mono and Flux helpers**](examples/reactive.md): a recorded workload replayed in time, as recorded or faster,
  and a value later; the same JBang script with core-utils and without it.
- [**JBang scripts**](examples/README.md#jbang-scripts): core-utils from a single `.java` file.
- [**Test and coverage reports for your project**](cu-reports-gradle-plugin/README.md): one HTML page each, no
  JavaScript, like [ours](https://krm-demo.github.io/core-utils/main/), from the XML your build already writes: the
  Gradle plugin `io.github.krm-demo.cu-reports` or the [Maven plugin](cu-reports-maven-plugin/README.md)
  `cu-reports-maven-plugin` (from 21.49); the numbers on the console too, at the end of the build.

  ![a real Gradle build with the plugin: the tests, the coverage and their summary at the end](examples/th-tool/record/summary-gradle-play.svg)
- [**Tested on Ubuntu, Red Hat, macOS and Windows**](examples/README.md#tested-on-ubuntu-red-hat-macos-and-windows):
  [what th-tool sees on each system](https://krm-demo.github.io/core-utils/os-matrix/), renewed after every push.

## Docs

**Use it**: install and usage

- [th-tool/README.md](th-tool/README.md): the help of every command, examples, errors and the Java API
- [docs/jbang-installation.md](docs/jbang-installation.md): JBang and th-tool step by step, with what each command prints
- [docs/th-tool.md](docs/th-tool.md): th-tool and `cu` in detail, LaTeX in templates
- [docs/th-tool-everywhere.md](docs/th-tool-everywhere.md): every example of th-tool on the command line, through
  JBang, in a GitHub workflow, Gradle, Maven, Python and JavaScript
- [docs/upgrading.md](docs/upgrading.md): a newer release of core-utils and th-tool, in every place it reaches

**See it**: pictures and examples

- [examples/README.md](examples/README.md): what core-utils and th-tool are for, an example of every use;
  [the gallery](examples/th-tool/gallery/rendered): plots and formulas from one JSON file, also
  [as a Jupyter notebook](examples/th-tool/notebooks/README.md) made from Python data
- [docs/ansi-escape-sequences.md](docs/ansi-escape-sequences.md): colored output of commands (ANSI escape
  sequences) explained, and turned into SVG pictures and HTML for documentation with `CuAnsi` and `th-tool ansi`

**Project**: how it is made

- [docs/structure.md](docs/structure.md): the modules and their test and coverage badges, packages,
  dependencies, versions and releases
- [docs/build.md](docs/build.md): how to build it: one module, one kind of test, reports, th-tool from the sources,
  the end-to-end tests through JBang
- [docs/how-it-is-built.md](docs/how-it-is-built.md): how core-utils is built with AI coding agents: GitHub issues
  as tasks, parallel sessions under one set of rules, CI, releases approved by the owner;
  [llms.txt](llms.txt): an index of these docs for AI tools

## Security

- **Report a vulnerability** privately with GitHub's
  [Report a vulnerability](https://github.com/krm-demo/core-utils/security/advisories/new); see [SECURITY.md](SECURITY.md).
- **Dependencies.** The [dependency graph](https://github.com/krm-demo/core-utils/network/dependencies) of GitHub gets
  the dependencies Gradle actually resolves ([`dependency-graph.yml`](.github/workflows/dependency-graph.yml)), so
  Dependabot raises alerts for them and opens security updates. Version updates come every day and are merged when
  the build is green. A pull request that brings in a dependency with a known high or critical vulnerability fails
  the dependency review.
- **Code.** CodeQL (Java and the GitHub workflows) and secret scanning with push protection;
  [OpenSSF Scorecard](https://scorecard.dev/viewer/?uri=github.com/krm-demo/core-utils) rates the practices of the repository.
- **On Maven Central** every library comes with its [CycloneDX](https://cyclonedx.org) SBOM
  (`<artifact>-<version>-cyclonedx.json` and `.xml`) next to the jar, all files signed with GPG.

## License

[Apache License 2.0](LICENSE) © 2025-2026 krm-demo. See [NOTICE](NOTICE) for bundled third-party files.

## Build

A JDK 21 or newer is all you need (CI uses 25): `./gradlew` downloads Gradle and the libraries.

```bash
git clone https://github.com/krm-demo/core-utils.git && cd core-utils
./gradlew clean build                             # every module from scratch: compile, tests, JavaDoc, coverage (about a minute)
./gradlew :core-utils:test                        # the unit tests of one module
./gradlew :th-tool:run --args="eval 1 + 2"        # th-tool from the sources
```

More (one kind of test, reports, the end-to-end tests through JBang): [docs/build.md](docs/build.md).

## Build from sources locally

To use the current sources from another project on your machine, build every library and install it into your local
Maven repository (`~/.m2/repository/io/github/krm-demo/`, version `<line>-SNAPSHOT` from `gradle.properties`):

```bash
git clone https://github.com/krm-demo/core-utils.git && cd core-utils
./gradlew publishToMavenLocal         # or an installed Gradle 9: gradle publishToMavenLocal
```

That puts core-utils, core-utils-index, cu-reports, core-utils-javadoc and th-tool into `~/.m2`, each as a jar,
a sources jar, a JavaDoc jar and a POM, unsigned (signing runs only when a key is given). A local build is the light
one: it leaves out the Gradle and Maven plugins of th-tool and cu-reports (`-Pcu.plugins=true` adds them) and the
CycloneDX SBOMs (`-Pcu.sbom=true`), and its
JavaDoc does not link to docs.oracle.com. CI (`CI=true`, set by GitHub Actions) builds everything. No native binaries
are built: those come from [krm-demo/th-tool-native](https://github.com/krm-demo/th-tool-native).

The tests run too, and `-x test` does not skip them: the JavaDoc jar of a module carries its test and coverage
reports, so the build fails without them. On a warm cache it takes about two minutes. Why a second run is
faster, and how to build with no caches at all: [Clean builds and caches](docs/build.md#clean-builds-and-caches).

JBang looks into `~/.m2` first, so the scripts and th-tool run the installed SNAPSHOT when you give its version:

```bash
jbang -Dcu.version=21.50-SNAPSHOT examples/jbang/SmokeTest.java   # any script of examples/jbang
jbang io.github.krm-demo:th-tool:21.50-SNAPSHOT --version             # th-tool from ~/.m2
.github/jbang-it.sh 21.50-SNAPSHOT                                     # every JBang end-to-end test of CI
```

The pages of the reports and demos open from the disk: the last section below builds them all into `build/site/`
(the viewport demo with its splitters: `build/site/viewport/index.html`).

## Install th-tool

**Native binary** (one file, no Java, starts in ~40 ms instead of ~570 ms), built from the jars on Maven Central by
[krm-demo/th-tool-native](https://github.com/krm-demo/th-tool-native):

| System | Install |
|---|---|
| macOS, Linux with [Homebrew](https://brew.sh) | `brew install krm-demo/native/th-tool` ([krm-demo/homebrew-native](https://github.com/krm-demo/homebrew-native)) |
| Windows with [Scoop](https://scoop.sh) | `scoop bucket add krm-demo-native https://github.com/krm-demo/scoop-native`, then `scoop install krm-demo-native/th-tool` ([krm-demo/scoop-native](https://github.com/krm-demo/scoop-native)) |
| Ubuntu 22.04+, Debian 12+, RHEL 9, Amazon Linux 2023 | `apt` or `dnf` from [krm-demo/linux-native](https://github.com/krm-demo/linux-native) |
| any Linux or macOS | `curl -fsSL https://raw.githubusercontent.com/krm-demo/th-tool-native/main/install.sh \| sh` (another folder: `TH_TOOL_BIN=<folder>` before `sh`) |
| Python, with the native binary for this system | `pip install th-tool` (below) |
| Node.js, with the native binary for this system | `npm install th-tool` (below) |

**On the JVM** with [JBang](https://www.jbang.dev/), the same release from Maven Central:

```bash
curl -Ls https://sh.jbang.dev | bash -s - app setup   # only if `jbang version` says "command not found"; then open a new terminal
jbang app install th-tool@krm-demo/core-utils          # the command th-tool, the newest release from Maven Central
th-tool --version                                      # the check: "th-tool 21.35.1", the build time and the Java
```

Or nothing installed but JBang: an alias, one line in the startup file of your shell, for bash and zsh
`alias th-tool='jbang th-tool@krm-demo/core-utils'` (PowerShell and cmd.exe:
[th-tool/README.md, A JBang alias](th-tool/README.md#a-jbang-alias)). Next to the native binary, name it `th-tool-jvm`.

To upgrade the installed command to a newer release, `--fresh` first, then install again over the old one:

```bash
jbang --fresh th-tool@krm-demo/core-utils --version    # JBang looks at Maven Central again: the newest release
jbang app install --force th-tool@krm-demo/core-utils  # the command th-tool now runs it
```

**In a build or a workflow**, with the same command line: the Gradle plugin `io.github.krm-demo.th-tool`, the Maven
plugin `io.github.krm-demo:th-tool-maven-plugin`, and the GitHub Action `krm-demo/core-utils/.github/actions/th-tool`;
every example of th-tool in each of these forms: [docs/th-tool-everywhere.md](docs/th-tool-everywhere.md).

**From Python and Jupyter**, the package [th-tool](th-tool-python/README.md) runs th-tool: its wheels bring the native
binary along (macOS, Linux with glibc 2.34+, Windows x64); elsewhere it runs an installed th-tool, or `TH_TOOL_BIN`
set to the path of any executable of th-tool. In Jupyter an SVG result shows as a picture, and `help(th)` documents
it all:

```python
# pip install th-tool
import th_tool as th
th.eval("1 + 2 * 3").text                                   # '7'
th.eval('cu.latex("x^2 - 1").svg()')                        # the formula, as a picture in Jupyter
th.eval("person", format="yaml", vars={"person": {"name": "Ann", "age": 7}}).text
th.process("page.html.th", output="page.html", vars={"items": [1, 2, 3]})
```

**From Node.js**, the npm package [th-tool](th-tool-node/README.md) does the same, as an ES module or with `require`,
with TypeScript types:

```js
// npm install th-tool   (with the native binary for this system, as the package @krm-demo/th-tool-<platform>)
import { evaluate, processTemplate, runSync } from "th-tool";
(await evaluate("1 + 2 * 3")).text;                                 // '7'
(await evaluate("person", { format: "yaml", vars: { person: { name: "Ann", age: 7 } } })).text;
await processTemplate("page.html.th", { output: "page.html", vars: { items: [1, 2, 3] } });
runSync(["--version"]).stdout;
```

Windows, updates, an exact version, a GitHub workflow, and what to do when a check fails:
[th-tool/README.md, Install](th-tool/README.md#install). Every step, with what each command prints:
[docs/jbang-installation.md](docs/jbang-installation.md).

## Use th-tool from an AI agent

[skills/th-tool](skills/th-tool/SKILL.md) is an [Agent Skill](https://agentskills.io): it teaches Claude Code,
Codex, Gemini CLI, Copilot, Cursor and other agents to draw formulas and plots with th-tool and to render templates,
from the examples of this repository, with a script that checks the result.

| Agent | Install |
|---|---|
| Claude Code | `/plugin marketplace add krm-demo/core-utils`, then `/plugin install th-tool@krm-demo` (Claude Code 2.1.275 or later: `/plugin install th-tool --marketplace krm-demo/core-utils`) |
| any agent that reads skills | `npx skills add krm-demo/core-utils --skill th-tool` |
| claude.ai | upload `th-tool-<version>.skill` (a zip of the skill) from a [release](https://github.com/krm-demo/core-utils/releases) as a skill in the settings |

Its references (every command, every example with its output, the gallery) are generated from the help and the
examples, and the tests fail when they are stale: `./gradlew :th-tool:updateDocs`.

[skills/core-utils](skills/core-utils/SKILL.md) is the second skill: for writing Java with the library. It names the
class and the import for each task and shows examples that compile, each one a test of the library written into the
pages with its imports and its output (`./gradlew :core-utils:updateDocs`).

| Agent | Install |
|---|---|
| Claude Code | `/plugin install core-utils@krm-demo` (after `/plugin marketplace add krm-demo/core-utils`) |
| any agent that reads skills | `npx skills add krm-demo/core-utils --skill core-utils` |
| claude.ai | upload `core-utils-<version>.skill` from a [release](https://github.com/krm-demo/core-utils/releases) |

Agents that install nothing of ours can ask a docs service:

| Service | How an agent uses it |
|---|---|
| [Context7](https://context7.com) | its MCP server or `npx ctx7 library core-utils`, then `npx ctx7 docs <library id> "<question>"`: the pages of `docs/`, `examples/` and `skills/` as [context7.json](context7.json) lists them |

## The reports on your machine

The reports of the build (tests, coverage, JavaDoc, the th-tool demos), as on
https://krm-demo.github.io/core-utils/main/, on your machine in `build/site/`, opened straight from the disk:

```bash
scripts/site-local.sh                  # ./gradlew pages, then build/site (GRADLE=gradle: an installed Gradle)
open build/site/index.html             # Linux: xdg-open, Windows: start
```
