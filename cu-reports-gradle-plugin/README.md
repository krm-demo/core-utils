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

| [![the test page of th-tool: the totals, the buttons all, failed, skipped, demo, regular and one per JUnit tag, the runs](../examples/cu-reports/pages/test-page.png)](https://krm-demo.github.io/core-utils/main/th-tool/tests/index.html) | [![the coverage page of th-tool: five totals, the tree of packages and the files with the most missed lines](../examples/cu-reports/pages/coverage-page.png)](https://krm-demo.github.io/core-utils/main/th-tool/coverage/index.html) |
|---|---|
| the test page ([open it](https://krm-demo.github.io/core-utils/main/th-tool/tests/index.html)) | the coverage page ([open it](https://krm-demo.github.io/core-utils/main/th-tool/coverage/index.html)) |

**The short way**: the plugin, then `./gradlew test jacocoTestReport`. Everything below is optional.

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

## Tags, step by step

Every JUnit tag of the tests is a button on the test page, with its number (`all`, `failed`, `skipped`, `demo` and
`regular` are always there): a project names its own layers and finds them in one click, also the tests that
published pictures. Nothing to configure: **the plugin switches on JUnit's Open Test Reporting XML**, the only XML
that has the tags and the files the tests published (`TestReporter.publishFile`), and adds
`junit-platform-reporting` to the test runtime when the build declares the JUnit BOM or a JUnit Jupiter version.

1. A tag per kind of test, best as a small annotation, so that nobody mistypes it:

   ```java
   @Target(ElementType.METHOD)
   @Retention(RetentionPolicy.RUNTIME)
   @Tag("db")
   @Test
   public @interface DbTest {
   }
   ```

2. The tests use it, with more tags where they help:

   ```java
   class StoreTest {
       @DbTest void saves() { }
       @DbTest @Tag("slow") void migratesAll() { }
       @Test @Tag("demo") void drawsTheSchema(TestReporter reporter) { /* publishFile: a picture */ }
   }
   ```

3. `./gradlew test`: the page has the buttons `demo 1`, `regular 2`, `db 2` and `slow 1`, the picture of the demo
   test inside it (loaded when the test is opened; the button `demo` or `index.html#demo` shows them all).
4. Optional: which buttons, in which order, with which words (a tag with no test gets none, at most 8):

   ```kotlin
   tasks.cuTestReport {
       tagButtons = listOf("db=Database", "slow")   // without it: a button for each tag the tests have
   }
   ```

5. A part of the tests in a run: `tasks.test { useJUnitPlatform { includeTags("db & !slow") } }`. More in
   [the kinds of tests](../docs/tests.md#any-tag-is-a-button).

One button at a time (no script, so no combining). The plugin leaves alone a test task that already sets
`junit.platform.reporting.open.xml.enabled`; `-Pcu-reports.openTestReporting=false` (or in `gradle.properties`) keeps
it off, and the page reads the JUnit XML as before: no tags, no pictures.

<details>
<summary>Demo pages, runs with a page of their own, where the XML goes</summary>

A test that publishes `publishEntry("demo page", "gallery/index.html")` links that page once the report knows where
the pages are ([the three kinds of tests](../docs/tests.md)). Every run is on the one page; a run so big that it
would bury the others can be listed with its numbers and a link instead of its tests:

```kotlin
tasks.cuTestReport {
    demoBase = "../../site/"                       // http(s) or relative, seen from the report; empty: no links
    runPages.put("stress", "../stress/index.html")  // listed, counted, linked
}
```

The Open Test Reporting XML of a task goes to `build/test-results/open-xml/<task>`; a task that sets
`junit.platform.reporting.output.dir` itself is read from there. A build that declares neither the JUnit BOM nor a
Jupiter version adds `testRuntimeOnly("org.junit.platform:junit-platform-reporting:<version of the platform>")` itself.

</details>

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
