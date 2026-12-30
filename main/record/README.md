# th-tool record: recordings of real pipes

Each `.cast` was recorded by `th-tool record` at the end of a real pipe on macOS (2026-12-08); the pictures and pages
next to it are rendered from the `.cast` alone, and `RecordExampleTest` checks that they are exactly what th-tool
renders today. The demo tests show them too (group 7 of the [demo report](https://krm-demo.github.io/core-utils/main/th-tool/tests/#demo)).

| Recording | Last screen | Played back (animated SVG) | GIF (for a mail or a chat) | Player page |
|---|---|---|---|---|
| `git log` with colors | [git-log.svg](git-log.svg) · [png](git-log.png) | [git-log-play.svg](git-log-play.svg) | [git-log.gif](git-log.gif) | [git-log.html](git-log.html) |
| a Gradle build, rich console | [gradle-build.svg](gradle-build.svg) · [png](gradle-build.png) | [gradle-build-play.svg](gradle-build-play.svg) | [gradle-build.gif](gradle-build.gif) | [gradle-build.html](gradle-build.html) |
| `ls --color` | [ls-color.svg](ls-color.svg) · [png](ls-color.png) | [ls-color-play.svg](ls-color-play.svg) | [ls-color.gif](ls-color.gif) | [ls-color.html](ls-color.html) |
| Gradle and the summary of cu-reports | [summary-gradle.svg](summary-gradle.svg) · [png](summary-gradle.png) | [summary-gradle-play.svg](summary-gradle-play.svg) | [summary-gradle.gif](summary-gradle.gif) | [summary-gradle.html](summary-gradle.html) |
| Maven and the summary of cu-reports | [summary-maven.svg](summary-maven.svg) · [png](summary-maven.png) | [summary-maven-play.svg](summary-maven-play.svg) | [summary-maven.gif](summary-maven.gif) | [summary-maven.html](summary-maven.html) |
| a failed test in the summary | [summary-failed.svg](summary-failed.svg) · [png](summary-failed.png) | [summary-failed-play.svg](summary-failed-play.svg) | [summary-failed.gif](summary-failed.gif) | [summary-failed.html](summary-failed.html) |

The three `summary-*` recordings are real builds of the small project [examples/cu-reports/sample](../../cu-reports/sample)
(recorded 2026-12-30); [scripts/record-summary.sh](../../../scripts/record-summary.sh) makes them again, and
`ConsoleSummaryRecordingTest` (cu-reports) checks that they still show the summary as the plugins print it today.

The same `git log`, as it plays by default and with `--loop`:

| Once, like a film (the default) | `--loop`: again after 3 seconds, forever |
|---|---|
| ![git log, played once](git-log-play.svg) | ![git log, played in a loop](git-log-loop.svg) |

The default plays once and stops on the last screen, where the command ended: reload the page to see it again. A loop
rarely helps a reader (a movie without an end), but it may suit a page that shows a recording in a corner:
`th-tool record --loop ...` or `th-tool ansi --loop ...`.

![a Gradle build, played back](gradle-build-play.svg)

The GIF of the same build, its first frame the result (a mail program that shows one frame shows that):

![a Gradle build as a GIF](gradle-build.gif)

How they were made (in the root of this repository):

```bash
# git prints all at once: perl passes each line on 0.12 s later, byte for byte, so the playback has steps
git -c color.ui=always log --oneline --graph -14 73b91f373 | perl -pe '$|=1; select(undef,undef,undef,0.12)' \
  | th-tool record --dir examples/th-tool/record --name git-log --skin macos -t '$ git log --oneline --graph -14'

# Gradle redraws its progress area with cursor moves (ESC[2A, ESC[38D, ESC[0K) and draws the bar with │ █ ▋ ·
./gradlew --console=rich --no-configuration-cache compileJava compileTestJava --rerun-tasks 2>&1 \
  | th-tool record --dir examples/th-tool/record --name gradle-build --skin macos --theme dark \
      -t '$ ./gradlew compileJava compileTestJava'

# all at once: the playback is one step, the last screen is the whole story
COLUMNS=88 ls --color=always -C | th-tool record --dir examples/th-tool/record --name ls-color --skin macos -t '$ ls --color'

# the summary of cu-reports: Gradle and Maven asked for colors in a pipe (scripts/record-summary.sh does all three)
./gradlew --console=colored test jacocoTestReport 2>&1 | th-tool record --skin macos --theme light -t '$ ./gradlew test jacocoTestReport'
mvn -Dstyle.color=always verify | th-tool record --skin macos --theme light -t '$ mvn verify'
```

Render them again after a change of the renderer: run `RecordExampleTest` (`--rerun`), then
`cp build/examples/record/* examples/th-tool/record/`. Any `.cast` renders on its own, too:
`th-tool ansi git-log.cast -o git-log.html` (the window and the theme come from the recording).

Back in the terminal, with the same pauses: `th-tool replay gradle-build.cast` (`--speed 2`, `--typed 0.2` line by
line, `--last` just the last screen). A recording with markers (`--mark '^> Task :'`) gets chapters in its player.
More: [Recording a command](../../../docs/th-tool.md#recording-a-command-th-tool-record-and-th-tool-replay), with
every skin in light and dark.

The player page: <kbd>space</kbd> play/pause, <kbd>.</kbd> <kbd>,</kbd> next/previous step, <kbd>&gt;</kbd> <kbd>&lt;</kbd>
faster/slower, <kbd>0</kbd>…<kbd>9</kbd> jump, <kbd>l</kbd> real time or line by line; `page.html#t=4.5` opens it paused
at 4.5 seconds.
