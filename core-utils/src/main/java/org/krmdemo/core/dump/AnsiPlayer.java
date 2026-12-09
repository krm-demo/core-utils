package org.krmdemo.core.dump;

/**
 * The page of {@link CuAnsi#htmlPlayer(String)}: the animated SVG inline, controls under it, a few lines of plain
 * script. The script drives the CSS animations of the SVG ({@code svg.getAnimations({subtree: true})}): it pauses
 * them, sets their {@code currentTime} and {@code playbackRate}. The SVG root carries {@code data-steps} (the moments
 * when the screen changes) and {@code data-duration} (the playback, which stops on the last screen).
 */
final class AnsiPlayer {

    private AnsiPlayer() {
    }

    static final String CSS = """
        :root{color-scheme:light dark}
        body{margin:0;font:14px/1.4 system-ui,-apple-system,"Segoe UI",sans-serif;background:#f6f8fa;color:#1f2328}
        body.cu-dark{background:#0d1117;color:#e6edf3}
        .cu-player{width:fit-content;min-width:min(560px,100%);max-width:100%;margin:24px auto;padding:0 16px;box-sizing:border-box}
        .cu-player figure{margin:0}
        .cu-player svg{display:block;max-width:100%;height:auto}
        .cu-player-bar{display:flex;align-items:center;gap:8px;margin-top:12px;font-variant-numeric:tabular-nums}
        .cu-player-bar[hidden]{display:none}
        .cu-seek{flex:1;min-width:120px}
        .cu-seek input{width:100%;margin:0;display:block}
        .cu-ticks{position:relative;height:6px;margin:2px 0 0}
        .cu-ticks span{position:absolute;top:0;width:1px;height:6px;background:currentColor;opacity:.35}
        .cu-player button{font:inherit;min-width:2.2em;padding:2px 8px;border:1px solid #8c959f;border-radius:6px;background:transparent;color:inherit;cursor:pointer}
        .cu-player button:hover{border-color:currentColor}
        .cu-time{min-width:7.5em;text-align:right}
        .cu-speed{min-width:3em;text-align:center}
        .cu-ticks span.cu-mark{height:10px;top:-2px;width:2px;opacity:.9;background:#d4a72c}
        .cu-chapters{margin:12px 0 0;padding:0 0 0 1.6em;font-size:13px}
        .cu-chapters a{font-variant-numeric:tabular-nums;color:inherit;opacity:.75;margin-right:.6em}
        .cu-keys{margin-top:8px;font-size:12px;opacity:.7}
        .cu-keys kbd{font:inherit;border:1px solid #8c959f;border-radius:3px;padding:0 3px}
        """;

    static final String JS = """
        (() => {
          const root = document.querySelector('.cu-player');
          const svg = root.querySelector('svg');
          const total = parseFloat(svg.dataset.duration) || 0;
          const loop = svg.dataset.loop === 'true';   // CuAnsi.loop: it starts again after the last screen
          const steps = (svg.dataset.steps || '0').split(' ').filter(Boolean).map(Number);
          const anims = svg.getAnimations ? svg.getAnimations({subtree: true}) : [];
          if (!anims.length || !total) {
            return;   // reduced motion or no animations: the picture shows the last screen
          }
          const $ = selector => root.querySelector(selector);
          const seek = $('.cu-seek input'), time = $('.cu-time'), play = $('.cu-play');
          const speedOut = $('.cu-speed'), mode = $('.cu-mode');
          const speeds = [0.25, 0.5, 1, 2, 4];
          const LINE = 0.4;   // seconds between two steps, line by line
          let speed = 2, playing = true, lines = false, pos = 0, timer = null;
          seek.max = total.toFixed(2);
          const ticks = $('.cu-ticks');
          steps.slice(1, 500).forEach(t => {
            const tick = document.createElement('span');
            tick.style.left = (100 * t / total) + '%';
            ticks.appendChild(tick);
          });
          root.querySelectorAll('.cu-chapters a').forEach(a => {   // the markers of the recording: chapters
            const tick = document.createElement('span');
            tick.className = 'cu-mark';
            tick.title = a.parentNode.textContent.trim();
            tick.style.left = (100 * parseFloat(a.dataset.t) / total) + '%';
            ticks.appendChild(tick);
          });
          const running = () => playing && !lines;
          const now = () => !running() ? pos
            : loop ? ((anims[0].currentTime || 0) / 1000) % total : Math.min(total, (anims[0].currentTime || 0) / 1000);
          const show = () => {
            const t = now();
            seek.value = t.toFixed(2);
            time.textContent = t.toFixed(1) + ' / ' + total.toFixed(1) + ' s';
          };
          const at = t => {
            pos = Math.max(0, Math.min(total, t));
            anims.forEach(a => { a.currentTime = pos * 1000; });
            show();
          };
          const stepOf = t => {
            let i = 0;
            while (i + 1 < steps.length && steps[i + 1] <= t + 1e-6) {
              i++;
            }
            return i;
          };
          const schedule = () => {
            clearTimeout(timer);
            if (playing && lines) {
              const i = stepOf(pos);
              if (i + 1 >= steps.length && loop) {   // the last screen, held, then from the start
                timer = setTimeout(() => { at(0); schedule(); }, (total - steps[i]) * 1000 / speeds[speed]);
                return;
              }
              if (i + 1 >= steps.length) {   // the last screen: the playback is over
                playing = false;
                update();
                return;
              }
              timer = setTimeout(() => {
                at(steps[i + 1]);
                schedule();
              }, LINE * 1000 / speeds[speed]);
            }
          };
          const update = () => {
            anims.forEach(a => {
              a.playbackRate = speeds[speed];
              if (running()) { a.play(); } else { a.pause(); }
            });
            play.textContent = playing ? '\\u23F8' : '\\u25B6';
            play.setAttribute('aria-label', playing ? 'pause' : 'play');
            speedOut.textContent = speeds[speed] + '\\u00D7';
            mode.textContent = lines ? 'line by line' : 'real time';
            schedule();
            show();
          };
          const stop = () => {   // keep the position, whatever runs now
            pos = now();
            at(pos);
          };
          const toggle = () => {
            stop();
            if (!playing && pos >= total - 1e-3) {
              at(0);   // over: play from the start again
            }
            playing = !playing;
            update();
          };
          anims[0].onfinish = () => {   // the command ended: the last screen stays, the player stops
            if (running()) {
              playing = false;
              at(total);
              update();
            }
          };
          const step = d => {
            stop();
            playing = false;
            const i = Math.max(0, Math.min(steps.length - 1, stepOf(pos) + d));
            at(steps[i]);
            update();
          };
          const faster = d => { stop(); speed = Math.max(0, Math.min(speeds.length - 1, speed + d)); update(); };
          const switchMode = () => {
            stop();
            lines = !lines;
            if (lines) {
              at(steps[stepOf(pos)]);
            }
            update();
          };
          play.onclick = toggle;
          $('.cu-slower').onclick = () => faster(-1);
          $('.cu-faster').onclick = () => faster(1);
          mode.onclick = switchMode;
          seek.oninput = () => { at(parseFloat(seek.value)); schedule(); };
          document.addEventListener('keydown', e => {
            if (e.ctrlKey || e.metaKey || e.altKey) {
              return;
            }
            const k = e.key;
            if (k === ' ') { toggle(); }
            else if (k === '.') { step(1); }
            else if (k === ',') { step(-1); }
            else if (k === '>') { faster(1); }
            else if (k === '<') { faster(-1); }
            else if (k === 'l' || k === 'L') { switchMode(); }
            else if (k >= '0' && k <= '9') { at(total * (k - '0') / 10); schedule(); }
            else { return; }
            e.preventDefault();
          });
          (function loop() {
            if (running()) {
              show();
            }
            requestAnimationFrame(loop);
          })();
          root.querySelector('.cu-player-bar').hidden = false;
          root.querySelector('.cu-keys').hidden = false;
          const moment = /[#&]t=([0-9.]+)/.exec(location.hash);   // page.html#t=4.5: paused at that moment
          if (moment) {
            playing = false;
          }
          at(moment ? parseFloat(moment[1]) : 0);
          update();
          addEventListener('hashchange', () => {   // a chapter link: paused at its moment
            const t = /[#&]t=([0-9.]+)/.exec(location.hash);
            if (t) {
              playing = false;
              at(parseFloat(t[1]));
              update();
            }
          });
        })();
        """;

    /**
     * @param title the title of the page
     * @param svg   the animated SVG with {@code data-steps} and {@code data-duration}
     * @param dark  whether the page around it is dark
     * @return the whole page
     */
    static String page(String title, String svg, boolean dark) {
        return page(title, svg, dark, java.util.List.of());
    }

    /**
     * @param title the title of the page
     * @param svg   the animated SVG with {@code data-steps} and {@code data-duration}
     * @param dark  whether the page around it is dark
     * @param marks the markers of the recording: a list of chapters under the player (links to their moments) and
     *              marks on its bar
     * @return the whole page
     */
    static String page(String title, String svg, boolean dark, java.util.List<CuAnsi.Mark> marks) {
        StringBuilder chapters = new StringBuilder();
        if (!marks.isEmpty()) {
            chapters.append("<ol class=\"cu-chapters\">\n");
            for (CuAnsi.Mark mark : marks) {
                String t = String.format(java.util.Locale.ROOT, "%.2f", mark.time());
                chapters.append("  <li><a href=\"#t=").append(t).append("\" data-t=\"").append(t).append("\">")
                    .append(String.format(java.util.Locale.ROOT, "%.1f s", mark.time())).append("</a>")
                    .append(CuDump.Markup.escape(mark.label())).append("</li>\n");
            }
            chapters.append("</ol>\n");
        }
        return """
            <!DOCTYPE html>
            <html lang="en">
            <head>
              <meta charset="utf-8">
              <meta name="viewport" content="width=device-width, initial-scale=1">
              <title>%s</title>
              <style>
            %s  </style>
            </head>
            <body%s>
            <main class="cu-player">
            <figure>
            %s</figure>
            <div class="cu-player-bar" hidden>
              <button type="button" class="cu-play" aria-label="pause" title="play / pause (space)">&#x23F8;</button>
              <div class="cu-seek"><input type="range" min="0" step="0.01" value="0" aria-label="position"><div class="cu-ticks"></div></div>
              <span class="cu-time"></span>
              <button type="button" class="cu-slower" aria-label="slower" title="slower (&lt;)">&#x2212;</button>
              <span class="cu-speed">1&#xD7;</span>
              <button type="button" class="cu-faster" aria-label="faster" title="faster (&gt;)">+</button>
              <button type="button" class="cu-mode" title="real time or line by line (l)">real time</button>
            </div>
            <p class="cu-keys" hidden>Keys: <kbd>space</kbd> play/pause &middot; <kbd>.</kbd> <kbd>,</kbd> next/previous step &middot;
              <kbd>&gt;</kbd> <kbd>&lt;</kbd> faster/slower &middot; <kbd>0</kbd>&hellip;<kbd>9</kbd> jump &middot; <kbd>l</kbd> real time / line by line</p>
            %s<noscript><p class="cu-keys">The recording plays on its own; the controls need JavaScript.</p></noscript>
            </main>
            <script>
            %s</script>
            </body>
            </html>
            """.formatted(CuDump.Markup.escape(title), CSS.indent(2), dark ? " class=\"cu-dark\"" : "", svg, chapters, JS);
    }
}
