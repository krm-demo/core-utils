# core-utils: structure, build and releases

[core-utils](../README.md) › [Project](../README.md#docs) › **Structure** · [🗺️ Site map](https://krm-demo.github.io/core-utils/)\
[Build](build.md) · [Release catalog](https://krm-demo.github.io/core-utils/releases/) · [Templates and `cu` in detail](th-tool.md)

## Modules

One repository, seven published modules, released together with one version. Java 21 or newer.

| Module | Maven coordinates | Description | Latest build of `main` |
|---|---|---|---|
| [`core-utils`](../core-utils) | `io.github.krm-demo:core-utils` | Java utilities: collectors and streams, files and resources, JSON with Jackson, dumps of any object as JSON or YAML in text, ANSI, HTML or SVG, build and system info | [![JUnit tests](https://img.shields.io/endpoint?url=https://krm-demo.github.io/core-utils/main/core-utils/badges/tests.json)](https://krm-demo.github.io/core-utils/main/core-utils/tests/index.html) [![JaCoCo coverage](https://img.shields.io/endpoint?url=https://krm-demo.github.io/core-utils/main/core-utils/badges/coverage.json)](https://krm-demo.github.io/core-utils/main/core-utils/coverage/index.html) |
| [`cu-reports`](../cu-reports) | `io.github.krm-demo:cu-reports` (until 21.57 `core-utils-badges`, which now only depends on it) | The test and coverage reports as HTML pages without JavaScript, from the XML of JUnit and JaCoCo; badges from build results: version, Maven Central, tests and coverage as shields.io links, Markdown, HTML or locally drawn SVG | [![JUnit tests](https://img.shields.io/endpoint?url=https://krm-demo.github.io/core-utils/main/cu-reports/badges/tests.json)](https://krm-demo.github.io/core-utils/main/cu-reports/tests/index.html) [![JaCoCo coverage](https://img.shields.io/endpoint?url=https://krm-demo.github.io/core-utils/main/cu-reports/badges/coverage.json)](https://krm-demo.github.io/core-utils/main/cu-reports/coverage/index.html) |
| [`core-utils-javadoc`](../core-utils-javadoc) | `io.github.krm-demo:core-utils-javadoc` | JavaDoc taglets: {@cu.src} links to sources on GitHub, {@cu.tested} shows test results, {@cu.img} images, {@cu.latex} LaTeX formulas, {@cu.dot} Graphviz graphs | [![JUnit tests](https://img.shields.io/endpoint?url=https://krm-demo.github.io/core-utils/main/core-utils-javadoc/badges/tests.json)](https://krm-demo.github.io/core-utils/main/core-utils-javadoc/tests/index.html) [![JaCoCo coverage](https://img.shields.io/endpoint?url=https://krm-demo.github.io/core-utils/main/core-utils-javadoc/badges/coverage.json)](https://krm-demo.github.io/core-utils/main/core-utils-javadoc/coverage/index.html) |
| [`core-utils-index`](../core-utils-index) | `io.github.krm-demo:core-utils-index` | The @CU annotation and its annotation processor: an index of utility classes whose static methods th-tool templates call through the single variable 'cu' | [![JUnit tests](https://img.shields.io/endpoint?url=https://krm-demo.github.io/core-utils/main/core-utils-index/badges/tests.json)](https://krm-demo.github.io/core-utils/main/core-utils-index/tests/index.html) [![JaCoCo coverage](https://img.shields.io/endpoint?url=https://krm-demo.github.io/core-utils/main/core-utils-index/badges/coverage.json)](https://krm-demo.github.io/core-utils/main/core-utils-index/coverage/index.html) |
| [`th-tool`](../th-tool) | `io.github.krm-demo:th-tool` | Command-line tool and Java API that renders Thymeleaf templates (Markdown, HTML, any text), single files or whole directories, with JSON and properties files as variables | [![JUnit tests](https://img.shields.io/endpoint?url=https://krm-demo.github.io/core-utils/main/th-tool/badges/tests.json)](https://krm-demo.github.io/core-utils/main/th-tool/tests/index.html) [![JaCoCo coverage](https://img.shields.io/endpoint?url=https://krm-demo.github.io/core-utils/main/th-tool/badges/coverage.json)](https://krm-demo.github.io/core-utils/main/th-tool/coverage/index.html) |
| [`db-tool`](../db-tool) | `io.github.krm-demo:db-tool` (since 21.102; `jbang db-tool@krm-demo/core-utils`) | Command-line tool, a sibling of `th-tool`, that runs SQL on any JDBC database (H2 and PostgreSQL included, others with `--driver-jar`) and shows the result in the console, as HTML and as SVG; read-only unless `--write` | [![JUnit tests](https://img.shields.io/endpoint?url=https://krm-demo.github.io/core-utils/main/db-tool/badges/tests.json)](https://krm-demo.github.io/core-utils/main/db-tool/tests/index.html) [![JaCoCo coverage](https://img.shields.io/endpoint?url=https://krm-demo.github.io/core-utils/main/db-tool/badges/coverage.json)](https://krm-demo.github.io/core-utils/main/db-tool/coverage/index.html) |
| [`pg-tool`](../pg-tool) | `io.github.krm-demo:pg-tool` (since 21.103; `jbang pg-tool@krm-demo/core-utils`; native binaries: [pg-tool-native](https://github.com/krm-demo/pg-tool-native), [#323](https://github.com/krm-demo/core-utils/issues/323)) | db-tool with the PostgreSQL driver alone, for a native binary: PostgreSQL and the databases that speak its protocol; another URL or `--driver-jar` names db-tool | [![JUnit tests](https://img.shields.io/endpoint?url=https://krm-demo.github.io/core-utils/main/pg-tool/badges/tests.json)](https://krm-demo.github.io/core-utils/main/pg-tool/tests/index.html) [![JaCoCo coverage](https://img.shields.io/endpoint?url=https://krm-demo.github.io/core-utils/main/pg-tool/badges/coverage.json)](https://krm-demo.github.io/core-utils/main/pg-tool/coverage/index.html) |
| [`th-tool-gradle-plugin`](../th-tool-gradle-plugin) | plugin id `io.github.krm-demo.th-tool` (Gradle Plugin Portal; jar and marker on Maven Central) | Gradle plugin of th-tool: any command line of th-tool as a task, templates processed in a build, the example pages ([every example as a task](th-tool-everywhere.md)) | [![JUnit tests](https://img.shields.io/endpoint?url=https://krm-demo.github.io/core-utils/main/th-tool-gradle-plugin/badges/tests.json)](https://krm-demo.github.io/core-utils/main/th-tool-gradle-plugin/tests/index.html) [![JaCoCo coverage](https://img.shields.io/endpoint?url=https://krm-demo.github.io/core-utils/main/th-tool-gradle-plugin/badges/coverage.json)](https://krm-demo.github.io/core-utils/main/th-tool-gradle-plugin/coverage/index.html) |
| [`cu-reports-gradle-plugin`](../cu-reports-gradle-plugin) | plugin id `io.github.krm-demo.cu-reports` (Gradle Plugin Portal; jar and marker on Maven Central) | Gradle plugin of our reports: the tests and the JaCoCo coverage of any project as HTML pages without JavaScript, from the XML the build already writes | [![JUnit tests](https://img.shields.io/endpoint?url=https://krm-demo.github.io/core-utils/main/cu-reports-gradle-plugin/badges/tests.json)](https://krm-demo.github.io/core-utils/main/cu-reports-gradle-plugin/tests/index.html) [![JaCoCo coverage](https://img.shields.io/endpoint?url=https://krm-demo.github.io/core-utils/main/cu-reports-gradle-plugin/badges/coverage.json)](https://krm-demo.github.io/core-utils/main/cu-reports-gradle-plugin/coverage/index.html) |
| [`cu-reports-maven-plugin`](../cu-reports-maven-plugin) | `io.github.krm-demo:cu-reports-maven-plugin` | Maven plugin of our reports: goals `cu-reports:tests` and `cu-reports:coverage`, the same pages from the XML of Surefire, Failsafe and JaCoCo | [![JUnit tests](https://img.shields.io/endpoint?url=https://krm-demo.github.io/core-utils/main/cu-reports-maven-plugin/badges/tests.json)](https://krm-demo.github.io/core-utils/main/cu-reports-maven-plugin/tests/index.html) [![JaCoCo coverage](https://img.shields.io/endpoint?url=https://krm-demo.github.io/core-utils/main/cu-reports-maven-plugin/badges/coverage.json)](https://krm-demo.github.io/core-utils/main/cu-reports-maven-plugin/coverage/index.html) |
| [`th-tool-maven-plugin`](../th-tool-maven-plugin) | `io.github.krm-demo:th-tool-maven-plugin` | Maven plugin of th-tool: goals `th-tool:run` (any command line), `th-tool:process`, `th-tool:process-dir` ([every example as an execution](th-tool-everywhere.md)) | [![JUnit tests](https://img.shields.io/endpoint?url=https://krm-demo.github.io/core-utils/main/th-tool-maven-plugin/badges/tests.json)](https://krm-demo.github.io/core-utils/main/th-tool-maven-plugin/tests/index.html) [![JaCoCo coverage](https://img.shields.io/endpoint?url=https://krm-demo.github.io/core-utils/main/th-tool-maven-plugin/badges/coverage.json)](https://krm-demo.github.io/core-utils/main/th-tool-maven-plugin/coverage/index.html) |
| [`th-tool-python`](../th-tool-python) | the Python package `th-tool` (`import th_tool`): source only, published by [th-tool-native](https://github.com/krm-demo/th-tool-native) | th-tool from Python and Jupyter: `run`, `eval`, `process`, results shown as SVG or HTML ([every example in Python](th-tool-everywhere.md)); tested with pytest against th-tool on the JVM, in CI (`cu.python`) | |
| [`th-tool-node`](../th-tool-node) | the npm package `th-tool`: source only, published by [th-tool-native](https://github.com/krm-demo/th-tool-native) | th-tool from Node.js: `run`, `evaluate`, `processTemplate` (and their `...Sync` forms), types, the command `th-tool` ([every example in JavaScript](th-tool-everywhere.md)); tested with `node --test` against th-tool on the JVM, in CI (`cu.node`) | |
| [`pg-tool-python`](../pg-tool-python) | the Python package `krm-demo-pg-tool` (`import pg_tool`): source only, published by [pg-tool-native](https://github.com/krm-demo/pg-tool-native) | pg-tool from Python: `query` (rows as dicts), `save` (HTML, SVG, PNG, GIF ...), `run`; tested with pytest against pg-tool and db-tool on the JVM, in CI (`cu.python`) | |
| [`pg-tool-node`](../pg-tool-node) | the npm package `@krm-demo/pg-tool`: source only, published by [pg-tool-native](https://github.com/krm-demo/pg-tool-native) | pg-tool from Node.js: `query` (rows as objects), `save`, `run`, types; tested with `node --test` against pg-tool and db-tool on the JVM, in CI (`cu.node`) | |


The latest build of `main`: **[https://krm-demo.github.io/core-utils/main/](https://krm-demo.github.io/core-utils/main/)**: per module the test results
(`<module>/tests/`), the coverage with every source (`<module>/coverage/`). Both are one HTML page each without JavaScript, made by
`org.krmdemo.badges.report` from the XML of JUnit and JaCoCo (Gradle tasks `testReport` and `coverageReport`).
For `core-utils` and `th-tool` there is the JavaDoc too (`<module>/index.html`, laid out as in a release). The badges in the table above link there.
The numbers count every test task of a module: for `th-tool` its unit tests and its integration tests
(`./gradlew :th-tool:integrationTest`, which work on this repository itself).


## Packages of core-utils

| Package | Contents |
|---|---|
| `org.krmdemo.core.collect` | `CuCollectors` (sorted and linked maps and sets, reversed lists), `CuStreams`, `Counting`, `MergeFunction` |
| `org.krmdemo.core.text` | `CuStrings` (words, multi-line joins), `CuBanner` (big letters, FIGlet fonts) |
| `org.krmdemo.core.io` | `CuFiles`, `CuResources` (classpath), `CuProperties` |
| `org.krmdemo.core.json` | `CuJson`: reading JSON with Jackson from strings, files and resources; many values of a file as a lazy `Stream` |
| `org.krmdemo.core.reactive` | `CuFlux` (a JSON file as a `Flux`, replays of recorded items in time), `CuMono` (a value later, a blocking call, a service that fails on purpose): [examples](../examples/reactive.md) |
| `org.krmdemo.core.dump` | `CuDump`, `DumpTheme`, `DumpToken`: any object as JSON or YAML in text, ANSI, HTML or SVG; `CuAnsi`: colored output of commands (ANSI escape sequences) as text, HTML or SVG ([docs](ansi-escape-sequences.md)) |
| `org.krmdemo.core.plot` | `CuPlot` (plots of y = f(x) and of data), `LaTeX` (formulas), `MathExpr` (functions written as text), `CuSurface`, `CuGlobe`, `CuChain`, `CuSpace`: SVG with no fonts, and PNG |
| `org.krmdemo.core.math` | `CuSteiner`: the shortest network that joins points in space or cities on the Earth |
| `org.krmdemo.core.lang` | `ObjectProps`: properties of any Java object |
| `org.krmdemo.core.time` | `DateTimeParts` and friends: a date-time as three parts (year-month, day and weekday, hours:minutes) for chronological lists |
| `org.krmdemo.core.buildinfo`, `org.krmdemo.core.sysinfo` | build information of a jar, the running JVM and host |

## Build

```bash
./gradlew clean build    # from scratch: compile, unit and integration tests, JavaDoc, coverage
```

Everything else (one module, one kind of test, reports, th-tool from the sources, the end-to-end tests through
JBang): [build.md](build.md).

Versions of libraries, plugins, Gradle and GitHub actions are kept up to date by Dependabot: it proposes updates
every day, and a pull request whose build is green is merged automatically
([`dependabot-merge.yml`](../.github/workflows/dependabot-merge.yml)); a failing one stays open.

## Dependencies

Every version is in [`gradle/libs.versions.toml`](../gradle/libs.versions.toml), with the reason it is used.

| Module | Depends on | Why |
|---|---|---|
| `core-utils` | Jackson 3 (`tools.jackson.core:jackson-databind`, with `java.time` built in) | turning objects into trees for `CuDump`, reading JSON (`CuJson`), `java.time` values |
| | Apache Commons (`lang3`, `text`, `io`), at run time | core helpers |
| | [Project Reactor](https://projectreactor.io) (`reactor-core`) | `Mono` and `Flux` of `CuMono` and `CuFlux` |
| `cu-reports` | - | JDK only |
| `core-utils-javadoc` | `core-utils` | `{@cu.latex}` draws formulas as SVG with `LaTeX`; the other taglets use only the JDK |
| `core-utils-index` | - | JDK only: the annotation processor runs inside `javac` |
| `th-tool` | `core-utils`, `cu-reports`, `core-utils-index` | the helpers available in templates (`cu`, `badges`: `BadgesHelper` counts the tests and the coverage with `cu-reports`) |
| | [picocli](https://picocli.info) | the command line: `eval`, `process`, `process-dir`, help |
| | [Thymeleaf](https://www.thymeleaf.org) | the template engine |
| | [JGit](https://www.eclipse.org/jgit/) | git history and tags for the release catalog, without the `git` command |
| | Jackson 3 (`dataformat-xml`, `dataformat-yaml`) | data files of variables in XML and YAML (`--var-file`, `files.yaml(...)`) |
| | Apache Commons (`lang3`, `text`) | core helpers |
| | SLF4J + Logback | logging into `$TH_TOOL_LOG_DIR` or `th-tool-logs` in the temporary directory (the console is for results and errors only) |
| | Lombok | compile time only |
| `th-tool-gradle-plugin` | `th-tool` (run in a separate JVM, from the configuration `thTool`) | the Gradle API only, provided by Gradle |
| `cu-reports-gradle-plugin` | `cu-reports` (JDK only, run inside Gradle) | the Gradle API only, provided by Gradle |
| `cu-reports-maven-plugin` | `cu-reports` (JDK only, run inside Maven) | Maven API (`maven-plugin-api`, provided by Maven) and `maven-plugin-annotations` at compile time |
| `th-tool-maven-plugin` | `th-tool` (run in a separate JVM) | Maven API (`maven-plugin-api`, `maven-core`, provided by Maven) and `maven-plugin-annotations` at compile time |
| `th-tool-python` | the executable `th-tool` (a native binary or th-tool on the JVM) | none; the tests: pytest (`requirements-test.txt`, pinned) |
| `th-tool-node` | the executable `th-tool` (a native binary or th-tool on the JVM) | none; the tests: `node:test` of Node.js, nothing to install |
| tests | JUnit 6, AssertJ, Mockito; `reactor-test` (virtual time) in `core-utils` | |

In the POM of `core-utils`, only the libraries whose types appear in its public API have the scope `compile`
(Jackson `databind`, `reactor-core`). Since 21.50 the others are `runtime`: Apache Commons
and JsonPath come along at run time, but code that calls them itself declares them itself. Every published library
also carries its [CycloneDX](https://cyclonedx.org) SBOM, `<artifact>-<version>-cyclonedx.json` and `.xml` (built in CI;
a local build leaves it out, `-Pcu.sbom=true` adds it).

## Versions and releases

`21.30.4` = minimal Java version `.` public line `.` build in that line.

| Step | Workflow | Result |
|---|---|---|
| every push to `main` | [`build`](../.github/workflows/build.yml) | tests, JavaDoc, JBang end-to-end tests |
| every push to `main` | [`main-pages`](../.github/workflows/main-pages.yml) | the reports and badges of the latest build on GitHub Pages under `main/` |
| every push to `main` and every PR | [`os-matrix`](../.github/workflows/os-matrix.yml) with [`os-test`](../.github/workflows/os-test.yml) | the tests and the JBang examples on Ubuntu, Red Hat and Windows; [the page of the systems](https://krm-demo.github.io/core-utils/os-matrix/) |
| every push to `main` and every PR | [`os-matrix-macos`](../.github/workflows/os-matrix-macos.yml) | the same on macOS, in its own workflow: the job `macos` of `os-matrix` waits for a runner at most `MACOS_QUEUE_LIMIT_MINUTES` (a repository variable, default 10; 0 skips macOS), then cancels it and stays green with a warning |
| **internal release** (staging) | [`release-internal`](../.github/workflows/release-internal.yml), run by hand | the next `21.30.N`: one signed build in GitHub Packages, a GitHub pre-release with the Maven Central bundle, docs on GitHub Pages |
| **public release** (production) | [`release-public`](../.github/workflows/release-public.yml), run by hand | the chosen internal release, byte for byte, on Maven Central; `main` moves to the next line `21.31`; the same run conducts the native binaries and every channel and ends with a timeline of the release in its summary; each release and what failed in it: [release-log.md](release-log.md) |

Nothing is built twice: what reaches Maven Central is exactly what was tested as an internal release.

Settings for releases: secrets `GPG_SIGNING_KEY` (base64 of the exported secret key), `GPG_PASSPHRASE`,
`MAVEN_CENTRAL_USERNAME` and `MAVEN_CENTRAL_PASSWORD` (a user token of central.sonatype.com), the variable
`GPG_KEY_ID`, and the environment `maven-central`.

The environment `maven-central` has **no required reviewers, on purpose**, and none should be added. The owner's view:
reviews and approvals before a deploy are a bureaucratic atavism from the past. Whoever deploys is the first one
responsible for the result; an approval gate does not add responsibility, it only turns into a permission to move on,
and here it only gets in the way. What is released and when is agreed between the owner and whoever does the
release (a person or an AI session) before the workflow is started, not by clicking a button in GitHub.
