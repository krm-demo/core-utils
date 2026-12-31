"""The tests of the package pg-tool, against the launchers of this build (pythonTest of build.gradle.kts):

- PG_TOOL_BIN: pg-tool on the JVM, for the version and what it refuses (no PostgreSQL in CI);
- DB_TOOL_BIN: db-tool on the JVM, the same command line, for queries on H2 in memory.
"""

import json
import os

import pytest

import pg_tool as pg

H2 = "jdbc:h2:mem:"


@pytest.fixture
def db_tool(monkeypatch):
    """the queries run through db-tool, which has the same command line and H2 inside"""
    monkeypatch.setenv("PG_TOOL_BIN", os.environ["DB_TOOL_BIN"])


def test_version():
    assert pg.run("--version").stdout.startswith("pg-tool " + os.environ["PG_TOOL_VERSION"])
    assert pg.__version__.startswith(os.environ["PG_TOOL_VERSION"].replace("-SNAPSHOT", ".dev"))


def test_another_database_names_db_tool():
    with pytest.raises(pg.PgToolError) as error:
        pg.query("select 1", url=H2)
    assert error.value.returncode == 2
    assert str(error.value).startswith("pg-tool works with PostgreSQL")
    assert "use db-tool (Java, JBang)" in str(error.value)


def test_no_server_gives_a_hint():
    with pytest.raises(pg.PgToolError) as error:
        pg.query("select 1", url="jdbc:postgresql://127.0.0.1:1/none", timeout=5, password="not-printed")
    assert error.value.returncode == 1
    assert "hint: " in error.value.stderr
    assert "not-printed" not in error.value.stderr


def test_rows_as_dicts(db_tool):
    rows = pg.query("select x as n, x * x as square, null as nothing from system_range(1, 3)", url=H2)
    assert rows == [{"N": 1, "SQUARE": 1, "NOTHING": None}, {"N": 2, "SQUARE": 4, "NOTHING": None},
                    {"N": 3, "SQUARE": 9, "NOTHING": None}]


def test_url_from_the_environment(db_tool, monkeypatch):
    monkeypatch.setenv("DB_TOOL_URL", H2)
    assert pg.query("select 'Ann' as name") == [{"NAME": "Ann"}]


def test_read_only_unless_write(db_tool):
    with pytest.raises(pg.PgToolError) as error:
        pg.query("create table t (id int)", url=H2)
    assert error.value.returncode in (1, 2)
    assert pg.query("create table t (id int)", url=H2, write=True) == [{"updated": 0}]


@pytest.mark.parametrize("name, start", [("rows.html", "<!DOCTYPE html>"), ("rows.svg", "<svg"),
                                         ("rows.json", "["), ("rows.txt", "┌")])
def test_save(db_tool, tmp_path, name, start):
    path = pg.save("select x as n from system_range(1, 25)", tmp_path / name, url=H2, title="Rows", page_rows=10)
    with open(path, encoding="utf-8") as file:
        assert file.read().lstrip().startswith(start)


def test_save_png(db_tool, tmp_path):
    path = pg.save("select 1 as one", tmp_path / "one.png", url=H2)
    with open(path, "rb") as file:
        assert file.read(8) == b"\x89PNG\r\n\x1a\n"


def test_no_binary(monkeypatch, tmp_path):
    monkeypatch.setenv("PG_TOOL_BIN", str(tmp_path))
    with pytest.raises(pg.PgToolError, match="not a file"):
        pg.find_binary()
