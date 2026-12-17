# cu-reports-maven-plugin

[core-utils](../README.md) › [Use it](../README.md#docs) › **cu-reports for Maven** · [🗺️ Site map](https://krm-demo.github.io/core-utils/)\
[the same for Gradle](../cu-reports-gradle-plugin)

The test and coverage reports of any Maven project as **single HTML pages without JavaScript**: the same pages as
[the reports of core-utils itself](https://krm-demo.github.io/core-utils/main/). A page opens from the disk, from a
CI artifact or from GitHub Pages, light or dark like the system; failures are open with their stack traces, the
coverage shows every source line by line.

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
| `cu-reports.surefireReports`, `cu-reports.failsafeReports`, `cu-reports.jacocoXml` | the directories and file above |
| `cu-reports.testsOutput`, `cu-reports.coverageOutput` | the pages above |
| `cu-reports.skip` | `false` |

The pages are written by [core-utils-badges](../core-utils-badges) (`org.krmdemo.badges.report`, JDK only) inside
the Maven JVM: nothing else to download.
