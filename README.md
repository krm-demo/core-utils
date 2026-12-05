# core-utils

[![build](https://github.com/krm-demo/core-utils/actions/workflows/build.yml/badge.svg)](https://github.com/krm-demo/core-utils/actions/workflows/build.yml)
[![main-pages](https://github.com/krm-demo/core-utils/actions/workflows/main-pages.yml/badge.svg)](https://github.com/krm-demo/core-utils/actions/workflows/main-pages.yml)
[![Maven Central](https://img.shields.io/maven-central/v/io.github.krm-demo/core-utils)](https://central.sonatype.com/artifact/io.github.krm-demo/core-utils)

[![Release catalog](https://img.shields.io/badge/release-catalog-4D7A97?logo=github&logoColor=f8981d&labelColor=4D7A97)](https://krm-demo.github.io/core-utils/)
[![JavaDoc](https://img.shields.io/badge/JavaDoc-latest_release-4D7A97?logo=github&logoColor=f8981d&labelColor=4D7A97)](https://krm-demo.github.io/core-utils/latest/core-utils/)
[![Demo tests](https://img.shields.io/badge/demo--tests-sources_%E2%86%92_pictures-4D7A97?logo=github&logoColor=f8981d&labelColor=4D7A97)](https://krm-demo.github.io/core-utils/main/th-tool/demo/)
[![Gallery](https://img.shields.io/badge/gallery-plots_%C2%B7_formulas_%C2%B7_colors-4D7A97?logo=github&logoColor=f8981d&labelColor=4D7A97)](https://krm-demo.github.io/core-utils/main/gallery/)
[![Test site](https://img.shields.io/badge/test--site-th--tool-4D7A97?logo=github&logoColor=f8981d&labelColor=4D7A97)](https://krm-demo.github.io/core-utils/main/th-test-site/processed/)
[![Reports of main](https://img.shields.io/badge/reports-tests_%C2%B7_coverage_of_main-4D7A97?logo=github&logoColor=f8981d&labelColor=4D7A97)](https://krm-demo.github.io/core-utils/main/)
[![th-tool reference](https://img.shields.io/badge/docs-th--tool_%26_cu-4D7A97?logo=github&logoColor=f8981d&labelColor=4D7A97)](docs/th-tool.md)
[![Structure](https://img.shields.io/badge/docs-structure_%C2%B7_build_%C2%B7_releases-4D7A97?logo=github&logoColor=f8981d&labelColor=4D7A97)](docs/structure.md)

**Java utilities that draw, dump and document**, and **th-tool**, a template tool built on them: plots like
matplotlib in pure Java, LaTeX written once for SVG, HTML and Markdown, any object as colored JSON or YAML, and
templates that call any utility through one variable, `cu`, with no Java code. Java 21 or newer.

<a href="examples/th-tool/gallery/rendered/parabola.svg"><img src="examples/th-tool/gallery/rendered/parabola.svg" width="49%" alt="The most beautiful parabola: y = x² − 2x − 3"></a>
<a href="examples/th-tool/gallery/rendered/euler.svg"><img src="examples/th-tool/gallery/rendered/euler.svg" width="49%" alt="Euler's identity, every constant in its color"></a>

No fonts in any picture: every letter is a path (Latin Modern, the Computer Modern of LaTeX), laid out with LaTeX's own
rules, so a formula looks like LaTeX in every browser, on GitHub and in any SVG viewer or editor. Words in any
language, from one template: the same card [in Russian](examples/th-tool/gallery/rendered/euler.ru.svg)
(Тождество Эйлера).

Every picture on this page and in the [gallery](examples/th-tool/gallery/rendered) is made by the code shown next to it; the
[demo tests](https://krm-demo.github.io/core-utils/main/th-tool/demo/) show dozens more, each next to its source.
Docs and usage of every release: the **[release catalog](https://krm-demo.github.io/core-utils/)**.

## Get it

```kotlin
dependencies {
    implementation("io.github.krm-demo:core-utils:<version>")      // plots, LaTeX, dumps, utilities
}
```

It brings Jackson and Apache Commons on the versions it is tested with. th-tool needs nothing installed but
[JBang](https://www.jbang.dev/) (or a JDK); new to JBang? [step by step, with what each command prints](docs/jbang-installation.md):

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

# a plot from a script, with th-tool's Java API
jbang examples/jbang/PlotSvg.java "x^3 - 3x" cubic.svg
```

Every `th-tool` line here is one of the examples that a test runs in bash and zsh;
[th-tool/README.md](th-tool/README.md#examples) has all of them with their output.

In a GitHub workflow: `uses: krm-demo/core-utils/.github/actions/th-tool@main` with `args: process ...`.

## What it can do

### Plots like matplotlib, in pure Java

```java
String svg = CuPlot.plot()
    .title("The most beautiful parabola: y = x^2 - 2x - 3")
    .function("x^2 - 2x - 3")                 // written the way people write it
    .markIntercepts().markExtrema()           // (−1, 0), (3, 0), (0, −3), (1, −4): found and labelled
    .svg();                                   // no fonts (letters are paths), light or dark after the viewer
```

In a template the same is one line: `[(${cu.plot().function(f).markIntercepts().svg()})]`, or
`[(${cu.plotOf(data.plot).svg()})]` from a JSON description. Several functions, data points, dashed lines,
LaTeX labels, poles (`tan x`, `1/x`) without lines across them: see the
[demo tests](https://krm-demo.github.io/core-utils/main/th-tool/demo/).

### LaTeX written once, the same in every output

```java
LaTeX euler = LaTeX.of("\\color{C0}{e}^{\\color{C3}{i}\\color{C2}{\\pi}} + \\color{C1}{1} = \\color{C4}{0}");
euler.svg();      // a picture: every letter a path, laid out like LaTeX, no fonts
euler.html();     // the same picture, inline in a page
euler.size(28).paths(430, 132, "middle");   // the <path>s, for an SVG of your own
euler.md();       // $…$ for GitHub Markdown: the same symbols and colors
euler.plain();    // e^(iπ) + 1 = 0
```

In templates: `cu.latex(f).svg()`, `.html()`, `.md()`, or `cu.latex(f)` for plain text ([how each output is drawn](docs/th-tool.md#latex-in-templates)).

**Why not [KaTeX](https://katex.org)?** We used KaTeX for formulas in JavaDoc and don't anymore. KaTeX renders all
of LaTeX math, but only in a browser page that loads its JavaScript, CSS and fonts. core-utils draws a subset of
LaTeX math (the formulas of labels, docs and articles: scripts, fractions, roots, Greek, operators, colors) once,
at build time, as SVG paths. So the same formula works where KaTeX can't: an `.svg` file, a GitHub README, JavaDoc
read offline, a terminal (plain text), and it looks the same everywhere. For a formula beyond the subset (matrices,
`aligned`, accents), give your page KaTeX or MathJax: `cu.latex(f).katex()` returns the LaTeX for them
([details](docs/th-tool.md#latex-and-katex)).

### Any object as colored JSON or YAML

```java
CuDump.json(order).text();                                    // pretty JSON, types kept
CuDump.yaml(order).print(System.out);                         // colored in a terminal, plain in a file
CuDump.yaml(order).html();                                    // <pre> with colored, escaped spans
CuDump.json(order).theme(DumpTheme.DARK).terminal("$ cat order.json").save(Path.of("order.svg"));
```

An SVG dump is how a Markdown file gets colored JSON or YAML: ![YAML as SVG](examples/th-tool/gallery/rendered/parabola.yaml.svg)

### Templates with no Java code: one variable, `cu`

`cu` has every public static method of every registered utility class (core-utils, yours, the JDK and Apache
Commons under their usual names), the environment, the system properties and the runtime:

```html
<p>[(${ cu.splitWordsList('a b c') })] [(${ cu.capitalize('hello') })] [(${ cu.Math.max(a, b) })]</p>
<p>[(${ cu.env.GITHUB_SHA })] [(${ cu.sys['java.version'] })] [(${ cu.rt.javaVersion })] [(${ cu.now })]</p>
```

Your own utilities: `@CU` on the class (and `core-utils-index` as annotation processor), or `--cu com.acme.TextUtils`.
`th-tool eval cu.help` lists everything; the [th-tool reference](docs/th-tool.md) has the rules.
For whole sites: `md.file(...)` (Markdown to HTML), `files.jsonAll('docs/*.json')` and
`git.pathHistory(...)` (created, updated and released dates) — [pages from Markdown, data files and git](docs/th-tool.md#pages-from-markdown-data-files-and-git).

### A typo is easy to find

```
error: site/index.html:12:9: cu has no 'splitWordList' - did you mean cu.splitWordsList(...)?
   12 |   <p>[(${cu.splitWordList(page.title)})]</p>
      |            ^^^^^^^^^^^^^
  (--debug or TH_TOOL_DEBUG=1 for details)
```

Misspelled functions, variables, properties and methods, nulls in the middle of a path, wrong arguments, LaTeX with a
single backslash, unbalanced brackets: each is reported at its line and column, compact by default.

### Badges and JavaDoc that documents itself

```java
Badges.coverage(Coverage.fromJacocoXml(Path.of("build/reports/jacoco/test/jacocoTestReport.xml"))).svg();
Badges.mavenCentral("io.github.krm-demo", "core-utils", "21.30.2").markdown();
```

`core-utils-javadoc` adds `{@cu.src}` (a link to the source at the release tag), `{@cu.tested}` (✅ with the test
counts of the same build), `{@cu.latex …}` (a formula drawn as SVG by core-utils, no KaTeX), `{@cu.dot …}` and
`{@cu.img …}` to JavaDoc.

## More

- [docs/structure.md](docs/structure.md): the modules and their test and coverage badges, packages, build,
  dependencies, versions and releases
- [th-tool/README.md](th-tool/README.md): the help of every command, examples, errors and the Java API;
  [docs/jbang-installation.md](docs/jbang-installation.md): JBang and th-tool step by step
- [docs/th-tool.md](docs/th-tool.md): th-tool and `cu` in detail, LaTeX in templates
- [examples/th-tool/gallery](examples/th-tool/gallery/rendered): plots and formulas from one JSON file;
  [examples/jbang](examples/jbang): scripts

## License

[Apache License 2.0](LICENSE) © 2025-2026 krm-demo. See [NOTICE](NOTICE) for bundled third-party files.
