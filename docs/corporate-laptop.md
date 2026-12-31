# core-utils: building on a corporate laptop

[core-utils](../README.md) › [Project](../README.md#docs) › **On a corporate laptop** · [🗺️ Site map](https://krm-demo.github.io/core-utils/)\
[Build](build.md)

An ordinary build needs none of this page: `./gradlew build` works the same on any machine. Read on when a corporate
network (an Artifactory mirror, a proxy, blocked installers) gets in the way.

## Gradle behind an Artifactory

A local build already leaves out what a corporate network tends to break: the plugins and the links to the JDK API.
Behind a corporate Artifactory you may still need a switch or two. None of them changes a file: put them into
`~/.gradle/gradle.properties` once, or pass them as `-P...` (all of them: [`settings.gradle.kts`](../settings.gradle.kts)).

| Property | What it does |
|---|---|
| `cu.repo.url=<url>` | one Maven repository (an Artifactory "virtual" one, which proxies Maven Central and the Gradle Plugin Portal) instead of both, for the build, `build-logic` and the TestKit tests; `cu.repo.username` and `cu.repo.password` when it asks for a login. Not needed when an init script in `~/.gradle/init.d` already points Gradle at the mirror |
| `cu.plugins=true` | adds the Gradle and Maven plugins of th-tool and cu-reports and their tests to a local build (they need `com.gradle.plugin-publish`, `org.gradlex.maven-plugin-development`, the Maven API, and run Gradle TestKit and your `mvn`); CI builds them always |
| `cu.python=true` | adds `th-tool-python` (and `pg-tool-python`) and its tests (pytest and the notebook in `build/venv` against th-tool on the JVM) to a local build: they need Python 3.11+ (the package itself 3.9+) and PyPI (or a mirror that `pip` is set up for); `cu.python.cmd=<python>` picks the interpreter. CI builds it always |
| `cu.node=true` | adds `th-tool-node` (and `pg-tool-node`) and its tests (`node --test` against th-tool on the JVM, with the package packed and installed by `npm` into `build/npm-test`) to a local build: they need Node.js 18+ and npm, but no npm registry (the package has no dependencies); `cu.node.cmd=<node>` picks Node.js. CI builds it always |
| `cu.mcp=true` | adds the official MCP Java SDK and the test that calls `th-tool mcp` through it (`ThToolMcpClientTest`) to a local build: a rare artifact that a mirror may have only in an older version. The protocol test of `th-tool mcp` runs in every build. CI builds it always |
| `cu.sbom=true` | adds the CycloneDX SBOM (`<artifact>-<version>-cyclonedx.json` and `.xml`) to a local build; its Gradle plugin `org.cyclonedx.bom` is on the Gradle Plugin Portal only. CI builds it always, so every release carries it |
| `cu.javadoc.jdkLink=<url>` | the JDK API that JavaDoc links to, which javadoc fetches and fails without; locally none, in CI docs.oracle.com |
| `cu.version.<name>=<version>` | another version of any entry of `gradle/libs.versions.toml`, like `cu.version.jackson=3.0.0`, when the mirror has not got the newest one yet. Since 21.100 the build needs Jackson 3 (group `tools.jackson`), any 3.x from 3.0.0 |

Also worth knowing:

- `./gradlew` first downloads Gradle itself from services.gradle.org (the version in `gradle/wrapper/gradle-wrapper.properties`).
  If that host is closed, run an installed Gradle of the same major version (`gradle build ...`) instead, and
  `GRADLE=gradle scripts/site-local.sh` for the site.
- `build-logic` is compiled by the Kotlin compiler of that Gradle (`org.jetbrains.kotlin:*`): the mirror must have it.
- A JDK 21 is enough. JVM notes on standard error such as `Picked up JAVA_TOOL_OPTIONS` (a corporate truststore or
  proxy) and a global `commit.gpgSign` in `~/.gitconfig` do not fail the tests.
- th-tool reads the git history: clone the whole repository (with tags), not `--depth 1`.

## A first look at db-tool

db-tool ([db-tool/README.md](../db-tool/README.md)) runs SQL and shows the result as a table, a page or a picture. It is
on Maven Central since 21.102 (`jbang db-tool@krm-demo/core-utils`), but on a corporate laptop the checkout is the
surer way: it builds from the mirror the build already uses. A first query needs no database server: H2 in memory
comes with it.

```bash
git pull --ff-only --tags origin-github main          # or the remote your checkout pulls from
./gradlew :db-tool:installDist
db-tool/build/install/db-tool/bin/db-tool query --url jdbc:h2:mem: \
    "select x as n, x*x as square, case when mod(x,2)=0 then 'even' end as kind from system_range(1, 5)"
db-tool/build/install/db-tool/bin/db-tool query --url jdbc:h2:mem: -o squares.html \
    "select x as n, x*x as square from system_range(1, 30)"     # a page with sorting; open squares.html
```

On Windows the script is `db-tool\build\install\db-tool\bin\db-tool.bat`. db-tool adds two libraries to the build,
both on Maven Central for many years; when the mirror lacks these versions, an older one works:

| Library | Version | Replace with |
|---|---|---|
| `com.h2database:h2` (the database in memory, and the tests) | 2.6.260 | `cu.version.h2=2.3.232` |
| `org.postgresql:postgresql` (the PostgreSQL driver) | 42.7.15 | `cu.version.postgresql=42.7.4` |

The rest (picocli, core-utils, Jackson) is what th-tool already needs. A PostgreSQL inside the corporate network is
`--url jdbc:postgresql://<host>:5432/<database> --user <user>`, with the password in `$DB_TOOL_PASSWORD`; db-tool only
reads unless `--write` is given.

## Installing JBang by hand on a Mac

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
`./gradlew publishToMavenLocal` (see [build.md, As users get it](build.md#as-users-get-it-maven-local-then-jbang)).
