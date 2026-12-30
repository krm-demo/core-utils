# cu-reports

[core-utils](../README.md) › [Structure](../docs/structure.md) › **cu-reports** · [🗺️ Site map](https://krm-demo.github.io/core-utils/)

The test and coverage reports of a build as **HTML pages without JavaScript**, and badges of its numbers. A small
library of its own, **JDK only**: the build plugins run it inside Gradle and Maven, where a library with dependencies
would be in the way. `io.github.krm-demo:cu-reports`, until 21.57 called `core-utils-badges` (below).

## The reports (`org.krmdemo.badges.report`)

- **Tests**: `TestRun` reads a run of JUnit from its [Open Test Reporting](https://github.com/ota4j-team/open-test-reporting)
  XML (with the pictures, text and values the tests published) or from the ordinary JUnit XML of Surefire and Gradle
  (`TEST-*.xml`). `TestReportPage` writes the page: each class a section that opens, failures open with their stack
  traces, buttons for all, failed and skipped tests. Demo tests (`@Tag("demo")`) stand out and are counted, and the demo
  pages that tests name are linked: [the three kinds of tests](../docs/tests.md). Whatever the tags, a test that
  published pictures and a test that names a demo page get marks of their own, with a button each; the layout is
  checked in headless Chrome at the same six widths as the coverage report (`TestReportPageLayoutTest`).
- **Coverage**: `CoverageReport` reads the XML report of JaCoCo down to its lines, with the counters of every class;
  `CoverageReportPage` writes a tree that opens and closes on the left (folders tinted, files and classes white,
  methods lighter, each row with
  a bar and the percent of instructions and branches, missed lines and missed methods) and the source of the file in the
  address on the right (`#f-org/sample/Calc.java`, a line `#f-org/sample/Calc.java-L5`): its lines colored, the missed
  branches at their end, each missed block linked to the next, a strip that shows where they are. Before the first
  click, the totals and the ten files with the most missed lines. The page takes the whole width of the window. From
  900 pixels the two panels are side by side: the tree as wide as its widest package or file (at most half the window;
  a longer name is cut with "…" and whole on hover, the border can be dragged), the source gets the rest; there the
  page is one window high and never scrolls, so no link moves the header: only the panes scroll, and in an open source
  only its code, below its title. A package (its name in the tree or above a source) shows its numbers, sub-packages
  and files on the right and marks its row. The right pane has its own compact header (a tinted bar with the kind, the
  name and one line of numbers), unlike the five boxes of the page; in the tree the numbers show what is part of what:
  a package's bold with a thick bar, a file's plain, a class's and a method's smaller and lighter, set in from the edge.
  Below 900 pixels an open source covers the screen. A percent is rounded down, so 99.96 % never reads as 100. Its
  layout is checked in headless Chrome at 360, 412, 900, 1280, 1920 and 2560 pixels (`CoverageReportPageTest`), with
  the line-up of the krm-demo.org header with the report and, at 1920 and 2560, clicks on a file of the ten, a missed
  method, a mark of the strip, the package, a file of the package and a file in the tree: the header stays and the
  target is visible.

A page links its stylesheet, a file next to it (`cu-tests.css`, `cu-coverage.css`): no `<style>`, no `style="…"`, no
script, so it keeps its look behind the Content-Security-Policy of Jenkins. Publish the whole folder, not only
`index.html`. One look, light. The pages of core-utils itself: [the build of main](https://krm-demo.github.io/core-utils/main/).

## The badges (`org.krmdemo.badges`)

`Badges` makes the badges of a project as shields.io links, Markdown, HTML or locally drawn SVG: the version, Maven
Central, the tests (`TestSummary`, counted by `TestRun`), the coverage (`Coverage`, read by `CoverageReport`), the
license. `BadgeEndpoints` writes `tests.json` and `coverage.json`, [shields.io endpoints](https://shields.io/badges/endpoint-badge)
that a README shows with the numbers of the latest build, and, given the Open Test Reporting XML, `demo.json` with the
number of demo tests. The template variable `badges` of [th-tool](../th-tool) uses
this library.

## The command line

```bash
java -cp cu-reports.jar org.krmdemo.badges.report.Reports tests  OUT.html TITLE [--expand] NAME=open-test-report.xml ...
java -cp cu-reports.jar org.krmdemo.badges.report.Reports tests  OUT.html TITLE NAME=target/surefire-reports ...
java -cp cu-reports.jar org.krmdemo.badges.report.Reports coverage OUT.html TITLE jacoco.xml SOURCE_DIR ...
java -cp cu-reports.jar org.krmdemo.badges.BadgeEndpoints OUT_DIR JUNIT_XML_DIR JACOCO_XML [OPEN_TEST_XML ...]
```

Options of `tests`:

- `--expand`: every class and test open, not only the failed ones;
- `--demo-base HREF`: where the demo pages are, seen from the report (`http(s)` or relative): the entry `demo page` of a
  test becomes a link under it; without it a relative page stays text;
- `--run-page NAME=HREF`: the run NAME has a page of its own; it is listed with its numbers, counted in the totals and
  linked, and its tests are not repeated (may be given more than once); for a run so big that it would bury the others;
- `--tag-buttons TAG[=WORDS],...`: which JUnit tags get a button, in this order, with these words (`db=Database,slow`);
  without it, a button for each tag the tests have, the most used first, at most 8; `demo=...` and `regular=...` change
  the words of those buttons. The tags are only in the Open Test Reporting XML
  ([any tag is a button](../docs/tests.md#any-tag-is-a-button)).

`--summary`, for `tests` and `coverage`: the numbers of the page on the console as well (`ConsoleSummary`, which the
Gradle and Maven plugins print too), in colors on a terminal, as plain text otherwise or with `NO_COLOR` or `CI` set.

`BadgeEndpoints` writes `demo.json` only when it gets Open Test Reporting XML files or directories (searched for
`open-test-report*.xml`): the JUnit XML has no tags.

## In a build

Without code: the plugins [cu-reports for Gradle](../cu-reports-gradle-plugin) (`io.github.krm-demo.cu-reports`) and
[cu-reports for Maven](../cu-reports-maven-plugin) (`cu-reports:tests`, `cu-reports:coverage`).

## The old name `core-utils-badges`

The library was `io.github.krm-demo:core-utils-badges` up to 21.57. From 21.58 on, every version of
`core-utils-badges` is a jar without classes whose POM depends on `cu-reports` of the same version: a build that still
names the old artifact gets the new one, with the same classes. Change the coordinates when it suits you:

```xml
<dependency>
  <groupId>io.github.krm-demo</groupId>
  <artifactId>cu-reports</artifactId>   <!-- was core-utils-badges -->
  <version><!-- 21.58.x or later --></version>
</dependency>
```

The Java package stays `org.krmdemo.badges`, and so does the automatic module name `org.krmdemo.coreutilsbadges`:
existing code needs no change. It is not a Maven `<relocation>`, which Maven and Gradle would follow too, because
exec-maven-plugin with an `<executableDependency>` on the old name finds nothing after a relocation.
