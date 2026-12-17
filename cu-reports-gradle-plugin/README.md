# cu-reports-gradle-plugin

[core-utils](../README.md) › [Use it](../README.md#docs) › **cu-reports for Gradle** · [🗺️ Site map](https://krm-demo.github.io/core-utils/)\
[the same for Maven](../cu-reports-maven-plugin)

The test and coverage reports of any Gradle project as **single HTML pages without JavaScript**: the same pages as
[the reports of core-utils itself](https://krm-demo.github.io/core-utils/main/). A page opens from the disk, from a
CI artifact or from GitHub Pages, light or dark like the system; failures are open with their stack traces, the
coverage shows every source line by line.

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

The pages are written by [core-utils-badges](../core-utils-badges) (`org.krmdemo.badges.report`, JDK only) inside the
Gradle JVM: no other JVM, nothing else to download. Besides the JUnit XML, a run may be an Open Test Reporting XML
file of JUnit, which adds what the tests published (pictures, text, values).
