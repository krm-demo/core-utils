# th-tool from Node.js

[core-utils](https://github.com/krm-demo/core-utils/blob/main/README.md) › [Use it](https://github.com/krm-demo/core-utils/blob/main/README.md#docs) › **th-tool from Node.js** · [🗺️ Site map](https://krm-demo.github.io/core-utils/)

The npm package `th-tool` runs [th-tool](https://github.com/krm-demo/core-utils/tree/main/th-tool) from Node.js:
Thymeleaf templates and expressions, LaTeX formulas and plots as SVG, any data as colored JSON or YAML. The package is
small and has no dependencies: th-tool does the work, and anything not covered here is `run([...])` with a command
line of th-tool. It works as an ES module and with `require`, and has its TypeScript types.

## Install

```bash
npm install th-tool
```

The package on [npm](https://www.npmjs.com/package/th-tool) brings the native binary of th-tool along, as the optional
dependency `@krm-demo/th-tool-<platform>` for this system. The alternative, from a checkout of this repository
(`<version>`: a release, like `21.58.1`):

```bash
git clone --depth 1 --branch <version> https://github.com/krm-demo/core-utils.git
npm install ./core-utils/th-tool-node
```

The package needs th-tool itself, found in this order:

1. the environment variable `TH_TOOL_BIN`: the path of an executable of th-tool (the program, not its folder: for
   `install.sh` of th-tool-native the same name means the folder to install into);
2. the native binary of the package `@krm-demo/th-tool-<platform>` (linux-x64, linux-arm64, macos-arm64, macos-x64,
   windows-x64), which `npm install th-tool` adds for this system;
3. `th-tool` on `PATH`: a native binary (`brew install krm-demo/native/th-tool`, Scoop, apt, dnf; see
   [Install](https://github.com/krm-demo/core-utils/tree/main/th-tool#install)) or th-tool on the JVM.

Without any of them, a call throws `ThToolError` with these ways to install it; on a Linux without glibc (Alpine) it
says that the native binaries need glibc 2.34+. `findBinary()` says which one is used.

## Use

```js
import { evaluate, evaluateSync, processTemplate, run, runSync } from "th-tool";
// or: const { evaluate, ... } = require("th-tool");

(await evaluate("1 + 2 * 3")).text;                    // '7'
(await evaluate("person.name + ' knows ' + person.langs.size() + ' languages'",
  { vars: { person: { name: "Ann", langs: ["Java", "Kotlin"] } } })).text;
// 'Ann knows 2 languages'

evaluateSync("data", { format: "json", vars: { data: { city: "Zürich" } } }).json();   // { city: 'Zürich' }
evaluateSync('cu.latex("x = \\\\frac{-b \\\\pm \\\\sqrt{b^2 - 4ac}}{2a}").svg()').text;   // the formula as SVG
evaluateSync("#{'name': 'Ann', 'age': 7}", { format: "yaml-svg" }).kind;               // 'svg'

(await processTemplate("report.md.th", { vars: { prs: [{ number: 42, title: "Retry on 503" }] } })).text;
await processTemplate("page.html.th", { output: "public/", vars: { items: [1, 2, 3] } });   // writes public/page.html

(await run(["--version"])).stdout;                     // any command line of th-tool, one argument each
runSync(["diff", "--format", "changes", "staging.yaml", "production.json"]).stdout;
```

| Function | What it does |
|---|---|
| `evaluate(expression, { format, vars, args, cwd })` | `th-tool eval`: an expression of Thymeleaf (OGNL), the inside of `${...}`; `format` is any `--format` of `eval` (`text`, `json`, `yaml`, `yaml-svg`, `json-html`, ...). `eval` is a reserved word in strict mode, hence the name |
| `processTemplate(template, { output, vars, args, cwd })` | `th-tool process`: a template file; with `output` (a file or a directory) it writes there, without it the result is the text |
| `run(args, { check, input, cwd, timeout })` | th-tool with these arguments; gives the finished process (`stdout`, `stderr`, `exitCode`, `command`); `input` is the standard input, like for `--var-file data=-`; `timeout` in milliseconds |
| `evaluateSync`, `processTemplateSync`, `runSync` | the same, without a Promise |
| `findBinary()` | the executable of th-tool that is used |

- **`vars`**: each value is an object or an array (a variable of th-tool is an object or an array), with nested data,
  any text, numbers, booleans, `null`, dates (as ISO text), `Set` and `Map`. It goes to th-tool as a temporary JSON file
  (`--var-file name=...`), deleted afterwards.
- **`Result`**: `.text` (what th-tool printed, without the last line break), `.exitCode`, `.stderr`, `.kind` (`svg`
  for `*-svg` formats, `.svg` templates and text that starts with `<svg`; `html` for `*-html` formats, `.html`
  templates and whole pages; `text` otherwise), `.json()` for `format: "json"`. A notebook of Deno shows it as a
  picture or a page.
- **Colors**: the results have no ANSI colors, except the `*-svg` and `*-html` formats, which draw them.
- **Errors**: `ThToolError` with `.exitCode` (1: an error while running, like a typo in an expression or a template;
  2: a wrong command line), `.stderr` (the message of th-tool, with the line and a caret for a template), `.command`
  and the message itself. `run(args, { check: false })` returns the process instead.

## From the command line

The package has the command `th-tool`, which is th-tool itself, with the same input, output and exit code:

```bash
npx th-tool eval '1 + 2 * 3'
```

## More

- [th-tool](https://github.com/krm-demo/core-utils/tree/main/th-tool): every command and option, with examples
- [th-tool everywhere](https://github.com/krm-demo/core-utils/blob/main/docs/th-tool-everywhere.md): every example
  of the help in JavaScript too, next to the command line, JBang, a GitHub workflow, Gradle, Maven and Python
- [Templates and `cu` in detail](https://github.com/krm-demo/core-utils/blob/main/docs/th-tool.md)

The tests (`./gradlew :th-tool-node:nodeTest -Pcu.node=true`, on in CI) pack the package, install it as npm does, and
run every function and every example of the help in its JavaScript form against th-tool on the JVM. License: Apache 2.0.
