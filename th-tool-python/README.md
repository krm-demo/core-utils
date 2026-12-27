# th-tool from Python

[core-utils](https://github.com/krm-demo/core-utils/blob/main/README.md) › [Use it](https://github.com/krm-demo/core-utils/blob/main/README.md#docs) › **th-tool from Python** · [🗺️ Site map](https://krm-demo.github.io/core-utils/)

The package `th-tool` (`import th_tool`) runs [th-tool](https://github.com/krm-demo/core-utils/tree/main/th-tool)
from Python: Thymeleaf templates and expressions, LaTeX formulas and plots as SVG, any data as colored JSON or YAML.
In Jupyter an SVG result shows as a picture and an HTML result as a page. The package is small and has no
dependencies: th-tool does the work, and anything not covered here is `th.run(...)` with a command line of th-tool.

## Install

```bash
pip install th-tool
```

The wheels on [PyPI](https://pypi.org/project/th-tool/) bring the native binary of th-tool along: macOS (arm64,
x64), Linux with glibc 2.34+ (x64, arm64) and Windows x64. The alternative is a release from this repository, without
the binary (`<version>`: a release of core-utils, like `21.58.1`,
[the releases](https://github.com/krm-demo/core-utils/releases)):

```bash
pip install "git+https://github.com/krm-demo/core-utils@<version>#subdirectory=th-tool-python"
```

The package runs th-tool, found in this order:

1. the environment variable `TH_TOOL_BIN`: the path of an executable of th-tool (the program, not its folder: for
   `install.sh` of th-tool-native the same name means the folder to install into);
2. the binary that a platform wheel installed into the scripts directory of the Python environment;
3. `th-tool` on `PATH`: a native binary (`brew install krm-demo/native/th-tool`, Scoop, apt, dnf; see
   [Install](https://github.com/krm-demo/core-utils/tree/main/th-tool#install)) or th-tool on the JVM.

Without any of them, a call raises `ThToolError` with these ways to install it. `th.find_binary()` says which one
is used.

## Use

```python
import th_tool as th

th.eval("1 + 2 * 3")                                   # Result('7'); str(...) and .text give '7'
th.eval("person.name + ' knows ' + person.langs.size() + ' languages'",
        vars={"person": {"name": "Ann", "langs": ["Java", "Kotlin"]}}).text
# 'Ann knows 2 languages'

th.eval("data", format="json", vars={"data": {"city": "Zürich"}}).json()     # {'city': 'Zürich'}
th.eval('cu.latex("x = \\\\frac{-b \\\\pm \\\\sqrt{b^2 - 4ac}}{2a}").svg()')    # in Jupyter: the formula, drawn
th.eval("#{'name': 'Ann', 'age': 7}", format="yaml-svg")                    # colored YAML as a picture

th.process("report.md.th", vars={"prs": [{"number": 42, "title": "Retry on 503"}]}).text
th.process("page.html.th", output="public/", vars={"items": [1, 2, 3]})   # writes public/page.html

th.run("--version").stdout                             # any command line of th-tool, one argument each
th.run("diff", "--format", "changes", "staging.yaml", "production.json").stdout
```

| Function | What it does |
|---|---|
| `th.eval(expression, *, format=None, vars=None, args=(), cwd=None)` | `th-tool eval`: an expression of Thymeleaf (OGNL), the inside of `${...}`; `format` is any `--format` of `eval` (`text`, `json`, `yaml`, `yaml-svg`, `json-html`, ...) |
| `th.process(template, *, output=None, vars=None, args=(), cwd=None)` | `th-tool process`: a template file; with `output` (a file or a directory) it writes there, without it the result is the text |
| `th.run(*args, check=True, input=None, cwd=None, timeout=None)` | th-tool with these arguments; gives the finished process (`stdout`, `stderr`, `returncode`); `input` is the standard input, like for `--var-file data=-` |
| `th.find_binary()` | the executable of th-tool that is used |

- **`vars`**: each value is a `dict` or a `list` (a variable of th-tool is an object or an array), with nested data,
  any text, numbers, `True`, `None`, dates. It goes to th-tool as a temporary JSON file (`--var-file name=...`),
  deleted afterwards.
- **`Result`**: `.text` (what th-tool printed, without the last line break), `.returncode`, `.stderr`, `.json()` for
  `format="json"`. Jupyter shows it as SVG when it is an SVG (`*-svg` formats, `.svg` templates, text that starts with
  `<svg`), as HTML for `*-html` formats, `.html` templates and whole pages, and as text otherwise.
- **Colors**: the results have no ANSI colors, except the `*-svg` and `*-html` formats, which draw them.
- **Errors**: `ThToolError` with `.returncode` (1: an error while running, like a typo in an expression or a
  template; 2: a wrong command line), `.stderr` (the message of th-tool, with the line and a caret for a template)
  and the message itself. `th.run(..., check=False)` returns the process instead.

## From the command line

`python -m th_tool ARGS` is `th-tool ARGS`, with the same input, output and exit code:

```bash
python -m th_tool eval '1 + 2 * 3'
```

## More

- [th-tool](https://github.com/krm-demo/core-utils/tree/main/th-tool): every command and option, with examples
- [th-tool everywhere](https://github.com/krm-demo/core-utils/blob/main/docs/th-tool-everywhere.md): every example
  of the help in Python too, next to the command line, JBang, a GitHub workflow, Gradle and Maven
- [Templates and `cu` in detail](https://github.com/krm-demo/core-utils/blob/main/docs/th-tool.md)

The tests (`./gradlew :th-tool-python:pythonTest -Pcu.python=true`, on in CI) run every function and every example
of the help in its Python form against th-tool on the JVM. A notebook of the gallery, made from Python data:
[th-tool-gallery.ipynb](https://github.com/krm-demo/core-utils/blob/main/examples/th-tool/notebooks/th-tool-gallery.ipynb)
(tested the same way, `notebookTest`). License: Apache 2.0.
