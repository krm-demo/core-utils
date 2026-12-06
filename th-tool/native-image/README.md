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

An internal release (`release-internal.yml`) calls it with its version and attaches the archives and
`th-tool-<version>-checksums.txt` to the GitHub pre-release. The public release (`release-public.yml`) then writes the
Homebrew formula ([homebrew-formula.sh](../../.github/native/homebrew-formula.sh)) into
[krm-demo/homebrew-tap](https://github.com/krm-demo/homebrew-tap) and the Scoop manifest
([scoop-manifest.sh](../../.github/native/scoop-manifest.sh)) into
[krm-demo/scoop-bucket](https://github.com/krm-demo/scoop-bucket), with the secret `TH_TOOL_TAP_TOKEN`. In a binary
built by a release, the second line of `th-tool --version` is the link to that workflow run.
