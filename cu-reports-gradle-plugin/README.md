# cu-reports-gradle-plugin

[core-utils](../README.md) › [Use it](../README.md#docs) › **cu-reports for Gradle** · [🗺️ Site map](https://krm-demo.github.io/core-utils/)\
[the same for Maven](../cu-reports-maven-plugin)

The test and coverage reports of any Gradle project as **HTML pages without JavaScript**: the same pages as
[the reports of core-utils itself](https://krm-demo.github.io/core-utils/main/). A page opens from the disk, from a
CI artifact (Jenkins too) or from GitHub Pages, one look, light; failures are open with their stack traces, the
coverage is a tree of folders, files, classes and methods beside the source, line by line.

![a real Gradle build of a small project with the plugin: the tests, the coverage and their summary at the end](../examples/th-tool/record/summary-gradle-play.svg)

A real build of [a small project](../examples/cu-reports/sample), recorded by `th-tool record`; it stops on its last
screen ([the last screen alone](../examples/th-tool/record/summary-gradle.svg), [the same with a failed
test](../examples/th-tool/record/summary-failed.svg)).

```kotlin
plugins {
    java
    jacoco                                          // optional: for the coverage report
    id("io.github.krm-demo.cu-reports") version "<version>"   // the first release with it: 21.49
}
```

The versions: [Gradle Plugin Portal](https://plugins.gradle.org/plugin/io.github.krm-demo.cu-reports), or the
[release catalog](https://krm-demo.github.io/core-utils/releases/).

Nothing else to configure. The plugin reads the XML that the build writes anyway:

| Task | Reads | Writes | Runs |
|---|---|---|---|
| `cuTestReport` | the JUnit XML of every `Test` task (`build/test-results/<task>/TEST-*.xml`) | `build/reports/cu-tests/index.html` | after the tests, **also when they fail** |
| `cuCoverageReport` (with `jacoco`) | the XML report of `jacocoTestReport` (the plugin switches it on) and the sources of `main` | `build/reports/cu-coverage/index.html` | after `jacocoTestReport` |

```bash
./gradlew test                      # ... The test report: file:///.../build/reports/cu-tests/index.html
./gradlew test jacocoTestReport     # ... and The coverage report: file:///.../build/reports/cu-coverage/index.html
```

**On the console**, above the link to each page, the numbers of the page: the tests, with every failed one named,
and the coverage of lines with a bar and the files that miss the most lines (th-tool itself, as plain text):

```text
Tests: 231 passed, 0 failed, 3 skipped (234 in 2 runs)
Coverage: 88.8 % of lines [#################---] medium, 3016 of 3395
  instructions 87.9 %, branches 79.9 %
  the most missed lines:
    67 missed   60.1 %  org/krmdemo/thtool/McpServer.java
    44 missed   81.5 %  org/krmdemo/thtool/ThToolClipboard.java
    34 missed   86.9 %  org/krmdemo/thtool/ThToolErrors.java
    32 missed   78.0 %  org/krmdemo/thtool/ThymeleafToolRecord.java
    17 missed   88.6 %  org/krmdemo/thtool/ThymeleafToolEval.java
```

The numbers are those of the pages, rounded down the same way (99.96 % reads 99.9). Colors (the counts, the percent
and the bar in the colors of the coverage badges) come with `--console=rich` or `verbose`, and with the default `auto`
unless `NO_COLOR` or `CI` is set or `TERM` is `dumb`; `--console=plain` gives plain ASCII text, which says the same.
No line is longer than 100 characters. Switched off, or with another number of files:

```kotlin
tasks.cuTestReport { summary = false }
tasks.cuCoverageReport { summaryFiles = 10 }      // 5 by default, 0: only the totals
```

To record your own build as above, ask Gradle for colors in the pipe (`--console=colored`: colors without the progress
area) and let [`th-tool record`](../docs/th-tool.md#recording-a-command-th-tool-record-and-th-tool-replay) draw it;
[scripts/record-summary.sh](../scripts/record-summary.sh) made the recording above:

```bash
./gradlew --console=colored test jacocoTestReport 2>&1 | th-tool record --skin macos --theme light -o build.svg --play
```

Neither task runs the tests: they show what the last run left. Both work with the configuration cache and are
up to date when nothing changed.

The title of a page, and every class and test open (by default only the failed ones):

```kotlin
tasks.cuTestReport {
    title = "Calc: the tests"
    expand = true
}
tasks.cuCoverageReport { title = "Calc: the coverage" }
```

**Demo tests and demo pages** ([the three kinds of tests](../docs/tests.md)): a test tagged `demo` is marked and counted
in the report (it needs the Open Test Reporting XML below, which has the tags). A test that publishes
`publishEntry("demo page", "gallery/index.html")` links that page once the report knows where the pages are. A run with
a page of its own is listed with its numbers and a link instead of its tests:

```kotlin
tasks.cuTestReport {
    demoBase = "../../site/"                          // http(s) or relative, seen from the report; empty: no links
    runPages.put("demoTest", "../demo/index.html")    // listed, counted, linked
}
```

**The pictures and files that the tests published** (`TestReporter.publishFile`) are not in the JUnit XML. JUnit
writes them into its Open Test Reporting XML; a test task that writes it is read from there instead:

```kotlin
dependencies { testRuntimeOnly("org.junit.platform:junit-platform-reporting") }
tasks.test {
    systemProperty("junit.platform.reporting.open.xml.enabled", "true")
    systemProperty("junit.platform.reporting.output.dir", layout.buildDirectory.dir("open-xml/test").get().asFile.path)
}
```

**In Jenkins** (or any CI that keeps the page as an artifact), publish the whole folder of a report, not only
`index.html`: the page links its stylesheet next to it (`cu-tests.css`, `cu-coverage.css`) and the pictures that the
tests published. With the [HTML Publisher](https://plugins.jenkins.io/htmlpublisher/) plugin:

```groovy
publishHTML(target: [reportDir: 'build/reports/cu-tests', reportFiles: 'index.html', reportName: 'Tests', keepAll: true])
```

The pages have no `<style>`, no `style="…"` and no script, so they keep their look under the Content-Security-Policy
that Jenkins sends by default (`default-src 'none'; img-src 'self'; style-src 'self'`). Without the stylesheet a page is
still readable. A page is not one self-contained file any more: a test report links the pictures anyway.

The pages are written by [cu-reports](../cu-reports) (`org.krmdemo.badges.report`, JDK only) inside the
Gradle JVM: no other JVM, nothing else to download.
