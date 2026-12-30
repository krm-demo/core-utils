# Tests: regular, demo, and demo pages

[core-utils](../README.md) › [Project](../README.md#docs) › [Build](build.md) › **Kinds of tests** · [🗺️ Site map](https://krm-demo.github.io/core-utils/)\
[cu-reports](../cu-reports/README.md) · [The reports of main](https://krm-demo.github.io/core-utils/main/)

The test report of [cu-reports](../cu-reports/README.md) tells three kinds apart, so a reader sees at once which tests
have output worth a look, and how many there are.

| Kind | What it is | How it is marked |
|---|---|---|
| **Regular test** | only its result and the coverage matter | nothing |
| **Demo test** | a unit or functional test whose output is worth a look: SVG, HTML, colored text | `@Tag("demo")` on the class or the method; it publishes the output with `TestReporter.publishFile` |
| **Demo page** | a page for readers, not a test; a test makes or checks it | that test publishes its address: `publishEntry("demo page", "gallery/index.html")` |

```java
import org.junit.jupiter.api.MediaType;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestReporter;
import java.nio.file.Files;

@Tag("demo")
class PlotExampleTest {
    @Test
    void parabola(TestReporter reporter) {
        reporter.publishFile("1-picture--parabola.svg", MediaType.create("image", "svg+xml"), file -> Files.writeString(file, svg));
        reporter.publishEntry("demo page", "gallery/index.html#five-steps");   // only when a page shows it to readers
    }
}
```

**In the report**, a demo test has a mark (an icon, a colored bar and the word "demo"), and a class says how many demo
tests it has. When a demo test is closed, its first picture shows small in its line. A line under the totals counts
them all, like `82 demo tests · 279 regular · 2 demo pages`, and the button `demo 82` shows only the demo tests.
The demo pages are listed at the top and linked from their tests. Two things get a mark when they don't fit: a demo
test that published nothing, and a test without the tag that published files (a paperclip with their number).

**Pictures and demo pages are found from the output**, whatever the tags. A test that published pictures gets a teal
edge and a picture mark with their number; a test that names a demo page gets an orange edge and a page mark that is
the link. A class shows the same marks with the number of such tests, the buttons `pictures` and `demo page` show only
those tests, and a short legend under the buttons says what each mark means. Every mark has an icon and a word or a
number, so the color is never the only sign. The paperclip now counts only the files that are not pictures.

**Where the pages are** is something only the build knows. The test knows the page, so the report is given the base
address: `--demo-base ../../` on the command line (`demoBase` in the Gradle and Maven plugins). It takes only
`http(s)` and relative addresses. Without it, a relative page stays text.

**One page for all tests** (#288): every run of a module is on its test page, the demo tests of th-tool too, with
their pictures and sources inside. The page opens as a list; a picture loads only when its test is opened. The button
`demo` (and the address `index.html#demo`) shows the demo tests with their pictures, without a click on each (in
browsers that know `::details-content`: Chrome 131, Safari 18.4, Firefox 143; older ones show the small first picture
and open a test on a click). The old address main/th-tool/demo/ leads there. A run can still have a page of its own,
listed with its numbers and a link instead of its tests (`--run-page NAME=HREF`, `runPages`): for a run so big that
it would bury the others.

## Any tag is a button

Besides `all`, `failed`, `skipped`, `demo` and `regular` (not demo, whatever other tags a test has), the page has a
button for each JUnit tag that its tests have, with its number, the most used first: a project names its own layers,
like `db`, `web` or `slow`. A test with several tags is under each of them; a tag is a small plain label in its line,
`demo` keeps its own mark. One button at a time: radio buttons and CSS, no script, so `demo` and `db` together is not a
choice (a tag expression in the build does that, below). The build can choose the buttons, their order and their words:
`--tag-buttons db=Database,slow` on the command line, `tagButtons` in the Gradle and Maven plugins
([Gradle](../cu-reports-gradle-plugin/README.md#tags-step-by-step), [Maven](../cu-reports-maven-plugin/README.md#tags-step-by-step));
at most 8, a tag with no test gets no button.

**One small annotation per kind**, so that nobody mistypes a tag: `@DbTest` instead of `@Test` and `@Tag("db")`.

```java
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Tag("db")
@Test
public @interface DbTest {
}
```

```java
class StoreTest {
    @DbTest void saves() { }
    @DbTest @Tag("slow") void migratesAll() { }
}
```

**A part of the tests**, with a JUnit tag expression:

```kotlin
// Gradle
tasks.test { useJUnitPlatform { includeTags("db & !slow") } }
```

```xml
<!-- Maven: Surefire -->
<configuration><groups>db &amp; !slow</groups></configuration>
```

or from the command line: `mvn test -Dgroups='db & !slow'`. core-utils itself needs no tags for this: its tags (`demo`,
`integration-test`, `cli-examples`, `race`) are already buttons on its pages.

**The number for a landing page**: `BadgeEndpoints` writes `demo.json` next to `tests.json` when it is given the Open
Test Reporting XML. Only that XML has the tags: a report read from the JUnit XML of Surefire or Gradle has no demo line.
