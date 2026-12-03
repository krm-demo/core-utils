# core-utils

[![build](https://github.com/krm-demo/core-utils/actions/workflows/build.yml/badge.svg)](https://github.com/krm-demo/core-utils/actions/workflows/build.yml)
[![main-pages](https://github.com/krm-demo/core-utils/actions/workflows/main-pages.yml/badge.svg)](https://github.com/krm-demo/core-utils/actions/workflows/main-pages.yml)
[![Maven Central](https://img.shields.io/maven-central/v/io.github.krm-demo/core-utils)](https://central.sonatype.com/artifact/io.github.krm-demo/core-utils)

**Docs and usage start here: the [release catalog](https://krm-demo.github.io/core-utils/)**, every release with its
JavaDoc, tests and coverage, built by th-tool from the git history and tags (JGit), with links to everything below.

[![Release catalog](https://img.shields.io/badge/release-catalog-4D7A97?logo=github&logoColor=f8981d&labelColor=4D7A97)](https://krm-demo.github.io/core-utils/)
[![JavaDoc](https://img.shields.io/badge/JavaDoc-latest_release-4D7A97?logo=github&logoColor=f8981d&labelColor=4D7A97)](https://krm-demo.github.io/core-utils/latest/core-utils/)
[![Reports of main](https://img.shields.io/badge/reports-tests_%C2%B7_coverage_%C2%B7_JavaDoc_of_main-4D7A97?logo=github&logoColor=f8981d&labelColor=4D7A97)](https://krm-demo.github.io/core-utils/main/)
[![Test site](https://img.shields.io/badge/test--site-th--tool-4D7A97?logo=github&logoColor=f8981d&labelColor=4D7A97)](https://krm-demo.github.io/core-utils/main/th-test-site/processed/)
[![Gallery](https://img.shields.io/badge/gallery-plots_%C2%B7_formulas_%C2%B7_colors-4D7A97?logo=github&logoColor=f8981d&labelColor=4D7A97)](https://krm-demo.github.io/core-utils/main/gallery/)
[![Demo tests](https://img.shields.io/badge/demo--tests-sources_%E2%86%92_pictures-4D7A97?logo=github&logoColor=f8981d&labelColor=4D7A97)](https://krm-demo.github.io/core-utils/main/th-tool/demo/)

Java utilities, badges from build results, JavaDoc that documents itself, and a template tool built on them.

| Module | Maven coordinates | Description | Latest build of `main` |
|---|---|---|---|
| [`core-utils`](core-utils) | `io.github.krm-demo:core-utils` | Java utilities: collectors and streams, files and resources, JSON with Jackson, dumps of any object as JSON or YAML in text, ANSI, HTML or SVG, build and system info | [![JUnit tests](https://img.shields.io/endpoint?url=https://krm-demo.github.io/core-utils/main/core-utils/badges/tests.json)](https://krm-demo.github.io/core-utils/main/core-utils/tests/index.html) [![JaCoCo coverage](https://img.shields.io/endpoint?url=https://krm-demo.github.io/core-utils/main/core-utils/badges/coverage.json)](https://krm-demo.github.io/core-utils/main/core-utils/coverage/index.html) |
| [`core-utils-badges`](core-utils-badges) | `io.github.krm-demo:core-utils-badges` | Badges from build results: version, Maven Central, JUnit test results and JaCoCo coverage as shields.io links, Markdown, HTML or locally drawn SVG | [![JUnit tests](https://img.shields.io/endpoint?url=https://krm-demo.github.io/core-utils/main/core-utils-badges/badges/tests.json)](https://krm-demo.github.io/core-utils/main/core-utils-badges/tests/index.html) [![JaCoCo coverage](https://img.shields.io/endpoint?url=https://krm-demo.github.io/core-utils/main/core-utils-badges/badges/coverage.json)](https://krm-demo.github.io/core-utils/main/core-utils-badges/coverage/index.html) |
| [`core-utils-javadoc`](core-utils-javadoc) | `io.github.krm-demo:core-utils-javadoc` | JavaDoc taglets: {@cu.src} links to sources on GitHub, {@cu.tested} shows test results, {@cu.img} images, {@cu.tex} LaTeX formulas, {@cu.dot} Graphviz graphs | [![JUnit tests](https://img.shields.io/endpoint?url=https://krm-demo.github.io/core-utils/main/core-utils-javadoc/badges/tests.json)](https://krm-demo.github.io/core-utils/main/core-utils-javadoc/tests/index.html) [![JaCoCo coverage](https://img.shields.io/endpoint?url=https://krm-demo.github.io/core-utils/main/core-utils-javadoc/badges/coverage.json)](https://krm-demo.github.io/core-utils/main/core-utils-javadoc/coverage/index.html) |
| [`core-utils-index`](core-utils-index) | `io.github.krm-demo:core-utils-index` | The @CU annotation and its annotation processor: an index of utility classes whose static methods th-tool templates call through the single variable 'cu' | [![JUnit tests](https://img.shields.io/endpoint?url=https://krm-demo.github.io/core-utils/main/core-utils-index/badges/tests.json)](https://krm-demo.github.io/core-utils/main/core-utils-index/tests/index.html) [![JaCoCo coverage](https://img.shields.io/endpoint?url=https://krm-demo.github.io/core-utils/main/core-utils-index/badges/coverage.json)](https://krm-demo.github.io/core-utils/main/core-utils-index/coverage/index.html) |
| [`th-tool`](th-tool) | `io.github.krm-demo:th-tool` | Command-line tool and Java API that renders Thymeleaf templates (Markdown, HTML, any text), single files or whole directories, with JSON and properties files as variables | [![JUnit tests](https://img.shields.io/endpoint?url=https://krm-demo.github.io/core-utils/main/th-tool/badges/tests.json)](https://krm-demo.github.io/core-utils/main/th-tool/tests/index.html) [![JaCoCo coverage](https://img.shields.io/endpoint?url=https://krm-demo.github.io/core-utils/main/th-tool/badges/coverage.json)](https://krm-demo.github.io/core-utils/main/th-tool/coverage/index.html) |

All five are released together with one version.

Java 21 or newer. Documentation of every release, with test results and coverage, is in the
[release catalog](https://krm-demo.github.io/core-utils/).

The latest build of `main`: **[https://krm-demo.github.io/core-utils/main/](https://krm-demo.github.io/core-utils/main/)**: per module the test results
(`<module>/tests/`, JUnit as Open Test Reporting HTML), the coverage (`<module>/coverage/`, JaCoCo)
and, for `core-utils` and `th-tool`, the JavaDoc (`<module>/apidocs/`). The badges in the table above link there.
The numbers count every test task of a module: for `th-tool` its unit tests and its integration tests
(`./gradlew :th-tool:integrationTest`, which work on this repository itself).

## Use

```kotlin
dependencies {
    implementation("io.github.krm-demo:core-utils:<version>")
}
```

This one dependency also brings Jackson (`databind`, `jsr310`) and Apache Commons (`lang3`, `text`, `io`) on the versions
core-utils is tested with: no need to declare them or their versions.

```java
import org.krmdemo.core.dump.Dump;
import org.krmdemo.core.dump.Theme;

Dump.json(order).text();                                    // pretty JSON, types kept
Dump.yaml(order).print(System.out);                         // colored in a terminal, plain in a file
Dump.yaml(order).html();                                    // <pre> with colored, escaped spans
Dump.json(order).theme(Theme.DARK).terminal("$ cat order.json").save(Path.of("order.svg"));
```

Without a project, through [JBang](https://www.jbang.dev/):

```bash
jbang sysinfo@krm-demo/core-utils                     # this JVM and host as colored YAML
jbang dump@krm-demo/core-utils data.json --yaml       # any JSON file as YAML
jbang th-tool@krm-demo/core-utils eval "1 + 2"        # th-tool from Maven Central
jbang th-tool:21.30.2@krm-demo/core-utils --help      # a fixed version
```

In a GitHub workflow, with the action in this repository:

```yaml
- uses: krm-demo/core-utils/.github/actions/th-tool@main
  with:
    args: process docs/README.md.th --output README.md
```

## Packages of core-utils

| Package | Contents |
|---|---|
| `org.krmdemo.core.collect` | `MoreCollectors` (sorted and linked maps and sets, reversed lists), `MoreStreams`, `Counting`, `MergeFunction` |
| `org.krmdemo.core.text` | `MoreStrings` |
| `org.krmdemo.core.io` | `MoreFiles`, `Resources` (classpath), `MoreProperties` |
| `org.krmdemo.core.json` | `Json`: reading JSON with Jackson from strings, files and resources |
| `org.krmdemo.core.dump` | `Dump`, `Theme`, `Token`: any object as JSON or YAML in text, ANSI, HTML or SVG |
| `org.krmdemo.core.time` | `DateTimeParts` and friends: a date-time as three parts (year-month, day and weekday, hours:minutes) for chronological lists |
| `org.krmdemo.core.buildinfo`, `org.krmdemo.core.sysinfo` | build information of a jar, the running JVM and host |

## One variable for every utility: `cu`

In a th-tool template, `cu` is the only reserved name. It has every public static method of every registered
utility class, the environment, the system properties and the runtime, so templates need no Java code and no
class names:

```html
<p>[(${ cu.splitWordsList('a b c') })]</p>                 <!-- core-utils, flat on cu -->
<p>[(${ cu.MoreStrings.splitWordsList('a b') })]</p>       <!-- the same, through its namespace -->
<p>[(${ cu.slug(page.title) })]</p>                        <!-- your own @CU class -->
<p>[(${ cu.capitalize('hello') })]</p>                     <!-- Apache Commons: the namespace is optional -->
<p>[(${ cu.WordUtils.capitalize('a b') })]</p>             <!-- ...and picks the class when two have the name -->
<p>[(${ cu.Math.max(a, b) })] [(${ cu.Arrays.asList('x', 'y') })]</p>   <!-- the JDK, by its usual names -->
<p>[(${ cu.env.GITHUB_SHA })] [(${ cu.env('BUILD_ID', 'local') })] [(${ cu.sys['java.version'] })]</p>
<p>[(${ cu.rt.javaVersion })] on [(${ cu.rt.hostName })], CI: [(${ cu.rt.ci })], at [(${ cu.now })]</p>
```

A gallery of what that gives, rendered by th-tool from one JSON file into Markdown, HTML and SVG:
[examples/th-tool/gallery/rendered](examples/th-tool/gallery/rendered): matplotlib-like plots of a parabola, sinc, log-normal
densities and sigmoids (`cu.plotOf(...)`), Euler's identity with each constant in its own color, and multi-color YAML.

`th-tool eval cu.help` lists everything with signatures, `th-tool eval "cu.which('capitalize')"` shows where a
name resolves. `cu.name(...)` finds a method in any registered class: your own and core-utils first, then the JDK
and Apache Commons; overloads are chosen by the arguments, like in Java.

A mistake in a template is reported like a compiler does: file, line, column, the line itself with a caret under
the wrong name, and what to write instead. `process-dir` reports every broken template, not only the first.
`--debug` (or `TH_TOOL_DEBUG=1`) adds the chain of causes and the stack trace.

```
error: site/index.html:12:9: cu has no 'splitWordList' - did you mean cu.splitWordsList(...)?
   12 |   <p>[(${cu.splitWordList(page.title)})]</p>
      |            ^^^^^^^^^^^^^
  (--debug or TH_TOOL_DEBUG=1 for details)
```

Other typos are caught the same way: an unknown variable (`pgae.title` → did you mean `page`?), a null in the
middle of a path, a missing property or method of any object, wrong arguments (the existing signatures are
listed), an exception inside a utility, an unbalanced bracket or quote.

Your own utilities: annotate the class and add the annotation processor, and the class is found on the class path
with no configuration:

```java
@CU                                     // cu.slug(...), and cu.TextUtils.slug(...)
public final class TextUtils {
    public static String slug(String title) { ... }
}

@CU(include = { com.google.common.base.Strings.class })   // external classes, on any class or package-info
package com.acme.site;
```

```kotlin
compileOnly("io.github.krm-demo:core-utils-index:<version>")
annotationProcessor("io.github.krm-demo:core-utils-index:<version>")
```

A class you cannot annotate: `th-tool --cu com.acme.TextUtils ...` (flat), `--cu text=com.acme.TextUtils`
(namespace only), or one line `com.acme.TextUtils text nested` in `META-INF/cu/utilities` of your jar.
JDK and Apache Commons classes are listed in th-tool's own index under their usual names
(`Math`, `String`, `Objects`, `Arrays`, `Collections`, `List`, `Map`, `UUID`, `java.time`, `StringUtils`, `WordUtils`, ...).
Since Thymeleaf 3.1, a template cannot call static methods of these classes directly
(`@java.util.Arrays@asList(...)` is "forbidden"), so `cu` is the easy way to reach them. The list is curated:
nothing that starts processes, exits the JVM or uses reflection.

## Badges

`core-utils-badges` makes badges from the results of a build, as [shields.io](https://shields.io) links,
Markdown, HTML, or SVG drawn locally (no network):

```java
Badges.coverage(Coverage.fromJacocoXml(Path.of("build/reports/jacoco/test/jacocoTestReport.xml"))).svg();
Badges.tests(TestSummary.fromJunitXml(Path.of("build/test-results/test"))).markdown();
Badges.mavenCentral("io.github.krm-demo", "core-utils", "21.30.2").html();
```

In th-tool templates: `[(${badges.coverage('build/reports/jacoco/test/jacocoTestReport.xml').svg()})]`.

## Self-documenting JavaDoc

`core-utils-javadoc` adds inline tags to JavaDoc, so the API documentation needs no separate site:

```java
/**
 * Balances the tree after an insert. {@cu.src}  {@cu.tested}
 * Runs in {@cu.tex O(\log n)}; a left rotation looks like this:
 * {@cu.dot digraph { rankdir=LR; x -> y; x -> a; y -> b; y -> c }}
 * {@cu.img docs/images/rotation.svg the same as a picture}
 */
```

- `{@cu.src}` links to the source on GitHub, at the line, at the tag of the release;
- `{@cu.tested}` shows ✅ or ❌ with the counts from the tests of the same build and links to the test report;
- `{@cu.img path}` puts an image into the page (SVG inline, other images as data URIs);
- `{@cu.tex …}` / `{@cu.tex.block …}` are LaTeX formulas (KaTeX), `{@cu.dot …}` is a Graphviz graph (Viz.js).

See the package documentation of `org.krmdemo.javadoc` for the Gradle setup.

## Build

```bash
./gradlew build          # compile, unit and integration tests, JavaDoc, coverage
./gradlew docs           # <module>/build/docs-site: JavaDoc + test-report/ + coverage/
./gradlew pages          # <module>/build/pages: tests/ + coverage/ + badges/*.json (+ apidocs/), as on GitHub Pages under main/
./gradlew :th-tool:run --args="eval 1 + 2"
./gradlew publishToMavenLocal && .github/jbang-it.sh 21.30-SNAPSHOT   # JBang end-to-end tests
```

Versions of libraries, plugins, Gradle and GitHub actions are kept up to date by Dependabot: it proposes updates
every day, and a pull request whose build is green is merged automatically
([`dependabot-merge.yml`](.github/workflows/dependabot-merge.yml)); a failing one stays open.

## Dependencies

Every version is in [`gradle/libs.versions.toml`](gradle/libs.versions.toml), with the reason it is used.

| Module | Depends on | Why |
|---|---|---|
| `core-utils` | Jackson (`databind`, `jsr310`) | turning objects into trees for `Dump`, reading JSON (`Json`), `java.time` values |
| | Apache Commons (`lang3`, `text`, `io`) | core helpers |
| `core-utils-badges` | - | JDK only |
| `core-utils-javadoc` | - | JDK only: the taglets run inside the `javadoc` tool |
| `core-utils-index` | - | JDK only: the annotation processor runs inside `javac` |
| `th-tool` | `core-utils`, `core-utils-badges`, `core-utils-index` | the helpers available in templates (`cu`, `badges`) |
| | [picocli](https://picocli.info) | the command line: `eval`, `process`, `process-dir`, help |
| | [Thymeleaf](https://www.thymeleaf.org) | the template engine |
| | [JGit](https://www.eclipse.org/jgit/) | git history and tags for the release catalog, without the `git` command |
| | Jackson (`dataformat-xml`), [Open Test Reporting](https://github.com/ota4j-team/open-test-reporting) | reading JaCoCo and JUnit reports for badges and test-report pages |
| | Apache Commons (`lang3`, `text`) | core helpers |
| | SLF4J + Logback | logging into `build/logs` (the console is for results only) |
| | Lombok | compile time only |
| tests | JUnit 6, AssertJ, Mockito | |

## Versions and releases

`21.30.4` = minimal Java version `.` public line `.` build in that line.

| Step | Workflow | Result |
|---|---|---|
| every push to `main` | [`build`](.github/workflows/build.yml) | tests, JavaDoc, JBang end-to-end tests |
| every push to `main` | [`main-pages`](.github/workflows/main-pages.yml) | the reports and badges of the latest build on GitHub Pages under `main/` |
| **internal release** (staging) | [`release-internal`](.github/workflows/release-internal.yml), run by hand | the next `21.30.N`: one signed build in GitHub Packages, a GitHub pre-release with the Maven Central bundle, docs on GitHub Pages |
| **public release** (production) | [`release-public`](.github/workflows/release-public.yml), run by hand | the chosen internal release, byte for byte, on Maven Central; `main` moves to the next line `21.31` |

Nothing is built twice: what reaches Maven Central is exactly what was tested as an internal release.

Settings for releases: secrets `GPG_SIGNING_KEY` (base64 of the exported secret key), `GPG_PASSPHRASE`,
`MAVEN_CENTRAL_USERNAME` and `MAVEN_CENTRAL_PASSWORD` (a user token of central.sonatype.com), the variable
`GPG_KEY_ID`, and the environment `maven-central` (add a required reviewer to approve every public release).

## License

[MIT](LICENSE) © 2025-2026 krm-demo
