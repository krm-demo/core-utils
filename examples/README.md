# What core-utils and th-tool are for

[core-utils](../README.md) › [See it](../README.md#docs) › **Examples** · [🗺️ Site map](https://krm-demo.github.io/core-utils/)

Examples of every kind of use, each one tested: the th-tool lines below are examples that a test runs in bash and
zsh, through JBang, on [Ubuntu, Red Hat, macOS and Windows](#tested-on-ubuntu-red-hat-macos-and-windows).

- [th-tool in one line](#th-tool-in-one-line): formulas, environment variables, templates, from the command line
- [th-tool recipes](th-tool/recipes/README.md): tasks from work, like a table of open pull requests from `gh`, or
  what differs between the configs of staging and production
- [Plots like matplotlib, in pure Java](#plots-like-matplotlib-in-pure-java)
- [LaTeX written once, the same in every output](#latex-written-once-the-same-in-every-output)
- [Any object as colored JSON or YAML](#any-object-as-colored-json-or-yaml)
- [Templates with no Java code: one variable, `cu`](#templates-with-no-java-code-one-variable-cu)
- [A typo is easy to find](#a-typo-is-easy-to-find)
- [Badges and JavaDoc that documents itself](#badges-and-javadoc-that-documents-itself)
- [JBang scripts](#jbang-scripts): core-utils from a single `.java` file
- [Mono and Flux](reactive.md): a recorded workload replayed in time, a value later; with core-utils and without it
- [The gallery](#the-gallery): plots and formulas from one JSON file
- [SVG and the viewport](#svg-and-the-viewport): what a picture sees at every size, and why it looks so
- [A plot in five steps](#a-plot-in-five-steps): from one command line to a responsive SVG with a coordinate cross
- [Tested on Ubuntu, Red Hat, macOS and Windows](#tested-on-ubuntu-red-hat-macos-and-windows): what th-tool sees on each

## th-tool in one line

th-tool needs nothing installed but [JBang](https://www.jbang.dev/) (or a JDK); new to JBang?
[step by step, with what each command prints](../docs/jbang-installation.md).

```bash
# the whole help of th-tool, with examples (after a new release: once with --fresh, JBang remembers the old one)
jbang th-tool@krm-demo/core-utils --help

# x² − 1
jbang th-tool@krm-demo/core-utils eval 'cu.latex("x^2 - 1")'

# the items of PATH as a YAML sequence (--format json: a JSON array)
jbang th-tool@krm-demo/core-utils eval --format yaml 'cu.env.PATH.split(cu.sys["path.separator"])'

# a few environment variables as YAML
jbang th-tool@krm-demo/core-utils eval --format yaml '#{"home": cu.env.HOME, "user": cu.env("USER", "nobody"), "shell": cu.env("SHELL", "none")}'

# a template into a file: prints "wrote page.html"
echo '<h1>Hello, [(${cu.env("USER", "world")})]!</h1>' > page.html.th && jbang th-tool@krm-demo/core-utils process page.html.th --output page.html

# a word in big letters (FIGlet fonts; on a terminal in colors with --gradient rainbow)
jbang th-tool@krm-demo/core-utils banner --font small th-tool
```

[th-tool/README.md](../th-tool/README.md#examples) has every example with its output. In a GitHub workflow:
`uses: krm-demo/core-utils/.github/actions/th-tool@main` with `args: process ...`.

## Plots like matplotlib, in pure Java

```java
import org.krmdemo.core.plot.CuPlot;

String svg = CuPlot.plot()
    .title("The most beautiful parabola: y = x^2 - 2x - 3")
    .function("x^2 - 2x - 3")                 // written the way people write it
    .markIntercepts().markExtrema()           // (−1, 0), (3, 0), (0, −3), (1, −4): found and labelled
    .svg();                                   // no fonts (letters are paths), light or dark after the viewer
```

<a href="th-tool/gallery/rendered/parabola.svg"><img src="th-tool/gallery/rendered/parabola.svg" width="60%" alt="The most beautiful parabola: y = x² − 2x − 3"></a>

In a template the same is one line: `[(${cu.plot().function(f).markIntercepts().svg()})]`, or
`[(${cu.plotOf(data.plot).svg()})]` from a JSON description. Several functions, data points, dashed lines,
LaTeX labels, poles (`tan x`, `1/x`) without lines across them: see the
[demo tests](https://krm-demo.github.io/core-utils/main/th-tool/tests/#demo).

## LaTeX written once, the same in every output

```java
import org.krmdemo.core.plot.LaTeX;

LaTeX euler = LaTeX.of("\\color{C0}{e}^{\\color{C3}{i}\\color{C2}{\\pi}} + \\color{C1}{1} = \\color{C4}{0}");
euler.svg();      // a picture: every letter a path, laid out like LaTeX, no fonts
euler.html();     // the same picture, inline in a page
euler.size(28).paths(430, 132, "middle");   // the <path>s, for an SVG of your own
euler.png();      // the same picture as PNG bytes (no AWT), for an email or a messenger
euler.md();       // $…$ for GitHub Markdown: the same symbols and colors
euler.plain();    // e^(iπ) + 1 = 0
```

In templates: `cu.latex(f).svg()`, `.html()`, `.md()`, `.png()`, or `cu.latex(f)` for plain text ([how each output is drawn](../docs/th-tool.md#latex-in-templates)).

A derivation, not just one line: the Gaussian integral by Poisson's trick, every step a LaTeX string in a JSON file,
drawn as one card and put on the clipboard with `--clip`, ready to paste
([how it is made](th-tool/gallery/rendered/README.md#the-area-under-the-bell-curve)):

<a href="th-tool/gallery/rendered/gauss.svg"><img src="th-tool/gallery/rendered/gauss.svg" width="70%" alt="The area under the bell curve: the Gaussian integral computed in polar coordinates"></a>

The bell itself in 3D, turning by CSS alone, from one line of a template, `cu.surface('e^(-(x^2+y^2)/2)').spin()`
([how it is made](th-tool/gallery/rendered/README.md#the-bell-over-a-square-and-over-a-disc-of-the-same-area)):

<a href="th-tool/gallery/rendered/gauss-bells-spin.svg"><img src="th-tool/gallery/rendered/gauss-bells-spin.svg" width="70%" alt="The Gaussian bell over a square and over a disc, turning"></a>

**Why not [KaTeX](https://katex.org)?** We used KaTeX for formulas in JavaDoc and don't anymore. KaTeX renders all
of LaTeX math, but only in a browser page that loads its JavaScript, CSS and fonts. core-utils draws a subset of
LaTeX math (the formulas of labels, docs and articles: scripts, fractions, roots, Greek, operators, colors) once,
at build time, as SVG paths. So the same formula works where KaTeX can't: an `.svg` file, a GitHub README, JavaDoc
read offline, a terminal (plain text), and it looks the same everywhere. For a formula beyond the subset (matrices,
`aligned`, accents), give your page KaTeX or MathJax: `cu.latex(f).katex()` returns the LaTeX for them
([details](../docs/th-tool.md#latex-and-katex)).

## Any object as colored JSON or YAML

```java
import org.krmdemo.core.dump.CuDump;
import org.krmdemo.core.dump.DumpTheme;
import java.nio.file.Path;

CuDump.json(order).text();                                    // pretty JSON, types kept
CuDump.yaml(order).print(System.out);                         // colored in a terminal, plain in a file
CuDump.yaml(order).html();                                    // <pre> with colored, escaped spans
CuDump.json(order).theme(DumpTheme.DARK).terminal("$ cat order.json").save(Path.of("order.svg"));
```

An SVG dump is how a Markdown file gets colored JSON or YAML: ![YAML as SVG](th-tool/gallery/rendered/parabola.yaml.svg)

## Templates with no Java code: one variable, `cu`

`cu` has every public static method of every registered utility class (core-utils, yours, the JDK and Apache
Commons under their usual names), the environment, the system properties and the runtime:

```html
<p>[(${ cu.splitWordsList('a b c') })] [(${ cu.capitalize('hello') })] [(${ cu.Math.max(a, b) })]</p>
<p>[(${ cu.env.GITHUB_SHA })] [(${ cu.sys['java.version'] })] [(${ cu.rt.javaVersion })] [(${ cu.now })]</p>
```

Your own utilities: `@CU` on the class (and `core-utils-index` as annotation processor), or `--cu com.acme.TextUtils`.
`th-tool eval cu.help` lists everything; the [th-tool reference](../docs/th-tool.md) has the rules.
For whole sites: `md.file(...)` (Markdown to HTML), `files.jsonAll('docs/*.json')` and
`git.pathHistory(...)` (created, updated and released dates) — [pages from Markdown, data files and git](../docs/th-tool.md#pages-from-markdown-data-files-and-git).
The [release catalog](https://krm-demo.github.io/core-utils/releases/) and the
[page of the four systems](https://krm-demo.github.io/core-utils/os-matrix/) are made that way.

## A typo is easy to find

```
error: site/index.html:12:9: cu has no 'splitWordList' - did you mean cu.splitWordsList(...)?
   12 |   <p>[(${cu.splitWordList(page.title)})]</p>
      |            ^^^^^^^^^^^^^
  (--debug or TH_TOOL_DEBUG=1 for details)
```

Misspelled functions, variables, properties and methods, nulls in the middle of a path, wrong arguments, LaTeX with a
single backslash, unbalanced brackets: each is reported at its line and column, compact by default.

## Badges and JavaDoc that documents itself

```java
import org.krmdemo.badges.Badges;
import org.krmdemo.badges.Coverage;   // the module cu-reports
import java.nio.file.Path;

Badges.coverage(Coverage.fromJacocoXml(Path.of("build/reports/jacoco/test/jacocoTestReport.xml"))).svg();
Badges.mavenCentral("io.github.krm-demo", "core-utils", "21.30.2").markdown();
```

`core-utils-javadoc` adds `{@cu.src}` (a link to the source at the release tag), `{@cu.tested}` (✅ with the test
counts of the same build), `{@cu.latex …}` (a formula drawn as SVG by core-utils, no KaTeX), `{@cu.dot …}` and
`{@cu.img …}` to JavaDoc.

## JBang scripts

core-utils from a single `.java` file: JBang downloads the library from Maven Central, no build needed.
The sources are in [`jbang/`](jbang); the first two also have short names in the JBang catalog of this repository.

| Script | What it does | Run it |
|---|---|---|
| [`SysInfo.java`](jbang/SysInfo.java) | a short report about this JVM and host, as colored YAML (or JSON) | `jbang sysinfo@krm-demo/core-utils` |
| [`DumpJson.java`](jbang/DumpJson.java) | a JSON file or standard input as colored JSON or YAML, or saved as SVG or HTML | `jbang dump@krm-demo/core-utils data.json --yaml` |
| [`PlotSvg.java`](jbang/PlotSvg.java) | th-tool's Java API from a script: a plot of any function into an SVG file | `jbang examples/jbang/PlotSvg.java "x^3 - 3x" cubic.svg` |
| [`GlobeTunnels.java`](jbang/GlobeTunnels.java) | the shortest network of straight tunnels between cities (a Steiner tree) inside a turning transparent globe, [an animated SVG](jbang/globe-tunnels.svg) without JavaScript; `--frames=360` [turns smoothly on a large screen](jbang/globe-tunnels-smooth.svg) | `jbang examples/jbang/GlobeTunnels.java globe-tunnels.svg` |
| [`GlobeSeasons.java`](jbang/GlobeSeasons.java) | the same tunnels seen from the Sun on the equinoxes and solstices: four turning globes with a clock, and [one still picture](jbang/globe-seasons.svg) | `jbang examples/jbang/GlobeSeasons.java 2027` |
| [`HangingChain.java`](jbang/HangingChain.java) | a chain hanging over a gorge from its span, the levels of its ends and its length: the catenary with the marks a, s, h and 45° and the parabola beside it, [one SVG](jbang/hanging-chain.svg); it prints a, the sag, the tensions and how straight links come nearer to the curve | `jbang examples/jbang/HangingChain.java hanging-chain.svg 100 20 135` |
| [`CubeNetwork.java`](jbang/CubeNetwork.java) | the shortest network that joins the corners of a cube, inside a turning cube of glass, [an animated SVG](jbang/cube-network.svg) without JavaScript, and [all the 12 networks](jbang/cube-networks.svg) by one formula | `jbang examples/jbang/CubeNetwork.java cube-network.svg` |
| [`TimedReplay.java`](jbang/TimedReplay.java) | replays recorded events (JSON Lines or a JSON array) at the moments they happened, or faster; [the same without core-utils](jbang/TimedReplayPlain.java), compared in [reactive.md](reactive.md) | `jbang examples/jbang/TimedReplay.java examples/jbang/orders.jsonl 10` |
| [`ValueLater.java`](jbang/ValueLater.java) | one value later, as `Optional`, `Stream`, `CompletableFuture` and `Flux`; lazy and cached | `jbang examples/jbang/ValueLater.java` |
| [`Retries.java`](jbang/Retries.java) | retries, backoff and timeouts on a service that fails on purpose, each attempt in real time | `jbang examples/jbang/Retries.java` |
| [`SmokeTest.java`](jbang/SmokeTest.java) | checks a published core-utils the way users get it; the release workflows run it | `jbang -Dcu.version=21.34.1 examples/jbang/SmokeTest.java` |

**A turning globe on a large screen.** 144 frames a day (2.1 MB) turn 2.5° ten times a second: fine on a phone,
visibly stepped on a large monitor. `--frames=360` turns 1° 25 times a second, at 5.1 MB (1.6 MB gzipped). So that
phones keep the small file, a page gives the smooth one only to wide screens:

```html
<picture>
  <source media="(min-width: 1200px)" srcset="globe-tunnels-smooth.svg">
  <img src="globe-tunnels.svg" alt="Tunnels between ten cities inside a turning globe" width="480" height="480">
</picture>
```

All but the first two run from the root of a clone. `-Dcu.version=...` picks a version (the newest release otherwise).

## The gallery

[`th-tool/gallery`](th-tool/gallery/rendered): plots, Euler's identity and colors from one JSON file, rendered by
th-tool into Markdown, an HTML page and standalone SVG images. Each picture has its template and data next to it.
The same pictures from Python data, in a notebook that GitHub shows and Colab runs:
[`th-tool/notebooks`](th-tool/notebooks/README.md).

<a href="th-tool/gallery/rendered/euler.svg"><img src="th-tool/gallery/rendered/euler.svg" width="49%" alt="Euler's identity, every constant in its color"></a>
<a href="th-tool/gallery/rendered/sigmoids.svg"><img src="th-tool/gallery/rendered/sigmoids.svg" width="49%" alt="Sigmoid functions"></a>

## SVG and the viewport

[`th-tool/viewport`](th-tool/viewport): a few SVGs in boxes you resize, [live on GitHub Pages](https://krm-demo.github.io/core-utils/main/viewport/).
Each section shows the size the picture sees (the box for an `<img>`, the window for an inline `<svg>`), which of its
`@media` and `@container` rules match now and why, where the next breakpoint is, and the scale of its `viewBox`.
th-tool puts every SVG file into the one HTML page with `th:replace`. The same page for any SVG files, directories
or URLs: `th-tool example svg-viewport a.svg https://example.org/b.svg --output page.html`
([th-tool README](../th-tool/README.md#any-svg-in-a-page-of-its-own)).

## A plot in five steps

A section of the [gallery](th-tool/gallery) (sources in [`th-tool/gallery/src/steps`](th-tool/gallery/src/steps)):
[live on GitHub Pages](https://krm-demo.github.io/core-utils/main/gallery/index.html#five-steps), each step adding one
call to the same line: `svg()` from the command line, the same expression in an
HTML template, `responsive()` (five levels of detail by the size the picture is shown at, from a finer grid down to an icon),
`crosshair()` (a coordinate cross under the mouse pointer with the values on the axes and the curves), and both at
once in a resizable frame, where the cross follows the levels too.

<a href="th-tool/gallery/rendered/steps/parabola-responsive.svg"><img src="th-tool/gallery/rendered/steps/parabola-responsive.svg" width="49%" alt="The parabola y = x² − 2x − 3, responsive"></a>
<a href="th-tool/gallery/rendered/steps/parabola-responsive.svg"><img src="th-tool/gallery/rendered/steps/parabola-responsive.svg" width="96" alt="The same file as an icon"></a>

## Tested on Ubuntu, Red Hat, macOS and Windows

**[The page of the four systems](https://krm-demo.github.io/core-utils/os-matrix/)** shows what th-tool sees on
each of them (the system, Java, separators, encoding, `PATH`, in every shell) and how many tests ran there. It is
renewed after every push to `main`.

The workflow [`os-matrix`](../.github/workflows/os-matrix.yml) runs on Ubuntu, Red Hat (a UBI 9 container),
macOS and Windows. It installs core-utils and th-tool the way users get them, from a Maven repository through JBang,
and JUnit runs them in every shell there: bash and zsh, and on Windows the bash of Git for Windows and `cmd.exe`.

- `ThToolExamplesIT`: every example of th-tool's help.
- `ThToolEnvironmentIT`: th-tool dumps what it sees, and every value is checked against the JVM of the test and
  against the system the job is meant for.
- `CoreUtilsJBangIT`: the JBang scripts above.

The page itself is one more example: th-tool renders it from
[`site/th-templates/os-matrix.html.th`](../site/th-templates/os-matrix.html.th), with the Markdown report of each
system turned into HTML by `md.file(...)`.
