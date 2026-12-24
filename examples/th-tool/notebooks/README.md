# th-tool notebooks

[← examples](../../README.md) · [Gallery](../gallery/rendered/README.md) · [The Python package](../../../th-tool-python/README.md)

[![Open in Colab](https://colab.research.google.com/assets/colab-badge.svg)](https://colab.research.google.com/github/krm-demo/core-utils/blob/main/examples/th-tool/notebooks/th-tool-gallery.ipynb)
[![view on nbviewer](https://img.shields.io/badge/view-nbviewer-f37626?labelColor=555&logo=jupyter)](https://nbviewer.org/github/krm-demo/core-utils/blob/main/examples/th-tool/notebooks/th-tool-gallery.ipynb)

[`th-tool-gallery.ipynb`](th-tool-gallery.ipynb): the pictures of the gallery made from Python data, with
`import th_tool as th`. Plots from dicts (change a function or a range, run the cell again), formulas, colored YAML,
a template, a diff of two YAML documents. GitHub shows it with its outputs; Colab runs it.

[`steiner-networks.ipynb`](steiner-networks.ipynb): the shortest network that joins points in space or cities on the
Earth (a Steiner tree), with `cu.steiner`, `cu.tunnels`, `cu.spaceOf` and `cu.globeOf`: change the points or the cities
and run the cell again. [Open it in Colab](https://colab.research.google.com/github/krm-demo/core-utils/blob/main/examples/th-tool/notebooks/steiner-networks.ipynb).

**Where it runs.** Anywhere with Python and th-tool: Jupyter or VS Code on your machine, after
`pip install "git+https://github.com/krm-demo/core-utils@<version>#subdirectory=th-tool-python"` and th-tool
installed ([the ways](../../../README.md#install-th-tool)); Colab once `pip install th-tool` is live on PyPI (the
first cell installs it). Not in JupyterLite or Pyodide (Python in the browser cannot start a program), and not where
there is no native th-tool (Alpine, Windows on ARM) unless `TH_TOOL_BIN` points at th-tool on the JVM.

**Tested.** CI runs the notebooks against th-tool on the JVM and compares every output with the saved one, SVG byte
for byte (`./gradlew :th-tool-python:notebookTest -Pcu.python=true`). After an intended change of th-tool's output,
`./gradlew :th-tool-python:updateNotebook -Pcu.python=true` saves the new outputs. The outputs have no randomness or
timestamps; only the first cell, the version of th-tool, is not compared.
