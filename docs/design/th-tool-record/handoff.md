# th-tool record: handoff (8 Dec 2026)

**For the implementing session.** Read this file first, then follow the plan. The research is done: the evidence
and sources are in [research.md](research.md). Open it only when you doubt a decision. Do not search the web again
for what it already covers, and add anything new you learn there. The task and its checklist are the GitHub issue
that links here.

## 1. What the owner asked (8 Dec 2026, chat with Claude)

1. A **command-line recorder**: `th-tool` is the last link of a pipe, records everything that comes on the standard
   input, and renders it **exactly the way the user saw it in their terminal**.
2. Outputs: an **animated SVG**, a **GIF**, or **one HTML page**, which can go into an email or a message body in a
   convenient way.
3. A Picocli command **`record`**; only the standard input. Lines are saved as they come or at the end (or both).
   It ends by printing the **path of the report**, or an error in th-tool's usual way.
4. Saved in `~/.th-tool` or the current folder, with a default or a given file name.
5. A **window frame skin**: macOS Terminal, Windows CMD, or a web console of Ubuntu or Red Hat with an SSH window.
   The **os-matrix tests verify the skin**.
6. Playback **line by line or in real time (second by second)**, with a **speed toggle** and the ability to **stop
   at any position**. This is definitely doable in a single HTML page; research whether SVG or GIF can do it.
7. The **last snapshot only** is a natural default, with **PNG** too, and a **replay** in the terminal as ANSI text,
   colored or plain.
8. Improve `CuAnsi` (the owner called it `CuAnsiParser`; there is no such class) where it is not convenient.

## 2. Answers from the research (short)

- **Controls (pause, seek, speed, line by line) are possible only in the HTML page.** An SVG used as an image (`<img>`,
  GitHub, Markdown) and a GIF play and loop but cannot be controlled (research §1).
- **The HTML player needs no new renderer.** It inlines the same animated SVG that `CuAnsi` already makes and controls
  its CSS animations with `svg.getAnimations({subtree:true})`: `pause()`, `currentTime`, `playbackRate` (research §1).
- **In email, only GIF and PNG work**, attached or pasted as files (not `data:` URIs, which Gmail drops). Outlook
  desktop shows the **first GIF frame only**, so the GIF starts with the last screen as a poster. An HTML email can
  only be a still with inline styles under 100 KB (research §2).
- **GIF needs its own pure-Java encoder** (no AWT, for the native binary). Delays ≥ 20 ms, rows that change as
  sub-rectangles, a global palette from color pairs × blend levels, no dithering (research §3).
- **The recording is asciicast v2** (`.cast`), the format every terminal tool reads. `CuAnsi.cast()` already plays it
  (research §4).

## 3. Decisions

| # | Decision | Why |
|---|---|---|
| D1 | Every run keeps a **`.cast`**, written **synchronously** (one `o` event per read, flushed). Reports are rendered **at the end**. | Ctrl+C or a crash loses nothing; any report can be made again later (`th-tool ansi rec.cast -o x.gif`). |
| D2 | **Default report = the last screen as a still SVG** (plus the `.cast`). Animation is asked for: `--play`, or an output that only makes sense animated (`.gif`, `.html`). | The owner's "last snapshot by default". A still SVG is small and shows everywhere. |
| D3 | Formats by extension, `-o` repeatable: `.svg` (still, or animated with `--play`), `.png` (still), `.gif` (animated), `.html` (player page), `.txt` (plain last screen), `.ansi` (colored last screen), `.cast`. Plus `--email`: a still `email.html` (inline styles, under 100 KB) and a `.gif` next to it. | One option set for every target. |
| D4 | **HTML player** = the animated SVG inline + ~150 lines of vanilla JS + CSS, all in one file (no CDN, works from `file://`). Controls: ▶/⏸, a seek bar with step and marker ticks, time, speed `0.25×–4×`, mode **real time / line by line**, keys like asciinema-player (space, `.`, `,`, `<`, `>`, 0–9). Without JS, or with `prefers-reduced-motion`: the still last screen. | Research §1, §5. The same picture as the SVG, byte for byte. |
| D5 | **"Line by line" mode** = the player steps through the **step times** (`data-steps` on the SVG root) at a fixed interval (default 0.4 s, adjustable), ignoring real gaps. The SVG and GIF get it from **`--typed SEC`** (exists) at render time. | One recording, two pacings. |
| D6 | **GIF frame 0 = the last screen for 1.5 s** ("poster"), then the playback from the start. `--gif-poster none` turns it off. Loop forever; the last screen holds `HOLD` (3 s). | Outlook desktop shows frame 0 only (research §2). |
| D7 | **SVG controls inside the SVG file: no** (only maybe later, opt-in `--svg-controls`). | Scripts don't run in `<img>`/GitHub, and scripted SVG trips safety filters (research §1). |
| D8 | **Replay in the terminal** = a new command **`th-tool replay REC.cast`**: writes the recording to stdout with its timing (`--speed`, `--idle-limit`, `--typed SEC` for line by line, `--last` = just the last screen). Colors follow `ThToolTerminal`'s rule (colors only on a terminal), with `--color=always|never` to override. No interactive keys (Java has no portable raw mode; Ctrl+C stops). | The owner's "replay colored or uncolored". The same as `asciinema play`/`cat`. |
| D9 | **Skins** are data plus a painter in core-utils, **generic look-alikes** (shapes and colors only, no logos or names): `macos`, `windows-cmd`, `windows-terminal`, `ubuntu-web`, `rhel-web`, `plain` (today's `TerminalSvg`), `none`. `auto` = by the system th-tool runs on. `ansi` gets `--skin` too. | Research §7; trademarks. |
| D10 | `auto`: macOS → `macos`; Windows → `windows-terminal` if `WT_SESSION` is set, else `windows-cmd`; Linux → `/etc/os-release` `ID`/`ID_LIKE` contains `rhel`/`fedora`/`centos` → `rhel-web`, else `ubuntu-web`; anything else → `plain`. The choice is written into the `.cast` (D11), so a re-render keeps it. | Matches the os-matrix labels. |
| D11 | `.cast` header: `width`/`height` (D12), `timestamp`, `title`, `command` (from `--command`), `env: {SHELL, TERM, TH_TOOL_SKIN, TH_TOOL_OS}`, `theme {fg, bg, palette}` of the skin. Only standard keys (unknown header keys are unspecified: research §4). | Readable by asciinema and agg. |
| D12 | Size: `--cols/--rows`; default cols = `COLUMNS` env, else 80. Rows: the window grows with the output up to `--rows` (default 40), then scrolls (screen model, step 1). The still last screen shows at most `--rows` rows. `--full` shows everything. | A terminal window has a height. |
| D13 | Default folder `~/.th-tool/records/` (`TH_TOOL_HOME` overrides `~/.th-tool`); `--here` = the current folder; base name `<yyyy-MM-dd_HH-mm-ss>` or `--name`. | The owner's ask. |
| D14 | **Tee on by default**: every chunk goes to stdout at once (`--no-tee`). The final message (`Recorded 312 lines in 14.2 s → <path>` plus the other files) goes to **stderr**. | The user still watches the command; `| th-tool record > log.txt` stays clean. |
| D15 | Markers: `--mark REGEX` adds an `m` event for each matching line (e.g. `'^> Task :'`), shown as ticks and chapters in the player. | Cheap; asciicast has markers (research §4). |
| D16 | Out of scope (next issue): `th-tool record -- CMD ARGS` under a pseudo-terminal (colors, line buffering, stderr, exit code). It needs pty4j/JNA, which has to be checked with th-tool-native first. | Keeps this task pure Java. |

## 4. Command lines

```
th-tool record [-o FILE]... [--here | --dir DIR] [--name NAME] [--play] [--email]
               [--skin auto|macos|windows-cmd|windows-terminal|ubuntu-web|rhel-web|plain|none]
               [--theme light|dark] [--title TITLE] [--command "CMD"] [--cols N] [--rows N] [--full]
               [--font-size PX] [--idle-limit SEC] [--speed X] [--typed SEC] [--mark REGEX]...
               [--gif-poster last|none] [--no-tee] [--clip [--clip-as png|gif|html|svg]]
               [--max-duration SEC] [--max-bytes SIZE]

th-tool replay REC.cast [--speed X] [--idle-limit SEC] [--typed SEC] [--last] [--color auto|always|never]

th-tool ansi … --skin SKIN        (and .gif / .png from a .cast: th-tool ansi rec.cast -o rec.gif)
```

Examples for the help (they run in `ThToolExamplesIT`, so they must work in bash, zsh and cmd.exe):

```bash
git -c color.ui=always log --oneline -15 | th-tool record                      # still SVG + .cast in ~/.th-tool/records
./gradlew build --console=rich 2>&1 | th-tool record --play -o build.html      # player page
ls --color=always -l | th-tool record --skin macos --title "$ ls -l" -o ls.gif -o ls.png
th-tool replay ~/.th-tool/records/2026-12-08_13-58-04.cast --speed 2
```

Exit codes as everywhere: 0 done, 1 reading/writing/rendering failed (the `.cast` path is still printed), 2 a wrong
command line. Limits: `--max-duration` (1 h), `--max-bytes` (64 MB). Past a limit, recording stops, the tee goes on,
and a warning is printed.

## 5. Architecture (where code goes)

```
stdin ──► CuRecorder (core-utils) ──► tee → stdout
            │  chunks + nanoTime, UTF-8 decoder across chunks
            ▼
         rec.cast (asciicast v2, flushed per event)
            │  at EOF / SIGINT
            ▼
         CuAnsi.cast(…) → steps (screen model) ──► svg() still/animated ──► SvgRaster → PNG
                                                 ├► gif() (CuGif encoder, line bitmaps)
                                                 ├► htmlPlayer() (inline animated SVG + JS)
                                                 └► text()/ansiText() (last screen), html() email-safe
         skin: TerminalSkin (frame painter + palette + metrics) used by svg()/gif()/html
```

| Piece | Where | Notes |
|---|---|---|
| Screen model | `core-utils/.../dump/CuAnsi.java`, inner `Screen` (≈ line 519) | Today it skips cursor moves. Add: `ESC[K` (erase in line 0/1/2), `ESC[nA/B/C/D`, `ESC[nG` (column), `ESC[H`/`ESC[r;cH`, `ESC[2J`/`ESC[J`, a scroll window of `rows`. Keep the alternate screen (`?1049h`) **ignored but harmless**. Progress bars (`\r` + `ESC[K`, or `ESC[1A`) must come out right. |
| Step times | `CuAnsi.Step` (line 248), `played()` (line 1006), `STEP` 0.05 s, `MAX_STEPS` 2000, `HOLD` 3 s | Expose `List<Double> stepTimes()` (package or public) for the player and the GIF. |
| Animated SVG | `CuAnsi.animatedSvg()` (line 1037) | Already "each line version once + keyframes". Add `data-steps` and `data-duration` on the root; give the `<g>`s nothing new. |
| Skins | new `core-utils/.../dump/TerminalSkin.java` (enum or records) + refactor `TerminalSvg.java` (100 lines: today's frame = `plain`) | A skin = palette (16 colors, fg, bg, cursor), font metrics (cell width/height factor), padding, `frame(width, height, title)` → SVG fragment drawn **with paths/rects only** (`SvgRaster` cannot draw `<text>`: titles go through `SvgText`, as today). Add `data-skin="<id>"` on the root `<svg>`. |
| Recorder | new `core-utils/.../dump/CuRecorder.java` | `record(InputStream in, OutputStream tee, Path cast, Options)` → summary (lines, bytes, seconds, truncated). Clock injectable (`LongSupplier nanoTime`) for tests. |
| GIF | new `core-utils/.../plot/CuGif.java` (next to `SvgRaster`/`Png`), or `…/image/` if you prefer | Encoder: `GifWriter(width, height, globalPalette, loop)`, `frame(x, y, w, h, byte[] indices, delayCs)`. Rendering: rasterize **each distinct line version once** (the same set `animatedSvg` draws) through `SvgRaster` at `--scale` (default 1 for GIF), plus the frame once, then put the frames together by copying rows. A frame = the rows that changed since the previous frame (sub-rectangle). |
| HTML player | `CuAnsi.htmlPlayer(String title)` + `core-utils/src/main/resources/…/dump/player.js` and `player.css` (inlined at build or read from resources) | Plain JS, no dependencies, `file://` safe, ~150 lines. Keyboard + buttons + `<input type=range>`. `<noscript>` and reduced motion → still. |
| CLI | `th-tool/.../ThymeleafToolRecord.java`, `ThymeleafToolReplay.java`; register in `ThymeleafTool` `subcommands` | Follow `ThymeleafToolAnsi` (format/theme converters with "did you mean", `ThToolException.usage`, `ThToolErrors`). Reuse its `Format`/`Theme` and move them to a shared place if both need them. SIGINT: a shutdown hook renders what the `.cast` has. |
| Clipboard | `ThToolClipboard` (`--clip-as`) | Add `png` and `gif` (image formats). On macOS `NSPasteboard` with `public.png`/`com.compuserve.gif`, on Windows a `DataObject` with `PNG` + `CF_DIB` or the file list, on Linux `wl-copy --type image/png`, `xclip -t image/png`. If a system can't put a GIF on the clipboard as an image, copy the **file** (file list) instead and say so. |

## 6. Plan: pull requests in this order (each one green and merged before the next)

1. **Screen model**: cursor moves, erase, scroll window in `CuAnsi`, `stepTimes()`, `data-steps` on the SVG.
   Fixtures in `core-utils/src/test/resources/…/ansi/`: a `\r` progress bar, `ESC[1A` redraws (npm/pip style), a
   Gradle `--console=rich` sample, `git log --color`, `ls --color`, long lines (wrap at cols). Golden tests.
2. **Skins**: `TerminalSkin`, the six frames, `--skin` in `th-tool ansi`, `data-skin`. Golden SVGs for every skin ×
   light/dark, shown in the demo report (`ThToolDemoTest`, group "terminal skins").
3. **GIF**: `CuGif` encoder (unit tests: decode back with a tiny test decoder, or with `javax.imageio` **in tests
   only**: tests may use AWT), `CuAnsi.gif()`, `ansi -o x.gif`, the poster frame, size report.
4. **Recorder + `record`**: `CuRecorder`, `ThymeleafToolRecord`, defaults, tee, stderr summary, limits, SIGINT,
   `--email`, `--mark`. Unit tests with a fake clock and a piped `InputStream`; CLI tests in
   `ThymeleafToolCliTest` (fake stdin).
5. **HTML player**: `htmlPlayer()`, the JS/CSS, line-by-line mode, keys. A Playwright check is not available in CI:
   test the page structure in JUnit (one `<svg data-steps>`, controls present, no external URLs) and check the
   behaviour by hand on the demo page.
6. **`replay`** command.
7. **os-matrix + docs**: §7 below; `docs/th-tool.md` section "Recording a command" (with the buffering, colors,
   stderr, pipefail and Windows hints from research §6), README gallery row with one recording per skin,
   `--clip` image formats.

## 7. Tests on every system (os-matrix)

`ThToolEnvironmentIT` already runs th-tool through JBang in every shell (bash, zsh; cmd.exe on Windows) and knows
the expected system from `CU_EXPECTED_OS` / `CU_EXPECTED_DISTRO`. Add a `ThToolRecordIT` next to it:

- Input: a fixture with colors, UTF-8 (`äöü ✓ 中文`), a `\r` progress bar and a `\r\n` line, printed by
  `th-tool example ansi-fixture` (a new hidden example), so no external tool is needed and the bytes are the same
  on every system. The pipe: `th-tool example ansi-fixture | th-tool record --here --name rec -o rec.svg -o rec.gif -o rec.html --play`.
  On Windows, also in **PowerShell** (`Shells` would need a `powershell -NoProfile -Command` entry) and in cmd.exe
  with and without `chcp 65001`.
- Check: `rec.cast` parses, its events concatenated equal the fixture; `th-tool replay rec.cast --last --color=never`
  equals the expected plain text; `--skin auto` gave the skin of D10 (`data-skin` in the SVG, `TH_TOOL_SKIN` in
  the cast) for `CU_EXPECTED_OS/DISTRO`; the GIF decodes, has more than one frame, and loops; the HTML has one inline
  SVG and no external URL; the summary line on stderr names all files.
- Publish `rec.svg`, `rec.gif` and `rec.png` of each system on the os-matrix page (`site/th-templates/os-matrix.html.th`)
  next to the environment dump, so the owner can compare the skins by eye.

## 8. Things to keep in mind

- **No AWT, no `javax.imageio`, no new runtime dependency** in core-utils or th-tool (the native binaries are built from
  the jar by th-tool-native). Tests may use AWT.
- **Glyph coverage, a real blocker for PNG/GIF:** `CuAnsi.svg()` draws letters as paths through
  `SvgText.MonoGlyphs` (the `tt` set from LM Mono, made by `core-utils/src/fonts/make_glyphs.py`: only U+0020–007E,
  U+00A0–017F, U+2010–2026). A character outside that set is written as `<text>`, which **`SvgRaster` refuses**
  (`UnsupportedSvgException`). Real command output is full of such characters: box drawing and blocks U+2500–259F
  (Gradle, tree, progress bars), braille spinners U+2800–28FF, ✓ ✗ → • …, Cyrillic, CJK, emoji. Fix it in PR 1 or 2:
  add a monospace font with that coverage as a second glyph source (e.g. DejaVu Sans Mono, under a free license; extract
  its outlines with the same script, and commit its license next to the glyph file), and draw a visible "tofu" box (a path)
  for anything still missing, never `<text>`, so PNG/GIF never fail. Cover it with a test fixture.
- Wide characters (CJK, emoji) take two cells: the screen model must count them (`wcwidth`-like table, e.g. the East
  Asian Width ranges), or columns drift.
- Size guards: `MAX_STEPS` (2000) already merges steps. For the GIF also cap the pixel area and the frame count, and
  warn when the GIF is over 5 MB (mail limits) with a hint (`--speed`, `--idle-limit`, `--cols`, `--scale`).
- Owner's naming rules: public entry points get `Cu` only when the name is generic or taken (`CuRecorder`, `CuGif`);
  never "tex"/"TeX" in names; `@CU` on classes that templates should reach (`CuGif`? probably not).
- CLAUDE.md rules: a branch per PR, `Part of #N` in each PR, tick the issue checklist, merge with
  `gh pr merge N --merge --delete-branch` when `build` is green, no publishing without the owner.

## 9. Open questions for the owner (ask in the issue; don't block on them, take the default)

1. GIF poster frame (D6) on by default? Default: **on**.
2. Default window height 40 rows (D12)? Default: **40**.
3. `ubuntu-web` and `rhel-web`: a browser frame around the terminal, or just the console's own look without a
   browser? Default: **browser frame** (it says "web console" at a glance).
4. PowerShell as a fourth shell on Windows in the matrix: welcome or too slow? Default: **yes**.
