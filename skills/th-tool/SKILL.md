---
name: th-tool
description: >-
  Render LaTeX formulas, function plots (like matplotlib), the Earth as a globe with your cities (turning, or lit
  by the Sun on a date), a hanging chain or a bridge, 3-D surfaces, and colored JSON/YAML as pure SVG with no fonts,
  and fill Thymeleaf templates (HTML, Markdown, SVG, any text) from JSON, YAML or XML data, with the command-line tool
  th-tool (krm-demo/core-utils). Use it to draw a formula or a graph of y = f(x) for a README, docs or a web page;
  to show places on a globe or a chain between two posts;
  to render one template or a whole directory of templates into a static site; to evaluate an expression over
  environment variables or a data file; to diff two JSON/YAML files; or to turn colored terminal output (ANSI) into
  an SVG or HTML picture.
license: Apache-2.0
metadata:
  author: krm-demo
  homepage: https://github.com/krm-demo/core-utils
---

# th-tool

th-tool renders [Thymeleaf](https://www.thymeleaf.org) templates and expressions from the command line. In every
template and expression one variable, `cu`, gives all utilities of core-utils (LaTeX, plots, dumps), the JDK and
Apache Commons, the environment and the system properties, with no Java code.

Pictures contain **no fonts**: every letter is an SVG `<path>` (Latin Modern, the letters of LaTeX), so an SVG looks
the same on GitHub, in every browser and viewer, and inside an `<img>`.

## Run it

Check first whether it is installed: `th-tool --version`. If not, prefer a way that changes nothing on the machine:

| Way | Command |
|---|---|
| JBang, nothing installed (JBang downloads a JDK if needed) | `jbang th-tool@krm-demo/core-utils <args>` |
| Homebrew (macOS, Linux), native, starts in ~40 ms | `brew install krm-demo/native/th-tool` |
| Scoop (Windows) | `scoop bucket add krm-demo-native https://github.com/krm-demo/scoop-native` then `scoop install krm-demo-native/th-tool` |
| apt / dnf | see https://github.com/krm-demo/linux-native |
| GitHub workflow | `uses: krm-demo/core-utils/.github/actions/th-tool@main` with `args: <args>` |
| Gradle, Maven | plugin `io.github.krm-demo.th-tool`, Maven plugin `io.github.krm-demo:th-tool-maven-plugin` |
| Python | `pip install th-tool` (with the native binary for macOS, Linux with glibc 2.34+ and Windows x64), then `import th_tool as th`: `th.run(...)`, `th.eval(...)`, `th.process(...)`; elsewhere it runs an installed th-tool or `TH_TOOL_BIN` (the path of the program, not a folder) |
| Node.js | `npm install th-tool` (with the native binary for this system), then `import { runSync, evaluate, processTemplate } from "th-tool"`; elsewhere it runs an installed th-tool or `TH_TOOL_BIN` |

Ask the user before installing anything. `jbang app install` and `jbang app setup` edit the shell startup files
(`~/.zshrc`, `~/.bash_profile`): do not run them on your own.

Below, `th-tool` stands for whichever form you use.

## Commands

| Command | What it does |
|---|---|
| `th-tool eval EXPR` | evaluate one expression: simple values and their lists as text, maps as JSON (`cu.env`, `cu.sys` with path lists as arrays, `--no-split-paths`); `--format text\|json\|yaml\|json-svg\|yaml-svg\|json-html\|yaml-html`, `--output FILE` |
| `th-tool process FILE` | render a template to standard output, or `--output FILE`; into a directory with `--output DIR/`, where `page.html.th` becomes `page.html`; a `.png` output draws an SVG result as a picture |
| `th-tool process-dir --input-dir IN --output-dir OUT` | render every file of a directory, in parallel; `--clean-output` empties OUT first |
| `th-tool diff A B` | compare two JSON/YAML files; `--format changes --match-by '$=id'` matches list items by a key |
| `th-tool ansi FILE` | colored terminal output (ANSI escape sequences) to `--format text\|html\|svg`, `--title`, `--theme light\|dark`; an asciinema recording (`.cast`) or `--typed 0.5` gives an SVG that plays (CSS only) |
| `th-tool example NAME [--output FILE]` | a built-in example (`runtime-info`, `build-info`, `svg-viewport SVG...` for SVG files, directories or URLs in resizable boxes and panes): an HTML page into a file or a pipe, text on a terminal (`--format text\|html`) |

Options of th-tool itself (before or after the command): `--var-file NAME=FILE` (JSON, YAML or XML, repeatable), `--vars-dir DIR`
(every `var-NAME.json`/`.yaml` in it), `--cu NAME=CLASS` (your own utility class), `--color auto|always|never`.
`th-tool COMMAND --help` prints the help of a command, `th-tool COMMAND --help-ex` the same with every example
of it and its output (use it when you need an example). Exit codes: `0` success, `1` an error while running, `2` a wrong
command line; errors go to standard error.

The full help of every command: [references/commands.md](references/commands.md). Every example of the help with
what it prints: [references/examples.md](references/examples.md).

## Templates

Thymeleaf syntax. In text and SVG templates use inlined expressions:

- `[(${expr})]` writes the value as it is (use it for SVG and HTML that `cu` produces);
- `[[${expr}]]` writes it escaped for HTML;
- `th:text`, `th:utext`, `th:each`, `th:if`, `th:with`, `th:replace` on elements as usual.

```bash
echo '{"name": "Ann"}' > person.json
echo '<p>[(${person.name})]</p>' > card.html.th
th-tool process --var-file person=person.json --output public/ card.html.th     # writes public/card.html
```

Useful parts of `cu` (`th-tool eval cu.help` lists everything; `th-tool eval "cu.which('name')"` finds a name):

| Expression | Gives |
|---|---|
| `cu.latex('e^{i\\pi} + 1 = 0').svg()` | a standalone SVG of the formula; `.html()` inline SVG, `.md()` `$…$` for GitHub, `.paths(x, y, 'middle')` the `<path>`s for an SVG of your own; `cu.latex(f)` alone is plain Unicode text |
| `cu.latex(f).ansi()`, `.overline()`, `.twoLine()` | a root with a real bar in text: drawn by the terminal (SGR 53), by the font (U+0305), or as a line of `_` above (any font, chats) |
| `cu.text('any words').bold().size(14).paths(x, y)` | plain text as paths, in any language |
| `cu.plotOf(spec).svg()` | a plot from a JSON spec (below) |
| `cu.surface('e^(-(x^2+y^2)/2)').square(-3, 3).svg()` | a 3D surface z = f(x, y), shaded, light and dark; `.disc(r)` over a disc, `.view(azimuth, elevation)`, `.spin(24, 12)` an SVG that turns (CSS only); `cu.surfaceOf(spec)` from JSON |
| `cu.globe().center(25, 15).responsive().svg()` | the Earth as a globe (land, ocean, grid; no countries); `.transparent(0.4)` shows the far side, `.style('atlas'\|'paper'\|'ink')`, `.grid(15)`, `.size(480)`, `.place('London', 51.5, -0.1)`, `.rollingTube().zeroMeridian()` its axis and the zero meridian, `.spin()` an SVG that turns (CSS only), `.fromSun('2027-06-21')` a day seen from the Sun, `.fromOrbit('2027-06-21T12:00')` seen from the side with day and night and the axis leaning by the season; `cu.globeOf(spec)` from JSON |
| `cu.space().cube().spin()` | a turning cube of glass (CSS only); lines inside and other convex bodies with `cu.spaceOf(spec)` from JSON (`faces`, `lines`, `points`) |
| `cu.steiner(points)`, `cu.tunnels(places)` | the shortest network of up to 10 points (a Steiner tree), or of tunnels between places `[latitude, longitude]`; `"network": true` in the spec of `cu.globeOf` and `cu.spaceOf` draws it |
| `cu.chain().span(100).rise(20).length(135).svg()` | a hanging chain (the catenary): the ends 100 apart, the right one 20 higher; or `.sag(s)`, `.parameter(a)`; `.look('rope'\|'chain'\|'footbridge'\|'bridge')`, `.scene('gorge'\|'river'\|'valley'\|'none')`, `.links(8)`, `.marks()`, `.parabola()`; `.a()`, `.sag()`, `.tension(x)` read it. `cu.suspension().sag(11)` a suspension bridge, `cu.cableStayed().stays('harp', 7)` a cable-stayed one, `cu.chainOf(spec)` from JSON ([docs/chain.md](https://github.com/krm-demo/core-utils/blob/main/docs/chain.md)) |
| `cu.json(obj).svg()`, `cu.yaml(obj).html()` | colored JSON or YAML as SVG or HTML |
| `cu.env.HOME`, `cu.env('USER', 'default')`, `cu.sys['os.name']`, `cu.rt`, `cu.now` | the environment, system properties, runtime, time |
| `cu.capitalize(s)`, `cu.Math.max(a, b)`, `cu.Arrays.asList(...)` | Apache Commons and the JDK by their usual names |
| `md.file('a.md')`, `files.jsonAll('docs/*.json')`, `git.pathHistory('docs/a.md')` | Markdown to HTML, data files, git history: for building a site |

**Backslashes**: inside an expression a LaTeX backslash is written twice (`cu.latex('\\frac{1}{2}')`). Easier: keep
LaTeX and plot specs in a JSON file and pass it with `--var-file`; in JSON it is `"\\frac{1}{2}"` as usual.

## Plots

A plot is a JSON object (`cu.plotOf(spec)`). Functions are written as people write them: `x^2 - 2x - 3`,
`sin(x)/x`, `e^(-x^2/2)`, `exp(-(ln(x))^2/2) / (x*sqrt(2pi))`, `abs(x)`.

```json
{
  "title": "The most beautiful parabola: y = x^2 - 2x - 3",
  "x": [-3, 5], "y": [-5, 6],
  "functions": [
    {"f": "x^2 - 2x - 3"},
    {"f": "2x - 3", "label": "y = 2x - 3", "color": "C3", "dashed": true}
  ],
  "points": [{"data": [{"x": 0, "y": -3}], "label": "data", "line": false}],
  "marks": [{"x": 1, "y": -4, "label": "vertex"}],
  "markIntercepts": true,
  "markExtrema": true
}
```

`title`, `labels` (`["x", "y"]`) and every `label` are LaTeX. `x` and `y` are the ranges (optional), `grid`
(`true`/`false`), `theme` (`auto`, the default, follows the light or dark mode of the viewer, GitHub included; `light` and
`dark` fix it). Colors `C0`…`C9` (the matplotlib
cycle) or any CSS color. A template that draws it:

```bash
th-tool --var-file plot=plot.json eval --output parabola.svg 'cu.plotOf(plot).svg()'
```

or, as a template `parabola.svg` with the one line `[(${cu.plotOf(plot).svg()})]`:
`th-tool --var-file plot=plot.json process parabola.svg --output out/parabola.svg`.

## A globe with your cities

Places are `.place(name, latitude, longitude)`. `.fromSun(date)` looks from the Sun, so the side in front has day;
`.transparent(0.4)` shows the places on the night side through the globe. Today, at 00:00 UTC (`'2026-12-30T18:00'`
for another hour):

```bash
th-tool eval --output cities.svg "cu.globe().fromSun(#dates.format(#dates.createNow(), 'yyyy-MM-dd')).transparent(0.4)
  .place('Paris', 48.86, 2.35).place('Tokyo', 35.68, 139.69).place('New York', 40.71, -74.01)
  .place('Sydney', -33.87, 151.21).svg()"
```

`.center(lat, lon)` instead of `.fromSun` turns the globe to a point, and `.spin()` instead of `.svg()` makes it turn
(CSS only, about 0.7 MB). `cu.chain().span(100).length(130).svg()` draws a hanging chain and `cu.suspension()` a
bridge ([docs/chain.md](https://github.com/krm-demo/core-utils/blob/main/docs/chain.md)). A chat app without a shell
gets the same through `th-tool mcp`: `draw_globe` and `draw_chain`.

## A whole directory

For several templates use one `process-dir`, not th-tool once per file: one start, the variables read once, the
files rendered in parallel. Every file is a template; with PATTERNs (`'*.html' '*.svg'`) only the matching files
are, and the rest are copied as they are.

```bash
th-tool --vars-dir vars process-dir --input-dir src --output-dir rendered --clean-output
```

`vars/var-gallery.json` becomes the variable `gallery`. A template must not read another file rendered in the same
run. A complete working example, with plots, formulas, Euler's identity in two languages and a README that shows them:
[references/gallery.md](references/gallery.md) (each template next to the data it reads).

## Check your work

Run [scripts/check.sh](scripts/check.sh) `TEMPLATE [th-tool options...]`: it renders the template, prints errors
the way th-tool reports them, and checks that an SVG output is well-formed XML. Errors look like a compiler's:

```
error: site/index.html:12:9: cu has no 'splitWordList' - did you mean cu.splitWordsList(...)?
   12 |   <p>[(${cu.splitWordList(page.title)})]</p>
      |            ^^^^^^^^^^^^^
```

Fix what the message says; `--debug` adds the stack trace.

## Pitfalls

- In a shell, put expressions in single quotes: `$`, `!` and `"` are special.
- LaTeX: a subset (scripts, `\frac`, `\sqrt`, Greek, operators, `\text`, `\mathrm`, `\mathbf`, colors). Not
  supported: `\iint`, `\mathbb`, matrices, `aligned`. For those, `cu.latex(f).katex()` gives the source for KaTeX.
- A template that must show `[(` or `[[` as text needs `th:inline="none"` on its root element.
- The output of an SVG template must be one SVG document: write the `<svg>` element in the template, or let
  `cu.plotOf(...).svg()` / `cu.latex(...).svg()` be its whole content.

## More

- Templates and `cu` in detail: https://github.com/krm-demo/core-utils/blob/main/docs/th-tool.md
- The same examples in JBang, a GitHub workflow, Gradle, Maven, Python and JavaScript: https://github.com/krm-demo/core-utils/blob/main/docs/th-tool-everywhere.md
- The gallery, rendered: https://krm-demo.github.io/core-utils/main/gallery/
- Demo tests, every picture next to its source: https://krm-demo.github.io/core-utils/main/th-tool/tests/#demo
