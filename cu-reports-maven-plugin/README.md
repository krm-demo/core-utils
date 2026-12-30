# cu-reports-maven-plugin

[core-utils](../README.md) › [Use it](../README.md#docs) › **cu-reports for Maven** · [🗺️ Site map](https://krm-demo.github.io/core-utils/)\
[the same for Gradle](../cu-reports-gradle-plugin)

The test and coverage reports of any Maven project as **HTML pages without JavaScript**: the same pages as
[the reports of core-utils itself](https://krm-demo.github.io/core-utils/main/). A page opens from the disk, from a
CI artifact (Jenkins too) or from GitHub Pages, one look, light; failures are open with their stack traces, the
coverage is a tree of folders, files, classes and methods beside the source, line by line.

![a real Maven build of a small project with the plugin: the tests, the coverage and their summary at the end](../examples/th-tool/record/summary-maven-play.svg)

A real build of [a small project](../examples/cu-reports/sample), recorded by `th-tool record`; it stops on its last
screen ([the last screen alone](../examples/th-tool/record/summary-maven.svg)).

| [![the test page of th-tool: the totals, the buttons all, failed, skipped, demo, regular and one per JUnit tag, the runs](../examples/cu-reports/pages/test-page.png)](https://krm-demo.github.io/core-utils/main/th-tool/tests/index.html) | [![the coverage page of th-tool: five totals, the tree of packages and the files with the most missed lines](../examples/cu-reports/pages/coverage-page.png)](https://krm-demo.github.io/core-utils/main/th-tool/coverage/index.html) |
|---|---|
| the test page ([open it](https://krm-demo.github.io/core-utils/main/th-tool/tests/index.html)) | the coverage page ([open it](https://krm-demo.github.io/core-utils/main/th-tool/coverage/index.html)) |

**The short way**: the plugin below, then `mvn verify`. Everything after it is optional.

```xml
<plugin>
  <groupId>io.github.krm-demo</groupId>
  <artifactId>cu-reports-maven-plugin</artifactId>
  <version><!-- the first release with it: 21.49 --></version>
  <executions>
    <execution>
      <goals>
        <goal>tests</goal>
        <goal>coverage</goal>   <!-- with jacoco-maven-plugin: prepare-agent and report -->
      </goals>
    </execution>
  </executions>
</plugin>
```

Nothing else to configure. The plugin reads the XML that the build writes anyway:

| Goal | Reads | Writes |
|---|---|---|
| `cu-reports:tests` | the JUnit XML of Surefire (`target/surefire-reports`) and of Failsafe (`target/failsafe-reports`) | `target/reports/cu-tests/index.html` |
| `cu-reports:coverage` | the XML report of JaCoCo (`target/site/jacoco/jacoco.xml`) and the sources of the module | `target/reports/cu-coverage/index.html` |

```bash
mvn verify                       # ... The test report: file:///.../target/reports/cu-tests/index.html
```

Both run in `verify`; without results (no tests ran, no JaCoCo) they do nothing. **When tests fail**, Maven stops
before `verify`, so the report is not written; either run the goal alone afterwards, it shows what the tests left:

```bash
mvn verify                       # tests fail, the build stops
mvn cu-reports:tests             # the page of what failed
```

or let the build go on with `mvn verify -Dmaven.test.failure.ignore=true`.

| Parameter (`-D` property) | Default |
|---|---|
| `cu-reports.testsTitle`, `cu-reports.coverageTitle` | `<artifactId> tests`, `<artifactId> coverage` |
| `cu-reports.expand` | `false`: only failed classes and tests are open |
| `cu-reports.demoBase` | empty: where the demo pages are, seen from the report (`http(s)` or relative); the entry `demo page` of a test becomes a link under it |
| `cu-reports.tagButtons` | empty: a button for each JUnit tag the tests have; `db=Database,slow` (or `<tagButtons><tagButton>db=Database</tagButton>…`): these, in this order, with these words ([tags](#tags-step-by-step)) |
| `runPages` (no property) | none: runs with a page of their own, `<runPages><it>../it/index.html</it></runPages>`, listed with their numbers and a link instead of their tests (for a run so big that it would bury the others) |
| `cu-reports.surefireReports`, `cu-reports.failsafeReports`, `cu-reports.jacocoXml` | the directories and file above |
| `cu-reports.openTestReports` | `target/open-test-report`: JUnit's Open Test Reporting XML, below |
| `cu-reports.testsOutput`, `cu-reports.coverageOutput` | the pages above |
| `cu-reports.summary` | `true`: the numbers on the console, below |
| `cu-reports.summaryFiles` | `5`: the files with the most missed lines under the coverage; `0`: only the totals |
| `cu-reports.skip` | `false` |

**On the console**, above the link to each page, the numbers of the page: the tests, with every failed one named,
and the coverage of lines with a bar and the files that miss the most lines (th-tool itself; Maven puts `[INFO]` in
front of each line):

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

The numbers are those of the pages, rounded down the same way (99.96 % reads 99.9). With `--batch-mode` (`-B`), with
`NO_COLOR` or `CI` set, or without a terminal it is plain ASCII text, which says the same as the colors;
`-Dstyle.color=always` or `never` decides it as for the rest of Maven. No line is longer than 100 characters.

To record your own build as above, ask Maven for colors in the pipe and let
[`th-tool record`](../docs/th-tool.md#recording-a-command-th-tool-record-and-th-tool-replay) draw it;
[scripts/record-summary.sh](../scripts/record-summary.sh) made the recording above:

```bash
mvn -Dstyle.color=always verify | th-tool record --skin macos --theme light -o build.svg --play
```

## Tags, step by step

Every JUnit tag of the tests is a button on the test page, with its number (`all`, `failed`, `skipped`, `demo` and
`regular` are always there): a project names its own layers and finds them in one click. The tags, and the pictures
and files that the tests published (`TestReporter.publishFile`), are only in JUnit's Open Test Reporting XML, not in
the JUnit XML of Surefire.

1. Let Surefire (and Failsafe, with another folder) write that XML into `target/open-test-report/<run>`;
   `cu-reports:tests` reads it instead of the JUnit XML, one run per folder:

   ```xml
   <plugin>
     <artifactId>maven-surefire-plugin</artifactId>
     <configuration>
       <properties>
         <configurationParameters>
           junit.platform.reporting.open.xml.enabled = true
           junit.platform.reporting.output.dir = ${project.build.directory}/open-test-report/test
         </configurationParameters>
       </properties>
     </configuration>
     <dependencies>   <!-- writes that XML -->
       <dependency>
         <groupId>org.junit.platform</groupId>
         <artifactId>junit-platform-reporting</artifactId>
         <version><!-- that of your JUnit --></version>
       </dependency>
     </dependencies>
   </plugin>
   ```

2. A tag per kind of test, best as a small annotation, so that nobody mistypes it:

   ```java
   @Target(ElementType.METHOD)
   @Retention(RetentionPolicy.RUNTIME)
   @Tag("db")
   @Test
   public @interface DbTest {
   }
   ```

3. The tests use it, with more tags where they help:

   ```java
   class StoreTest {
       @DbTest void saves() { }
       @DbTest @Tag("slow") void migratesAll() { }
       @Test @Tag("demo") void drawsTheSchema(TestReporter reporter) { /* publishFile: a picture */ }
   }
   ```

4. `mvn verify`: the page has the buttons `demo 1`, `regular 2`, `db 2` and `slow 1`, the picture of the demo test
   inside it (loaded when the test is opened; the button `demo` or `index.html#demo` shows them all).
5. Optional: which buttons, in which order, with which words (a tag with no test gets none, at most 8):

   ```xml
   <configuration>
     <tagButtons>
       <tagButton>db=Database</tagButton>
       <tagButton>slow</tagButton>
     </tagButtons>
   </configuration>
   ```

6. A part of the tests: `<groups>db &amp; !slow</groups>` in Surefire, or `mvn verify -Dgroups='db & !slow'`. More in
   [the kinds of tests](../docs/tests.md#any-tag-is-a-button).

One button at a time (no script, so no combining). `cu-reports.openTestReports` may also name one
`open-test-report.xml`.

**In Jenkins** (or any CI that keeps the page as an artifact), publish the whole folder of a report, not only
`index.html`: the page links its stylesheet next to it (`cu-tests.css`, `cu-coverage.css`) and the pictures that the
tests published. With the [HTML Publisher](https://plugins.jenkins.io/htmlpublisher/) plugin:

```groovy
publishHTML(target: [reportDir: 'target/reports/cu-tests', reportFiles: 'index.html', reportName: 'Tests', keepAll: true])
```

The pages have no `<style>`, no `style="…"` and no script, so they keep their look under the Content-Security-Policy
that Jenkins sends by default (`default-src 'none'; img-src 'self'; style-src 'self'`). Without the stylesheet a page is
still readable. A page is not one self-contained file any more: a test report links the pictures anyway.

The pages are written by [cu-reports](../cu-reports) (`org.krmdemo.badges.report`, JDK only) inside
the Maven JVM: nothing else to download.
