"""Tests of the package th-tool against a real th-tool: TH_TOOL_BIN (./gradlew :th-tool-python:pythonTest sets it to
the launcher of ./gradlew :th-tool:installDist, th-tool on the JVM)."""

import builtins
import json
import os
import re
import subprocess
import sys
import sysconfig
import tempfile

import pytest

import th_tool as th
from th_tool import _binary
from th_tool import _kind_of

POSIX = os.name != "nt"


@pytest.fixture(autouse=True)
def needs_th_tool():
    if not os.environ.get("TH_TOOL_BIN"):
        pytest.fail("TH_TOOL_BIN is not set: run ./gradlew :th-tool-python:pythonTest -Pcu.python=true")


# ---- run --------------------------------------------------------------------------------------------------------

def test_run_gives_the_finished_process():
    done = th.run("--version")
    assert done.returncode == 0
    assert done.stdout.startswith("th-tool ")


def test_run_passes_the_standard_input():
    done = th.run("--color", "never", "--var-file", "data=-", "eval", "data.city", input='{"city": "Zürich"}')
    assert done.stdout.strip() == "Zürich"


def test_run_without_check_returns_the_exit_code():
    done = th.run("no-such-command", check=False)
    assert done.returncode == 2
    assert "unknown command" in done.stderr


def test_run_in_a_directory(tmp_path):
    (tmp_path / "hello.txt").write_text("[(${1 + 1})]", encoding="utf-8")
    assert th.run("process", "hello.txt", cwd=tmp_path).stdout.strip() == "2"


# ---- eval -------------------------------------------------------------------------------------------------------

def test_eval_an_expression():
    result = th.eval("1 + 2 * 3")
    assert str(result) == "7"
    assert result.text == "7"
    assert result.returncode == 0
    assert repr(result) == "Result('7')"


def test_eval_an_expression_that_starts_with_a_minus():
    assert th.eval("-1 + 2").text == "1"


def test_eval_with_nested_variables_and_non_ascii_text():
    person = {"name": "Zoë", "city": {"name": "Zürich", "zip": 8001}, "langs": ["Java", "Kotlin", "日本語"]}
    assert th.eval("person.name + ' from ' + person.city.name", vars={"person": person}).text == "Zoë from Zürich"
    assert th.eval("person.langs[2] + ' ' + person.city.zip", vars={"person": person}).text == "日本語 8001"


def test_eval_with_several_variables_of_lists_and_dicts():
    result = th.eval("a.size() + b.x", vars={"a": [1, 2, 3], "b": {"x": 4}})
    assert result.text == "7"


def test_eval_as_json():
    data = {"name": "Ann", "tags": ["a", "ü"], "n": 7, "ok": True, "none": None}
    result = th.eval("data", format="json", vars={"data": data})
    assert result.json() == data


def test_eval_as_yaml():
    assert th.eval("#{'name': 'Ann'}", format="yaml").text == "name: Ann"


def test_json_only_for_the_json_format():
    with pytest.raises(ValueError, match='format="json"'):
        th.eval("1").json()


def test_eval_with_more_options():
    result = th.eval("#{'name': 'Ann', 'age': 7}", format="json", args=("--only", "$.name"))
    assert result.json() == {"name": "Ann"}


def test_the_variable_files_are_deleted(monkeypatch):
    made = []
    mkdtemp = tempfile.mkdtemp

    def recording(*args, **kwargs):
        made.append(mkdtemp(*args, **kwargs))
        return made[-1]

    monkeypatch.setattr(tempfile, "mkdtemp", recording)
    th.eval("p.x", vars={"p": {"x": 1}})
    with pytest.raises(th.ThToolError):
        th.eval("p.x +", vars={"p": {"x": 1}})
    assert len(made) == 2
    assert not any(os.path.exists(d) for d in made)


def test_a_variable_is_a_dict_or_a_list():
    with pytest.raises(ValueError, match="an object or a list"):
        th.eval("name", vars={"name": "Ann"})


def test_a_variable_has_a_name_of_letters_digits_and_underscores():
    with pytest.raises(ValueError, match="not a name of a variable"):
        th.eval("x", vars={"my-var": {}})


def test_variables_of_dates_tuples_and_sets_go_as_json():
    import datetime
    result = th.eval("d.day + ' ' + d.pair[1]", vars={"d": {"day": datetime.date(2026, 12, 12), "pair": (1, 2)}})
    assert result.text == "2026-12-12 2"


# ---- errors -----------------------------------------------------------------------------------------------------

def test_a_wrong_expression_is_an_error_with_exit_code_1():
    with pytest.raises(th.ThToolError) as error:
        th.eval("1 +")
    assert error.value.returncode == 1
    assert "syntax error" in error.value.stderr
    assert "syntax error" in str(error.value)
    assert error.value.args_[-1] == "1 +"


def test_a_wrong_command_line_is_an_error_with_exit_code_2():
    with pytest.raises(th.ThToolError) as error:
        th.run("evl", "1")
    assert error.value.returncode == 2
    assert "did you mean" in error.value.stderr


def test_a_missing_template_is_an_error():
    with pytest.raises(th.ThToolError) as error:
        th.process("no-such-template.html.th")
    assert error.value.returncode in (1, 2)
    assert "no-such-template.html.th" in error.value.stderr


# ---- process ----------------------------------------------------------------------------------------------------

def test_process_to_the_result(tmp_path):
    (tmp_path / "list.md.th").write_text(
        "# [(${page.title})]\n<th:block th:each=\"x : ${items}\">- [(${x})]\n</th:block>", encoding="utf-8")
    result = th.process("list.md.th", cwd=tmp_path, vars={"page": {"title": "Größe"}, "items": ["a", "b"]})
    assert result.text == "# Größe\n- a\n- b"
    assert result._repr_html_() is None and result._repr_svg_() is None  # .md: text, as it is


def test_process_into_a_file(tmp_path):
    (tmp_path / "page.html.th").write_text("<p>[(${p.name})]</p>", encoding="utf-8")
    result = th.process(tmp_path / "page.html.th", output=tmp_path / "out" / "page.html", vars={"p": {"name": "Ann"}})
    assert result.text == ""
    assert "wrote" in result.stderr
    assert (tmp_path / "out" / "page.html").read_text(encoding="utf-8").strip() == "<p>Ann</p>"


def test_process_an_svg_template_shows_as_a_picture(tmp_path):
    (tmp_path / "dot.svg.th").write_text('<svg xmlns="http://www.w3.org/2000/svg"><circle th:attr="r=${2 + 3}"/></svg>',
                                         encoding="utf-8")
    result = th.process("dot.svg.th", cwd=tmp_path)
    assert 'r="5"' in result._repr_svg_()
    assert result._repr_html_() is None


# ---- Result in Jupyter ------------------------------------------------------------------------------------------

def test_an_svg_result_shows_as_a_picture():
    result = th.eval('cu.latex("x^2 - 1").svg()')
    assert result.text.startswith("<svg")
    assert result._repr_svg_() == result.text
    assert result._repr_html_() is None


def test_an_svg_format_shows_as_a_picture():
    result = th.eval("#{'name': 'Ann'}", format="yaml-svg")
    assert result._repr_svg_() is not None


def test_an_html_format_shows_as_a_page():
    result = th.eval("#{'name': 'Ann'}", format="json-html")
    assert result._repr_html_() == result.text
    assert result._repr_svg_() is None


def test_a_text_result_shows_as_text():
    result = th.eval("'<b>not html</b>'")
    assert result._repr_svg_() is None and result._repr_html_() is None


@pytest.mark.parametrize("name, text, kind", [
    ("yaml-svg", "", "svg"),
    ("json-html", "", "html"),
    ("page.html", "", "html"),
    ("page.htm", "", "html"),
    ("pic.svg", "", "svg"),
    ("notes.md", "<svg>", "text"),            # the name decides: .md is text
    (None, "  <svg xmlns=...>", "svg"),
    (None, '<?xml version="1.0"?>\n<svg>', "svg"),
    (None, "<!DOCTYPE html><html>", "html"),
    (None, "<html lang=en>", "html"),
    (None, "<p>a fragment</p>", "text"),
    ("text", "7", "text"),
    ("json", "{}", "text"),
])
def test_the_kind_of_a_result_as_for_clip_as_auto(name, text, kind):
    assert _kind_of(name, text) == kind


# ---- python -m th_tool ------------------------------------------------------------------------------------------

def test_python_m_th_tool_runs_th_tool():
    done = subprocess.run([sys.executable, "-m", "th_tool", "--version"], capture_output=True, text=True,
                          encoding="utf-8")
    assert done.returncode == 0
    assert done.stdout.startswith("th-tool ")


def test_python_m_th_tool_exits_with_the_code_of_th_tool():
    done = subprocess.run([sys.executable, "-m", "th_tool", "evl", "1"], capture_output=True, text=True,
                          encoding="utf-8")
    assert done.returncode == 2
    assert "did you mean" in done.stderr


def test_python_m_th_tool_without_th_tool(monkeypatch, tmp_path):
    env = {k: v for k, v in os.environ.items() if k != "TH_TOOL_BIN"}
    env["PATH"] = str(tmp_path)
    done = subprocess.run([sys.executable, "-m", "th_tool", "--version"], capture_output=True, text=True,
                          encoding="utf-8", env=env)
    if done.returncode == 0:  # a platform wheel's binary in this environment's scripts: nothing to test here
        pytest.skip("th-tool is in the scripts directory of this environment")
    assert done.returncode == 1
    assert "th-tool is not installed" in done.stderr


# ---- where the binary comes from --------------------------------------------------------------------------------

def fake(directory, name="th-tool"):
    os.makedirs(directory, exist_ok=True)
    path = os.path.join(directory, name)
    with open(path, "w", encoding="utf-8") as file:
        file.write("#!/bin/sh\necho fake\n")
    os.chmod(path, 0o755)
    return path


@pytest.mark.skipif(not POSIX, reason="fake binaries are shell scripts")
class TestFindBinary:

    def test_th_tool_bin_wins(self, monkeypatch, tmp_path):
        mine = fake(tmp_path / "mine")
        monkeypatch.setenv("TH_TOOL_BIN", mine)
        monkeypatch.setattr(sysconfig, "get_path", lambda name: fake(tmp_path / "scripts") and str(tmp_path / "scripts"))
        monkeypatch.setenv("PATH", os.path.dirname(fake(tmp_path / "path")))
        assert th.find_binary() == mine

    def test_th_tool_bin_that_is_not_a_file(self, monkeypatch, tmp_path):
        monkeypatch.setenv("TH_TOOL_BIN", str(tmp_path / "missing"))
        with pytest.raises(th.ThToolError, match="TH_TOOL_BIN"):
            th.find_binary()

    def test_th_tool_bin_that_is_a_folder(self, monkeypatch, tmp_path):
        monkeypatch.setenv("TH_TOOL_BIN", str(tmp_path))
        with pytest.raises(th.ThToolError, match="which is a folder, not a file: here it is the path of th-tool"):
            th.find_binary()

    def test_the_scripts_directory_before_path(self, monkeypatch, tmp_path):
        monkeypatch.delenv("TH_TOOL_BIN")
        scripts = fake(tmp_path / "scripts")
        monkeypatch.setattr(sysconfig, "get_path", lambda name: str(tmp_path / "scripts"))
        monkeypatch.setenv("PATH", os.path.dirname(fake(tmp_path / "path")))
        assert th.find_binary() == scripts

    def test_path_when_nothing_else(self, monkeypatch, tmp_path):
        monkeypatch.delenv("TH_TOOL_BIN")
        monkeypatch.setattr(sysconfig, "get_path", lambda name: str(tmp_path / "empty-scripts"))
        on_path = fake(tmp_path / "path")
        monkeypatch.setenv("PATH", os.path.dirname(on_path))
        assert th.find_binary() == on_path

    def test_a_file_in_scripts_that_cannot_run_is_skipped(self, monkeypatch, tmp_path):
        monkeypatch.delenv("TH_TOOL_BIN")
        os.chmod(fake(tmp_path / "scripts"), 0o644)
        monkeypatch.setattr(sysconfig, "get_path", lambda name: str(tmp_path / "scripts"))
        on_path = fake(tmp_path / "path")
        monkeypatch.setenv("PATH", os.path.dirname(on_path))
        assert th.find_binary() == on_path

    def test_none_gives_the_ways_to_install(self, monkeypatch, tmp_path):
        monkeypatch.delenv("TH_TOOL_BIN")
        monkeypatch.setattr(sysconfig, "get_path", lambda name: str(tmp_path / "empty-scripts"))
        monkeypatch.setenv("PATH", str(tmp_path / "empty-path"))
        with pytest.raises(th.ThToolError) as error:
            th.find_binary()
        assert error.value.returncode is None
        for line in ("brew install krm-demo/native/th-tool", "scoop install krm-demo-native/th-tool",
                     "linux-native", "jbang", "TH_TOOL_BIN"):
            assert line in str(error.value)
        assert _binary.INSTALL_HINT == str(error.value)


# ---- the version ------------------------------------------------------------------------------------------------

def test_the_version_is_the_one_of_the_build():
    expected = os.environ.get("TH_TOOL_VERSION")
    if not expected:
        pytest.skip("TH_TOOL_VERSION is not set (the Gradle build sets it)")
    pep440 = expected[: -len("-SNAPSHOT")] + ".dev0" if expected.endswith("-SNAPSHOT") else expected
    assert th.__version__ == pep440


# ---- every example of the help, in its Python form (docs/th-tool-everywhere.md) ----------------------------------

# generated by ./gradlew :th-tool:updateDocs from ThToolExamples, checked word for word by ThToolDocsTest
with open(os.path.join(os.path.dirname(__file__), "examples.json"), encoding="utf-8") as _file:
    EXAMPLES = json.load(_file)


@pytest.mark.skipif(not POSIX, reason="the files of an example are made by bash commands")
@pytest.mark.parametrize("ex", EXAMPLES, ids=[f"example{ex['n']}" for ex in EXAMPLES])
def test_every_example_of_the_help_in_python(ex, tmp_path):
    """the Python form of the example (python -c, as docs/th-tool-everywhere.md shows it), checked as ThToolExamplesIT
    checks the command line"""
    piped_input = None
    if ex["setup"]:
        made = subprocess.run(["bash", "-c", ex["setup"]], cwd=tmp_path, capture_output=True, text=True,
                              encoding="utf-8")
        assert made.returncode == 0, made.stderr
        if ex["piped"]:
            piped_input = made.stdout  # what the commands before | th-tool print
    if ex["piped"]:  # a shell only in the docs: here th.run with the output of the commands as the standard input
        done = th.run(*ex["args"], cwd=tmp_path, input=piped_input)
    else:  # the Python form of the docs, as it is
        done = subprocess.run([sys.executable, "-c", ex["python"]], cwd=tmp_path, capture_output=True, text=True,
                              encoding="utf-8")
        assert done.returncode == 0, done.stderr
    out = done.stdout.replace("\r\n", "\n")
    actual = out[:-1] if out.endswith("\n") else out
    assert "\x1b[" not in out, "no color codes when the output is not a terminal"
    assert [line for line in done.stderr.splitlines() if not line.startswith(("wrote ", "Picked up "))] == []
    if ex["check"] is None:
        assert actual == ex["output"]
    else:
        assert re.fullmatch(ex["check"], actual, re.DOTALL), f"{actual!r} should match {ex['check']!r}"
    if ex["file"]:
        assert (tmp_path / ex["file"]).stat().st_size > 0


# ---- help() -----------------------------------------------------------------------------------------------------

def test_help_documents_every_public_name():
    import pydoc
    for name in th.__all__:
        if name != "__version__":
            assert (getattr(th, name).__doc__ or "").strip(), name
    page = pydoc.render_doc(th, renderer=pydoc.plaintext)
    for text in ("import th_tool as th", ":param vars:", ":ivar text:", "TH_TOOL_BIN", "pip install"):
        assert text in page, text


def test_the_eval_lines_of_the_package_docstring_run():
    lines = [line.split("#")[0].strip() for line in th.__doc__.splitlines() if line.strip().startswith("th.eval(")]
    assert len(lines) >= 4
    for line in lines:
        result = builtins.eval(line, {"th": th})
        assert str(result).strip(), line
    assert repr(th.eval("person.name", vars={"person": {"name": "Ann"}})) == "Result('Ann')"

