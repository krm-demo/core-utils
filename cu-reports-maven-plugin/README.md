# cu-reports-maven-plugin

[core-utils](../README.md) › [Use it](../README.md#docs) › **cu-reports for Maven** · [🗺️ Site map](https://krm-demo.github.io/core-utils/)\
[the same for Gradle](../cu-reports-gradle-plugin)

The test and coverage reports of any Maven project as **HTML pages without JavaScript**: the same pages as
[the reports of core-utils itself](https://krm-demo.github.io/core-utils/main/). A page opens from the disk, from a
CI artifact (Jenkins too) or from GitHub Pages, one look, light; failures are open with their stack traces, the
coverage is a tree of folders, files, classes and methods beside the source, line by line.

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
| `runPages` (no property) | none: runs with a page of their own, `<runPages><it>../it/index.html</it></runPages>`, listed with their numbers and a link instead of their tests |
| `cu-reports.surefireReports`, `cu-reports.failsafeReports`, `cu-reports.jacocoXml` | the directories and file above |
| `cu-reports.openTestReports` | `target/open-test-report`: JUnit's Open Test Reporting XML, below |
| `cu-reports.testsOutput`, `cu-reports.coverageOutput` | the pages above |
| `cu-reports.skip` | `false` |

**The pictures and files that the tests published** (`TestReporter.publishFile`) are not in the JUnit XML of
Surefire. JUnit writes them into its Open Test Reporting XML; let Surefire (and Failsafe, with another folder) write it
into `target/open-test-report/<run>`, and `cu-reports:tests` reads that instead of the JUnit XML, one run per folder:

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

`cu-reports.openTestReports` may also name one `open-test-report.xml`. That XML also has the tags: a test tagged `demo`
is marked and counted ([the three kinds of tests](../docs/tests.md)), which the JUnit XML of Surefire cannot tell.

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
