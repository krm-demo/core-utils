"""th-tool from Python: Thymeleaf templates and expressions, plots, formulas and colored JSON or YAML.

A thin layer over the command ``th-tool``, which does the work; anything not covered here is :func:`run` with the
command line of th-tool (``th-tool --help``)::

    import th_tool as th
    th.eval("1 + 2 * 3").text                                   # '7'
    th.eval("person.name", vars={"person": {"name": "Ann"}})    # Result('Ann')
    th.eval("person", format="yaml", vars={"person": {"name": "Ann", "age": 7}}).text
    th.eval('cu.latex("x^2 - 1").svg()')                        # Jupyter shows the formula
    th.eval('cu.plot().function("sin(x)").svg()')              # and the plot
    th.process("page.html.th", output="page.html", vars={"items": [1, 2, 3]})
    th.run("--version").stdout

The functions:

- :func:`eval`: an expression, like ``th-tool eval``; the result is a :class:`Result`;
- :func:`process`: a template file, like ``th-tool process``; the result is a :class:`Result`;
- :func:`run`: any command line of th-tool; the result is a ``subprocess.CompletedProcess``;
- :func:`find_binary`: the th-tool that runs.

When th-tool fails, they raise :class:`ThToolError` with its exit code and its message. ``python -m th_tool ARGS``
is ``th-tool ARGS`` from the command line.

Install: ``pip install th-tool``; its wheels bring the native binary of th-tool along (macOS, Linux with glibc 2.34+,
Windows x64). Elsewhere, th-tool itself is found by :func:`find_binary`: the native binary
(``brew install krm-demo/native/th-tool``, Scoop, apt or dnf), or ``TH_TOOL_BIN`` set to the path of any executable
of th-tool (the program, not its folder). The alternative to PyPI, a release from this repository:
``pip install "git+https://github.com/krm-demo/core-utils@<version>#subdirectory=th-tool-python"``.

Every example of th-tool, also in Python: https://github.com/krm-demo/core-utils/blob/main/docs/th-tool-everywhere.md
"""

import json
import os
import re
import shutil
import subprocess
import tempfile
from typing import Any, Mapping, Optional, Sequence, Union

from ._binary import find_binary
from ._error import ThToolError
from ._version import __version__

__all__ = ["run", "eval", "process", "Result", "ThToolError", "find_binary", "__version__"]

PathLike = Union[str, "os.PathLike[str]"]

_NAME = re.compile(r"[A-Za-z_][A-Za-z0-9_]*")


def run(*args: str, check: bool = True, input: Optional[str] = None, cwd: Optional[PathLike] = None,
        timeout: Optional[float] = None) -> "subprocess.CompletedProcess[str]":
    """Runs th-tool with these arguments, like ``th-tool ARGS`` in a shell (without the quoting of a shell).

    :param args: the command line of th-tool, one argument each: ``run("eval", "--format", "yaml", "cu.rt")``
    :param check: raise :class:`ThToolError` when th-tool exits with another code than 0
    :param input: the text for the standard input of th-tool (UTF-8), like a ``--var-file data=-``
    :param cwd: the working directory; templates and files are found relative to it
    :param timeout: seconds to wait for th-tool (``subprocess.TimeoutExpired`` after that)
    :return: the finished process, with ``stdout`` and ``stderr`` as text
    """
    command = [find_binary(), *[str(arg) for arg in args]]
    done = subprocess.run(command, input=input, capture_output=True, text=True, encoding="utf-8",
                          cwd=cwd, timeout=timeout, stdin=None if input is not None else subprocess.DEVNULL)
    if check and done.returncode != 0:
        raise _failure(done)
    return done


def eval(expression: str, *, format: Optional[str] = None, vars: Optional[Mapping[str, Any]] = None,
         args: Sequence[str] = (), cwd: Optional[PathLike] = None) -> "Result":
    """Evaluates an expression, like ``th-tool eval``: the inside of ``${...}`` in a template.

    :param expression: an expression of Thymeleaf (OGNL), like ``'cu.latex("x^2").svg()'`` or ``"person.name"``
    :param format: any ``--format`` of ``th-tool eval``: ``text`` (the default), ``json``, ``yaml``,
        ``yaml-svg``, ``json-html``, ...
    :param vars: variables of the expression, each a dict or a list (as in th-tool, a variable is an object or an
        array); it goes to th-tool as JSON
    :param args: more options of ``th-tool eval``, like ``("--only", "$.name")``
    :param cwd: the working directory
    :return: the result; :class:`ThToolError` when th-tool fails (a typo in the expression: exit code 1)
    """
    options = [] if format is None else ["--format", format]
    with _Vars(vars) as var_args:
        done = run(*_color(format), *var_args, "eval", *options, *args, "--", expression, cwd=cwd)
    return Result(done.stdout, done.returncode, done.stderr, name=format, format=format)


def process(template: PathLike, *, output: Optional[PathLike] = None, vars: Optional[Mapping[str, Any]] = None,
            args: Sequence[str] = (), cwd: Optional[PathLike] = None) -> "Result":
    """Renders a template file, like ``th-tool process``.

    :param template: the template: any text file with ``[(${...})]`` or ``th:*`` attributes in it,
        like ``page.html.th`` (relative to ``cwd``)
    :param output: a file or a directory to write into (``page.html.th`` becomes ``page.html``); ``None``: the
        result is the :attr:`Result.text`
    :param vars: variables of the template, as in :func:`eval`
    :param args: more options of ``th-tool process``
    :param cwd: the working directory
    :return: the result (its text is empty when ``output`` is given)
    """
    options = [] if output is None else ["--output", os.fspath(output)]
    name = os.path.basename(os.fspath(template))
    name = name[:-3] if name.endswith(".th") else name
    with _Vars(vars) as var_args:
        done = run(*_color(None), *var_args, "process", *options, *args, "--", os.fspath(template), cwd=cwd)
    return Result(done.stdout, done.returncode, done.stderr, name=name)


class Result:
    """What th-tool printed: the text, and how Jupyter shows it (an SVG as a picture, HTML as a page).

    ``str(result)`` is the text; ``result.json()`` parses the text of ``format="json"``; in Jupyter the last
    expression of a cell shows an SVG result as a picture and an HTML result as a page.

    :ivar text: the standard output of th-tool, without the last line break
    :ivar returncode: the exit code of th-tool
    :ivar stderr: the standard error of th-tool (like ``wrote page.html``)
    :ivar format: the ``--format`` of :func:`eval`, or ``None``
    """

    def __init__(self, text: str, returncode: int = 0, stderr: str = "", *, name: Optional[str] = None,
                 format: Optional[str] = None):
        #: the standard output of th-tool, without the last line break
        self.text = text[:-1] if text.endswith("\n") else text
        #: the exit code of th-tool
        self.returncode = returncode
        #: the standard error of th-tool (like ``wrote page.html``)
        self.stderr = stderr
        #: the ``--format`` of :func:`eval`, or ``None``
        self.format = format
        self._kind = _kind_of(name, self.text)

    def json(self) -> Any:
        """:return: the text of ``eval(..., format="json")`` as Python data"""
        if self.format != "json":
            raise ValueError(f'json() needs format="json", not {self.format!r}')
        return json.loads(self.text)

    def _repr_svg_(self) -> Optional[str]:
        return self.text if self._kind == "svg" else None

    def _repr_html_(self) -> Optional[str]:
        return self.text if self._kind == "html" else None

    def __str__(self) -> str:
        return self.text

    def __repr__(self) -> str:
        text = self.text if len(self.text) <= 60 else self.text[:57] + "..."
        return f"Result({text!r})"

    def __eq__(self, other: object) -> bool:
        return isinstance(other, Result) and (self.text, self.returncode) == (other.text, other.returncode)

    __hash__ = None  # type: ignore[assignment]


def _kind_of(name: Optional[str], text: str) -> str:
    """svg, html or text: by the name (a format like yaml-svg, a file like page.html), else by the start of the text.

    Keep in step with ThToolClipboard.kindOf (th-tool), which decides the same for --clip-as=auto, and with kindOf of
    th-tool-node.
    """
    lower = (name or "").lower()
    if lower.endswith((".html", ".htm", "-html")):
        return "html"
    if lower.endswith((".svg", "-svg")):
        return "svg"
    if lower and re.search(r"\.\w+$", lower):
        return "text"  # .md, .txt, .json, ... as they are
    start = text.lstrip()[:512].lower()
    if start.startswith("<svg") or start.startswith("<?xml") and "<svg" in start:
        return "svg"
    if start.startswith("<!doctype html") or start.startswith("<html"):
        return "html"
    return "text"


def _color(format: Optional[str]) -> Sequence[str]:
    """no ANSI colors in a result, except for the formats that draw them (an SVG, an HTML page)"""
    return () if format and format.endswith(("-svg", "-html")) else ("--color", "never")


def _failure(done: "subprocess.CompletedProcess[str]") -> ThToolError:
    message = done.stderr.strip() or f"th-tool exited with the code {done.returncode}"
    return ThToolError(message, done.returncode, done.stderr, done.args)


class _Vars:
    """the variables as JSON files in a temporary directory, deleted afterwards: ``--var-file name=path`` each"""

    def __init__(self, values: Optional[Mapping[str, Any]]):
        self.values = dict(values or {})
        self.dir: Optional[str] = None

    def __enter__(self) -> Sequence[str]:
        if not self.values:
            return ()
        for name in self.values:
            if not isinstance(name, str) or not _NAME.fullmatch(name):
                raise ValueError(f"{name!r} is not a name of a variable: letters, digits and _, like person or data_2")
            value = self.values[name]
            if not isinstance(value, (Mapping, list, tuple, set, frozenset)):
                raise ValueError(f"the variable {name!r} is {type(value).__name__}: a variable of th-tool is an object "
                                 f"or a list (dict, list), like vars={{{name!r}: {{'value': ...}}}}")
        self.dir = tempfile.mkdtemp(prefix="th-tool-vars-")
        result = []
        for name, value in self.values.items():
            path = os.path.join(self.dir, f"var-{name}.json")
            with open(path, "w", encoding="utf-8") as file:
                json.dump(value, file, ensure_ascii=False, default=_json_default)
            result += ["--var-file", f"{name}={path}"]
        return result

    def __exit__(self, *exc: object) -> None:
        if self.dir:
            shutil.rmtree(self.dir, ignore_errors=True)


def _json_default(value: Any) -> Any:
    if isinstance(value, (set, frozenset, tuple)):
        return list(value)
    if hasattr(value, "isoformat"):  # date, datetime, time
        return value.isoformat()
    if isinstance(value, os.PathLike):
        return os.fspath(value)
    raise TypeError(f"a variable of th-tool must be JSON data (dict, list, str, number, bool, None), "
                    f"not {type(value).__name__}")
