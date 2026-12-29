# ANSI escape sequences: colored output of commands, in a terminal and in documentation

[core-utils](../README.md) › [See it](../README.md#docs) › **ANSI escape sequences** · [🗺️ Site map](https://krm-demo.github.io/core-utils/)\
[th-tool commands](../th-tool/README.md) · [Templates and `cu` in detail](th-tool.md)

Many command-line tools print colors: `ls`, `git`, `grep`, test runners, build tools, th-tool itself. This page
explains how these colors are written in the text (escape sequences), and how to bring such output into
documentation (a README, a site, a JavaDoc page) as a picture or as HTML, with
[`CuAnsi`](../core-utils/src/main/java/org/krmdemo/core/dump/CuAnsi.java) of core-utils and
[`th-tool ansi`](../th-tool/README.md#help).

Every picture and every HTML fragment here is generated from the text it shows (`./gradlew :th-tool:updateDocs`),
and a test fails when they are out of date.

## 1. A red fragment of text

To print a part of a line in another color, the text gets special sequences of characters before and after that
part. In bash or zsh (`echo -e` reads `\x1b` as one character; `printf` does the same in any POSIX shell):

```shell
echo -e "This is a \x1b[31mred fragment\x1b[39m of text"
printf 'This is a \033[31mred fragment\033[39m of text\n'
```

A terminal shows this (here on a light and on a dark background):

![the text "This is a red fragment of text" in a terminal window, "red fragment" in red](images/ansi/red-fragment.svg)

![the same on a dark background](images/ansi/red-fragment-dark.svg)

The same text saved to a file and shown with `cat` (`type` on Windows) gives the same colors: the colors are in
the text itself. `hexdump` shows every byte of it:

<!-- generated:ansi-hexdump -->
```console
$ echo -e "This is a \x1b[31mred fragment\x1b[39m of text" | hexdump -C
00000000  54 68 69 73 20 69 73 20  61 20 1b 5b 33 31 6d 72  |This is a .[31mr|
00000010  65 64 20 66 72 61 67 6d  65 6e 74 1b 5b 33 39 6d  |ed fragment.[39m|
00000020  20 6f 66 20 74 65 78 74  0a                       | of text.|
00000029
```
<!-- /generated:ansi-hexdump -->

The red fragment starts with the bytes `1b 5b 33 31 6d` and ends with `1b 5b 33 39 6d`. The byte `1b` (27 in
decimal) is the **escape character**, written `ESC`; the bytes after it are an **escape sequence**. A sequence of
colors and styles starts with `ESC[` and ends with `m`, so a terminal never shows anything between them:

- `ESC[31m`: from here on, the text is red;
- `ESC[39m`: from here on, the text has the default color again.

`ESC[0m` would also end the red fragment, but it resets everything (the background, bold and so on), not only the
color of the text.

## 2. The escape character

| Written as | Where |
|---|---|
| `\x1b`, `\x1B` | `echo -e`, bash `$'...'`, C, Python, JavaScript |
| `\033` | `printf`, `echo -e`, C, Python (octal) |
| `\u001b`, `\u001B` | Java, JavaScript, Python, JSON |
| `\e` | bash, zsh, GCC (not standard C: better use one of the above) |
| `^[` | how a terminal shows it when typed (Ctrl+[), and `cat -v` |
| 27 | decimal |

Other control characters that a terminal acts on:

| Name | Hex | C-escape | What a terminal does |
|---|---|---|---|
| `BEL` | `07` | `\a` | rings the bell (shows nothing) |
| `BS` | `08` | `\b` | moves one column back |
| `HT` | `09` | `\t` | moves to the next tab stop (every 8 columns) |
| `LF` | `0A` | `\n` | moves to the next line |
| `CR` | `0D` | `\r` | moves to the start of the line: what follows is written over it |
| `ESC` | `1B` | `\e` | starts an escape sequence |

## 3. Kinds of escape sequences

| Starts with | Name | Ends with | Examples |
|---|---|---|---|
| `ESC[` (or the byte `9B`) | CSI, Control Sequence Introducer | a letter or another character from `@` to `~` | colors `ESC[31m`, cursor `ESC[2A`, erase `ESC[2K` |
| `ESC]` | OSC, Operating System Command | `BEL` or `ESC\` | the title of the window `ESC]0;title BEL`, links `ESC]8;;url ESC\` |
| `ESC P`, `ESC X`, `ESC ^`, `ESC _` | DCS, SOS, PM, APC | `ESC\` | rare |
| `ESC` and one character | | | `ESC 7` (save the cursor), `ESC(B` (a character set) |

A CSI sequence has parameters: numbers separated by `;`, like `ESC[1;31m` (bold and red). The letter at the end is
the command; `m` is **SGR**, Select Graphic Rendition: the colors and the styles of the text that follows.

## 4. Styles of text (SGR)

![the codes 1, 2, 3, 4, 7, 9, 53 and a combination, each followed by a word in that style](images/ansi/attributes.svg)

| Code | Style | Reset by |
|---|---|---|
| `0` (or nothing: `ESC[m`) | resets everything | |
| `1` | bold | `22` |
| `2` | dim, faint | `22` |
| `3` | italic | `23` |
| `4` | underline (`4:3` and similar: curly and other kinds) | `24` |
| `5` | blinking | `25` |
| `7` | inverse: the colors of the text and of the background are swapped | `27` |
| `8` | hidden | `28` |
| `9` | strike-through | `29` |
| `21` | double underline in most terminals (bold off in some old ones) | `24` |
| `53` | overline: a line above the text (kitty, WezTerm, VTE, Konsole, Windows Terminal, foot, mintty, recent iTerm2; not xterm) | `55` |

Several codes go into one sequence: `ESC[1;3;4;35m` is bold, italic, underlined and magenta. A code changes only
its own style: after `ESC[1m` and `ESC[3m` the text is bold and italic, `ESC[22m` then leaves it italic only.

### Lines over, under and through text

The same three lines come in two ways: as SGR codes, drawn by the terminal, or as combining characters, which are a
part of the text and drawn by the font:

| Line | SGR (the terminal draws it, even) | Combining character (in the text, the font draws it) |
|---|---|---|
| over | `53` / `55` | U+0305 COMBINING OVERLINE `a̅` |
| under | `4` / `24` (`21` double) | U+0332 COMBINING LOW LINE `a̲` |
| through | `9` / `29` | U+0336 COMBINING LONG STROKE OVERLAY `a̶` |

SGR is for a terminal: one solid line, and the text stays clean for `grep` and copying. Combining characters are for
text pasted elsewhere: the line travels with the text, but its height and the gaps between letters depend on the
font. The bar of a root in a formula uses both, and a third way, a line of `_` above: see
[A real radical in the terminal](th-tool.md#a-real-radical-in-the-terminal) (`cu.latex(f).ansi()`, `.overline()`,
`.twoLine()`).

## 5. Colors

### 16 colors

| Color | Text | Bright text | Background | Bright background |
|---|---|---|---|---|
| black | `30` | `90` | `40` | `100` |
| red | `31` | `91` | `41` | `101` |
| green | `32` | `92` | `42` | `102` |
| yellow | `33` | `93` | `43` | `103` |
| blue | `34` | `94` | `44` | `104` |
| magenta | `35` | `95` | `45` | `105` |
| cyan | `36` | `96` | `46` | `106` |
| white | `37` | `97` | `47` | `107` |
| default | `39` | | `49` | |

These are names, not exact colors: every terminal has its own palette of the 16 colors, and a light theme needs
other shades than a dark one. `CuAnsi` uses the palettes of the terminal of VS Code, the light one or the dark one
by the background:

| Light | Dark |
|---|---|
| ![the 16 colors on a light background](images/ansi/colors-16-light.svg) | ![the 16 colors on a dark background](images/ansi/colors-16-dark.svg) |

### 256 colors

`ESC[38;5;Nm` sets the color of the text, `ESC[48;5;Nm` the background, `N` from 0 to 255:

- 0-15: the 16 colors above;
- 16-231: a 6×6×6 cube, `16 + 36 × r + 6 × g + b` with `r`, `g`, `b` from 0 to 5 (the levels 0, 95, 135, 175,
  215, 255);
- 232-255: 24 greys from `#080808` to `#eeeeee`.

![the 256 colors: the 16 standard ones, the 6×6×6 cube, the 24 greys](images/ansi/colors-256.svg)

### 24-bit colors (truecolor)

`ESC[38;2;R;G;Bm` and `ESC[48;2;R;G;Bm`, each of `R`, `G`, `B` from 0 to 255. Most terminals of today support
them; the environment variable `COLORTERM=truecolor` tells programs so.

![three rows of 72 colors each: a rainbow, green to crimson, black to white](images/ansi/truecolor.svg)

The parameters are separated by `;` (as above) or, by the standard ITU T.416, by `:`: `ESC[38:2::255:128:0m` (the
empty field is a color space). `CuAnsi` reads both.

## 6. Other sequences

Programs that draw on the screen (progress bars, editors, `top`) move the cursor and erase. Some of these sequences:

| Sequence | What it does |
|---|---|
| `ESC[H`, `ESC[{line};{column}H` | moves the cursor to the top left, to a line and a column |
| `ESC[{n}A`, `B`, `C`, `D` | moves the cursor up, down, right, left |
| `ESC[{n}G` | moves the cursor to a column |
| `ESC[2J`, `ESC[K`, `ESC[2K` | erases the screen, the end of the line, the whole line |
| `ESC[?25l`, `ESC[?25h` | hides, shows the cursor |
| `ESC[?1049h`, `ESC[?1049l` | the alternative screen of full-screen programs, and back |
| `ESC]0;title BEL` | the title of the window |
| `ESC]8;;https://... ESC\` text `ESC]8;; ESC\` | a link |

The complete reference is [XTerm Control Sequences](https://invisible-island.net/xterm/ctlseqs/ctlseqs.html).

`CuAnsi` keeps only what matters for a picture of the output. It skips every sequence but SGR safely, including
cut-off ones at the end of the text. It follows the characters that move the cursor on the line: `\r` writes the
following text over the start of the line, `\b` steps back, `\t` goes to the next multiple of 8. So the last state of
a progress bar is what you see:

```java
"[#####               ]  25%\r[##########          ]  50%\r[####################] 100%\n"
```

![a progress bar at 100% and the word "done" in green](images/ansi/progress.svg)

## 7. From sequences to markup: HTML

A terminal reads the text as a **stream**: every sequence changes the state (the current color, bold...) for
everything after it, until another sequence changes it again. HTML is **markup**: a style belongs to an element and
ends with it. So the sequences can't be translated one by one into tags. `CuAnsi` first plays the stream as a
terminal would, keeps the style of every character, and then groups neighbouring characters of the same style into
spans. A span never starts in one line and ends in another, so the markup is always well-formed.

The red fragment as an HTML fragment (`CuAnsi.of(text).html()`):

<!-- generated:ansi-html -->
```html
<pre class="cu-ansi cu-dump-theme-light" style="background:#ffffff;color:#1f2328;font-family:ui-monospace,SFMono-Regular,Menlo,Consolas,&quot;Liberation Mono&quot;,monospace;font-size:14px;padding:0.75em 1em;border-radius:6px">This is a <span style="color:#cd3131">red fragment</span> of text</pre>
```
<!-- /generated:ansi-html -->

As with [`CuDump`](../core-utils/src/main/java/org/krmdemo/core/dump/CuDump.java), the colors can be written in
three ways (the `DumpTheme.Mode`):

- hex colors right in the markup, as above (`INLINE`, the default): the fragment looks right anywhere;
- CSS variables with the hex colors as fallbacks (`CSS_VARS`), so a page can restyle the 16 colors, for example for
  its dark skin, with `--cu-ansi-0` ... `--cu-ansi-15` (and `--cu-dump-bg`, `--cu-dump-fg`):

<!-- generated:ansi-html-vars -->
```html
<pre class="cu-ansi cu-dump-theme-light" style="background:var(--cu-dump-bg,#ffffff);color:var(--cu-dump-fg,#1f2328);font-family:ui-monospace,SFMono-Regular,Menlo,Consolas,&quot;Liberation Mono&quot;,monospace;font-size:14px;padding:0.75em 1em;border-radius:6px">This is a <span style="color:var(--cu-ansi-1,#cd3131)">red fragment</span> of text</pre>
```
<!-- /generated:ansi-html-vars -->

- only classes (`CSS_CLASSES`), and the page has the style sheet (`styleSheet()` writes one, for HTML and SVG):

<!-- generated:ansi-html-classes -->
```html
<pre class="cu-ansi cu-dump-theme-light">This is a <span class="cu-ansi-fg-1">red fragment</span> of text</pre>
```

```css
.cu-ansi{background:#ffffff;color:#1f2328;fill:#1f2328}
.cu-ansi .cu-ansi-fg-1{color:#cd3131;fill:#cd3131}
.cu-ansi span.cu-ansi-bold{font-weight:bold}
/* ... */
```
<!-- /generated:ansi-html-classes -->

Colors out of the 16 (256 colors and 24-bit) are always written as hex colors.

GitHub removes the `style` attributes of HTML in a README, so on GitHub use the SVG pictures: GitHub shows them as
they are.

## 8. SVG: a picture of a terminal

`CuAnsi.svg()` draws the text as a picture: every letter is a path of the font LM Mono 10, so the picture needs no
font and looks the same in every browser, on GitHub, in Inkscape and in a PDF. Each letter is drawn once and reused,
so long output stays small: the picture at the top of the [README of th-tool](../th-tool/README.md), 37 lines of
its help, takes 123 KB (1 MB with every letter drawn in place). Bold letters get an outline, italic
ones a slant, underline and strike-through a line; `.terminal("$ command")` adds a caption above the text (a card, no window of any system; `.skin(...)` draws the window of a real terminal). The
text is also kept in the `<desc>` of the picture, for screen readers and search.

In Java:

```java
import org.krmdemo.core.dump.CuAnsi;
import org.krmdemo.core.dump.DumpTheme;
import java.nio.file.Path;

String out = "This is a \u001B[31mred fragment\u001B[39m of text";
CuAnsi.of(out).text();                                              // This is a red fragment of text
CuAnsi.of(out).html();                                              // <pre class="cu-ansi ..."> with a red span
CuAnsi.of(out).theme(DumpTheme.DARK).terminal("$ ./demo.sh").svg(); // the picture
CuAnsi.of(out).save(Path.of("docs/images/demo.svg"));               // .svg, .html or text, by the extension
```

On the command line, with [th-tool](../th-tool/README.md):

```shell
printf 'This is a \033[31mred fragment\033[39m of text\n' > out.txt
th-tool ansi --title '$ ./demo.sh' --output out.svg out.txt    # a picture (the format by the extension)
th-tool ansi --theme dark --output out.html out.txt            # an HTML page
th-tool ansi out.txt                                           # the text without the sequences
git -c color.ui=always log --oneline -5 | th-tool ansi --title '$ git log --oneline -5' --output log.svg
```

In a template of th-tool: `[(${cu.ansi(text).html()})]`, `cu.ansiToSvg(text)`, `cu.ansiStrip(text)`.

The picture at the top of the [README of th-tool](../th-tool/README.md) is its own help, drawn this way.

## 9. Getting the colors into a file

Most tools print colors only when their output is a terminal, so `ls > out.txt` has no colors. Ask for them:

| Tool | How |
|---|---|
| `ls` (GNU, macOS 13+), `grep`, `diff` | `--color=always` |
| `git` | `git -c color.ui=always ...` |
| th-tool, picocli programs | `--color always` |
| Gradle | `--console=rich` |
| Maven | `-Dstyle.color=always` |
| many Node.js and Python tools | the environment variable `FORCE_COLOR=1` (or `CLICOLOR_FORCE=1`) |
| anything else | run it under `script`, which gives it a terminal: `script -q out.txt cmd` (macOS), `script -qc cmd out.txt` (Linux) |

And the other way round: the environment variable [`NO_COLOR`](https://no-color.org) asks programs for no colors.

## 10. Animation: an SVG that plays

`CuAnsi` and `th-tool ansi` also draw an SVG that plays the output back, with no JavaScript and no SMIL: each version
of each line is drawn once, and CSS `@keyframes` show it from the moment it appears to the moment it is replaced, so it
plays in an `<img>`, in a GitHub README and on any page. Where animations do not run (a PNG, a viewer without CSS
animations) and with `prefers-reduced-motion: reduce`, the last screen stands still.

A recording of [asciinema](https://asciinema.org) (`asciinema rec demo.cast`, an asciicast of version 2 or 3) is
played with its own timing; pauses are cut to its `idle_time_limit` (2 seconds when it has none). Like a film, it
starts with the first output and ends with the last one: it plays once and stops on the last screen, where the command
ended. `--loop` (`CuAnsi.loop(true)`) starts it again after the last screen, held for 3 seconds, forever: rarely
wanted, a movie without an end.

```bash
th-tool ansi --title '~/project' --output test-run.svg test-run.cast
```

![A test run played back: a command typed, a progress bar, the result](images/ansi/test-run.svg)

[`test-run.cast`](images/ansi/test-run.cast) is made up, so that it is the same on every build. `--typed` plays any
colored text line by line instead:

```bash
./gradlew test --console=rich > out.txt; th-tool ansi --typed 0.5 --theme dark --title '$ ./gradlew test' --output typed.svg out.txt
```

![The lines of a result, one by one](images/ansi/typed.svg)

In a template: `cu.ansi(files.text('demo.cast')).svg()` (a recording is recognized by its content), or
`cu.ansi(out).typed(0.5).svg()`. In Java: `CuAnsi.cast(text)`, `CuAnsi.of(text).typed(0.5)`, and `.still()` for the
last screen only.

The screen is as tall as the whole output: programs that redraw the screen with cursor moves (editors, `top`) are not
played back, only what a command prints line by line, with `\r` for progress bars. For those, and for GIF or video:

- [VHS](https://github.com/charmbracelet/vhs) writes GIF, MP4 or WebM from a script of keystrokes (a `.tape` file),
  so the recording is reproducible;
- asciinema has its own player for web pages (JavaScript), and [agg](https://github.com/asciinema/agg) turns a
  recording into a GIF.

## Resources

- [Wikipedia: ANSI escape code](https://en.wikipedia.org/wiki/ANSI_escape_code)
- [XTerm Control Sequences](https://invisible-island.net/xterm/ctlseqs/ctlseqs.html)
- [ECMA-48: Control Functions for Coded Character Sets](https://ecma-international.org/publications-and-standards/standards/ecma-48/)
- [ANSI Escape Sequences](https://gist.github.com/fnky/458719343aabd01cfb17a3a4f7296797), a cheat sheet that the tables
  of sections 2-6 started from
- [Build your own Command Line with ANSI escape codes](https://www.lihaoyi.com/post/BuildyourownCommandLinewithANSIescapecodes.html)
- [xterm.js: supported terminal sequences](https://xtermjs.org/docs/api/vtfeatures/)
- [NO_COLOR](https://no-color.org), [FORCE_COLOR](https://force-color.org)
