"""pg-tool from Python: SQL on PostgreSQL and the databases that speak its protocol.

A thin layer over the command ``pg-tool``, which does the work; anything not covered here is :func:`run` with the
command line of pg-tool (``pg-tool query --help``)::

    import pg_tool as pg
    rows = pg.query("select datname from pg_database", url="jdbc:postgresql://localhost:5432/app", user="app",
                    password=os.environ["APP_PASSWORD"])
    rows[0]["datname"]                                          # the rows are dicts, column -> value
    pg.save("select * from pg_stat_activity", "activity.html", url=...)   # also .svg, .png, .gif, .json, .yaml
    pg.run("--version").stdout

The password never goes on the command line: it is handed to pg-tool in its environment (``DB_TOOL_PASSWORD``).
pg-tool only reads unless ``write=True``.

pg-tool itself is found by :func:`find_binary`: ``PG_TOOL_BIN`` (the path of the executable), the binary a platform
wheel installed, or ``pg-tool`` on ``PATH``. For a database other than PostgreSQL use db-tool (Java, JBang), which
takes any JDBC driver: ``jbang db-tool@krm-demo/core-utils query ...``.
"""

import json
import os
import shutil
import subprocess
import sysconfig
from importlib.metadata import PackageNotFoundError, version as _version
from typing import Any, Dict, List, Optional, Sequence, Union

try:
    __version__ = _version("krm-demo-pg-tool")  # the name on PyPI (#350); the command and the import stay pg-tool
except PackageNotFoundError:  # run from the sources, not installed
    __version__ = "0+unknown"

__all__ = ["run", "query", "save", "find_binary", "PgToolError", "__version__"]

PathLike = Union[str, "os.PathLike[str]"]

#: what to do when there is no pg-tool at all
INSTALL_HINT = """pg-tool is not installed (not in PG_TOOL_BIN, not in this Python environment, not on PATH).
Point PG_TOOL_BIN at an executable of pg-tool, or use db-tool on the JVM (any JDBC database):
  jbang db-tool@krm-demo/core-utils query --url jdbc:postgresql://host:5432/database "select 1\""""

_NAMES = ("pg-tool.exe", "pg-tool.cmd", "pg-tool.bat") if os.name == "nt" else ("pg-tool",)


class PgToolError(Exception):
    """pg-tool failed, or there is no pg-tool to run.

    :ivar returncode: the exit code (1: an error while running, like no connection; 2: a wrong command line, like
        a URL of another database), or ``None`` when pg-tool did not run
    :ivar stderr: what pg-tool wrote to its standard error: the message and a hint
    """

    def __init__(self, message: str, returncode: Optional[int] = None, stderr: str = ""):
        super().__init__(message)
        self.returncode = returncode
        self.stderr = stderr


def find_binary() -> str:
    """The pg-tool executable: ``PG_TOOL_BIN``, then the scripts directory of this Python, then ``PATH``."""
    env = os.environ.get("PG_TOOL_BIN", "").strip()
    if env:
        if os.path.isfile(env):
            return env
        raise PgToolError(f"PG_TOOL_BIN is {env!r}, which is not a file: it is the path of pg-tool itself")
    scripts = sysconfig.get_path("scripts")
    for name in _NAMES if scripts else ():
        path = os.path.join(scripts, name)
        if os.path.isfile(path) and os.access(path, os.X_OK):
            return path
    found = shutil.which("pg-tool")
    if found:
        return found
    raise PgToolError(INSTALL_HINT)


def run(*args: str, check: bool = True, input: Optional[str] = None, password: Optional[str] = None,
        timeout: Optional[float] = None) -> "subprocess.CompletedProcess[str]":
    """Runs pg-tool with these arguments, like ``pg-tool ARGS`` in a shell (without the quoting of a shell).

    :param args: the command line, one argument each: ``run("query", "--url", url, "select 1")``
    :param check: raise :class:`PgToolError` when pg-tool exits with another code than 0
    :param input: the text for the standard input (UTF-8), like a statement after ``-``
    :param password: the password of the database, given to pg-tool in its environment, never as an argument
    :param timeout: seconds before the process is stopped
    """
    env = dict(os.environ)
    if password is not None:
        env["DB_TOOL_PASSWORD"] = password
    env.setdefault("NO_COLOR", "1")
    done = subprocess.run([find_binary(), *args], input=input, capture_output=True, text=True, encoding="utf-8",
                          env=env, timeout=timeout)
    if check and done.returncode != 0:
        message = done.stderr.strip().splitlines()[0] if done.stderr.strip() else f"pg-tool exited with {done.returncode}"
        raise PgToolError(message, done.returncode, done.stderr)
    return done


def _options(url: Optional[str], user: Optional[str], max_rows: Optional[int], timeout: Optional[int],
             write: bool) -> List[str]:
    opts: List[str] = []
    if url:
        opts += ["--url", url]
    if user:
        opts += ["--user", user]
    if max_rows is not None:
        opts += ["--max-rows", str(max_rows)]
    if timeout is not None:
        opts += ["--timeout", str(timeout)]
    if write:
        opts.append("--write")
    return opts


def query(sql: str, url: Optional[str] = None, user: Optional[str] = None, password: Optional[str] = None,
          max_rows: Optional[int] = None, timeout: Optional[int] = None, write: bool = False) -> List[Dict[str, Any]]:
    """Runs one statement and returns its rows as dicts, column name -> value (numbers, strings, ``None``).

    :param url: ``jdbc:postgresql://host:5432/database``; without it ``DB_TOOL_URL`` of the environment
    :param user: the user; without it ``DB_TOOL_USER``
    :param password: the password, given in the environment; without it ``DB_TOOL_PASSWORD`` or ``~/.pgpass``
    """
    out = run("query", *_options(url, user, max_rows, timeout, write), "--format", "json", "-", input=sql,
              password=password).stdout
    return json.loads(out) if out.strip() else []


def save(sql: str, output: PathLike, url: Optional[str] = None, user: Optional[str] = None,
         password: Optional[str] = None, title: Optional[str] = None, page_rows: Optional[int] = None,
         order_by: Sequence[str] = (), max_rows: Optional[int] = None, timeout: Optional[int] = None) -> str:
    """Runs one statement and writes its result to a file, the format from its extension: ``.html`` (sorting and
    filters), ``.svg`` (pages, or several orderings), ``.png``, ``.gif``, ``.json``, ``.yaml``, ``.txt`` (a table).

    :return: the path of the file
    """
    opts = _options(url, user, max_rows, timeout, False) + ["-o", os.fspath(output)]
    if title:
        opts += ["--title", title]
    if page_rows is not None:
        opts += ["--page-rows", str(page_rows)]
    for column in order_by:
        opts += ["--order-by", column]
    run("query", *opts, "-", input=sql, password=password)
    return os.fspath(output)
