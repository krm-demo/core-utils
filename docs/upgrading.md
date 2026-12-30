# Upgrading core-utils and th-tool

[core-utils](../README.md) › [Use it](../README.md#docs) › **Upgrading** · [🗺️ Site map](https://krm-demo.github.io/core-utils/)\
[th-tool commands](../th-tool/README.md) · [Native binaries](https://github.com/krm-demo/th-tool-native)

One release of core-utils reaches many places: Maven Central, the native binaries, Homebrew, Scoop, apt, dnf, PyPI,
npm. This page says how a new version gets to each of them, and what you do to move to it.

## How a new version travels

| Step | Where | When, after the public release |
|---|---|---|
| 1 | [Maven Central](https://central.sonatype.com/artifact/io.github.krm-demo/th-tool/versions): the jars, the Gradle and Maven plugins; a [GitHub release](https://github.com/krm-demo/core-utils/releases) with signed assets | minutes |
| 2 | [th-tool-native](https://github.com/krm-demo/th-tool-native/releases): the native binaries for 5 systems, built from the signed bundle of the GitHub release while step 1 runs; public once Maven Central serves the same th-tool jar | about 20 minutes |
| 3 | Homebrew, Scoop, apt, dnf, PyPI, npm: each channel packs the binaries of step 2 | about 10 minutes after step 2 |

Each step happens by itself; nobody uploads anything by hand. One run of `release-public` conducts all three: it
starts each step, waits until each channel serves the new version, and ends with a timeline of every stage in its
summary; a step that failed opens an issue. A failed native build is tried again up to 3 times; when th-tool-native
gives up, the run stops within minutes instead of waiting out its time limit. Past releases and what failed in them:
[release-log.md](release-log.md). Until the last step is done, the channels can serve different versions
for a while. `scripts/sync-status.sh` in th-tool-native prints the newest version on Maven Central
next to what th-tool-native, Homebrew, Scoop, apt, dnf, PyPI and npm serve, and an hourly check reports a channel
that is still behind after 3 hours.

**To hear about new versions:** **Watch → Custom → Releases** on this repository (step 1), on th-tool-native (step 2),
or on the channel repository you use: each publishes a release `th-tool-<version>` when that version reaches it.

**A published version never changes.** Maven Central, PyPI and npm do not let anyone replace a file. A broken release
is fixed by the next version, not by overwriting this one; read the release notes before you move to a new version.

## Which version do I have?

| You use | Ask it |
|---|---|
| the command `th-tool` (any way of installing) | `th-tool --version`: its first line says `native binary` for the native binary, nothing like it for the JVM |
| Python | `python -m th_tool --version` |
| Node.js | `npx th-tool --version` |
| a Gradle or Maven build | the version in your build file |

## Upgrade, way by way

### The Java library and the build plugins

Change the version in your build file: the dependency `io.github.krm-demo:core-utils`, the Gradle plugins
`io.github.krm-demo.th-tool` and `io.github.krm-demo.cu-reports`, the Maven plugins `th-tool-maven-plugin` and
`cu-reports-maven-plugin`. Dependabot and Renovate open these pull requests for you.

### JBang (alias or `jbang app install`)

JBang remembers the version it found the first time and does not ask Maven Central again. After a new release:

```bash
jbang --fresh th-tool@krm-demo/core-utils --version          # the alias: asks Maven Central once more
jbang app install --force th-tool@krm-demo/core-utils        # the installed command
```

For scripts and CI that must not change by themselves, name the version:
`jbang io.github.krm-demo:th-tool:<version> --version`.

### The GitHub Action

`uses: krm-demo/core-utils/.github/actions/th-tool@main` runs the newest release on every run (input `version`,
default `RELEASE`): a runner starts empty, so there is nothing to upgrade. For a workflow that must not change by
itself, set `version: <version>`.

### The native binary

| Installed with | Upgrade |
|---|---|
| Homebrew | `brew update && brew upgrade krm-demo/native/th-tool` |
| Scoop | `scoop update` then `scoop update th-tool` |
| apt | `sudo apt update && sudo apt install --only-upgrade th-tool` |
| dnf | `sudo dnf upgrade th-tool` |
| `install.sh` | run the same `curl ... install.sh \| sh` again (an exact version: `sh -s -- <version>`) |
| an archive unpacked by hand | download the new one from [th-tool-native releases](https://github.com/krm-demo/th-tool-native/releases) |

The apt and dnf repositories keep the last 3 versions, so a recent older version stays installable for a while.

### Python: `pip`

```bash
pip install -U th-tool               # in the virtual environment you use
```

With a pinned version (`th-tool==21.51.2` in `requirements.txt`), change the pin. The wheel brings its own native
binary, so upgrading the package upgrades th-tool too. Two things decide which th-tool actually runs:

- `TH_TOOL_BIN`, when set, wins: then that file's version runs, whatever the package's version is;
- a th-tool from Homebrew or apt is used only when the package has no binary of its own; `pip` does not upgrade it.

`th.find_binary()` tells which file runs.

### Node.js: `npm`

The npm package follows the same chain (step 3). Once a version of `th-tool` is there:

```bash
npm install th-tool@latest           # in your project; or: npm update th-tool
npx th-tool@latest --version         # npx without @latest may keep an older copy in its cache
```

The package for your system (`@krm-demo/th-tool-<target>`) comes with it, always at exactly the same version.
`TH_TOOL_BIN` wins here too.

### Jupyter notebooks (`.ipynb`)

- **Colab** starts every session on a fresh machine, and the first cell of the notebooks installs `th-tool` from
  PyPI: you get the newest release each time, unless the notebook pins a version.
- **Your own Jupyter**: `%pip install -U th-tool` in a cell, then **restart the kernel**, so Python loads the new
  package.
- **Saved pictures** in a notebook come from the version that last ran it. Run the notebook again to see what the new
  version draws.

## Versions that break the API

Our versions are `<minimal JDK>.<line>.<build>`, like 21.64.1. The first number is the oldest Java that runs the
version, so it cannot say that the API broke. The line says it instead: **a line that is a multiple of 100 breaks
the API**, like a new major version. Between two such lines a new version is a drop-in replacement. Maven and Gradle
compare every part as a number, so 21.100 comes after 21.65. Dependabot and Renovate show 21.100 as a minor update,
so read this section before you merge it.

### 21.100: Jackson 3

core-utils moved from Jackson 2 (`com.fasterxml.jackson`) to Jackson 3 (`tools.jackson`) ([#278](https://github.com/krm-demo/core-utils/issues/278)).
Jackson types are part of the core-utils API, so code that touches them has to move too:

| In core-utils | Before 21.100 | Since 21.100 |
|---|---|---|
| `CuJson.MAPPER`, `CuDump.MAPPER`, `new JsonReadOnly(mapper)` | `com.fasterxml.jackson.databind.ObjectMapper` | `tools.jackson.databind.ObjectMapper` |
| `CuJson.jsonTreeFrom*`, `CuDump.toTree`, `CuReconcile.Change`, `CuJson.jsonValueFrom*(…, JavaType)` | `com.fasterxml.jackson.databind.JsonNode`, `JavaType` | `tools.jackson.databind.JsonNode`, `JavaType` |
| `CuJson.jsonValueFrom*(…, TypeReference)` | `com.fasterxml.jackson.core.type.TypeReference` | `tools.jackson.core.type.TypeReference` |
| `CoreDateTimeUtils.DATE_TIME_PARTS_SERIALIZER` / `_DESERIALIZER`, `jacksonModuleDateTimeParts()` | `JsonSerializer`, `JsonDeserializer`, `SimpleModule` of Jackson 2 | `ValueSerializer`, `ValueDeserializer`, `SimpleModule` of Jackson 3 |
| the dependency it brings | `com.fasterxml.jackson.core:jackson-databind`, `jackson-datatype-jsr310` | `tools.jackson.core:jackson-databind` (`java.time` is built in) |

What stays the same:

- **The annotations.** `@JsonProperty`, `@JsonIgnore`, `@JsonInclude` and the rest stay in
  `com.fasterxml.jackson.annotation`. Jackson 3 uses them as they are, so annotated classes need no change.
- **What core-utils writes.** Dumps, JSON and YAML come out as before. Jackson 3 sorts bean properties by name by
  default, but `CuJson.MAPPER` keeps the order of the class. Dates stay ISO strings, unknown properties are still
  ignored, and empty beans are still allowed.
- **th-tool on the command line.** Templates, `--var-file` (JSON, YAML, XML), `th-tool mcp` and the error messages
  work as before.

How to move:

1. Raise core-utils to 21.100 or newer. If your build also declares Jackson 2 itself, both can live side by side,
   because the packages differ. Only the objects you pass to core-utils have to be Jackson 3 ones.
2. Change the imports from `com.fasterxml.jackson.core` and `com.fasterxml.jackson.databind` to `tools.jackson.core` and
   `tools.jackson.databind`. OpenRewrite does most of it: the recipe `org.openrewrite.java.jackson.UpgradeJackson_2_3`
   of `org.openrewrite.recipe:rewrite-jackson`. Read its result: it can call `registerModule` on an `ObjectMapper` (Jackson 3
   mappers are immutable; use `mapper.rebuild().addModule(m).build()`), and its catches of `JacksonException` around a
   stream that is closed still need `IOException`.
3. The renames you will meet most: `asText()` → `asString()`, `isTextual()` → `isString()`, `isContainerNode()` →
   `isContainer()`, `JsonProcessingException` → `JacksonException` (now unchecked), `new ObjectMapper()` →
   `new JsonMapper()` or `JsonMapper.builder()…build()`. The full list is in the
   [Jackson 3 migration guide](https://github.com/FasterXML/jackson/blob/main/jackson3/MIGRATING_TO_JACKSON_3.md).
4. Lombok `@Jacksonized` writes Jackson 2 annotations unless `lombok.config` says
   `lombok.jacksonized.jacksonVersion += 3`.

The JBang examples (`examples/jbang/`) and the skill `skills/core-utils` follow the newest version. To build on a
mirror that serves an older Jackson 3, see [corporate-laptop.md](corporate-laptop.md) (`cu.version.jackson`, any 3.x
from 3.0.0).

## For the maintainers: after each release

- The chain runs by itself (release bot): do not start the workflows of th-tool-native or of the channels by hand.
  Check `scripts/sync-status.sh` in th-tool-native when a channel seems late.
- **Notebooks with saved outputs** follow a release on purpose, not by themselves:
  - the gallery notebook here (`examples/th-tool/notebooks/`) is checked against its saved outputs by
    `notebookTest`; after an intended change of what th-tool draws, `./gradlew :th-tool-python:updateNotebook`
    saves the new ones;
  - the notebooks of krm-demo.org pin `th-tool==<version>` in their `requirements.txt`; raise the pin and run them
    again to show a new version there.
- Release notes that change behaviour or output deserve a line in the GitHub release: the people who pin a version
  read them before they move.
