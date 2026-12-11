# core-utils: how to build it

[← README](../README.md) · [Structure](structure.md) · [th-tool reference](th-tool.md)

## What you need

- **A JDK 25.** That's what CI uses. The jars themselves need Java 21 or newer, because the build compiles them with
  `--release 21`.
- **Nothing else.** `./gradlew` downloads Gradle itself (the version is in
  [`gradle/wrapper/gradle-wrapper.properties`](../gradle/wrapper/gradle-wrapper.properties)), and Gradle downloads
  every library (the versions are in [`gradle/libs.versions.toml`](../gradle/libs.versions.toml)).
- **[JBang](https://www.jbang.dev/), only for the end-to-end tests** below. To install it, see
  [jbang-installation.md](jbang-installation.md).
- **bash.** `cliExamplesTest` runs every example of th-tool in bash, and in zsh too where zsh is installed. On
  Windows it uses the bash of Git for Windows and `cmd.exe`.

## Everything

```bash
git clone https://github.com/krm-demo/core-utils.git && cd core-utils
./gradlew clean build
```

`clean` deletes the `build/` folders first, so nothing from an earlier build (classes of deleted sources, old
reports, a stale JavaDoc) gets into the result. Without it Gradle rebuilds only what changed, which is faster and
usually right; use `clean build` before you trust a result, and after switching branches or updating Gradle.

A local build leaves out the four modules of Gradle and Maven plugins (th-tool and cu-reports), and its JavaDoc does
not link to docs.oracle.com, so it works on a corporate laptop too; `-Pcu.plugins=true` adds the plugins. CI
(`CI=true`, set by GitHub Actions) builds everything: `CI=true ./gradlew clean build` is the build of CI on your machine.

`build` does the same as the workflow [`build`](../.github/workflows/build.yml) on every pull request. For every
module it compiles, runs the unit tests and JavaDoc, and makes the coverage. On top of that, th-tool runs its
integration, demo and shell-example tests. It takes about a minute once Gradle's caches are warm; the first run
downloads Gradle and the libraries.

Add `--continue` to see every failing module at once. Add `--no-watch-fs` if an IDE has the project open: Gradle's
file-system watching can miss changes made from a shell while the IDE is running, and then it compiles stale classes.

## One module, one kind of test

```bash
./gradlew :core-utils:test                  # the unit tests of one module (any of the five)
./gradlew :core-utils:test --tests '*CuDumpTest'   # one test class
./gradlew :th-tool:test                     # th-tool's unit tests only
./gradlew :th-tool:integrationTest          # tests on the build of :core-utils itself (its JavaDoc, reports)
./gradlew :th-tool:demoTest :th-tool:demoHtml   # the demo tests and their page: th-tool/build/reports/demo/index.html
./gradlew :th-tool:cliExamplesTest          # every example of th-tool's help, in bash and zsh, through its launcher
```

## Reports and pages

```bash
./gradlew docs      # <module>/build/docs-site: JavaDoc + test-report/ + coverage/
./gradlew pages     # <module>/build/pages: tests/ + coverage/ + badges/*.json (+ apidocs/), as on GitHub Pages under main/
```

The workflow [`main-pages`](../.github/workflows/main-pages.yml) publishes the same pages for every push to `main`:
https://krm-demo.github.io/core-utils/main/. Its landing page is rendered by th-tool from README.md and these reports
([`scripts/main-index.sh`](../scripts/main-index.sh), template
[`site/th-templates/main-index.html.th`](../site/th-templates/main-index.html.th)), so it says what the README says;
`scripts/site-local.sh` makes the same page in `build/site/index.html`.

## Run th-tool from the sources

```bash
./gradlew :th-tool:run --args="eval 1 + 2"          # the working directory is the root of the repository
./gradlew :th-tool:installDist                       # th-tool/build/install/th-tool/bin/th-tool (and th-tool.bat)
th-tool/build/install/th-tool/bin/th-tool --help
./gradlew :th-tool:updateDocs                        # after a change of the help: th-tool/README.md and jbang-installation.md
```

## As users get it: Maven local, then JBang

```bash
./gradlew publishToMavenLocal                        # every module into ~/.m2, as the current SNAPSHOT
VERSION=$(./gradlew -q properties --property version | awk '/^version:/ {print $2}')
.github/jbang-it.sh "$VERSION"                       # the JBang scripts and th-tool from ~/.m2
./gradlew :th-tool:cliExamplesTest "-Pth-tool.cmd=jbang io.github.krm-demo:th-tool:$VERSION" "-Pcu.jbang.version=$VERSION"
```

The last line is what the workflow [`os-matrix`](../.github/workflows/os-matrix.yml) runs on Ubuntu, Red Hat, macOS
and Windows. Its results: [the page of the four systems](https://krm-demo.github.io/core-utils/os-matrix/).
macOS runs in a workflow of its own, [`os-matrix-macos`](../.github/workflows/os-matrix-macos.yml): GitHub's macOS
runners are sometimes not available for many minutes. When none starts it within `MACOS_QUEUE_LIMIT_MINUTES` (a
repository variable, default 10; `0` skips macOS), `os-matrix` cancels it and stays green with a warning; macOS is then
checked on a Mac by hand (`TH_TOOL_CLIP_REAL=1 ./gradlew :th-tool:test`).

## Releases

A release is not built on a laptop. The workflows `release-internal` (GitHub Packages) and `release-public`
(Maven Central) build, sign and publish it; see [structure.md, Versions and releases](structure.md#versions-and-releases).
