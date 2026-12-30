# th-tool everywhere: the command line, JBang, a GitHub workflow, Gradle, Maven, Python, JavaScript

[core-utils](../README.md) › [Use it](../README.md#docs) › **th-tool everywhere** · [🗺️ Site map](https://krm-demo.github.io/core-utils/)\
[th-tool commands](../th-tool/README.md) · [Native binaries](https://github.com/krm-demo/th-tool-native) · [Templates and `cu` in detail](th-tool.md)

th-tool takes the same command line wherever it runs. Below, each example of `th-tool --help` is shown in all seven
forms. The Gradle, Maven, Python and JavaScript forms are tested too: the tests of the plugins, of th-tool-python and of
th-tool-node run every one of them and check what it prints, as `ThToolExamplesIT` does for the command line.

## Set up once

| Where | Set up | A command line of th-tool, `eval '1 + 2'`, is then |
|---|---|---|
| **Command line** | a [native binary](https://github.com/krm-demo/th-tool-native#install) (`brew`, `scoop`, `apt`, `dnf`), or `jbang app install th-tool@krm-demo/core-utils` ([how](../th-tool/README.md#install)) | `th-tool eval '1 + 2'` |
| **JBang** | [JBang](jbang-installation.md) | `jbang th-tool@krm-demo/core-utils eval '1 + 2'` |
| **GitHub workflow** | nothing | `uses: krm-demo/core-utils/.github/actions/th-tool@main` with `args: eval '1 + 2'` |
| **Gradle** | `plugins { id("io.github.krm-demo.th-tool") version "<version>" }` and `repositories { mavenCentral() }` | `gradle thTool --args="eval '1 + 2'"`, or a task `ThTool` with `args("eval", "1 + 2")` |
| **Maven** | the plugin `io.github.krm-demo:th-tool-maven-plugin:<version>` in `pom.xml` (below) | `mvn th-tool:run -Dth-tool.args="eval '1 + 2'"`, or an execution with `<args>` |
| **Python** | the package `th-tool` (below), and th-tool itself as for the command line | `th.run("eval", "1 + 2")`, or `th.eval("1 + 2")` |
| **JavaScript** | the npm package `th-tool` (below), and th-tool itself as for the command line | `runSync(["eval", "1 + 2"])`, or `await evaluate("1 + 2")` |

JBang keeps the newest version it saw for up to a day: right after a release, `jbang --fresh th-tool@krm-demo/core-utils --version`
takes the new one ([more](../th-tool/README.md#where-th-tool-comes-from)).

`<version>` is the newest release on Maven Central:
[![Maven Central](https://img.shields.io/maven-central/v/io.github.krm-demo/th-tool)](https://central.sonatype.com/artifact/io.github.krm-demo/th-tool).
The Gradle plugin comes from the [Gradle Plugin Portal](https://plugins.gradle.org/plugin/io.github.krm-demo.th-tool),
the Maven plugin from Maven Central. Both run th-tool of their own version in a separate JVM, in the directory of the
project (or the Maven module), so relative paths work as on the command line. What th-tool prints goes to the output
of the build, and an error fails the build with the message of th-tool.

### Gradle

```kotlin
// build.gradle.kts
plugins {
    id("io.github.krm-demo.th-tool") version "<version>"
}

repositories {
    mavenCentral()                    // where the plugin gets th-tool itself (always needed)
}

// any command line of th-tool: one string per argument, no quotes for a shell
tasks.register<org.krmdemo.thtool.gradle.ThTool>("readme") {
    args("process", "README.md.th", "--output", "README.md")
    inputs.file("README.md.th")       // Gradle cannot know what a command line reads and writes:
    outputs.file("README.md")         // declared, the task is up to date until they change
}

// a directory of templates, copied and rendered
tasks.register<org.krmdemo.thtool.gradle.ThToolProcessDir>("site") {
    inputDir = layout.projectDirectory.dir("src/site")
    outputDir = layout.buildDirectory.dir("site")
}
```

From the shell, without a task in the build: `gradle -q thTool --args="eval '1 + 2 * 3'"` (or `--args=--version`)
runs th-tool with the command line as typed after `th-tool`, quotes included, like `-Dth-tool.args` of Maven.

The plugin also adds the tasks `thToolRuntimeInfo` (this JVM and its host) and `thToolBuildInfo` (the jar of the
project, with the `java` plugin); they write into `build/reports/th-tool/`. `thTool { version = "..." }` runs another version
of th-tool than the plugin's.

### Maven

```xml
<plugin>
  <groupId>io.github.krm-demo</groupId>
  <artifactId>th-tool-maven-plugin</artifactId>
  <version><!-- version --></version>
  <executions>
    <!-- any command line of th-tool: one <arg> per argument, no quotes for a shell -->
    <execution>
      <id>readme</id>
      <phase>generate-resources</phase>
      <goals><goal>run</goal></goals>
      <configuration>
        <args><arg>process</arg><arg>README.md.th</arg><arg>--output</arg><arg>README.md</arg></args>
      </configuration>
    </execution>
    <!-- a directory of templates, copied and rendered (generate-resources by default) -->
    <execution>
      <id>site</id>
      <goals><goal>process-dir</goal></goals>
      <configuration>
        <inputDir>src/site</inputDir>
        <outputDir>${project.build.directory}/site</outputDir>
        <!-- <threads>4</threads>: files rendered at once (default: the number of processors) -->
      </configuration>
    </execution>
  </executions>
</plugin>
```

With the plugin in `pom.xml`, `mvn th-tool:run@readme` runs one execution, and
`mvn th-tool:run -Dth-tool.args="eval '1 + 2'"` any command line. Without a `pom.xml`, the full name works anywhere:
`mvn io.github.krm-demo:th-tool-maven-plugin:<version>:run -Dth-tool.args="eval '1 + 2'"`. The goal `process`
renders `<templates>` into `<output>`; `-Dth-tool.skip` skips every goal. `process-dir` renders the files in parallel,
on as many threads as there are processors: `<threads>` (or `-Dth-tool.threads=N`) sets another number, and in Gradle
the property `threads` of the task `ThToolProcessDir` does the same.

### Python

The package [th-tool](../th-tool-python/README.md) (`import th_tool`) runs the command `th-tool`: the native binary or
th-tool on the JVM, whichever it finds first (`TH_TOOL_BIN`, the environment's scripts, `PATH`). Its wheels bring the
native binary along (macOS, Linux with glibc 2.34+, Windows x64):

```bash
pip install th-tool
```

The alternative is a release from this repository (`<version>`: a release tag, like `21.58.1`):
`pip install "git+https://github.com/krm-demo/core-utils@<version>#subdirectory=th-tool-python"`. `TH_TOOL_BIN` here is the path of the program itself, like `/usr/local/bin/th-tool`; for `install.sh` of th-tool-native it is the folder to install into, like `/usr/local/bin`.

```python
import th_tool as th
th.run("eval", "1 + 2").stdout                  # any command line of th-tool, one argument each: '3\n'
th.eval("person.name", vars={"person": {"name": "Ann"}}).text   # 'Ann': a dict or a list is a variable
th.eval('cu.latex("x^2 - 1").svg()')            # in Jupyter: the formula as a picture
th.process("page.html.th", output="page.html", vars={"items": [1, 2, 3]})
```

`run` gives the finished process (`stdout`, `stderr`, `returncode`); `eval` and `process` a `Result` that Jupyter
shows as SVG or HTML. A failure raises `ThToolError` with the exit code and the message of th-tool. More:
[th-tool-python/README.md](../th-tool-python/README.md).

### JavaScript

The npm package [th-tool](../th-tool-node/README.md) runs the command `th-tool` the same way (`TH_TOOL_BIN`, the
native package `@krm-demo/th-tool-<platform>` of the npm channel, `PATH`), from Node.js 18+, as an ES module or with
`require`. It brings the native binary along for this system:

```bash
npm install th-tool
```

The alternative, from a checkout of this repository: `npm install /path/to/core-utils/th-tool-node`.

```js
import { evaluate, processTemplate, runSync } from "th-tool";
runSync(["eval", "1 + 2"]).stdout;              // any command line of th-tool, one argument each: '3\n'
(await evaluate("person.name", { vars: { person: { name: "Ann" } } })).text;   // 'Ann'
(await evaluate('cu.latex("x^2 - 1").svg()')).kind;                          // 'svg'
await processTemplate("page.html.th", { output: "page.html", vars: { items: [1, 2, 3] } });
```

`run` and `runSync` give the finished process (`stdout`, `stderr`, `exitCode`); `evaluate` and `processTemplate` (and
their `...Sync` forms) a `Result` with the text and its kind (`svg`, `html` or `text`). A failure throws `ThToolError`
with the exit code and the message of th-tool. More: [th-tool-node/README.md](../th-tool-node/README.md).

## Examples

Each example as on the command line, then (unfold it) in the other forms. The files an example reads are created by
the shell commands before `&&`: in a build, check them in or create them first.

<!-- generated:everywhere -->
### 1. A simple expression

```console
$ th-tool eval '1 + 2 * 3'
7
```

<details><summary>JBang · GitHub workflow · Gradle · Maven · Python · JavaScript</summary>

JBang:

```bash
jbang th-tool@krm-demo/core-utils eval '1 + 2 * 3'
```

A GitHub workflow:

```yaml
- uses: krm-demo/core-utils/.github/actions/th-tool@main
  with:
    args: >-
      eval '1 + 2 * 3'
```

Gradle (`build.gradle.kts`), then `./gradlew -q example1`:

```kotlin
tasks.register<org.krmdemo.thtool.gradle.ThTool>("example1") {
    args("eval", "1 + 2 * 3")
}
```

Maven (an execution of the plugin in `pom.xml`), then `mvn -q th-tool:run@example1`:

```xml
<execution>
  <id>example1</id>
  <goals><goal>run</goal></goals>
  <configuration>
    <args>
      <arg>eval</arg>
      <arg>1 + 2 * 3</arg>
    </args>
  </configuration>
</execution>
```

Python ([th-tool-python](../th-tool-python/README.md)):

```python
import th_tool as th
print(th.run("eval", "1 + 2 * 3").stdout, end="")
```

JavaScript ([th-tool-node](../th-tool-node/README.md)):

```js
import { runSync } from "th-tool";
process.stdout.write(runSync(["eval", "1 + 2 * 3"]).stdout);
```

</details>

### 2. Text with an environment variable ("world" when USER is not set)

```console
$ th-tool eval '"Hello, " + cu.env("USER", "world") + "."'
Hello, ann.
```

<details><summary>JBang · GitHub workflow · Gradle · Maven · Python · JavaScript</summary>

JBang:

```bash
jbang th-tool@krm-demo/core-utils eval '"Hello, " + cu.env("USER", "world") + "."'
```

A GitHub workflow:

```yaml
- uses: krm-demo/core-utils/.github/actions/th-tool@main
  with:
    args: >-
      eval '"Hello, " + cu.env("USER", "world") + "."'
```

Gradle (`build.gradle.kts`), then `./gradlew -q example2`:

```kotlin
tasks.register<org.krmdemo.thtool.gradle.ThTool>("example2") {
    args("eval", "\"Hello, \" + cu.env(\"USER\", \"world\") + \".\"")
}
```

Maven (an execution of the plugin in `pom.xml`), then `mvn -q th-tool:run@example2`:

```xml
<execution>
  <id>example2</id>
  <goals><goal>run</goal></goals>
  <configuration>
    <args>
      <arg>eval</arg>
      <arg>"Hello, " + cu.env("USER", "world") + "."</arg>
    </args>
  </configuration>
</execution>
```

Python ([th-tool-python](../th-tool-python/README.md)):

```python
import th_tool as th
print(th.run("eval", '"Hello, " + cu.env("USER", "world") + "."').stdout, end="")
```

JavaScript ([th-tool-node](../th-tool-node/README.md)):

```js
import { runSync } from "th-tool";
process.stdout.write(runSync(["eval", '"Hello, " + cu.env("USER", "world") + "."']).stdout);
```

</details>

### 3. An environment variable

```console
$ th-tool eval cu.env.HOME
/home/ann
```

<details><summary>JBang · GitHub workflow · Gradle · Maven · Python · JavaScript</summary>

JBang:

```bash
jbang th-tool@krm-demo/core-utils eval cu.env.HOME
```

A GitHub workflow:

```yaml
- uses: krm-demo/core-utils/.github/actions/th-tool@main
  with:
    args: >-
      eval cu.env.HOME
```

Gradle (`build.gradle.kts`), then `./gradlew -q example3`:

```kotlin
tasks.register<org.krmdemo.thtool.gradle.ThTool>("example3") {
    args("eval", "cu.env.HOME")
}
```

Maven (an execution of the plugin in `pom.xml`), then `mvn -q th-tool:run@example3`:

```xml
<execution>
  <id>example3</id>
  <goals><goal>run</goal></goals>
  <configuration>
    <args>
      <arg>eval</arg>
      <arg>cu.env.HOME</arg>
    </args>
  </configuration>
</execution>
```

Python ([th-tool-python](../th-tool-python/README.md)):

```python
import th_tool as th
print(th.run("eval", "cu.env.HOME").stdout, end="")
```

JavaScript ([th-tool-node](../th-tool-node/README.md)):

```js
import { runSync } from "th-tool";
process.stdout.write(runSync(["eval", "cu.env.HOME"]).stdout);
```

</details>

### 4. The items of PATH, one per line

```console
$ th-tool eval 'cu.env.PATH.split(cu.sys["path.separator"])'
/home/ann/.sdkman/candidates/jbang/current/bin
/usr/local/bin
/usr/bin
/bin
```

<details><summary>JBang · GitHub workflow · Gradle · Maven · Python · JavaScript</summary>

JBang:

```bash
jbang th-tool@krm-demo/core-utils eval 'cu.env.PATH.split(cu.sys["path.separator"])'
```

A GitHub workflow:

```yaml
- uses: krm-demo/core-utils/.github/actions/th-tool@main
  with:
    args: >-
      eval 'cu.env.PATH.split(cu.sys["path.separator"])'
```

Gradle (`build.gradle.kts`), then `./gradlew -q example4`:

```kotlin
tasks.register<org.krmdemo.thtool.gradle.ThTool>("example4") {
    args("eval", "cu.env.PATH.split(cu.sys[\"path.separator\"])")
}
```

Maven (an execution of the plugin in `pom.xml`), then `mvn -q th-tool:run@example4`:

```xml
<execution>
  <id>example4</id>
  <goals><goal>run</goal></goals>
  <configuration>
    <args>
      <arg>eval</arg>
      <arg>cu.env.PATH.split(cu.sys["path.separator"])</arg>
    </args>
  </configuration>
</execution>
```

Python ([th-tool-python](../th-tool-python/README.md)):

```python
import th_tool as th
print(th.run("eval", 'cu.env.PATH.split(cu.sys["path.separator"])').stdout, end="")
```

JavaScript ([th-tool-node](../th-tool-node/README.md)):

```js
import { runSync } from "th-tool";
process.stdout.write(runSync(["eval", 'cu.env.PATH.split(cu.sys["path.separator"])']).stdout);
```

</details>

### 5. The items of PATH as a YAML sequence

```console
$ th-tool eval --format yaml 'cu.env.PATH.split(cu.sys["path.separator"])'
- /home/ann/.sdkman/candidates/jbang/current/bin
- /usr/local/bin
- /usr/bin
- /bin
```

<details><summary>JBang · GitHub workflow · Gradle · Maven · Python · JavaScript</summary>

JBang:

```bash
jbang th-tool@krm-demo/core-utils eval --format yaml 'cu.env.PATH.split(cu.sys["path.separator"])'
```

A GitHub workflow:

```yaml
- uses: krm-demo/core-utils/.github/actions/th-tool@main
  with:
    args: >-
      eval --format yaml 'cu.env.PATH.split(cu.sys["path.separator"])'
```

Gradle (`build.gradle.kts`), then `./gradlew -q example5`:

```kotlin
tasks.register<org.krmdemo.thtool.gradle.ThTool>("example5") {
    args("eval", "--format", "yaml", "cu.env.PATH.split(cu.sys[\"path.separator\"])")
}
```

Maven (an execution of the plugin in `pom.xml`), then `mvn -q th-tool:run@example5`:

```xml
<execution>
  <id>example5</id>
  <goals><goal>run</goal></goals>
  <configuration>
    <args>
      <arg>eval</arg>
      <arg>--format</arg>
      <arg>yaml</arg>
      <arg>cu.env.PATH.split(cu.sys["path.separator"])</arg>
    </args>
  </configuration>
</execution>
```

Python ([th-tool-python](../th-tool-python/README.md)):

```python
import th_tool as th
print(th.run("eval", "--format", "yaml", 'cu.env.PATH.split(cu.sys["path.separator"])').stdout, end="")
```

JavaScript ([th-tool-node](../th-tool-node/README.md)):

```js
import { runSync } from "th-tool";
process.stdout.write(runSync(["eval", "--format", "yaml", 'cu.env.PATH.split(cu.sys["path.separator"])']).stdout);
```

</details>

### 6. The items of PATH as a JSON array

```console
$ th-tool eval --format json 'cu.env.PATH.split(cu.sys["path.separator"])'
[
  "/home/ann/.sdkman/candidates/jbang/current/bin",
  "/usr/local/bin",
  "/usr/bin",
  "/bin"
]
```

<details><summary>JBang · GitHub workflow · Gradle · Maven · Python · JavaScript</summary>

JBang:

```bash
jbang th-tool@krm-demo/core-utils eval --format json 'cu.env.PATH.split(cu.sys["path.separator"])'
```

A GitHub workflow:

```yaml
- uses: krm-demo/core-utils/.github/actions/th-tool@main
  with:
    args: >-
      eval --format json 'cu.env.PATH.split(cu.sys["path.separator"])'
```

Gradle (`build.gradle.kts`), then `./gradlew -q example6`:

```kotlin
tasks.register<org.krmdemo.thtool.gradle.ThTool>("example6") {
    args("eval", "--format", "json", "cu.env.PATH.split(cu.sys[\"path.separator\"])")
}
```

Maven (an execution of the plugin in `pom.xml`), then `mvn -q th-tool:run@example6`:

```xml
<execution>
  <id>example6</id>
  <goals><goal>run</goal></goals>
  <configuration>
    <args>
      <arg>eval</arg>
      <arg>--format</arg>
      <arg>json</arg>
      <arg>cu.env.PATH.split(cu.sys["path.separator"])</arg>
    </args>
  </configuration>
</execution>
```

Python ([th-tool-python](../th-tool-python/README.md)):

```python
import th_tool as th
print(th.run("eval", "--format", "json", 'cu.env.PATH.split(cu.sys["path.separator"])').stdout, end="")
```

JavaScript ([th-tool-node](../th-tool-node/README.md)):

```js
import { runSync } from "th-tool";
process.stdout.write(runSync(["eval", "--format", "json", 'cu.env.PATH.split(cu.sys["path.separator"])']).stdout);
```

</details>

### 7. A few environment variables as YAML

```console
$ th-tool eval --format yaml '#{"home": cu.env.HOME, "user": cu.env("USER", "nobody"), "shell": cu.env("SHELL", "none")}'
home: /home/ann
user: ann
shell: /bin/bash
```

<details><summary>JBang · GitHub workflow · Gradle · Maven · Python · JavaScript</summary>

JBang:

```bash
jbang th-tool@krm-demo/core-utils eval --format yaml '#{"home": cu.env.HOME, "user": cu.env("USER", "nobody"), "shell": cu.env("SHELL", "none")}'
```

A GitHub workflow:

```yaml
- uses: krm-demo/core-utils/.github/actions/th-tool@main
  with:
    args: >-
      eval --format yaml '#{"home": cu.env.HOME, "user": cu.env("USER", "nobody"), "shell": cu.env("SHELL", "none")}'
```

Gradle (`build.gradle.kts`), then `./gradlew -q example7`:

```kotlin
tasks.register<org.krmdemo.thtool.gradle.ThTool>("example7") {
    args("eval", "--format", "yaml", "#{\"home\": cu.env.HOME, \"user\": cu.env(\"USER\", \"nobody\"), \"shell\": cu.env(\"SHELL\", \"none\")}")
}
```

Maven (an execution of the plugin in `pom.xml`), then `mvn -q th-tool:run@example7`:

```xml
<execution>
  <id>example7</id>
  <goals><goal>run</goal></goals>
  <configuration>
    <args>
      <arg>eval</arg>
      <arg>--format</arg>
      <arg>yaml</arg>
      <arg>#{"home": cu.env.HOME, "user": cu.env("USER", "nobody"), "shell": cu.env("SHELL", "none")}</arg>
    </args>
  </configuration>
</execution>
```

Python ([th-tool-python](../th-tool-python/README.md)):

```python
import th_tool as th
print(th.run("eval", "--format", "yaml", '#{"home": cu.env.HOME, "user": cu.env("USER", "nobody"), "shell": cu.env("SHELL", "none")}').stdout, end="")
```

JavaScript ([th-tool-node](../th-tool-node/README.md)):

```js
import { runSync } from "th-tool";
process.stdout.write(runSync(["eval", "--format", "yaml", '#{"home": cu.env.HOME, "user": cu.env("USER", "nobody"), "shell": cu.env("SHELL", "none")}']).stdout);
```

</details>

### 8. System properties as JSON: path lists of cu.sys and cu.env are arrays (--no-split-paths: strings)

```console
$ th-tool eval --only '$["java.class.path"]' --only '$["os.name"]' cu.sys
{
  "java.class.path": [
    "/home/ann/.m2/repository/io/github/krm-demo/th-tool/21.48.1/th-tool-21.48.1.jar"
  ],
  "os.name": "Linux"
}
```

<details><summary>JBang · GitHub workflow · Gradle · Maven · Python · JavaScript</summary>

JBang:

```bash
jbang th-tool@krm-demo/core-utils eval --only '$["java.class.path"]' --only '$["os.name"]' cu.sys
```

A GitHub workflow:

```yaml
- uses: krm-demo/core-utils/.github/actions/th-tool@main
  with:
    args: >-
      eval --only '$["java.class.path"]' --only '$["os.name"]' cu.sys
```

Gradle (`build.gradle.kts`), then `./gradlew -q example8`:

```kotlin
tasks.register<org.krmdemo.thtool.gradle.ThTool>("example8") {
    args("eval", "--only", "\$[\"java.class.path\"]", "--only", "\$[\"os.name\"]", "cu.sys")
}
```

Maven (an execution of the plugin in `pom.xml`), then `mvn -q th-tool:run@example8`:

```xml
<execution>
  <id>example8</id>
  <goals><goal>run</goal></goals>
  <configuration>
    <args>
      <arg>eval</arg>
      <arg>--only</arg>
      <arg>$["java.class.path"]</arg>
      <arg>--only</arg>
      <arg>$["os.name"]</arg>
      <arg>cu.sys</arg>
    </args>
  </configuration>
</execution>
```

Python ([th-tool-python](../th-tool-python/README.md)):

```python
import th_tool as th
print(th.run("eval", "--only", '$["java.class.path"]', "--only", '$["os.name"]', "cu.sys").stdout, end="")
```

JavaScript ([th-tool-node](../th-tool-node/README.md)):

```js
import { runSync } from "th-tool";
process.stdout.write(runSync(["eval", "--only", '$["java.class.path"]', "--only", '$["os.name"]', "cu.sys"]).stdout);
```

</details>

### 9. System properties of the JVM

```console
$ th-tool eval 'cu.sys["java.version"] + " on " + cu.sys["os.name"]'
25.0.1 on Linux
```

<details><summary>JBang · GitHub workflow · Gradle · Maven · Python · JavaScript</summary>

JBang:

```bash
jbang th-tool@krm-demo/core-utils eval 'cu.sys["java.version"] + " on " + cu.sys["os.name"]'
```

A GitHub workflow:

```yaml
- uses: krm-demo/core-utils/.github/actions/th-tool@main
  with:
    args: >-
      eval 'cu.sys["java.version"] + " on " + cu.sys["os.name"]'
```

Gradle (`build.gradle.kts`), then `./gradlew -q example9`:

```kotlin
tasks.register<org.krmdemo.thtool.gradle.ThTool>("example9") {
    args("eval", "cu.sys[\"java.version\"] + \" on \" + cu.sys[\"os.name\"]")
}
```

Maven (an execution of the plugin in `pom.xml`), then `mvn -q th-tool:run@example9`:

```xml
<execution>
  <id>example9</id>
  <goals><goal>run</goal></goals>
  <configuration>
    <args>
      <arg>eval</arg>
      <arg>cu.sys["java.version"] + " on " + cu.sys["os.name"]</arg>
    </args>
  </configuration>
</execution>
```

Python ([th-tool-python](../th-tool-python/README.md)):

```python
import th_tool as th
print(th.run("eval", 'cu.sys["java.version"] + " on " + cu.sys["os.name"]').stdout, end="")
```

JavaScript ([th-tool-node](../th-tool-node/README.md)):

```js
import { runSync } from "th-tool";
process.stdout.write(runSync(["eval", 'cu.sys["java.version"] + " on " + cu.sys["os.name"]']).stdout);
```

</details>

### 10. A LaTeX formula as plain text

```console
$ th-tool eval 'cu.latex("x^2 - 1")'
x² − 1
```

<details><summary>JBang · GitHub workflow · Gradle · Maven · Python · JavaScript</summary>

JBang:

```bash
jbang th-tool@krm-demo/core-utils eval 'cu.latex("x^2 - 1")'
```

A GitHub workflow:

```yaml
- uses: krm-demo/core-utils/.github/actions/th-tool@main
  with:
    args: >-
      eval 'cu.latex("x^2 - 1")'
```

Gradle (`build.gradle.kts`), then `./gradlew -q example10`:

```kotlin
tasks.register<org.krmdemo.thtool.gradle.ThTool>("example10") {
    args("eval", "cu.latex(\"x^2 - 1\")")
}
```

Maven (an execution of the plugin in `pom.xml`), then `mvn -q th-tool:run@example10`:

```xml
<execution>
  <id>example10</id>
  <goals><goal>run</goal></goals>
  <configuration>
    <args>
      <arg>eval</arg>
      <arg>cu.latex("x^2 - 1")</arg>
    </args>
  </configuration>
</execution>
```

Python ([th-tool-python](../th-tool-python/README.md)):

```python
import th_tool as th
print(th.run("eval", 'cu.latex("x^2 - 1")').stdout, end="")
```

JavaScript ([th-tool-node](../th-tool-node/README.md)):

```js
import { runSync } from "th-tool";
process.stdout.write(runSync(["eval", 'cu.latex("x^2 - 1")']).stdout);
```

</details>

### 11. A LaTeX formula as plain text (a LaTeX backslash is written twice)

```console
$ th-tool eval 'cu.latex("e^{i\\pi} + 1 = 0")'
e^(iπ) + 1 = 0
```

<details><summary>JBang · GitHub workflow · Gradle · Maven · Python · JavaScript</summary>

JBang:

```bash
jbang th-tool@krm-demo/core-utils eval 'cu.latex("e^{i\\pi} + 1 = 0")'
```

A GitHub workflow:

```yaml
- uses: krm-demo/core-utils/.github/actions/th-tool@main
  with:
    args: >-
      eval 'cu.latex("e^{i\\pi} + 1 = 0")'
```

Gradle (`build.gradle.kts`), then `./gradlew -q example11`:

```kotlin
tasks.register<org.krmdemo.thtool.gradle.ThTool>("example11") {
    args("eval", "cu.latex(\"e^{i\\\\pi} + 1 = 0\")")
}
```

Maven (an execution of the plugin in `pom.xml`), then `mvn -q th-tool:run@example11`:

```xml
<execution>
  <id>example11</id>
  <goals><goal>run</goal></goals>
  <configuration>
    <args>
      <arg>eval</arg>
      <arg>cu.latex("e^{i\\pi} + 1 = 0")</arg>
    </args>
  </configuration>
</execution>
```

Python ([th-tool-python](../th-tool-python/README.md)):

```python
import th_tool as th
print(th.run("eval", 'cu.latex("e^{i\\\\pi} + 1 = 0")').stdout, end="")
```

JavaScript ([th-tool-node](../th-tool-node/README.md)):

```js
import { runSync } from "th-tool";
process.stdout.write(runSync(["eval", 'cu.latex("e^{i\\\\pi} + 1 = 0")']).stdout);
```

</details>

### 12. A root with a real bar: a line of _ above (.ansi() lets the terminal draw it, .overline() the font)

```console
$ th-tool eval 'cu.latex("x = \\frac{-b \\pm \\sqrt{b^2 - 4ac}}{2a}").twoLine()'
           ________
x = (−b ± √b² − 4ac)/2a
```

<details><summary>JBang · GitHub workflow · Gradle · Maven · Python · JavaScript</summary>

JBang:

```bash
jbang th-tool@krm-demo/core-utils eval 'cu.latex("x = \\frac{-b \\pm \\sqrt{b^2 - 4ac}}{2a}").twoLine()'
```

A GitHub workflow:

```yaml
- uses: krm-demo/core-utils/.github/actions/th-tool@main
  with:
    args: >-
      eval 'cu.latex("x = \\frac{-b \\pm \\sqrt{b^2 - 4ac}}{2a}").twoLine()'
```

Gradle (`build.gradle.kts`), then `./gradlew -q example12`:

```kotlin
tasks.register<org.krmdemo.thtool.gradle.ThTool>("example12") {
    args("eval", "cu.latex(\"x = \\\\frac{-b \\\\pm \\\\sqrt{b^2 - 4ac}}{2a}\").twoLine()")
}
```

Maven (an execution of the plugin in `pom.xml`), then `mvn -q th-tool:run@example12`:

```xml
<execution>
  <id>example12</id>
  <goals><goal>run</goal></goals>
  <configuration>
    <args>
      <arg>eval</arg>
      <arg>cu.latex("x = \\frac{-b \\pm \\sqrt{b^2 - 4ac}}{2a}").twoLine()</arg>
    </args>
  </configuration>
</execution>
```

Python ([th-tool-python](../th-tool-python/README.md)):

```python
import th_tool as th
print(th.run("eval", 'cu.latex("x = \\\\frac{-b \\\\pm \\\\sqrt{b^2 - 4ac}}{2a}").twoLine()').stdout, end="")
```

JavaScript ([th-tool-node](../th-tool-node/README.md)):

```js
import { runSync } from "th-tool";
process.stdout.write(runSync(["eval", 'cu.latex("x = \\\\frac{-b \\\\pm \\\\sqrt{b^2 - 4ac}}{2a}").twoLine()']).stdout);
```

</details>

### 13. A map and a list as JSON (colored on a terminal)

```console
$ th-tool eval --format json '#{"name": "Ann", "langs": {"Java", "Kotlin"}}'
{
  "name": "Ann",
  "langs": [
    "Java",
    "Kotlin"
  ]
}
```

<details><summary>JBang · GitHub workflow · Gradle · Maven · Python · JavaScript</summary>

JBang:

```bash
jbang th-tool@krm-demo/core-utils eval --format json '#{"name": "Ann", "langs": {"Java", "Kotlin"}}'
```

A GitHub workflow:

```yaml
- uses: krm-demo/core-utils/.github/actions/th-tool@main
  with:
    args: >-
      eval --format json '#{"name": "Ann", "langs": {"Java", "Kotlin"}}'
```

Gradle (`build.gradle.kts`), then `./gradlew -q example13`:

```kotlin
tasks.register<org.krmdemo.thtool.gradle.ThTool>("example13") {
    args("eval", "--format", "json", "#{\"name\": \"Ann\", \"langs\": {\"Java\", \"Kotlin\"}}")
}
```

Maven (an execution of the plugin in `pom.xml`), then `mvn -q th-tool:run@example13`:

```xml
<execution>
  <id>example13</id>
  <goals><goal>run</goal></goals>
  <configuration>
    <args>
      <arg>eval</arg>
      <arg>--format</arg>
      <arg>json</arg>
      <arg>#{"name": "Ann", "langs": {"Java", "Kotlin"}}</arg>
    </args>
  </configuration>
</execution>
```

Python ([th-tool-python](../th-tool-python/README.md)):

```python
import th_tool as th
print(th.run("eval", "--format", "json", '#{"name": "Ann", "langs": {"Java", "Kotlin"}}').stdout, end="")
```

JavaScript ([th-tool-node](../th-tool-node/README.md)):

```js
import { runSync } from "th-tool";
process.stdout.write(runSync(["eval", "--format", "json", '#{"name": "Ann", "langs": {"Java", "Kotlin"}}']).stdout);
```

</details>

### 14. The runtime (Java, OS, host, CI) as YAML

```console
$ th-tool eval --format yaml cu.rt
hostName: my-laptop
userName: ann
osName: Linux (amd64)
javaVersion: 25.0.1+8-LTS
...
```

<details><summary>JBang · GitHub workflow · Gradle · Maven · Python · JavaScript</summary>

JBang:

```bash
jbang th-tool@krm-demo/core-utils eval --format yaml cu.rt
```

A GitHub workflow:

```yaml
- uses: krm-demo/core-utils/.github/actions/th-tool@main
  with:
    args: >-
      eval --format yaml cu.rt
```

Gradle (`build.gradle.kts`), then `./gradlew -q example14`:

```kotlin
tasks.register<org.krmdemo.thtool.gradle.ThTool>("example14") {
    args("eval", "--format", "yaml", "cu.rt")
}
```

Maven (an execution of the plugin in `pom.xml`), then `mvn -q th-tool:run@example14`:

```xml
<execution>
  <id>example14</id>
  <goals><goal>run</goal></goals>
  <configuration>
    <args>
      <arg>eval</arg>
      <arg>--format</arg>
      <arg>yaml</arg>
      <arg>cu.rt</arg>
    </args>
  </configuration>
</execution>
```

Python ([th-tool-python](../th-tool-python/README.md)):

```python
import th_tool as th
print(th.run("eval", "--format", "yaml", "cu.rt").stdout, end="")
```

JavaScript ([th-tool-node](../th-tool-node/README.md)):

```js
import { runSync } from "th-tool";
process.stdout.write(runSync(["eval", "--format", "yaml", "cu.rt"]).stdout);
```

</details>

### 15. The same without colors (also when NO_COLOR is set, or the output is not a terminal)

```console
$ th-tool --color never eval --format yaml '#{"name": "Ann", "age": 7}'
name: Ann
age: 7
```

<details><summary>JBang · GitHub workflow · Gradle · Maven · Python · JavaScript</summary>

JBang:

```bash
jbang th-tool@krm-demo/core-utils --color never eval --format yaml '#{"name": "Ann", "age": 7}'
```

A GitHub workflow:

```yaml
- uses: krm-demo/core-utils/.github/actions/th-tool@main
  with:
    args: >-
      --color never eval --format yaml '#{"name": "Ann", "age": 7}'
```

Gradle (`build.gradle.kts`), then `./gradlew -q example15`:

```kotlin
tasks.register<org.krmdemo.thtool.gradle.ThTool>("example15") {
    args("--color", "never", "eval", "--format", "yaml", "#{\"name\": \"Ann\", \"age\": 7}")
}
```

Maven (an execution of the plugin in `pom.xml`), then `mvn -q th-tool:run@example15`:

```xml
<execution>
  <id>example15</id>
  <goals><goal>run</goal></goals>
  <configuration>
    <args>
      <arg>--color</arg>
      <arg>never</arg>
      <arg>eval</arg>
      <arg>--format</arg>
      <arg>yaml</arg>
      <arg>#{"name": "Ann", "age": 7}</arg>
    </args>
  </configuration>
</execution>
```

Python ([th-tool-python](../th-tool-python/README.md)):

```python
import th_tool as th
print(th.run("--color", "never", "eval", "--format", "yaml", '#{"name": "Ann", "age": 7}').stdout, end="")
```

JavaScript ([th-tool-node](../th-tool-node/README.md)):

```js
import { runSync } from "th-tool";
process.stdout.write(runSync(["--color", "never", "eval", "--format", "yaml", '#{"name": "Ann", "age": 7}']).stdout);
```

</details>

### 16. A YAML picture: SVG, the same in every browser and on GitHub

```console
$ th-tool eval --format yaml-svg --output person.svg '#{"name": "Ann", "age": 7}'
wrote person.svg
```

<details><summary>JBang · GitHub workflow · Gradle · Maven · Python · JavaScript</summary>

JBang:

```bash
jbang th-tool@krm-demo/core-utils eval --format yaml-svg --output person.svg '#{"name": "Ann", "age": 7}'
```

A GitHub workflow:

```yaml
- uses: krm-demo/core-utils/.github/actions/th-tool@main
  with:
    args: >-
      eval --format yaml-svg --output person.svg '#{"name": "Ann", "age": 7}'
```

Gradle (`build.gradle.kts`), then `./gradlew -q example16`:

```kotlin
tasks.register<org.krmdemo.thtool.gradle.ThTool>("example16") {
    args("eval", "--format", "yaml-svg", "--output", "person.svg", "#{\"name\": \"Ann\", \"age\": 7}")
}
```

Maven (an execution of the plugin in `pom.xml`), then `mvn -q th-tool:run@example16`:

```xml
<execution>
  <id>example16</id>
  <goals><goal>run</goal></goals>
  <configuration>
    <args>
      <arg>eval</arg>
      <arg>--format</arg>
      <arg>yaml-svg</arg>
      <arg>--output</arg>
      <arg>person.svg</arg>
      <arg>#{"name": "Ann", "age": 7}</arg>
    </args>
  </configuration>
</execution>
```

Python ([th-tool-python](../th-tool-python/README.md)):

```python
import th_tool as th
th.run("eval", "--format", "yaml-svg", "--output", "person.svg", '#{"name": "Ann", "age": 7}')  # writes person.svg
```

JavaScript ([th-tool-node](../th-tool-node/README.md)):

```js
import { runSync } from "th-tool";
runSync(["eval", "--format", "yaml-svg", "--output", "person.svg", '#{"name": "Ann", "age": 7}']);  // writes person.svg
```

</details>

### 17. Colored JSON as an HTML page

```console
$ th-tool eval --format json-html --output person.html '#{"name": "Ann", "age": 7}'
wrote person.html
```

<details><summary>JBang · GitHub workflow · Gradle · Maven · Python · JavaScript</summary>

JBang:

```bash
jbang th-tool@krm-demo/core-utils eval --format json-html --output person.html '#{"name": "Ann", "age": 7}'
```

A GitHub workflow:

```yaml
- uses: krm-demo/core-utils/.github/actions/th-tool@main
  with:
    args: >-
      eval --format json-html --output person.html '#{"name": "Ann", "age": 7}'
```

Gradle (`build.gradle.kts`), then `./gradlew -q example17`:

```kotlin
tasks.register<org.krmdemo.thtool.gradle.ThTool>("example17") {
    args("eval", "--format", "json-html", "--output", "person.html", "#{\"name\": \"Ann\", \"age\": 7}")
}
```

Maven (an execution of the plugin in `pom.xml`), then `mvn -q th-tool:run@example17`:

```xml
<execution>
  <id>example17</id>
  <goals><goal>run</goal></goals>
  <configuration>
    <args>
      <arg>eval</arg>
      <arg>--format</arg>
      <arg>json-html</arg>
      <arg>--output</arg>
      <arg>person.html</arg>
      <arg>#{"name": "Ann", "age": 7}</arg>
    </args>
  </configuration>
</execution>
```

Python ([th-tool-python](../th-tool-python/README.md)):

```python
import th_tool as th
th.run("eval", "--format", "json-html", "--output", "person.html", '#{"name": "Ann", "age": 7}')  # writes person.html
```

JavaScript ([th-tool-node](../th-tool-node/README.md)):

```js
import { runSync } from "th-tool";
runSync(["eval", "--format", "json-html", "--output", "person.html", '#{"name": "Ann", "age": 7}']);  // writes person.html
```

</details>

### 18. Only what JsonPaths select (--except leaves it out)

```console
$ th-tool eval --format json --only '$.name' --only '$.langs[0]' '#{"name": "Ann", "age": 7, "langs": {"Java", "Kotlin"}}'
{
  "name": "Ann",
  "langs": [
    "Java"
  ]
}
```

<details><summary>JBang · GitHub workflow · Gradle · Maven · Python · JavaScript</summary>

JBang:

```bash
jbang th-tool@krm-demo/core-utils eval --format json --only '$.name' --only '$.langs[0]' '#{"name": "Ann", "age": 7, "langs": {"Java", "Kotlin"}}'
```

A GitHub workflow:

```yaml
- uses: krm-demo/core-utils/.github/actions/th-tool@main
  with:
    args: >-
      eval --format json --only '$.name' --only '$.langs[0]' '#{"name": "Ann", "age": 7, "langs": {"Java", "Kotlin"}}'
```

Gradle (`build.gradle.kts`), then `./gradlew -q example18`:

```kotlin
tasks.register<org.krmdemo.thtool.gradle.ThTool>("example18") {
    args("eval", "--format", "json", "--only", "\$.name", "--only", "\$.langs[0]", "#{\"name\": \"Ann\", \"age\": 7, \"langs\": {\"Java\", \"Kotlin\"}}")
}
```

Maven (an execution of the plugin in `pom.xml`), then `mvn -q th-tool:run@example18`:

```xml
<execution>
  <id>example18</id>
  <goals><goal>run</goal></goals>
  <configuration>
    <args>
      <arg>eval</arg>
      <arg>--format</arg>
      <arg>json</arg>
      <arg>--only</arg>
      <arg>$.name</arg>
      <arg>--only</arg>
      <arg>$.langs[0]</arg>
      <arg>#{"name": "Ann", "age": 7, "langs": {"Java", "Kotlin"}}</arg>
    </args>
  </configuration>
</execution>
```

Python ([th-tool-python](../th-tool-python/README.md)):

```python
import th_tool as th
print(th.run("eval", "--format", "json", "--only", "$.name", "--only", "$.langs[0]", '#{"name": "Ann", "age": 7, "langs": {"Java", "Kotlin"}}').stdout, end="")
```

JavaScript ([th-tool-node](../th-tool-node/README.md)):

```js
import { runSync } from "th-tool";
process.stdout.write(runSync(["eval", "--format", "json", "--only", "$.name", "--only", "$.langs[0]", '#{"name": "Ann", "age": 7, "langs": {"Java", "Kotlin"}}']).stdout);
```

</details>

### 19. A picture with what a JsonPath selects highlighted

```console
$ th-tool eval --format yaml-svg --output todo.svg --highlight '$.todo[?(@.done == false)].task' '#{"todo": {#{"task": "build", "done": true}, #{"task": "deploy", "done": false}}}'
wrote todo.svg
```

<details><summary>JBang · GitHub workflow · Gradle · Maven · Python · JavaScript</summary>

JBang:

```bash
jbang th-tool@krm-demo/core-utils eval --format yaml-svg --output todo.svg --highlight '$.todo[?(@.done == false)].task' '#{"todo": {#{"task": "build", "done": true}, #{"task": "deploy", "done": false}}}'
```

A GitHub workflow:

```yaml
- uses: krm-demo/core-utils/.github/actions/th-tool@main
  with:
    args: >-
      eval --format yaml-svg --output todo.svg --highlight '$.todo[?(@.done == false)].task' '#{"todo": {#{"task": "build", "done": true}, #{"task": "deploy", "done": false}}}'
```

Gradle (`build.gradle.kts`), then `./gradlew -q example19`:

```kotlin
tasks.register<org.krmdemo.thtool.gradle.ThTool>("example19") {
    args("eval", "--format", "yaml-svg", "--output", "todo.svg", "--highlight", "\$.todo[?(@.done == false)].task", "#{\"todo\": {#{\"task\": \"build\", \"done\": true}, #{\"task\": \"deploy\", \"done\": false}}}")
}
```

Maven (an execution of the plugin in `pom.xml`), then `mvn -q th-tool:run@example19`:

```xml
<execution>
  <id>example19</id>
  <goals><goal>run</goal></goals>
  <configuration>
    <args>
      <arg>eval</arg>
      <arg>--format</arg>
      <arg>yaml-svg</arg>
      <arg>--output</arg>
      <arg>todo.svg</arg>
      <arg>--highlight</arg>
      <arg>$.todo[?(@.done == false)].task</arg>
      <arg>#{"todo": {#{"task": "build", "done": true}, #{"task": "deploy", "done": false}}}</arg>
    </args>
  </configuration>
</execution>
```

Python ([th-tool-python](../th-tool-python/README.md)):

```python
import th_tool as th
th.run("eval", "--format", "yaml-svg", "--output", "todo.svg", "--highlight", "$.todo[?(@.done == false)].task", '#{"todo": {#{"task": "build", "done": true}, #{"task": "deploy", "done": false}}}')  # writes todo.svg
```

JavaScript ([th-tool-node](../th-tool-node/README.md)):

```js
import { runSync } from "th-tool";
runSync(["eval", "--format", "yaml-svg", "--output", "todo.svg", "--highlight", "$.todo[?(@.done == false)].task", '#{"todo": {#{"task": "build", "done": true}, #{"task": "deploy", "done": false}}}']);  // writes todo.svg
```

</details>

### 20. Where a name of cu comes from

```console
$ th-tool eval 'cu.which("capitalize")'
cu.capitalize(...) picks by the arguments one of (earlier wins a tie):
  StringUtils.capitalize(String) : String
  WordUtils.capitalize(String, char[]) : String
...
```

<details><summary>JBang · GitHub workflow · Gradle · Maven · Python · JavaScript</summary>

JBang:

```bash
jbang th-tool@krm-demo/core-utils eval 'cu.which("capitalize")'
```

A GitHub workflow:

```yaml
- uses: krm-demo/core-utils/.github/actions/th-tool@main
  with:
    args: >-
      eval 'cu.which("capitalize")'
```

Gradle (`build.gradle.kts`), then `./gradlew -q example20`:

```kotlin
tasks.register<org.krmdemo.thtool.gradle.ThTool>("example20") {
    args("eval", "cu.which(\"capitalize\")")
}
```

Maven (an execution of the plugin in `pom.xml`), then `mvn -q th-tool:run@example20`:

```xml
<execution>
  <id>example20</id>
  <goals><goal>run</goal></goals>
  <configuration>
    <args>
      <arg>eval</arg>
      <arg>cu.which("capitalize")</arg>
    </args>
  </configuration>
</execution>
```

Python ([th-tool-python](../th-tool-python/README.md)):

```python
import th_tool as th
print(th.run("eval", 'cu.which("capitalize")').stdout, end="")
```

JavaScript ([th-tool-node](../th-tool-node/README.md)):

```js
import { runSync } from "th-tool";
process.stdout.write(runSync(["eval", 'cu.which("capitalize")']).stdout);
```

</details>

### 21. Everything that cu has, with signatures

```console
$ th-tool eval cu.help
cu: 635 function names from 41 utility classes
  cu.name(...) finds a method in any of them; cu.Namespace.name(...) picks one class;
...
```

<details><summary>JBang · GitHub workflow · Gradle · Maven · Python · JavaScript</summary>

JBang:

```bash
jbang th-tool@krm-demo/core-utils eval cu.help
```

A GitHub workflow:

```yaml
- uses: krm-demo/core-utils/.github/actions/th-tool@main
  with:
    args: >-
      eval cu.help
```

Gradle (`build.gradle.kts`), then `./gradlew -q example21`:

```kotlin
tasks.register<org.krmdemo.thtool.gradle.ThTool>("example21") {
    args("eval", "cu.help")
}
```

Maven (an execution of the plugin in `pom.xml`), then `mvn -q th-tool:run@example21`:

```xml
<execution>
  <id>example21</id>
  <goals><goal>run</goal></goals>
  <configuration>
    <args>
      <arg>eval</arg>
      <arg>cu.help</arg>
    </args>
  </configuration>
</execution>
```

Python ([th-tool-python](../th-tool-python/README.md)):

```python
import th_tool as th
print(th.run("eval", "cu.help").stdout, end="")
```

JavaScript ([th-tool-node](../th-tool-node/README.md)):

```js
import { runSync } from "th-tool";
process.stdout.write(runSync(["eval", "cu.help"]).stdout);
```

</details>

### 22. Render a template to the standard output

```console
$ echo 'Hello, [(${cu.env("USER", "world")})]!' > hello.txt && th-tool process hello.txt
Hello, ann!
```

<details><summary>JBang · GitHub workflow · Gradle · Maven · Python · JavaScript</summary>

First the files it reads (in a shell, or check them in):

```bash
echo 'Hello, [(${cu.env("USER", "world")})]!' > hello.txt
```

JBang:

```bash
jbang th-tool@krm-demo/core-utils process hello.txt
```

A GitHub workflow:

```yaml
- uses: krm-demo/core-utils/.github/actions/th-tool@main
  with:
    args: >-
      process hello.txt
```

Gradle (`build.gradle.kts`), then `./gradlew -q example22`:

```kotlin
tasks.register<org.krmdemo.thtool.gradle.ThTool>("example22") {
    args("process", "hello.txt")
}
```

Maven (an execution of the plugin in `pom.xml`), then `mvn -q th-tool:run@example22`:

```xml
<execution>
  <id>example22</id>
  <goals><goal>run</goal></goals>
  <configuration>
    <args>
      <arg>process</arg>
      <arg>hello.txt</arg>
    </args>
  </configuration>
</execution>
```

Python ([th-tool-python](../th-tool-python/README.md)):

```python
import th_tool as th
print(th.run("process", "hello.txt").stdout, end="")
```

JavaScript ([th-tool-node](../th-tool-node/README.md)):

```js
import { runSync } from "th-tool";
process.stdout.write(runSync(["process", "hello.txt"]).stdout);
```

</details>

### 23. Render a template into a file

```console
$ echo '<h1>Hello, [(${cu.env("USER", "world")})]!</h1>' > page.html.th && th-tool process page.html.th --output page.html
wrote page.html
```

<details><summary>JBang · GitHub workflow · Gradle · Maven · Python · JavaScript</summary>

First the files it reads (in a shell, or check them in):

```bash
echo '<h1>Hello, [(${cu.env("USER", "world")})]!</h1>' > page.html.th
```

JBang:

```bash
jbang th-tool@krm-demo/core-utils process page.html.th --output page.html
```

A GitHub workflow:

```yaml
- uses: krm-demo/core-utils/.github/actions/th-tool@main
  with:
    args: >-
      process page.html.th --output page.html
```

Gradle (`build.gradle.kts`), then `./gradlew -q example23`:

```kotlin
tasks.register<org.krmdemo.thtool.gradle.ThTool>("example23") {
    args("process", "page.html.th", "--output", "page.html")
}
```

Maven (an execution of the plugin in `pom.xml`), then `mvn -q th-tool:run@example23`:

```xml
<execution>
  <id>example23</id>
  <goals><goal>run</goal></goals>
  <configuration>
    <args>
      <arg>process</arg>
      <arg>page.html.th</arg>
      <arg>--output</arg>
      <arg>page.html</arg>
    </args>
  </configuration>
</execution>
```

Python ([th-tool-python](../th-tool-python/README.md)):

```python
import th_tool as th
th.run("process", "page.html.th", "--output", "page.html")  # writes page.html
```

JavaScript ([th-tool-node](../th-tool-node/README.md)):

```js
import { runSync } from "th-tool";
runSync(["process", "page.html.th", "--output", "page.html"]);  // writes page.html
```

</details>

### 24. A JSON file as the variable person

```console
$ echo '{"name": "Ann"}' > person.json && th-tool --var-file person=person.json eval person.name
Ann
```

<details><summary>JBang · GitHub workflow · Gradle · Maven · Python · JavaScript</summary>

First the files it reads (in a shell, or check them in):

```bash
echo '{"name": "Ann"}' > person.json
```

JBang:

```bash
jbang th-tool@krm-demo/core-utils --var-file person=person.json eval person.name
```

A GitHub workflow:

```yaml
- uses: krm-demo/core-utils/.github/actions/th-tool@main
  with:
    args: >-
      --var-file person=person.json eval person.name
```

Gradle (`build.gradle.kts`), then `./gradlew -q example24`:

```kotlin
tasks.register<org.krmdemo.thtool.gradle.ThTool>("example24") {
    args("--var-file", "person=person.json", "eval", "person.name")
}
```

Maven (an execution of the plugin in `pom.xml`), then `mvn -q th-tool:run@example24`:

```xml
<execution>
  <id>example24</id>
  <goals><goal>run</goal></goals>
  <configuration>
    <args>
      <arg>--var-file</arg>
      <arg>person=person.json</arg>
      <arg>eval</arg>
      <arg>person.name</arg>
    </args>
  </configuration>
</execution>
```

Python ([th-tool-python](../th-tool-python/README.md)):

```python
import th_tool as th
print(th.run("--var-file", "person=person.json", "eval", "person.name").stdout, end="")
```

JavaScript ([th-tool-node](../th-tool-node/README.md)):

```js
import { runSync } from "th-tool";
process.stdout.write(runSync(["--var-file", "person=person.json", "eval", "person.name"]).stdout);
```

</details>

### 25. A YAML file as the variable person

```console
$ echo '{name: Ann, langs: [Java, Kotlin]}' > person.yaml && th-tool --var-file person=person.yaml eval 'person.langs[1]'
Kotlin
```

<details><summary>JBang · GitHub workflow · Gradle · Maven · Python · JavaScript</summary>

First the files it reads (in a shell, or check them in):

```bash
echo '{name: Ann, langs: [Java, Kotlin]}' > person.yaml
```

JBang:

```bash
jbang th-tool@krm-demo/core-utils --var-file person=person.yaml eval 'person.langs[1]'
```

A GitHub workflow:

```yaml
- uses: krm-demo/core-utils/.github/actions/th-tool@main
  with:
    args: >-
      --var-file person=person.yaml eval 'person.langs[1]'
```

Gradle (`build.gradle.kts`), then `./gradlew -q example25`:

```kotlin
tasks.register<org.krmdemo.thtool.gradle.ThTool>("example25") {
    args("--var-file", "person=person.yaml", "eval", "person.langs[1]")
}
```

Maven (an execution of the plugin in `pom.xml`), then `mvn -q th-tool:run@example25`:

```xml
<execution>
  <id>example25</id>
  <goals><goal>run</goal></goals>
  <configuration>
    <args>
      <arg>--var-file</arg>
      <arg>person=person.yaml</arg>
      <arg>eval</arg>
      <arg>person.langs[1]</arg>
    </args>
  </configuration>
</execution>
```

Python ([th-tool-python](../th-tool-python/README.md)):

```python
import th_tool as th
print(th.run("--var-file", "person=person.yaml", "eval", "person.langs[1]").stdout, end="")
```

JavaScript ([th-tool-node](../th-tool-node/README.md)):

```js
import { runSync } from "th-tool";
process.stdout.write(runSync(["--var-file", "person=person.yaml", "eval", "person.langs[1]"]).stdout);
```

</details>

### 26. An XML file: attributes and elements are properties, repeated elements a list

```console
$ echo '<person name="Ann"><lang>Java</lang><lang>Kotlin</lang></person>' > person.xml && th-tool --var-file person=person.xml eval 'person.name + ": " + person.lang[1]'
Ann: Kotlin
```

<details><summary>JBang · GitHub workflow · Gradle · Maven · Python · JavaScript</summary>

First the files it reads (in a shell, or check them in):

```bash
echo '<person name="Ann"><lang>Java</lang><lang>Kotlin</lang></person>' > person.xml
```

JBang:

```bash
jbang th-tool@krm-demo/core-utils --var-file person=person.xml eval 'person.name + ": " + person.lang[1]'
```

A GitHub workflow:

```yaml
- uses: krm-demo/core-utils/.github/actions/th-tool@main
  with:
    args: >-
      --var-file person=person.xml eval 'person.name + ": " + person.lang[1]'
```

Gradle (`build.gradle.kts`), then `./gradlew -q example26`:

```kotlin
tasks.register<org.krmdemo.thtool.gradle.ThTool>("example26") {
    args("--var-file", "person=person.xml", "eval", "person.name + \": \" + person.lang[1]")
}
```

Maven (an execution of the plugin in `pom.xml`), then `mvn -q th-tool:run@example26`:

```xml
<execution>
  <id>example26</id>
  <goals><goal>run</goal></goals>
  <configuration>
    <args>
      <arg>--var-file</arg>
      <arg>person=person.xml</arg>
      <arg>eval</arg>
      <arg>person.name + ": " + person.lang[1]</arg>
    </args>
  </configuration>
</execution>
```

Python ([th-tool-python](../th-tool-python/README.md)):

```python
import th_tool as th
print(th.run("--var-file", "person=person.xml", "eval", 'person.name + ": " + person.lang[1]').stdout, end="")
```

JavaScript ([th-tool-node](../th-tool-node/README.md)):

```js
import { runSync } from "th-tool";
process.stdout.write(runSync(["--var-file", "person=person.xml", "eval", 'person.name + ": " + person.lang[1]']).stdout);
```

</details>

### 27. A template with a JSON variable, into a directory (without .th)

```console
$ echo '{"name": "Ann"}' > person.json && echo '<p>[(${person.name})]</p>' > card.html.th && th-tool process --var-file person=person.json --output public/ card.html.th
wrote public/card.html
```

<details><summary>JBang · GitHub workflow · Gradle · Maven · Python · JavaScript</summary>

First the files it reads (in a shell, or check them in):

```bash
echo '{"name": "Ann"}' > person.json && echo '<p>[(${person.name})]</p>' > card.html.th
```

JBang:

```bash
jbang th-tool@krm-demo/core-utils process --var-file person=person.json --output public/ card.html.th
```

A GitHub workflow:

```yaml
- uses: krm-demo/core-utils/.github/actions/th-tool@main
  with:
    args: >-
      process --var-file person=person.json --output public/ card.html.th
```

Gradle (`build.gradle.kts`), then `./gradlew -q example27`:

```kotlin
tasks.register<org.krmdemo.thtool.gradle.ThTool>("example27") {
    args("process", "--var-file", "person=person.json", "--output", "public/", "card.html.th")
}
```

Maven (an execution of the plugin in `pom.xml`), then `mvn -q th-tool:run@example27`:

```xml
<execution>
  <id>example27</id>
  <goals><goal>run</goal></goals>
  <configuration>
    <args>
      <arg>process</arg>
      <arg>--var-file</arg>
      <arg>person=person.json</arg>
      <arg>--output</arg>
      <arg>public/</arg>
      <arg>card.html.th</arg>
    </args>
  </configuration>
</execution>
```

Python ([th-tool-python](../th-tool-python/README.md)):

```python
import th_tool as th
th.run("process", "--var-file", "person=person.json", "--output", "public/", "card.html.th")  # writes public/card.html
```

JavaScript ([th-tool-node](../th-tool-node/README.md)):

```js
import { runSync } from "th-tool";
runSync(["process", "--var-file", "person=person.json", "--output", "public/", "card.html.th"]);  // writes public/card.html
```

</details>

### 28. Render a directory of templates into another one

```console
$ mkdir -p site && echo '<h1>[(${cu.env("USER", "world")})]</h1>' > site/index.html && th-tool process-dir --input-dir site --output-dir public
rendered 1 and copied 0 files: site -> public
```

<details><summary>JBang · GitHub workflow · Gradle · Maven · Python · JavaScript</summary>

First the files it reads (in a shell, or check them in):

```bash
mkdir -p site && echo '<h1>[(${cu.env("USER", "world")})]</h1>' > site/index.html
```

JBang:

```bash
jbang th-tool@krm-demo/core-utils process-dir --input-dir site --output-dir public
```

A GitHub workflow:

```yaml
- uses: krm-demo/core-utils/.github/actions/th-tool@main
  with:
    args: >-
      process-dir --input-dir site --output-dir public
```

Gradle (`build.gradle.kts`), then `./gradlew -q example28`:

```kotlin
tasks.register<org.krmdemo.thtool.gradle.ThTool>("example28") {
    args("process-dir", "--input-dir", "site", "--output-dir", "public")
}
```

Maven (an execution of the plugin in `pom.xml`), then `mvn -q th-tool:run@example28`:

```xml
<execution>
  <id>example28</id>
  <goals><goal>run</goal></goals>
  <configuration>
    <args>
      <arg>process-dir</arg>
      <arg>--input-dir</arg>
      <arg>site</arg>
      <arg>--output-dir</arg>
      <arg>public</arg>
    </args>
  </configuration>
</execution>
```

Python ([th-tool-python](../th-tool-python/README.md)):

```python
import th_tool as th
print(th.run("process-dir", "--input-dir", "site", "--output-dir", "public").stdout, end="")
```

JavaScript ([th-tool-node](../th-tool-node/README.md)):

```js
import { runSync } from "th-tool";
process.stdout.write(runSync(["process-dir", "--input-dir", "site", "--output-dir", "public"]).stdout);
```

</details>

### 29. Reconcile two data files: YAML with JSON, as data (the order of the properties does not matter)

```console
$ echo '{name: Ann, langs: [Java]}' > a.yaml && echo '{"langs": ["Java", "Kotlin"], "name": "Anna"}' > b.json && th-tool diff a.yaml b.json
- name: Ann
+ name: Anna
  langs:
  - Java
+ - Kotlin
```

<details><summary>JBang · GitHub workflow · Gradle · Maven · Python · JavaScript</summary>

First the files it reads (in a shell, or check them in):

```bash
echo '{name: Ann, langs: [Java]}' > a.yaml && echo '{"langs": ["Java", "Kotlin"], "name": "Anna"}' > b.json
```

JBang:

```bash
jbang th-tool@krm-demo/core-utils diff a.yaml b.json
```

A GitHub workflow:

```yaml
- uses: krm-demo/core-utils/.github/actions/th-tool@main
  with:
    args: >-
      diff a.yaml b.json
```

Gradle (`build.gradle.kts`), then `./gradlew -q example29`:

```kotlin
tasks.register<org.krmdemo.thtool.gradle.ThTool>("example29") {
    args("diff", "a.yaml", "b.json")
}
```

Maven (an execution of the plugin in `pom.xml`), then `mvn -q th-tool:run@example29`:

```xml
<execution>
  <id>example29</id>
  <goals><goal>run</goal></goals>
  <configuration>
    <args>
      <arg>diff</arg>
      <arg>a.yaml</arg>
      <arg>b.json</arg>
    </args>
  </configuration>
</execution>
```

Python ([th-tool-python](../th-tool-python/README.md)):

```python
import th_tool as th
print(th.run("diff", "a.yaml", "b.json").stdout, end="")
```

JavaScript ([th-tool-node](../th-tool-node/README.md)):

```js
import { runSync } from "th-tool";
process.stdout.write(runSync(["diff", "a.yaml", "b.json"]).stdout);
```

</details>

### 30. The changes with their JsonPaths, the items of the list matched by their id

```console
$ echo '[{id: 1, name: Ann}, {id: 2, name: Bob}]' > a.yaml && echo '[{id: 2, name: Bob}, {id: 1, name: Anna}]' > b.yaml && th-tool diff --format changes --match-by '$=id' a.yaml b.yaml
~ $[?(@.id == 1)].name: "Ann" -> "Anna"
```

<details><summary>JBang · GitHub workflow · Gradle · Maven · Python · JavaScript</summary>

First the files it reads (in a shell, or check them in):

```bash
echo '[{id: 1, name: Ann}, {id: 2, name: Bob}]' > a.yaml && echo '[{id: 2, name: Bob}, {id: 1, name: Anna}]' > b.yaml
```

JBang:

```bash
jbang th-tool@krm-demo/core-utils diff --format changes --match-by '$=id' a.yaml b.yaml
```

A GitHub workflow:

```yaml
- uses: krm-demo/core-utils/.github/actions/th-tool@main
  with:
    args: >-
      diff --format changes --match-by '$=id' a.yaml b.yaml
```

Gradle (`build.gradle.kts`), then `./gradlew -q example30`:

```kotlin
tasks.register<org.krmdemo.thtool.gradle.ThTool>("example30") {
    args("diff", "--format", "changes", "--match-by", "\$=id", "a.yaml", "b.yaml")
}
```

Maven (an execution of the plugin in `pom.xml`), then `mvn -q th-tool:run@example30`:

```xml
<execution>
  <id>example30</id>
  <goals><goal>run</goal></goals>
  <configuration>
    <args>
      <arg>diff</arg>
      <arg>--format</arg>
      <arg>changes</arg>
      <arg>--match-by</arg>
      <arg>$=id</arg>
      <arg>a.yaml</arg>
      <arg>b.yaml</arg>
    </args>
  </configuration>
</execution>
```

Python ([th-tool-python](../th-tool-python/README.md)):

```python
import th_tool as th
print(th.run("diff", "--format", "changes", "--match-by", "$=id", "a.yaml", "b.yaml").stdout, end="")
```

JavaScript ([th-tool-node](../th-tool-node/README.md)):

```js
import { runSync } from "th-tool";
process.stdout.write(runSync(["diff", "--format", "changes", "--match-by", "$=id", "a.yaml", "b.yaml"]).stdout);
```

</details>

### 31. Colored output (ANSI escape sequences) without the colors

```console
$ printf 'This is a \033[31mred fragment\033[39m of text\n' > out.txt && th-tool ansi out.txt
This is a red fragment of text
```

<details><summary>JBang · GitHub workflow · Gradle · Maven · Python · JavaScript</summary>

First the files it reads (in a shell, or check them in):

```bash
printf 'This is a \033[31mred fragment\033[39m of text\n' > out.txt
```

JBang:

```bash
jbang th-tool@krm-demo/core-utils ansi out.txt
```

A GitHub workflow:

```yaml
- uses: krm-demo/core-utils/.github/actions/th-tool@main
  with:
    args: >-
      ansi out.txt
```

Gradle (`build.gradle.kts`), then `./gradlew -q example31`:

```kotlin
tasks.register<org.krmdemo.thtool.gradle.ThTool>("example31") {
    args("ansi", "out.txt")
}
```

Maven (an execution of the plugin in `pom.xml`), then `mvn -q th-tool:run@example31`:

```xml
<execution>
  <id>example31</id>
  <goals><goal>run</goal></goals>
  <configuration>
    <args>
      <arg>ansi</arg>
      <arg>out.txt</arg>
    </args>
  </configuration>
</execution>
```

Python ([th-tool-python](../th-tool-python/README.md)):

```python
import th_tool as th
print(th.run("ansi", "out.txt").stdout, end="")
```

JavaScript ([th-tool-node](../th-tool-node/README.md)):

```js
import { runSync } from "th-tool";
process.stdout.write(runSync(["ansi", "out.txt"]).stdout);
```

</details>

### 32. Colored output as a picture of a terminal window (SVG)

```console
$ printf 'This is a \033[31mred fragment\033[39m of text\n' > out.txt && th-tool ansi --title '$ ./demo.sh' --output out.svg out.txt
wrote out.svg
```

<details><summary>JBang · GitHub workflow · Gradle · Maven · Python · JavaScript</summary>

First the files it reads (in a shell, or check them in):

```bash
printf 'This is a \033[31mred fragment\033[39m of text\n' > out.txt
```

JBang:

```bash
jbang th-tool@krm-demo/core-utils ansi --title '$ ./demo.sh' --output out.svg out.txt
```

A GitHub workflow:

```yaml
- uses: krm-demo/core-utils/.github/actions/th-tool@main
  with:
    args: >-
      ansi --title '$ ./demo.sh' --output out.svg out.txt
```

Gradle (`build.gradle.kts`), then `./gradlew -q example32`:

```kotlin
tasks.register<org.krmdemo.thtool.gradle.ThTool>("example32") {
    args("ansi", "--title", "\$ ./demo.sh", "--output", "out.svg", "out.txt")
}
```

Maven (an execution of the plugin in `pom.xml`), then `mvn -q th-tool:run@example32`:

```xml
<execution>
  <id>example32</id>
  <goals><goal>run</goal></goals>
  <configuration>
    <args>
      <arg>ansi</arg>
      <arg>--title</arg>
      <arg>$ ./demo.sh</arg>
      <arg>--output</arg>
      <arg>out.svg</arg>
      <arg>out.txt</arg>
    </args>
  </configuration>
</execution>
```

Python ([th-tool-python](../th-tool-python/README.md)):

```python
import th_tool as th
th.run("ansi", "--title", "$ ./demo.sh", "--output", "out.svg", "out.txt")  # writes out.svg
```

JavaScript ([th-tool-node](../th-tool-node/README.md)):

```js
import { runSync } from "th-tool";
runSync(["ansi", "--title", "$ ./demo.sh", "--output", "out.svg", "out.txt"]);  // writes out.svg
```

</details>

### 33. Colored output as an HTML page, on a dark background

```console
$ printf '\033[1;32mPASS\033[0m 12  \033[1;31mFAIL\033[0m 1  \033[38;5;208mSKIP\033[0m 2\n' > tests.txt && th-tool ansi --theme dark --output tests.html tests.txt
wrote tests.html
```

<details><summary>JBang · GitHub workflow · Gradle · Maven · Python · JavaScript</summary>

First the files it reads (in a shell, or check them in):

```bash
printf '\033[1;32mPASS\033[0m 12  \033[1;31mFAIL\033[0m 1  \033[38;5;208mSKIP\033[0m 2\n' > tests.txt
```

JBang:

```bash
jbang th-tool@krm-demo/core-utils ansi --theme dark --output tests.html tests.txt
```

A GitHub workflow:

```yaml
- uses: krm-demo/core-utils/.github/actions/th-tool@main
  with:
    args: >-
      ansi --theme dark --output tests.html tests.txt
```

Gradle (`build.gradle.kts`), then `./gradlew -q example33`:

```kotlin
tasks.register<org.krmdemo.thtool.gradle.ThTool>("example33") {
    args("ansi", "--theme", "dark", "--output", "tests.html", "tests.txt")
}
```

Maven (an execution of the plugin in `pom.xml`), then `mvn -q th-tool:run@example33`:

```xml
<execution>
  <id>example33</id>
  <goals><goal>run</goal></goals>
  <configuration>
    <args>
      <arg>ansi</arg>
      <arg>--theme</arg>
      <arg>dark</arg>
      <arg>--output</arg>
      <arg>tests.html</arg>
      <arg>tests.txt</arg>
    </args>
  </configuration>
</execution>
```

Python ([th-tool-python](../th-tool-python/README.md)):

```python
import th_tool as th
th.run("ansi", "--theme", "dark", "--output", "tests.html", "tests.txt")  # writes tests.html
```

JavaScript ([th-tool-node](../th-tool-node/README.md)):

```js
import { runSync } from "th-tool";
runSync(["ansi", "--theme", "dark", "--output", "tests.html", "tests.txt"]);  // writes tests.html
```

</details>

### 34. A recording of asciinema (asciinema rec demo.cast) as an SVG that plays it back

```console
$ printf '{"version": 2}\n[0.5, "o", "$ make\\r\\n"]\n[1.5, "o", "\\u001b[32mdone\\u001b[0m\\r\\n"]\n' > demo.cast && th-tool ansi --title '$ make' --output demo.svg demo.cast
wrote demo.svg
```

<details><summary>JBang · GitHub workflow · Gradle · Maven · Python · JavaScript</summary>

First the files it reads (in a shell, or check them in):

```bash
printf '{"version": 2}\n[0.5, "o", "$ make\\r\\n"]\n[1.5, "o", "\\u001b[32mdone\\u001b[0m\\r\\n"]\n' > demo.cast
```

JBang:

```bash
jbang th-tool@krm-demo/core-utils ansi --title '$ make' --output demo.svg demo.cast
```

A GitHub workflow:

```yaml
- uses: krm-demo/core-utils/.github/actions/th-tool@main
  with:
    args: >-
      ansi --title '$ make' --output demo.svg demo.cast
```

Gradle (`build.gradle.kts`), then `./gradlew -q example34`:

```kotlin
tasks.register<org.krmdemo.thtool.gradle.ThTool>("example34") {
    args("ansi", "--title", "\$ make", "--output", "demo.svg", "demo.cast")
}
```

Maven (an execution of the plugin in `pom.xml`), then `mvn -q th-tool:run@example34`:

```xml
<execution>
  <id>example34</id>
  <goals><goal>run</goal></goals>
  <configuration>
    <args>
      <arg>ansi</arg>
      <arg>--title</arg>
      <arg>$ make</arg>
      <arg>--output</arg>
      <arg>demo.svg</arg>
      <arg>demo.cast</arg>
    </args>
  </configuration>
</execution>
```

Python ([th-tool-python](../th-tool-python/README.md)):

```python
import th_tool as th
th.run("ansi", "--title", "$ make", "--output", "demo.svg", "demo.cast")  # writes demo.svg
```

JavaScript ([th-tool-node](../th-tool-node/README.md)):

```js
import { runSync } from "th-tool";
runSync(["ansi", "--title", "$ make", "--output", "demo.svg", "demo.cast"]);  // writes demo.svg
```

</details>

### 35. Colored output as an SVG whose lines appear one by one

```console
$ printf '\033[32mPASS\033[0m 12\n\033[31mFAIL\033[0m 1\n' > tests.txt && th-tool ansi --typed 0.5 --output tests.svg tests.txt
wrote tests.svg
```

<details><summary>JBang · GitHub workflow · Gradle · Maven · Python · JavaScript</summary>

First the files it reads (in a shell, or check them in):

```bash
printf '\033[32mPASS\033[0m 12\n\033[31mFAIL\033[0m 1\n' > tests.txt
```

JBang:

```bash
jbang th-tool@krm-demo/core-utils ansi --typed 0.5 --output tests.svg tests.txt
```

A GitHub workflow:

```yaml
- uses: krm-demo/core-utils/.github/actions/th-tool@main
  with:
    args: >-
      ansi --typed 0.5 --output tests.svg tests.txt
```

Gradle (`build.gradle.kts`), then `./gradlew -q example35`:

```kotlin
tasks.register<org.krmdemo.thtool.gradle.ThTool>("example35") {
    args("ansi", "--typed", "0.5", "--output", "tests.svg", "tests.txt")
}
```

Maven (an execution of the plugin in `pom.xml`), then `mvn -q th-tool:run@example35`:

```xml
<execution>
  <id>example35</id>
  <goals><goal>run</goal></goals>
  <configuration>
    <args>
      <arg>ansi</arg>
      <arg>--typed</arg>
      <arg>0.5</arg>
      <arg>--output</arg>
      <arg>tests.svg</arg>
      <arg>tests.txt</arg>
    </args>
  </configuration>
</execution>
```

Python ([th-tool-python](../th-tool-python/README.md)):

```python
import th_tool as th
th.run("ansi", "--typed", "0.5", "--output", "tests.svg", "tests.txt")  # writes tests.svg
```

JavaScript ([th-tool-node](../th-tool-node/README.md)):

```js
import { runSync } from "th-tool";
runSync(["ansi", "--typed", "0.5", "--output", "tests.svg", "tests.txt"]);  // writes tests.svg
```

</details>

### 36. Record the output of a pipe: tests.cast, and its last screen as a picture of a terminal

```console
$ printf '\033[32mPASS\033[0m 12\n\033[31mFAIL\033[0m 1\n' | th-tool record --here --name tests --no-tee
wrote tests.svg
```

<details><summary>JBang</summary>

```bash
printf '\033[32mPASS\033[0m 12\n\033[31mFAIL\033[0m 1\n' | jbang th-tool@krm-demo/core-utils record --here --name tests --no-tee
```

</details>

### 37. A page that plays the recording back: pause, seek, speed, line by line

```console
$ printf 'step 1\nstep 2\n\033[1;32mdone\033[0m\n' | th-tool record --here --name steps --no-tee --skin macos --title '$ ./steps.sh' -o steps.html
wrote steps.html
```

<details><summary>JBang</summary>

```bash
printf 'step 1\nstep 2\n\033[1;32mdone\033[0m\n' | jbang th-tool@krm-demo/core-utils record --here --name steps --no-tee --skin macos --title '$ ./steps.sh' -o steps.html
```

</details>

### 38. An animated GIF for a mail or a chat; each line of a task is a marker (a chapter of the player)

```console
$ printf '> Task :compile\nok\n> Task :test\n\033[32mPASS\033[0m\n' | th-tool record --here --name build --no-tee --mark '^> Task :' -o build.gif
wrote build.gif
```

<details><summary>JBang</summary>

```bash
printf '> Task :compile\nok\n> Task :test\n\033[32mPASS\033[0m\n' | jbang th-tool@krm-demo/core-utils record --here --name build --no-tee --mark '^> Task :' -o build.gif
```

</details>

### 39. Play a recording back in the terminal, twice as fast (a pipe gets it without colors)

```console
$ printf '{"version": 2}\n[0.2, "o", "one\\r\\n"]\n[0.4, "o", "\\u001b[32mtwo\\u001b[0m\\r\\n"]\n' > demo.cast && th-tool replay demo.cast --speed 2
one
two
```

<details><summary>JBang · GitHub workflow · Gradle · Maven · Python · JavaScript</summary>

First the files it reads (in a shell, or check them in):

```bash
printf '{"version": 2}\n[0.2, "o", "one\\r\\n"]\n[0.4, "o", "\\u001b[32mtwo\\u001b[0m\\r\\n"]\n' > demo.cast
```

JBang:

```bash
jbang th-tool@krm-demo/core-utils replay demo.cast --speed 2
```

A GitHub workflow:

```yaml
- uses: krm-demo/core-utils/.github/actions/th-tool@main
  with:
    args: >-
      replay demo.cast --speed 2
```

Gradle (`build.gradle.kts`), then `./gradlew -q example39`:

```kotlin
tasks.register<org.krmdemo.thtool.gradle.ThTool>("example39") {
    args("replay", "demo.cast", "--speed", "2")
}
```

Maven (an execution of the plugin in `pom.xml`), then `mvn -q th-tool:run@example39`:

```xml
<execution>
  <id>example39</id>
  <goals><goal>run</goal></goals>
  <configuration>
    <args>
      <arg>replay</arg>
      <arg>demo.cast</arg>
      <arg>--speed</arg>
      <arg>2</arg>
    </args>
  </configuration>
</execution>
```

Python ([th-tool-python](../th-tool-python/README.md)):

```python
import th_tool as th
print(th.run("replay", "demo.cast", "--speed", "2").stdout, end="")
```

JavaScript ([th-tool-node](../th-tool-node/README.md)):

```js
import { runSync } from "th-tool";
process.stdout.write(runSync(["replay", "demo.cast", "--speed", "2"]).stdout);
```

</details>

### 40. One call of the MCP server by hand, the way a chat app calls it: a JSON-RPC message per line

```console
$ echo '{"jsonrpc":"2.0","id":1,"method":"tools/call","params":{"name":"compare_data","arguments":{"before":"a: 1","after":"a: 2"}}}' | th-tool mcp
{"jsonrpc":"2.0","id":1,"result":{"content":[{"type":"text","text":"0 added, 0 removed, 1 changed:\n~ $.a: 1 -> 2"}],"isError":false}}
```

<details><summary>JBang</summary>

```bash
echo '{"jsonrpc":"2.0","id":1,"method":"tools/call","params":{"name":"compare_data","arguments":{"before":"a: 1","after":"a: 2"}}}' | jbang th-tool@krm-demo/core-utils mcp
```

</details>

### 41. A word in big letters of a FIGlet font (on a terminal in colors with --gradient)

```console
$ th-tool banner --font small th-tool
 _   _       _            _
| |_| |_ ___| |_ ___  ___| |
|  _| ' \___|  _/ _ \/ _ \ |
 \__|_||_|   \__\___/\___/_|
```

<details><summary>JBang · GitHub workflow · Gradle · Maven · Python · JavaScript</summary>

JBang:

```bash
jbang th-tool@krm-demo/core-utils banner --font small th-tool
```

A GitHub workflow:

```yaml
- uses: krm-demo/core-utils/.github/actions/th-tool@main
  with:
    args: >-
      banner --font small th-tool
```

Gradle (`build.gradle.kts`), then `./gradlew -q example41`:

```kotlin
tasks.register<org.krmdemo.thtool.gradle.ThTool>("example41") {
    args("banner", "--font", "small", "th-tool")
}
```

Maven (an execution of the plugin in `pom.xml`), then `mvn -q th-tool:run@example41`:

```xml
<execution>
  <id>example41</id>
  <goals><goal>run</goal></goals>
  <configuration>
    <args>
      <arg>banner</arg>
      <arg>--font</arg>
      <arg>small</arg>
      <arg>th-tool</arg>
    </args>
  </configuration>
</execution>
```

Python ([th-tool-python](../th-tool-python/README.md)):

```python
import th_tool as th
print(th.run("banner", "--font", "small", "th-tool").stdout, end="")
```

JavaScript ([th-tool-node](../th-tool-node/README.md)):

```js
import { runSync } from "th-tool";
process.stdout.write(runSync(["banner", "--font", "small", "th-tool"]).stdout);
```

</details>

### 42. A ready style (classic, wordmark, neon, compact): a wordmark as a picture

```console
$ th-tool banner --style wordmark --theme dark --output core-utils.svg core-utils
wrote core-utils.svg
```

<details><summary>JBang · GitHub workflow · Gradle · Maven · Python · JavaScript</summary>

JBang:

```bash
jbang th-tool@krm-demo/core-utils banner --style wordmark --theme dark --output core-utils.svg core-utils
```

A GitHub workflow:

```yaml
- uses: krm-demo/core-utils/.github/actions/th-tool@main
  with:
    args: >-
      banner --style wordmark --theme dark --output core-utils.svg core-utils
```

Gradle (`build.gradle.kts`), then `./gradlew -q example42`:

```kotlin
tasks.register<org.krmdemo.thtool.gradle.ThTool>("example42") {
    args("banner", "--style", "wordmark", "--theme", "dark", "--output", "core-utils.svg", "core-utils")
}
```

Maven (an execution of the plugin in `pom.xml`), then `mvn -q th-tool:run@example42`:

```xml
<execution>
  <id>example42</id>
  <goals><goal>run</goal></goals>
  <configuration>
    <args>
      <arg>banner</arg>
      <arg>--style</arg>
      <arg>wordmark</arg>
      <arg>--theme</arg>
      <arg>dark</arg>
      <arg>--output</arg>
      <arg>core-utils.svg</arg>
      <arg>core-utils</arg>
    </args>
  </configuration>
</execution>
```

Python ([th-tool-python](../th-tool-python/README.md)):

```python
import th_tool as th
th.run("banner", "--style", "wordmark", "--theme", "dark", "--output", "core-utils.svg", "core-utils")  # writes core-utils.svg
```

JavaScript ([th-tool-node](../th-tool-node/README.md)):

```js
import { runSync } from "th-tool";
runSync(["banner", "--style", "wordmark", "--theme", "dark", "--output", "core-utils.svg", "core-utils"]);  // writes core-utils.svg
```

</details>

### 43. The same big letters in a template or an expression

```console
$ th-tool eval 'cu.banner("ok", "small")'
     _
 ___| |__
/ _ \ / /
\___/_\_\
```

<details><summary>JBang · GitHub workflow · Gradle · Maven · Python · JavaScript</summary>

JBang:

```bash
jbang th-tool@krm-demo/core-utils eval 'cu.banner("ok", "small")'
```

A GitHub workflow:

```yaml
- uses: krm-demo/core-utils/.github/actions/th-tool@main
  with:
    args: >-
      eval 'cu.banner("ok", "small")'
```

Gradle (`build.gradle.kts`), then `./gradlew -q example43`:

```kotlin
tasks.register<org.krmdemo.thtool.gradle.ThTool>("example43") {
    args("eval", "cu.banner(\"ok\", \"small\")")
}
```

Maven (an execution of the plugin in `pom.xml`), then `mvn -q th-tool:run@example43`:

```xml
<execution>
  <id>example43</id>
  <goals><goal>run</goal></goals>
  <configuration>
    <args>
      <arg>eval</arg>
      <arg>cu.banner("ok", "small")</arg>
    </args>
  </configuration>
</execution>
```

Python ([th-tool-python](../th-tool-python/README.md)):

```python
import th_tool as th
print(th.run("eval", 'cu.banner("ok", "small")').stdout, end="")
```

JavaScript ([th-tool-node](../th-tool-node/README.md)):

```js
import { runSync } from "th-tool";
process.stdout.write(runSync(["eval", 'cu.banner("ok", "small")']).stdout);
```

</details>

### 44. A built-in page: this JVM and its host

```console
$ th-tool example runtime-info --output runtime-info.html
wrote runtime-info.html
```

<details><summary>JBang · GitHub workflow · Gradle · Maven · Python · JavaScript</summary>

JBang:

```bash
jbang th-tool@krm-demo/core-utils example runtime-info --output runtime-info.html
```

A GitHub workflow:

```yaml
- uses: krm-demo/core-utils/.github/actions/th-tool@main
  with:
    args: >-
      example runtime-info --output runtime-info.html
```

Gradle (`build.gradle.kts`), then `./gradlew -q example44`:

```kotlin
tasks.register<org.krmdemo.thtool.gradle.ThTool>("example44") {
    args("example", "runtime-info", "--output", "runtime-info.html")
}
```

Maven (an execution of the plugin in `pom.xml`), then `mvn -q th-tool:run@example44`:

```xml
<execution>
  <id>example44</id>
  <goals><goal>run</goal></goals>
  <configuration>
    <args>
      <arg>example</arg>
      <arg>runtime-info</arg>
      <arg>--output</arg>
      <arg>runtime-info.html</arg>
    </args>
  </configuration>
</execution>
```

Python ([th-tool-python](../th-tool-python/README.md)):

```python
import th_tool as th
th.run("example", "runtime-info", "--output", "runtime-info.html")  # writes runtime-info.html
```

JavaScript ([th-tool-node](../th-tool-node/README.md)):

```js
import { runSync } from "th-tool";
runSync(["example", "runtime-info", "--output", "runtime-info.html"]);  // writes runtime-info.html
```

</details>

### 45. Any SVG files, directories or http(s) URLs in one page: resizable boxes, the rules that match, panes

```console
$ echo '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 40 20"><circle cx="10" cy="10" r="8"/></svg>' > dot.svg && th-tool example svg-viewport dot.svg --output dot.html
wrote dot.html
```

<details><summary>JBang · GitHub workflow · Gradle · Maven · Python · JavaScript</summary>

First the files it reads (in a shell, or check them in):

```bash
echo '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 40 20"><circle cx="10" cy="10" r="8"/></svg>' > dot.svg
```

JBang:

```bash
jbang th-tool@krm-demo/core-utils example svg-viewport dot.svg --output dot.html
```

A GitHub workflow:

```yaml
- uses: krm-demo/core-utils/.github/actions/th-tool@main
  with:
    args: >-
      example svg-viewport dot.svg --output dot.html
```

Gradle (`build.gradle.kts`), then `./gradlew -q example45`:

```kotlin
tasks.register<org.krmdemo.thtool.gradle.ThTool>("example45") {
    args("example", "svg-viewport", "dot.svg", "--output", "dot.html")
}
```

Maven (an execution of the plugin in `pom.xml`), then `mvn -q th-tool:run@example45`:

```xml
<execution>
  <id>example45</id>
  <goals><goal>run</goal></goals>
  <configuration>
    <args>
      <arg>example</arg>
      <arg>svg-viewport</arg>
      <arg>dot.svg</arg>
      <arg>--output</arg>
      <arg>dot.html</arg>
    </args>
  </configuration>
</execution>
```

Python ([th-tool-python](../th-tool-python/README.md)):

```python
import th_tool as th
th.run("example", "svg-viewport", "dot.svg", "--output", "dot.html")  # writes dot.html
```

JavaScript ([th-tool-node](../th-tool-node/README.md)):

```js
import { runSync } from "th-tool";
runSync(["example", "svg-viewport", "dot.svg", "--output", "dot.html"]);  // writes dot.html
```

</details>

### 46. The version of th-tool and of Java

```console
$ th-tool --version
th-tool 21.31.0
built at 2026-12-04T10:00:00Z
Java 25.0.1+8-LTS (Eclipse Adoptium)
```

<details><summary>JBang · GitHub workflow · Gradle · Maven · Python · JavaScript</summary>

JBang:

```bash
jbang th-tool@krm-demo/core-utils --version
```

A GitHub workflow:

```yaml
- uses: krm-demo/core-utils/.github/actions/th-tool@main
  with:
    args: >-
      --version
```

Gradle (`build.gradle.kts`), then `./gradlew -q example46`:

```kotlin
tasks.register<org.krmdemo.thtool.gradle.ThTool>("example46") {
    args("--version")
}
```

Maven (an execution of the plugin in `pom.xml`), then `mvn -q th-tool:run@example46`:

```xml
<execution>
  <id>example46</id>
  <goals><goal>run</goal></goals>
  <configuration>
    <args>
      <arg>--version</arg>
    </args>
  </configuration>
</execution>
```

Python ([th-tool-python](../th-tool-python/README.md)):

```python
import th_tool as th
print(th.run("--version").stdout, end="")
```

JavaScript ([th-tool-node](../th-tool-node/README.md)):

```js
import { runSync } from "th-tool";
process.stdout.write(runSync(["--version"]).stdout);
```

</details>
<!-- /generated:everywhere -->
