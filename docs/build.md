# core-utils: how to build it

[← README](../README.md) · [Structure](structure.md) · [th-tool reference](th-tool.md)

## What you need

- **A JDK 25.** That's what CI uses. The jars themselves need Java 21 or newer, because the build compiles them with
  `--release 21`.
- **Nothing else.** `./gradlew` downloads Gradle itself (the version is in
  [`gradle/wrapper/gradle-wrapper.properties`](../gradle/wrapper/gradle-wrapper.properties)), and Gradle downloads
  every library (the versions are in [`gradle/libs.versions.toml`](../gradle/libs.versions.toml)).
- **[JBang](https://www.jbang.dev/), only for the end-to-end tests** below. To install it, see
  [jbang-installation.md](jbang-installation.md); on a corporate Mac where the installer is blocked, see
  [Installing JBang by hand on a corporate Mac](#installing-jbang-by-hand-on-a-corporate-mac).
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

A local build leaves out the four modules of Gradle and Maven plugins (th-tool and cu-reports) and the CycloneDX SBOMs
(their plugin is on the Gradle Plugin Portal only), and its JavaDoc does not link to docs.oracle.com, so it works on a
corporate laptop too; `-Pcu.plugins=true` adds the plugins, `-Pcu.sbom=true` the SBOMs. CI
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

## Clean builds and caches

You rarely need this section: `./gradlew clean build` above is the ordinary way. Read on when a second run is
suspiciously fast, or when you want a build that reuses nothing.

### Why the second run is faster

The first `./gradlew` after a reboot, or after the wrapper moved to a new Gradle version, does work that later runs
skip:

- **A cold daemon.** It prints "Starting a Gradle Daemon", and a fresh JVM is noticeably slower than a warm one.
  Later runs reuse the daemon; it serves only its own Gradle version and JVM arguments.
- **A new Gradle version.** The wrapper downloads the distribution into `~/.gradle/wrapper/dists`, and the caches of
  one version (`~/.gradle/caches/<version>/`: compiled Kotlin DSL scripts, accessors, build-logic) start empty, so
  all of that is compiled again. The downloaded libraries (`~/.gradle/caches/modules-2`) are shared by every version
  and are not fetched again.
- **Both caches are on.** [`gradle.properties`](../gradle.properties) sets `org.gradle.caching=true` and
  `org.gradle.configuration-cache=true`:
  - the *build cache* (`~/.gradle/caches/build-cache-1`) keeps the outputs of cacheable tasks by their inputs. After
    `clean` such a task is not run again: its result is restored and the task is marked `FROM-CACHE`. Tests are
    cacheable too, so `clean build` with unchanged sources does not run them again;
  - the *configuration cache* (`.gradle/configuration-cache` in the checkout) lets the same command skip the
    configuration of the build ("Reusing configuration cache."). `clean` does not touch it.

The last line of a build says where the work went: `N actionable tasks: X executed, Y from cache, Z up-to-date`.

### A build that reuses nothing

No need to delete anything; tell Gradle to ignore the caches for one run:

```bash
./gradlew clean build --no-build-cache --no-configuration-cache --rerun-tasks
```

`--rerun-tasks` runs every task, build-logic included, even when it is up to date or in the build cache;
`--no-build-cache` neither reads nor writes the build cache; `--no-configuration-cache` configures the build again.
`clean` still matters: it removes stale files of deleted sources, which a rerun leaves in `build/`. The downloaded
libraries and the daemon stay, so nothing goes through the network. Any other task works the same way, like
`publishToMavenLocal`. For one task only there is `--rerun`: `./gradlew :core-utils:test --rerun`.

Use it when a result depends on something Gradle does not see as an input, such as which shells or which JBang
are installed, or when you suspect a cache.

### A full reset

Seldom needed:

```bash
./gradlew --stop                                      # stop the daemons of this Gradle version
rm -rf ~/.gradle/caches/build-cache-1                 # the local build cache
rm -rf .gradle .kotlin build */.gradle */.kotlin */build   # everything Gradle keeps in the checkout
```

`~/.gradle` is `$GRADLE_USER_HOME` when that is set. Do not delete the whole `~/.gradle/caches`: it also holds the
downloaded libraries, and the next build fetches all of them again, behind a corporate Artifactory too
([README.md, Building on a corporate laptop](../README.md#building-on-a-corporate-laptop)).

## Installing JBang by hand on a corporate Mac

Where the JBang installer script or Homebrew is blocked, install JBang from the ZIP of its official GitHub release.
The steps below use JBang 0.145.0 and the folder `/usr/local/tools`; put your company's tools folder there instead
(one you can write to, with a `bin` subfolder).

1. **Download.** Open <https://github.com/jbangdev/jbang/releases/tag/v0.145.0> in the browser and download
   **`jbang-0.145.0.zip`** from the **Assets** section. The file lands in `~/Downloads`.
2. **Unpack** it and remove the macOS "downloaded from the internet" flag:

   ```bash
   cd /usr/local/tools
   unzip ~/Downloads/jbang-0.145.0.zip
   xattr -dr com.apple.quarantine /usr/local/tools/jbang-0.145.0
   ```

   This creates `/usr/local/tools/jbang-0.145.0/bin/jbang`.
3. **Link the launcher** into the shared `bin` folder:

   ```bash
   ln -sf /usr/local/tools/jbang-0.145.0/bin/jbang /usr/local/tools/bin/jbang
   ```

4. **Put the `bin` folder on the `PATH`** (one time only). Add this line to `~/.bash_profile` (`~/.zshrc` for zsh) if
   it isn't there yet. It goes at the **end** of `PATH`, so it doesn't override the `mvn` from `M2_HOME`:

   ```bash
   export PATH=$PATH:/usr/local/tools/bin
   ```

5. **Reload the shell and check:**

   ```bash
   source ~/.bash_profile
   jbang version
   ```

   This prints `0.145.0`. Terminal windows that are already open only pick up the change after
   `source ~/.bash_profile`.

**Upgrading later:** download the new ZIP from the [JBang releases](https://github.com/jbangdev/jbang/releases), repeat
steps 2 and 3 with the new version number (step 3 moves the link to the new folder), and check with `jbang version`.
The `PATH` line stays as it is. Delete the old `jbang-<version>` folder once the new one works.

**Proxy settings:** when `http_proxy` and `https_proxy` point at a local proxy (such as `127.0.0.1:<port>`), JBang
routes its downloads through it. If JBang fails to download from Artifactory, check those variables first.

Do not use `jbang app install` or `jbang app setup` for this: they append their own `PATH` lines to `~/.zshrc` and
`~/.bash_profile`. With JBang installed, `-Dcu.version=<version>` makes it read core-utils from `~/.m2` after
`./gradlew publishToMavenLocal` (see [As users get it](#as-users-get-it-maven-local-then-jbang)).

## Releases

A release is not built on a laptop. The workflows `release-internal` (GitHub Packages) and `release-public`
(Maven Central) build, sign and publish it; see [structure.md, Versions and releases](structure.md#versions-and-releases).
