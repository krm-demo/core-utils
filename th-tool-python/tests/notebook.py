"""Runs notebooks against a real th-tool and compares their outputs with the saved ones (or saves them).

    python tests/notebook.py check  NOTEBOOK...   # ./gradlew :th-tool-python:notebookTest
    python tests/notebook.py update NOTEBOOK...   # ./gradlew :th-tool-python:updateNotebook

The kernel is the Python that runs this script (the venv of th-tool-python, with th_tool installed); th-tool is
TH_TOOL_BIN. The cells run in the folder of the notebook. Compared: the outputs of every code cell (text, SVG, HTML,
byte for byte), without execution counts and metadata. A cell tagged ``unchecked`` (the version of th-tool) runs,
but its output is not compared.
"""

import copy
import difflib
import pathlib
import sys

import nbformat
from nbclient import NotebookClient

HINT = "an intended change of th-tool's output? save the new outputs: ./gradlew :th-tool-python:updateNotebook"


def execute(path: pathlib.Path) -> nbformat.NotebookNode:
    nb = nbformat.read(path, as_version=4)
    NotebookClient(nb, timeout=600, kernel_name="python3",
                   resources={"metadata": {"path": str(path.parent)}}).execute()
    return nb


def joined(items: list) -> list:
    """What a cell prints comes in one piece or in many, as the timing has it: one after another they become one."""
    result = []
    for item in items:
        last = result[-1] if result else None
        if last is not None and item.output_type == last.output_type == "stream" and item.name == last.name:
            last.text += item.text
        else:
            result.append(item)
    return result


def clean(nb: nbformat.NotebookNode) -> nbformat.NotebookNode:
    """The notebook as it is saved: no local metadata, execution counts 1, 2, 3 ... (as after Run all)."""
    nb = copy.deepcopy(nb)
    nb.metadata = nbformat.from_dict({"kernelspec": {"name": "python3", "display_name": "Python 3",
                                                     "language": "python"}})
    count = 0
    for cell in nb.cells:
        tags = cell.metadata.get("tags")
        cell.metadata = nbformat.from_dict({"tags": tags} if tags else {})
        if cell.cell_type == "code":
            count += 1
            cell.execution_count = count
            cell.outputs = joined(cell.outputs)
            for output in cell.outputs:
                if "execution_count" in output:
                    output.execution_count = count
                if "metadata" in output:
                    output.metadata = nbformat.from_dict({})
    return nb


def outputs(cell) -> list:
    """What is compared: the outputs, without counts and metadata."""
    return [{k: v for k, v in o.items() if k not in ("execution_count", "metadata")} for o in cell.outputs]


def as_text(items: list) -> list:
    lines = []
    for item in items:
        for key, value in sorted(item.items()):
            if isinstance(value, dict):
                for mime, data in sorted(value.items()):
                    text = "".join(data) if isinstance(data, list) else str(data)
                    lines += [f"{key} {mime}:"] + text.splitlines()
            else:
                text = "".join(value) if isinstance(value, list) else str(value)
                lines += [f"{key}:"] + text.splitlines()
    return lines


def check(path: pathlib.Path) -> int:
    saved = nbformat.read(path, as_version=4)
    ran = clean(execute(path))
    if len(saved.cells) != len(ran.cells):
        print(f"{path}: {len(saved.cells)} cells saved, {len(ran.cells)} ran", file=sys.stderr)
        return 1
    failed = 0
    code = 0
    for old, new in zip(saved.cells, ran.cells):
        if new.cell_type != "code":
            continue
        code += 1
        if "unchecked" in new.metadata.get("tags", []):
            continue
        if outputs(old) != outputs(new):
            failed += 1
            diff = difflib.unified_diff(as_text(outputs(old)), as_text(outputs(new)), "saved", "now", n=1, lineterm="")
            print(f"{path.name}: code cell {code} printed something else:", file=sys.stderr)
            for line in list(diff)[:30]:
                print("    " + line[:160], file=sys.stderr)
    if failed:
        print(f"{failed} cell(s) differ; {HINT}", file=sys.stderr)
        return 1
    print(f"{path.name}: {code} code cells, the outputs are the saved ones")
    return 0


def update(path: pathlib.Path) -> int:
    nbformat.write(clean(execute(path)), path)
    print(f"{path}: outputs saved")
    return 0


if __name__ == "__main__":
    if len(sys.argv) < 3 or sys.argv[1] not in ("check", "update"):
        sys.exit("usage: notebook.py check|update NOTEBOOK...")
    action = {"check": check, "update": update}[sys.argv[1]]
    sys.exit(max([action(pathlib.Path(name).resolve()) for name in sys.argv[2:]]))
