# core-utils

Small, dependable helpers around core Java, a JavaDoc that documents itself, and a template tool built on both.

| Module | Maven coordinates | What it is |
|---|---|---|
| [`core-utils`](core-utils) | `io.github.krm-demo:core-utils` | the library: collections and streams, files and resources, JSON/YAML dumps in color, build info |
| [`core-utils-javadoc`](core-utils-javadoc) | `io.github.krm-demo:core-utils-javadoc` | JavaDoc taglets `{@cu.src}` `{@cu.tested}` `{@cu.img}` `{@cu.tex}` `{@cu.dot}` |
| [`th-tool`](th-tool) | `io.github.krm-demo:th-tool` | command-line tool: Thymeleaf templates (Markdown, HTML, any text) with JSON variables and helpers |

Java 21 or newer. Documentation of every release, with test results and coverage:
**https://krm-demo.github.io/core-utils/**

## Use

```kotlin
dependencies {
    implementation("io.github.krm-demo:core-utils:<version>")
}
```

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
| `org.krmdemo.core.time` | `DateTimeTriplet` and friends: compact, "natural" date-time formatting |
| `org.krmdemo.core.buildinfo`, `org.krmdemo.core.sysinfo` | build information of a jar, the running JVM and host |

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
./gradlew :th-tool:run --args="eval 1 + 2"
./gradlew publishToMavenLocal && .github/jbang-it.sh 21.30.1-SNAPSHOT   # JBang end-to-end tests
```

All versions of libraries, plugins, Gradle and GitHub actions are in [`gradle/libs.versions.toml`](gradle/libs.versions.toml)
and the workflow files. Dependabot proposes updates every day; a pull request whose build is green is merged
automatically ([`dependabot-merge.yml`](.github/workflows/dependabot-merge.yml)).

## Versions and releases

`21.30.4` = minimal Java version `.` public line `.` build in that line.

| Step | Workflow | Result |
|---|---|---|
| every push to `main` | [`build`](.github/workflows/build.yml) | tests, JavaDoc, JBang end-to-end tests |
| **internal release** (staging) | [`release-internal`](.github/workflows/release-internal.yml), run by hand | the next `21.30.N`: one signed build in GitHub Packages, a GitHub pre-release with the Maven Central bundle, docs on GitHub Pages |
| **public release** (production) | [`release-public`](.github/workflows/release-public.yml), run by hand | the chosen internal release, byte for byte, on Maven Central; `main` moves to the next line `21.31` |

Nothing is built twice: what reaches Maven Central is exactly what was tested as an internal release.

Settings for releases: secrets `GPG_SIGNING_KEY` (base64 of the exported secret key), `GPG_PASSPHRASE`,
`MAVEN_CENTRAL_USERNAME` and `MAVEN_CENTRAL_PASSWORD` (a user token of central.sonatype.com), the variable
`GPG_KEY_ID`, and the environment `maven-central` (add a required reviewer to approve every public release).

## License

[MIT](LICENSE)
