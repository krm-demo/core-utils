# th-tool record: research notes (8 Dec 2026)

[← Handoff](handoff.md)

These are the facts behind the decisions in [handoff.md](handoff.md), with sources. The implementing session
**does not need to repeat this research**: read a section only if you doubt a decision, and add new findings here.

## 1. Where an animation can be paused, sped up or seeked

| Medium | Plays | Pause / seek / speed | Why |
|---|---|---|---|
| SVG in `<img>`, CSS `background`, GitHub README (camo), Markdown `![]()` | yes: CSS `@keyframes` and SMIL | **no** | An SVG loaded as an image runs no scripts and gets no pointer events, so `:hover` inside it never fires. Declarative animations still run. [MDN/SitePoint](https://www.sitepoint.com/real-world-use-of-css-with-svg/), [SO 50157634](https://stackoverflow.com/a/50157634), [SVG 2 integration: "animated image document" mode](https://dvcs.w3.org/hg/svg2/specs/integration), [Smashing 2026: CSS and SMIL run in `<img>`, JS doesn't](https://smashingmagazine.com/2026/08/timing-charts-blueprint-smil-animations/) |
| SVG opened directly (browser tab), or `<object>`/`<iframe>` | yes | yes, with a `<script>` in the SVG | Scripts run when the SVG is the document. termtosvg ships a `window_frame_js` template with play/pause for this case. [termtosvg templates](https://github.com/nbedos/termtosvg/blob/develop/man/termtosvg-templates.md) |
| SVG **inline in an HTML page** | yes | **yes**, from the page's JS | `Element.getAnimations({subtree: true})` returns the CSS animations of every descendant as `Animation` objects (`pause()`, `play()`, `currentTime`, `playbackRate`). Baseline "widely available" since July 2020. [MDN getAnimations](https://developer.mozilla.org/docs/Web/API/Element/getAnimations), [Web Animations spec](https://www.w3.org/TR/web-animations-1/) |
| Future CSS `image-animation: paused` | — | play/pause only | A CSSWG draft (Image Animation Level 1, WD April 2026), not shipped; its explainer says not to expect more than play/pause. [explainer](https://drafts.csswg.org/css-image-animation-1/explainer) |
| GIF | yes | **no** | The browser has no controls for GIFs. |
| `<video>` (MP4/WebM) | yes | yes, natively | Needs a video encoder (ffmpeg), which is out of scope here. |

**Consequence:** controls (pause, seek, speed, line-by-line) are possible **only in the HTML page**. The SVG and the GIF
loop on their own. A script in a standalone SVG works only when the file is opened by itself, and such files trip
"unsafe SVG" filters (mail, Confluence), so the script stays opt-in.

**Key finding for the HTML player:** `CuAnsi.animatedSvg()` already draws each version of each line once as a `<g>`
with CSS `@keyframes` (opacity, `step-end`, one loop of `duration()` seconds, `infinite`). Inline that same SVG in the
page and drive it through `svg.getAnimations({subtree:true})`:
- pause/play: `a.pause()` / `a.play()` on all of them;
- seek to t seconds: `a.currentTime = t * 1000` on all of them (they share one duration, so they stay in step);
- speed: `a.playbackRate = x`;
- line by line: pause, then jump `currentTime` from one step time to the next (export the step times as
  `data-steps="0,0.05,0.4,…"` on the root).

So the page and the SVG are the **same picture**. There is no second renderer and no JS terminal emulator.
Keep in mind that the SVG has `@media (prefers-reduced-motion: reduce){animation:none}`: the player must check
`matchMedia` and then start paused (still frame plus controls) instead of finding no animations.

## 2. Email and messengers

| Feature | Apple Mail | Gmail | Outlook Windows desktop | Outlook.com / new Outlook | Source |
|---|---|---|---|---|---|
| Animated GIF | yes | yes | **first frame only** (2007–2019; 365 depends on version/settings) | yes | [Email on Acid](https://emailonacid.com/blog/article/email-development/gifs-and-outlook-what-can-we-do), [Oracle](https://blogs.oracle.com/marketingcloud/animated-gifs), [MS support](https://support.microsoft.com/en-us/outlook/the-animated-graphic-in-my-e-mail-message-doesn-t-work) |
| CSS animation / `@keyframes` | yes | **no** (removed 2016) | no | no | [Campaign Monitor](https://www.campaignmonitor.com/resources/guides/css-animation-in-email-keyframes-transitions-and-sample-code/), [caniemail](https://caniemail.com/features/css-animation), [hteumeuleu](https://medium.com/emails-hteumeuleu/how-gmail-came-to-stop-supporting-css-animations-4e6fd81f1b75) |
| SVG images | yes | **no** | no | no | [Email Love matrix](https://help.emaillove.com/getting-started/kdhRW3o5PnztNf2UBLceqh/email-client-compatibility-matrix/6XwWNkPUaHHUf3sb36khP6) |
| JavaScript | no | no | no | no | same |
| `data:` (base64) images | yes | **no** | partial | no | [caniemail image-base64](https://caniemail.com/features/image-base64), [labnol](https://labnol.org/gmail-base64-images-231026) |
| HTML size | — | **clipped above ~102 KB** ("View entire message") | — | — | [Mailjet](https://mailjet.com/blog/how-to-prevent-gmail-from-clipping-your-email), [AWeber](https://docs.aweber.com/message-editors/messages/why-is-my-message-clipped-in-gmail) |

**Consequences:**
- In an email body, only a **GIF** moves, and only a **PNG/GIF** shows at all. They must be attached or pasted as a
  file (CID), never as `data:` URIs.
- An "email HTML" made by th-tool can only be a **still**: `CuAnsi.html()` in the INLINE theme mode (inline styles,
  `<pre>`, no `<style>` dependency), under 100 KB, with a note that the animation is in the attached GIF.
- For Outlook desktop, **the first GIF frame is what people see**. Common advice: put the message on frame 1. For a
  terminal recording that is the **last screen**, so the GIF should start with the last screen as a short "poster",
  then play.
- Messengers (Slack, Teams, Telegram) show and loop pasted GIFs; they don't show pasted SVG. The `--clip` note in
  the project docs (PNG/GIF for pasting) says the same.

## 3. GIF facts

- **Delays are in 1/100 s.** Browsers treat a delay of 0 or 1 (≤ 10 ms) as **100 ms**; 2 (20 ms, 50 fps) is the
  shortest that is honoured everywhere. Old IE clamped ≤ 50 ms. So: never write a delay below 2; merge steps closer
  than 20 ms (`CuAnsi.STEP` is already 50 ms). [MathWorks blog](https://blogs.mathworks.com/steve/?p=5473),
  [wunkolo](https://wunkolo.github.io/post/2020/02/buttery-smooth-10fps), [Mozilla bug 125137](https://bugzilla.mozilla.org/show_bug.cgi?id=125137),
  [WebKit bug 36082](https://bugs.webkit.org/show_bug.cgi?id=36082)
- Looping uses the **NETSCAPE2.0** application extension (loop count 0 = forever). The format is GIF89a: Graphic
  Control Extension (delay, disposal, transparent index), Image Descriptor (a sub-rectangle is allowed), global or
  local color table of at most 256 entries, LZW with variable code size, clear code reset at 4096 codes.
  [GIF89a spec](https://www.w3.org/Graphics/GIF/spec-gif89a.txt)
- **Palette:** anti-aliased text adds blends of each (foreground, background) pair, beyond the terminal colors. A
  global table of up to 256 entries built from "pairs × N blend levels" (N = 4…8) fits nearly every recording. When
  it does not, use fewer levels, then local color tables per frame. **No dithering**: it makes text look dirty.
- **Size:** only the changed rows go into a frame (a sub-rectangle with disposal "do not dispose"). A terminal
  recording is mostly appends, so frames are small.
- Prior art: **agg** (asciinema's GIF generator, Rust, through gifski): options `--speed`, `--theme`, `--font-size`,
  `--cols/--rows`, `--last-frame-duration`, `--fps-cap`, idle limit. [agg](https://github.com/asciinema/agg),
  [docs](https://docs.asciinema.org/manual/agg/usage/). Copy its option names where they fit; users know them.
- Pure Java without AWT: `javax.imageio`'s GIF writer needs `BufferedImage` (`java.desktop`), which the native binary
  avoids (see `SvgRaster`). So we write our own encoder (≈ 250 lines: LZW plus blocks).

## 4. Recording format

asciicast v2 ([spec](https://docs.asciinema.org/manual/asciicast/v2/)): a JSON header line, then one
`[time, code, data]` per line.
- Header: `version` 2, `width`, `height` are required. Optional: `timestamp`, `duration`, `idle_time_limit`,
  `command`, `title`, `env`, `theme {fg, bg, palette}`.
- Codes: `o` output, `i` input, `m` **marker** (a label; a chapter, or a place where playback stops), `r` resize
  `"COLSxROWS"`. Readers must ignore unknown codes.
- The spec doesn't say what happens to **unknown header keys**. Before adding `"x_th_tool": {skin, os}`, check that
  `asciinema play` and asciinema-player accept it; if not, put it in `env` (`TH_TOOL_SKIN`), which is just a map of
  strings.
- `CuAnsi.cast()` already reads v2 and v3 `o` events. Recording writes **v2** (time since the start), the format
  every tool reads.
- Markers fit the player: a seek bar with chapter ticks. `record` can add them from lines that match `--mark REGEX`
  (e.g. `^> Task :`), which is a cheap and useful extra.

## 5. Players to look at

- **asciinema-player** (Apache-2.0, JS+WASM, standalone bundle `asciinema-player.min.js` + `.css`): speed,
  idleTimeLimit, markers, poster, `startAt`, keyboard shortcuts, API. [options](https://docs.asciinema.org/manual/player/options),
  [license](https://cdn.jsdelivr.net/npm/asciinema-player@3.15.1/README.md). **Not chosen:** its terminal emulator
  draws differently from our SVG (fonts, skins, palette), it adds a few hundred KB, and its WASM part runs in
  `file://` pages only with some extra setup. Its **controls (UI and keys) are the model** for ours: space = pause,
  `.` = next step, `,` = previous, `<`/`>` = slower/faster, 0–9 = jump to 0–90%.
- **termtosvg** / **termtosvg-ng** (templates with a window frame, macOS Terminal, Ubuntu, PowerShell palettes,
  `--still-frames`, min/max frame duration, loop delay). Its README says 15 of its 16 templates are pure CSS so they
  play in a GitHub README. [termtosvg-ng](https://pypi.org/project/termtosvg-ng/)
- **dvd** (macOS/Windows/minimal window templates; CSS vs SMIL engines, where SMIL is smoother on 120 Hz mobile
  Safari but larger). [dvd](https://github.com/tool3/dvd)

## 6. Capturing a pipe

- Programs linked with glibc stdio buffer stdout **line by line on a terminal and in blocks in a pipe** (4–64 KB), so
  timestamps arrive in bursts. Fixes, each one for the user to add: `stdbuf -oL CMD` (GNU, ELF only, not for programs
  that set their own buffering), `grep --line-buffered`, `sed -u`, `jq -u`, `python -u`, `script -q /dev/null CMD`
  (a pty), `unbuffer`. [jvns](https://jvns.ca/blog/2024/11/29/why-pipes-get-stuck-buffering/),
  [stdbuf(1)](https://man7.org/linux/man-pages/man1/stdbuf.1.html), [GNU stdbuf](https://www.gnu.org/software/coreutils/stdbuf)
- Colors: most CLIs drop colors when stdout is not a tty. `th-tool ansi --help` already lists the switches.
- stderr is a separate stream (`2>&1` is needed; the order of interleaved stderr/stdout is not guaranteed when the two
  are buffered differently).
- The exit code of the left side is invisible to th-tool (`set -o pipefail` in bash/zsh; PowerShell `$LASTEXITCODE`
  for the native command).
- **Reading in Java:** `System.in.read(byte[])` returns whatever the pipe has, which is what we want; take the time
  with `System.nanoTime()` right after each read. Decode with a `CharsetDecoder` that keeps a UTF-8 sequence split
  across two reads for the next chunk (don't `new String(bytes)` per chunk).
- **Windows:** in cmd.exe a pipe carries bytes in the console code page unless the program writes UTF-8 itself.
  `chcp 65001` makes it UTF-8. Use the strict UTF-8 decoder first, and on a malformed sequence fall back to
  `System.getProperty("stdin.encoding")` (Java 17+), which the JVM sets from the console. Test it in the matrix.

## 7. Window skins: what each looks like (for drawing generic look-alikes)

The hex values below are well-known defaults, not taken from a source in this research. The owner checks them by eye
next to the real terminals (last item of the checklist).

| Skin | Frame | Default palette and font |
|---|---|---|
| macOS Terminal | rounded corners (≈ 10 px), three circles left (red `#ff5f57`, yellow `#febc2e`, green `#28c840`), centred title, light grey title bar / dark grey in dark mode | "Basic" profile: black on white (light), Menlo-like 12–13 pt; dark: white on `#1e1e1e` |
| Windows console (conhost, cmd.exe) | square corners, title bar with a small icon on the left and `—  ☐  ✕` on the right, title like `C:\WINDOWS\system32\cmd.exe` | **Campbell**: bg `#0C0C0C`, fg `#CCCCCC`, Consolas/Cascadia Mono |
| Windows Terminal | a tab strip (active tab with the title and ✕, a `+` and `˅`), the same buttons on the right | Campbell, Cascadia Mono |
| Ubuntu (web console) | a **browser frame** (address bar with `https://host:9090/…`), inside it a terminal pane | Ubuntu (GNOME) dark: aubergine `#300A24` bg, `#FFFFFF` fg, Tango-like 16 colors |
| RHEL web console (Cockpit) | the same browser frame; inside it a left navigation strip (abstract bars) and a terminal pane on black | PatternFly-like dark: black or `#151515` bg, light grey fg, monospace |

Rule: **shapes and colors only**. No vendor logos, wordmarks, icons copied from products, or product names drawn in
the picture. The Campbell and Tango hex values are plain color data. termtosvg-ng also has `terminal_app`, `ubuntu`
and `window_frame_powershell` palettes for comparison.
