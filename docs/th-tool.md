# th-tool: templates with one variable, `cu`

[core-utils](../README.md) › [Use it](../README.md#docs) › **Templates and `cu` in detail** · [🗺️ Site map](https://krm-demo.github.io/core-utils/)\
[th-tool commands](../th-tool/README.md) · [Demo tests](https://krm-demo.github.io/core-utils/main/th-tool/tests/#demo) ·
[Gallery](https://krm-demo.github.io/core-utils/main/gallery/) · [Recording a command](#recording-a-command-th-tool-record-and-th-tool-replay) ·
[Big letters](#big-letters-th-tool-banner)


In a th-tool template, `cu` is the only reserved name. It has every public static method of every registered
utility class, the environment, the system properties and the runtime, so templates need no Java code and no
class names:

```html
<p>[(${ cu.splitWordsList('a b c') })]</p>                 <!-- core-utils, flat on cu -->
<p>[(${ cu.Strings.splitWordsList('a b') })]</p>       <!-- the same, through its namespace -->
<p>[(${ cu.slug(page.title) })]</p>                        <!-- your own @CU class -->
<p>[(${ cu.capitalize('hello') })]</p>                     <!-- Apache Commons: the namespace is optional -->
<p>[(${ cu.WordUtils.capitalize('a b') })]</p>             <!-- ...and picks the class when two have the name -->
<p>[(${ cu.Math.max(a, b) })] [(${ cu.Arrays.asList('x', 'y') })]</p>   <!-- the JDK, by its usual names -->
<p>[(${ cu.env.GITHUB_SHA })] [(${ cu.env('BUILD_ID', 'local') })] [(${ cu.sys['java.version'] })]</p>
<p>[(${ cu.rt.javaVersion })] on [(${ cu.rt.hostName })], CI: [(${ cu.rt.ci })], at [(${ cu.now })]</p>
```

A gallery of what that gives, rendered by th-tool from one JSON file into Markdown, HTML and SVG:
[examples/th-tool/gallery/rendered](../examples/th-tool/gallery/rendered): matplotlib-like plots of a parabola, sinc, log-normal
densities and sigmoids (`cu.plotOf(...)`), Euler's identity with each constant in its own color, the Gaussian bell
in 3D, still and turning (`cu.surface('e^(-(x^2+y^2)/2)').spin()`), and multi-color YAML.

`th-tool eval cu.help` lists everything with signatures, `th-tool eval "cu.which('capitalize')"` shows where a
name resolves. `cu.name(...)` finds a method in any registered class: your own and core-utils first, then the JDK
and Apache Commons; overloads are chosen by the arguments, like in Java.

**A directory: one `process-dir`, not th-tool once per template.** One start of the JVM (or of the native binary),
the variables read once, and the templates rendered in parallel, on as many threads as there are processors
(`--threads N`; `--threads 1` renders one after another). The output is the same byte for byte, and the errors come
in the order of the files. For the [gallery](../examples/th-tool/gallery/rendered) (11 templates, 12 cores) that is
0.8 s for the whole directory against 8.2 s for th-tool once per template:

```shell
th-tool --vars-dir examples/th-tool/gallery/vars \
        process-dir --input-dir examples/th-tool/gallery/src --output-dir examples/th-tool/gallery/rendered
```

The order in which files are rendered is not defined, so a template must not read a file rendered in the same run;
it may read the templates and any other file of the input directory (the gallery `README.md` reads `src/*.svg`).

The demo directories are checked byte for byte, one file after another and in parallel: `ProcessDirGoldenTest` renders
each of them and compares it with its committed output (for the gallery, `examples/th-tool/gallery/rendered`). After an
intended change of a template or of th-tool, render the demo again with the command that the failing test prints, for
the gallery:

```shell
th-tool --vars-dir examples/th-tool/gallery/vars process-dir \
        --input-dir examples/th-tool/gallery/src --output-dir examples/th-tool/gallery/rendered --clean-output
```

and commit the result with the change. A new demo directory is one line in `ProcessDirGolden.DEMOS`.

A mistake in a template is reported like a compiler does: file, line, column, the line itself with a caret under
the wrong name, and what to write instead. `process-dir` reports every broken template, not only the first.
`--debug` (or `TH_TOOL_DEBUG=1`) adds the chain of causes and the stack trace.

```
error: site/index.html:12:9: cu has no 'splitWordList' - did you mean cu.splitWordsList(...)?
   12 |   <p>[(${cu.splitWordList(page.title)})]</p>
      |            ^^^^^^^^^^^^^
  (--debug or TH_TOOL_DEBUG=1 for details)
```

Other typos are caught the same way: an unknown variable (`pgae.title` → did you mean `page`?), a null in the
middle of a path, a missing property or method of any object, wrong arguments (the existing signatures are
listed), an exception inside a utility, an unbalanced bracket or quote.

Your own utilities: annotate the class and add the annotation processor, and the class is found on the class path
with no configuration:

```java
import org.krmdemo.cu.CU;   // the module core-utils-index (compileOnly), with its annotation processor

@CU                                     // cu.slug(...), and cu.TextUtils.slug(...)
public final class TextUtils {
    public static String slug(String title) { ... }
}

@CU(include = { com.google.common.base.Strings.class })   // external classes, on any class or package-info
package com.acme.site;
```

```kotlin
compileOnly("io.github.krm-demo:core-utils-index:<version>")
annotationProcessor("io.github.krm-demo:core-utils-index:<version>")
```

A class you cannot annotate: `th-tool --cu com.acme.TextUtils ...` (flat), `--cu text=com.acme.TextUtils`
(namespace only), or one line `com.acme.TextUtils text nested` in `META-INF/cu/utilities` of your jar.
JDK and Apache Commons classes are listed in th-tool's own index under their usual names
(`Math`, `String`, `Objects`, `Arrays`, `Collections`, `List`, `Map`, `UUID`, `java.time`, `StringUtils`, `WordUtils`, ...).
Since Thymeleaf 3.1, a template cannot call static methods of these classes directly
(`@java.util.Arrays@asList(...)` is "forbidden"), so `cu` is the easy way to reach them. The list is curated:
nothing that starts processes, exits the JVM or uses reflection.

## Pages from Markdown, data files and git

Three more variables build a site from Markdown articles and JSON profiles, with no Python and no other generator
([krm-demo.org](https://github.com/krm-demo/krm-demo-org-site) is built this way):

| In a template | Gives |
|---|---|
| `md.file('docs/fft.en.md')`, `md.html(text)` | HTML from Markdown (see below) |
| `md.svg().file(...)`, `md.svg().html(text)` | the same, with every formula drawn as an inline SVG: no KaTeX, no script, no fonts |
| `files.jsonAll('docs/*.json')` | every matching JSON object, in path order, each with its path under `_file` |
| `files.list('docs/**/*.svg')`, `files.text(path)`, `files.json(path)`, `files.exists(path)` | globs and plain reading; paths are relative to the working directory |
| `git.pathHistory('docs/fft{.json,.md,.*.md}')` | `first` and `last`: commit times of the oldest and newest change of the matching files; `tag`, `tagged`: the earliest `v*` tag that contains the first change, and when it was made; `isKnown()` |

The Markdown is CommonMark with GitHub tables, strikethrough, fenced code (`<code class="language-bash">`) and:

- attributes after an element, `{.tech}` or the Python-Markdown / kramdown form `{: .tech}`:
  `[jq](https://jqlang.org/){: .cmd}` → `<a href="https://jqlang.org/" class="cmd">jq</a>`;
- ids of numbered sections the same in every language: `## 3. Title` → `id="s3"`, `### 1.4 Title` → `id="s1-4"`;
- math left for KaTeX or MathJax (or draw it with `cu.latex(...)`, see [LaTeX and KaTeX](#latex-and-katex)): `$…$` → `<span class="math inline">`, `$$…$$` → `<div class="math display">`, with the
  LaTeX source unchanged (no emphasis, no backslash escapes inside a formula; code spans stay code);
  with `md.svg()` the same elements hold the formula already drawn (`cu.latex(f).inline()`): an SVG sized in `em`
  on the baseline of the text, in its color (`currentColor`), so the page needs no script and opens from the disk;
- links to Markdown files become links to pages: `[§2](fft.en.md#s2)` → `href="fft.en.html#s2"`;
- `<details markdown="1">` with a blank line after `<summary>`: the inside is Markdown too.

Logic that a template should not carry (sorting, choosing, formatting dates in two languages) fits in a small class
of the site's own, passed with `--cu`: krm-demo.org runs `th-tool --cu home=Home process site/index.html …`, and its
`scripts/Home.java` gives the home page ready lists as `cu.home.items()`. A template that shows `[(` or `[[` as text
needs `th:inline="none"` on its root element.

## LaTeX in templates

Write a formula once in LaTeX, and ask each output for its form, with the same colors and symbols everywhere
(`LaTeX` in core-utils, `cu.latex(...)` in templates):

| In a template | Gives | Drawn by |
|---|---|---|
| `cu.latex(f).svg()` | a standalone SVG: every letter a path, no fonts | core-utils: the same picture in every browser, on GitHub and in viewers |
| `cu.latex(f).html()` | the same SVG inline in a page | core-utils |
| `cu.latex(f).inline()` | an SVG for a line of text: sized in `em`, on the baseline, in the color of the text (what `md.svg()` uses) | core-utils |
| `<g th:utext="${cu.latex(f).size(28).paths(x, y, 'middle')}"/>` | the `<path>`s for an SVG template of your own (the fill of the `<g>` is the default color) | core-utils |
| `cu.text(s).bold().size(14).fit(140).paths(...)` | plain text in any language (no LaTeX in it), the same letters | core-utils |
| `cu.latex(f).md()`, `.mdBlock()` | `$…$` and `$$…$$` for GitHub Markdown, colors `C0`…`C9` as `#hex` | GitHub's MathJax: the same symbols, colors and Computer Modern letters |
| `cu.latex(f)` | plain Unicode text: `e^(iπ) + 1 = 0`, `x²`, `α₁` | alt texts, the terminal, `th-tool eval "cu.latex('x^2')"` |
| `cu.latex(f).ansi()`, `.overline()`, `.twoLine()` | text with a real bar over a root: [below](#a-real-radical-in-the-terminal) | the terminal, the font, or a line of `_` |

For a formula that must look exactly the same in Markdown too, put the SVG in: `![formula](formula.svg)`.

### A real radical in the terminal

Plain text writes a root as `√(1 + x²)`: safe everywhere, but the parentheses are not a radical. Three more text forms
of the same formula draw the bar over everything under the root:

| Method | `\sqrt{1 + x^2}` | The bar | For |
|---|---|---|---|
| `cu.latex(f)` (`plain()`) | `√(1 + x²)` | none | files, pipes, `<title>`, any font |
| `.ansi()` | `√` `ESC[53m` `1 + x²` `ESC[55m` | drawn by the terminal at the top of the cells: even, solid | a terminal |
| `.overline()` | `√1̅ ̅+̅ ̅x̅²̅`: U+0305 after every character under the root | drawn by the font: its height and gaps vary | one line of text to copy |
| `.twoLine()` | a line of `_` over the radicand, the formula below | a line of its own: even in any font | chats, files, any font |

```console
$ th-tool eval 'cu.latex("t = \\sqrt{\\frac{2h}{g}}").overline()'
t = √2̅h̅/̅g̅
$ th-tool eval 'cu.latex("x = \\frac{-b \\pm \\sqrt{b^2 - 4ac}}{2a}").twoLine()'
           ________
x = (−b ± √b² − 4ac)/2a
$ th-tool eval 'cu.latex("t = \\sqrt{\\frac{2h}{g}}").ansi()'
```

![a terminal: the golden ratio, the time of a fall and the speed, a bar over each root](../examples/th-tool/gallery/rendered/radicals.svg)

`ansi()` is for a terminal: one solid line, and the text itself stays clean for `grep` and copying. SGR 53 is drawn by
kitty, WezTerm, VTE (GNOME Terminal), Konsole, Windows Terminal, foot, mintty and recent iTerm2; xterm, the Linux
console and the old Windows console show the text without the bar. Colors `C0`…`C9` and `#hex` become 24-bit SGR
colors, the same as in the SVG. `overline()` is for one line of text pasted elsewhere: the bar travels with the text,
but the font places U+0305 by each letter (high over digits, capitals and superscripts, low over `a` and `c`) and may
leave gaps over spaces and operators. `twoLine()` is even in any font; its columns are terminal cells (a combining
mark takes none, an East Asian wide character two). `overline()` and `twoLine()` drop colors, as plain text does.
The [`ANSI page`](ansi-escape-sequences.md#lines-over-under-and-through-text) puts SGR 53 next to underline and
strike-through.

- **Nested roots** are under one bar: the bar of `\sqrt{1 + \sqrt{x}}` covers the inner root (`√1̅ ̅+̅ ̅√̅x̅`, one
  `53m … 55m`, one line of `_`).
- **An index**: `\sqrt[3]{x}` is `∛x`, `\sqrt[4]{x}` is `∜x`, any other index a superscript before the sign (`⁵√x`),
  in every text form; the SVG puts the index in the crook of the sign, as LaTeX does.
- **A fraction under a root** stays on one line: `\sqrt{\frac{2h}{g}}` is `√2̅h̅/̅g̅`.

**A test card** for your font and terminal, in the gallery: [`radicals-test-card.txt`](../examples/th-tool/gallery/rendered/radicals-test-card.txt)
(`overline()` and `twoLine()`, one group of letters per line: x-height, ascenders, descenders, capitals, digits,
superscripts, operators and spaces, Cyrillic) and `cat radicals-test-card.ansi.txt` for `ansi()`:

```text
the mix
  √b̅²̅ ̅−̅ ̅4̅a̅c̅
   ________
  √b² − 4ac
```

**Prior art.** Others turn LaTeX into terminal text too, each with its own aim.
[LaTeX2Unicode](https://github.com/tomtung/latex2unicode) (Scala and Java, on the JVM) writes one line of Unicode and
puts U+0305 over the radicand (`∜ξ̅ᶿ̅⁺̅¹̅` in its README); [UnicodeIt](https://pypi.org/project/unicodeit/) (Python)
replaces LaTeX symbols with Unicode ones. Two-dimensional layout, with stacked fractions and big operators:
[termtex](https://github.com/doug/termtex) (Go, in the terminal), [libtexprintf and its `utftex`](https://github.com/bartp5/libtexprintf)
(C, UTF-8 text) and [Hyades](https://apology-is-policy.github.io/hyades/) (in the browser, WebAssembly).
What core-utils adds is one formula and one parser for SVG, HTML, Markdown, plain text, overline text, two-line text
and ANSI, with the same symbols and colors in each (the demo tests check it); the SGR 53 form, which we have not found
in the projects above; and the formula inside templates and `th-tool eval`, from Java, JBang, Python, Node.js and the
native binary. It does not lay out in two dimensions: a fraction stays `a/b`. For stacked fractions in a terminal,
use termtex or `utftex`.

### LaTeX and KaTeX

[KaTeX](https://katex.org) and core-utils both turn LaTeX math into something to look at, at different times and
for different places:

| | core-utils `LaTeX` (`cu.latex`, `{@cu.latex}`) | KaTeX |
|---|---|---|
| When | at build time (th-tool, JavaDoc, your Java code) | in the reader's browser |
| Result | SVG paths, plain Unicode text, `$…$` for GitHub | HTML + CSS with KaTeX's fonts |
| Needs | nothing: no JavaScript, fonts or CDN | its JavaScript, CSS and fonts |
| Works in | `.svg` files, GitHub READMEs, HTML, offline JavaDoc, the terminal | HTML pages with JavaScript |
| LaTeX | a subset: scripts, `\frac` (`\tfrac`, `\dfrac`, `\cfrac`), `\sqrt`, Greek, operators and relations, bars (`\lvert`, `\rvert`, `\mid`, `\lVert`, `\|`), `\dots`, `\bmod`, `\text`, `\mathrm`, `\mathbf`, colors; sizing (`\left`, `\bigl`, …) is ignored | almost all of LaTeX math: matrices, `aligned`, accents, `\binom`, … |

Our decision: core-utils and th-tool draw their own formulas, and KaTeX is not used here anymore (JavaDoc used it
until December 2026). KaTeX stays an option for pages of yours that need all of LaTeX: `cu.latex(f).katex()` gives
the formula for KaTeX or MathJax, and the Markdown of `md.html(...)` leaves `$…$` and `$$…$$` for them.

**No fonts, anywhere.** A font that the SVG names or embeds is up to the viewer: GitHub's image proxy, sanitizers,
Inkscape and PDF converters drop `@font-face`, and the formula falls back to whatever the machine has. So core-utils
draws every letter itself, as a `<path>`: Latin Modern (the OpenType Computer Modern of LaTeX, GUST Font License),
AMS Computer Modern Cyrillic for Russian (SIL Open Font License) and LM Mono for the JSON and YAML dumps. The layout
is LaTeX's: math italic variables, upright digits, words and `\sin`, LaTeX's spaces around `+` and `=` (spaces in the
source do not matter in math), scripts at 70% and 50% with the shifts of Latin Modern Math, stacked fractions with
a rule, a radical sign with a bar. Words of English, Spanish, German, French and Russian stay upright; anything else
goes in `\text{...}`. The glyph table is made by `core-utils/src/fonts/make_glyphs.py`.

One template, a file per language: `euler.ru.svg` is one line, `th:replace` of the card in `euler.svg`, and
`tth.inputLang` gives `ru` from the file name (the demo tests render the card in English, Russian, Spanish,
German and French).
In an expression, a LaTeX backslash is written twice (`cu.latex('e^{i\\pi}')`), or the LaTeX is kept in a JSON file
(`cu.latex(data.formula)`); th-tool's error report says so when a single one slips in.

Plots (`cu.plot()`, `cu.plotOf(spec)`) and the dumps of JSON and YAML (`cu.json(x).svg()`) are drawn the same way:
paths only, with an `aria-label` (plots) or a `<desc>` (dumps) that keeps the text for search and screen readers.
Surfaces `z = f(x, y)` (`cu.surface(f)`, `cu.surfaceOf(spec)`, the class `CuSurface`) too: shaded in 12 levels by
classes `.cu-s0` to `.cu-s11` with a dark palette, and `.spin()` turns them by CSS `@keyframes`, with no script, so the
picture turns in an `<img>` and on GitHub.

The Earth as a globe (`cu.globe()`, `cu.globeOf(spec)`, the class `CuGlobe`): land, ocean and a grid,
`.center(latitude, longitude)`, `.transparent(0.4)`, `.style('paper')`; `.responsive()` makes one file a detailed picture
when big and an icon when small. `.spin()` turns it (CSS only), `.place('London', 51.5, -0.1)` puts a name on it, and
`.tilt(23.4)` leans its axis, `.fromSun('2027-06-21')` shows a day as it is seen from the Sun, with a clock, and `.fromOrbit('2027-06-21')` from the side,
with day and night (`.tropics()`
draws the equator, the tropics and the polar circles, `.grid(15, 1.5)` a darker grid, `.focal(2)` takes a longer lens),
`.tunnel(from, to)` draws a straight line inside a transparent one, `.shadows()` its shadow on the surface: see
[`GlobeTunnels.java`](../examples/jbang/GlobeTunnels.java).

The view from the orbit: **the eye is on the orbit of the Earth ahead of it (where the Earth will be in a few hours), looks
back at it, and the north of the ecliptic is up.** So the Sun is to the right, the right half has day and the left half
night. The axis leans as the season says, by 23.4°: in June the north pole leans to the right (toward the Sun), in December
to the left, at the March equinox away from the eye and in September toward it. Without a date the axis is upright.

The axis is seen to roll: `.rollingTube()` draws it as a thin tube through the globe with five points on it (`.axis()` is the
same), `.zeroMeridian()` draws the zero meridian and its plane down to the axis, with five cables from the meridian to those
points: at the equator, the tropics and the polar circles. `.zeroMeridian('circle', 'solid', 0.1)` draws a whole circle,
not dashed, and paints more of the plane. In JSON: `"rollingTube": true`, `"zeroMeridian": true` or
`"zeroMeridian": {"shape": "circle", "line": "solid", "fill": 0.1}`. Inside the globe they are seen through a
`.transparent(...)` one only.

A hanging chain or a bridge (`cu.chain()`, `cu.suspension()`, `cu.cableStayed()`, `cu.chainOf(spec)`, the class
`CuChain`), drawn from the span, how much higher the right end is and one of the length, the sag or `a`:
`cu.chain().span(100).rise(20).length(135).svg()`. A chain hangs as the catenary `y = a·cosh(x/a)`, the cable of a suspension
bridge as a parabola (`H = w·d²/(8·sag)`), a cable-stayed bridge has straight stays (`.stays('harp', 7)`). `.look('chain')`,
`'footbridge'` or `'bridge'`, `.scene('gorge')`, `'river'`, `'valley'` (a cable car, `.cabins(2)`) or `'none'`; `.links(8)`
draws straight links, `.marks()` the marks `a`, `s`, `h` and 45°, `.parabola()` the other curve of the same sag, `.sway()` a
gentle sway. The readings: `.a()`, `.length()`, `.sag()`, `.lowest()`, `.angles()`, `.tension(x)`. The cabins and the planks
weigh nothing. Every method with an example: [chain.md](chain.md); see also [`HangingChain.java`](../examples/jbang/HangingChain.java):

![A chain over a gorge with the marks a, s, h and 45 degrees](../examples/jbang/hanging-chain.svg)

A body of glass with lines inside (`cu.space()`, `cu.spaceOf(spec)`, the class `CuSpace`): `cu.space().cube().spin()`, or any
convex body by its faces: see [`CubeNetwork.java`](../examples/jbang/CubeNetwork.java).

The shortest network that joins points (a Steiner tree, the class `CuSteiner`): `cu.steiner(points)` for up to ten points
`[x, y]` or `[x, y, z]`, `cu.tunnels(places)` for straight tunnels between `[latitude, longitude]`, with `.length()`,
`.direct()` (without junctions), `.junctions()` and `.lines()`. `.network()` of `cu.globe()` and `cu.space()`, or
`"network": true` in their JSON, draws it. How it works: [steiner.md](steiner.md). To play with it: the notebook
[`steiner-networks.ipynb`](../examples/th-tool/notebooks/steiner-networks.ipynb).

**The same picture in any page.** An SVG of core-utils looks the same as a file, in an `<img>` and pasted into an HTML
page. Its root gets an id of its own (`cu-` and a hash of the picture, the same on every build), and every rule of its
`<style>` is written under that id (`#cu-1a2b3c4d .ink`), as are the names of its `@keyframes` and its inner ids
(`url(#cu-1a2b3c4d-area)`). So its styles never reach the page or another picture, and the usual rules of a page
(`path {…}`, `.icon path {…}`) lose to it. Light and dark follow the system, or the page when it chooses:
`<html data-theme="dark">` or `<html class="dark">` (and `light` for light on a dark system). An SVG that a template
builds from parts (`paths(x, y)`, `cu.surfaceCss()`) is yours: `cu.svgScope(svg)` does the same for it, and the
names of `cu.surfaceCss()` start with `cu-` so they do not meet the page's own.

**Pictures and icons.** `--output FILE.png` draws an SVG result as a picture (2 pixels per unit, on white),
`--output FILE.ico` as an icon with the sizes 16, 32 and 48 pixels. `--png-background=transparent` draws on nothing:
the corners of a rounded tile stay empty and the anti-aliased edges become alpha, as a favicon needs them
(`th-tool process --png-background=transparent --output favicon.ico icon.svg`). In Java:
`SvgRaster.png(svg, scale, SvgRaster.Background.TRANSPARENT)` and `Png.ico(pngs)`.

## Recording a command: `th-tool record` and `th-tool replay`

`th-tool record` is the last link of a pipe. It passes the output of a command on to the terminal at once, so the
command is still watched, and records it with its timing into a `.cast` file of
[asciinema](https://docs.asciinema.org/manual/asciicast/v2/) (written as it comes: Ctrl+C keeps what came). At the end
it renders the recording the way the terminal showed it: colors, progress bars redrawn in place, box drawing, wide
characters, braille plots. Every picture is drawn by core-utils itself: the letters are paths, so no font is needed,
and the pictures look the same in every browser, on GitHub and in a mail.

```bash
git -c color.ui=always log --oneline -15 | th-tool record                 # ~/.th-tool/records/DATE.cast and .svg
./gradlew build --console=rich 2>&1 | th-tool record --play -o build.html # a page with a player
ls --color=always -l | th-tool record --skin macos -o ls.gif -o ls.png    # a GIF for a chat, a PNG
th-tool replay ~/.th-tool/records/2026-12-09_13-58-04.cast --speed 2      # back in the terminal, twice as fast
```

What `-o FILE` writes, by its extension (repeat it for several):

| Extension | What it is | Where it helps |
|---|---|---|
| `.svg` | the last screen; with `--play` the playback, animated by CSS | `<img>`, a README on GitHub, a page |
| `.png` | the last screen as a picture | a ticket, a document |
| `.gif` | the playback, the last screen first for 1.5 s (`--gif-poster none`: from the start) | a mail, a chat, slides |
| `.html` | one page with a player: pause, seek, speed, real time or line by line, chapters | a link to share |
| `.txt` | the last screen as plain text | a log, a diff |
| `.ansi` | the last screen with its colors as escape sequences | `cat` in a terminal |
| `.cast` | the recording itself | any player of asciinema; `th-tool ansi` and `replay` |

`--email` writes a page for a mail (the last screen with inline styles: it pastes with its colors) and a GIF next to
the recording; `--clip` puts the last screen on the clipboard as a picture.

**Timing.** Like a film, the pictures start with the first output and end with the last one: the animated SVG, the
GIF and the player play once and stop on the last screen, where the command ended; nothing is played before or after.
`--loop` starts them again after the last screen (held 3 seconds), forever: rarely wanted, a movie without an end.
The two side by side: [git log, once and with `--loop`](../examples/th-tool/record/README.md#th-tool-record-three-recordings-of-real-pipes).
Pauses longer than `--idle-limit` (2 seconds by default) are shortened in the pictures and in `replay`;
the limit is kept in the recording, so asciinema does the same. `--speed 2` plays the pictures twice as fast,
`--typed 0.4` line by line, 0.4 s apart, whatever the real timing. `--mark '^> Task :'` adds a marker for each line
that the regular expression finds: the player lists them as chapters under it, and a chapter link (`page.html#t=12.5`)
opens the page paused at that moment.

**Windows (skins).** `--skin` draws the window of a terminal around the output, with that terminal's colors: shapes
and colors only, no logos. `auto` (the default) takes the skin of the system th-tool runs on: macOS → `macos`;
Windows → `windows-terminal` in Windows Terminal, else `windows-cmd`; Linux → `rhel-web` on Red Hat and its kin,
else `ubuntu-web`. The skin is kept in the recording, so a picture rendered later looks the same.

| Skin | Light | Dark (`--theme dark`) |
|---|---|---|
| `macos` | ![macos](images/record/macos.svg) | ![macos, dark](images/record/macos-dark.svg) |
| `windows-cmd` | ![windows-cmd](images/record/windows-cmd.svg) | ![windows-cmd, dark](images/record/windows-cmd-dark.svg) |
| `windows-terminal` | ![windows-terminal](images/record/windows-terminal.svg) | ![windows-terminal, dark](images/record/windows-terminal-dark.svg) |
| `ubuntu-web` | ![ubuntu-web](images/record/ubuntu-web.svg) | ![ubuntu-web, dark](images/record/ubuntu-web-dark.svg) |
| `rhel-web` | ![rhel-web](images/record/rhel-web.svg) | ![rhel-web, dark](images/record/rhel-web-dark.svg) |
| `plain` | ![plain](images/record/plain.svg) | ![plain, dark](images/record/plain-dark.svg) |
| `none` | ![none](images/record/none.svg) | ![none, dark](images/record/none-dark.svg) |

**Getting the colors into the pipe.** Most tools print colors only to a terminal, and a pipe is not one. Ask them:
`--color=always` (ls, grep, diff), `git -c color.ui=always`, `./gradlew --console=rich`, `FORCE_COLOR=1` (Node.js),
`CLICOLOR_FORCE=1` (BSD tools). Errors go to the standard error, which a pipe does not take: add `2>&1`. A pipe
returns the exit code of its last command, here `th-tool record`; in bash `set -o pipefail` keeps the command's.
Some programs buffer their output when it is not a terminal and print it all at the end: the recording then has one
step (`stdbuf -oL cmd` or `python -u` helps). On Windows, run `chcp 65001` in `cmd.exe` first, so that the pipe
carries UTF-8. In `cmd.exe`, two commands of JBang in one pipe can collide (`jbang.cmd` names a temporary file by
`%RANDOM%`, the same for two commands started in the same second): with th-tool from JBang on both sides, write the
first one to a file and `type` it into `th-tool record`; the native th-tool and other shells are not affected.

**Replay.** `th-tool replay REC.cast` writes the recording to the terminal again with its pauses (`--speed`,
`--idle-limit`, `--typed`), or `--last` the last screen at once. A terminal gets the colors; a pipe or a file gets the
text without escape sequences (`--color=always` keeps them).

**In Java.** `CuRecorder.record(in, tee, cast, header)` records a stream; `CuAnsi.cast(text)` reads a recording and
gives the same outputs: `svg()`, `still().svg()`, `gif()`, `htmlPlayer(title)`, `text()`, `ansiText()`, with
`skin(TerminalSkin)`, `theme(DumpTheme)`, `speed(x)`, `typed(seconds)`, `loop(boolean)`. `CuGif.encode(...)` writes an animated GIF
from frames of pixels in pure Java (no AWT), and `SvgRaster` draws any of the pictures as pixels. Three real
recordings with all their outputs: [examples/th-tool/record](../examples/th-tool/record).

## Big letters: `th-tool banner`

A word in big letters made of characters, the way `figlet` does it, for a wordmark, the title of a script or the
banner of a command-line tool. Four FIGlet fonts come with core-utils: `standard` (the default), `small`, `slant` and
`big` (FIGlet 2.2.5, New BSD License). On a terminal the letters get one color or a gradient from left to right; a
pipe or a file gets plain text.

The quickest way is a ready style, a font with its colors:

| `--style` | font | colors | for |
|---|---|---|---|
| `classic` | standard | none | figlet as it is |
| `wordmark` | slant | navy to purple (`krm`) | a logo |
| `neon` | big | `rainbow` | a title |
| `compact` | small | `ocean` | a narrow terminal |

```bash
th-tool banner --style wordmark '[( th-tool )]'                      # a ready style; --font or --gradient change one part
th-tool banner '[( th-tool )]'                                       # the letters below, in the font standard
th-tool banner --font slant --gradient '#2b6cb0,#38b2ac' core-utils   # a gradient: two colors or more, or a name
th-tool banner --gradient rainbow --theme dark -o th-tool.svg th-tool # a picture of the colored letters (.png too)
```

```
 __ __  _   _           _              _  __ __
| _/ / | |_| |__       | |_ ___   ___ | | \ \_ |
| | |  | __| '_ \ _____| __/ _ \ / _ \| |  | | |
| | |  | |_| | | |_____| || (_) | (_) | |  | | |
| | |   \__|_| |_|      \__\___/ \___/|_|  | | |
|__\_\                                    /_/__|
```

Named gradients: `rainbow`, `sunset`, `ocean`, `forest`, `fire`, `krm`; named colors: `red`, `orange`, `blue`,
`purple` and a few more. A text wider than `--width` (80 by default) goes on in the next line of big letters, word
by word.

**In templates and Java.** `[(${cu.banner('th-tool')})]` gives the plain letters,
`cu.banner('th-tool', 'small').gradient('sunset').ansi()` the colored ones. In Java:
`CuBanner.banner("core-utils").font("slant").gradient("ocean").ansi()`, `.text()`, `.lines()`, `.svg()`;
`FigFont.parse(name, text)` reads any other `.flf` font. Pictures as letters (images in blocks or braille) are out
of its scope on purpose: short words look good, everything else rarely does.
