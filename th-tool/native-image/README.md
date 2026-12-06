# th-tool as a native binary

[GraalVM native-image](https://www.graalvm.org/latest/reference-manual/native-image/) compiles th-tool and everything
it uses into one executable file per system. Nothing else is needed to run it, and it starts about 15 times faster
than on the JVM:

| `th-tool eval '1 + 2'` on an M-series Mac | Time |
|---|---|
| on the JVM (JDK 25), as JBang runs it | ~570 ms |
| native binary | ~40 ms |

How to install it: [th-tool/README.md#install](../README.md#install).

## Build it

You need [GraalVM 25](https://www.graalvm.org/downloads/) (Community is enough) in `GRAALVM_HOME`, and on Linux
`gcc`, the glibc headers and `zlib-devel`; on Windows the Visual Studio C++ build tools.

```bash
export GRAALVM_HOME=/path/to/graalvm-25
./gradlew :th-tool:nativeCompile                     # about 1.5 minutes -> th-tool/build/native/nativeCompile/th-tool
th-tool/build/native/nativeCompile/th-tool eval '1 + 2'

# every example of the help, run by the binary
./gradlew :th-tool:cliExamplesTest -Pth-tool.cmd=$PWD/th-tool/build/native/nativeCompile/th-tool
```

## Reflection: what a template may call

A native binary can use reflection only on what was registered when it was built, and templates use it all the
time: OGNL finds and calls the methods of their values by reflection. Two things register it, both in the jar of
th-tool under `META-INF/native-image/io.github.krm-demo/` (so the jar from Maven Central can be compiled too):

- `th-tool/`: `native-image.properties` turns on
  [ThToolFeature](../src/main/java/org/krmdemo/thtool/nativeimage/ThToolFeature.java), which registers every class of
  `org.krmdemo` completely and the public classes of `java.lang`, `java.util`, `java.time`, `java.nio.file` and a few
  more, and `reachability-metadata.json` keeps the resources of th-tool in the binary;
- `th-tool-agent/reachability-metadata.json`: what the libraries (Thymeleaf, Jackson, logback, flexmark, picocli, ...)
  reach by reflection, recorded by the tracing agent of GraalVM while th-tool runs every example of its help.

When a template works on the JVM but the binary says `MissingReflectionRegistrationError` or `NullPointerException`
where the JVM has none, the type it names is missing. If it is a type of a library, record the metadata again:

```bash
GRAALVM_HOME=/path/to/graalvm-25 th-tool/native-image/collect-metadata.sh
```

It runs `cliExamplesTest` with the agent (one directory per run of th-tool in `th-tool/build/native-image-agent`)
and merges them with [merge-metadata.py](merge-metadata.py) into one sorted file, so the diff shows only what
changed. If an example does not cover the case yet, add one to `ThToolExamples` first. A type of the JDK or of
`org.krmdemo` belongs into `ThToolFeature`.

`th-tool --version` and `${cu.rt}` show `native binary` and `javaHome: (native)`: a native binary has no JDK
directory.

## Releases

[native.yml](../../.github/workflows/native.yml) builds and checks the binary on five systems for every pull request
and push to main:

| Target | Runner | Notes |
|---|---|---|
| `linux-x64`, `linux-arm64` | `ubuntu-latest`, `ubuntu-24.04-arm` | built in Red Hat UBI 9: glibc 2.34+ |
| `macos-arm64`, `macos-x64` | `macos-latest`, `macos-15-intel` | |
| `windows-x64` | `windows-latest` | `th-tool.exe` in a `.zip` |

The binaries of a release are built only after the public release (`release-public.yml`): once JBang has checked the
version on Maven Central, it calls native.yml with that version. Each binary is made by the standalone build
[release/](release/) from the jars that Maven Central serves for the version, not from the sources, and is checked
with the examples of the release tag. Then native.yml:

1. checks that `th-tool-<version>.jar` has the same SHA-256 on the GitHub release, on Maven Central and in every
   build;
2. attaches the archives and `th-tool-<version>-checksums.txt` to the GitHub release;
3. sends `repository_dispatch` (`th-tool-release`, with the version) to the channel repositories, with the secret
   `TH_TOOL_CHANNELS_TOKEN`. Each of them writes its package from the checksums, tests an install, and only then
   publishes it:

| Repository | For | Install |
|---|---|---|
| [krm-demo/homebrew-native](https://github.com/krm-demo/homebrew-native) | macOS, Linux | `brew install krm-demo/native/th-tool` |
| [krm-demo/scoop-native](https://github.com/krm-demo/scoop-native) | Windows | `scoop install krm-demo-native/th-tool` |
| [krm-demo/linux-native](https://github.com/krm-demo/linux-native) | Ubuntu, RHEL 9, Amazon Linux 2023 | `apt install th-tool`, `dnf install th-tool` (signed repositories) |

To build the binaries of a public release again (and tell the channels again): Actions → native → Run workflow, with
the version. The last line of `th-tool --version` of such a binary names the jars and links that workflow run.
