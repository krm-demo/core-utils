"""Finds the th-tool executable that this package runs."""

import os
import shutil
import sysconfig
from typing import Optional

from ._error import ThToolError

#: what to do when there is no th-tool at all
INSTALL_HINT = """th-tool is not installed (not in TH_TOOL_BIN, not in this Python environment, not on PATH).
Install it in one of these ways (https://github.com/krm-demo/core-utils/tree/main/th-tool#install):
  macOS, Linux:  brew install krm-demo/native/th-tool
  Windows:       scoop bucket add krm-demo-native https://github.com/krm-demo/scoop-native
                 scoop install krm-demo-native/th-tool
  Linux:         apt or dnf from https://github.com/krm-demo/linux-native
  on the JVM:    jbang app install th-tool@krm-demo/core-utils   (needs JBang: https://www.jbang.dev/)
or point TH_TOOL_BIN at an executable of th-tool."""

_NAMES = ("th-tool.exe", "th-tool.cmd", "th-tool.bat") if os.name == "nt" else ("th-tool",)


def find_binary() -> str:
    """The th-tool executable; the first one of these wins:

    1. the environment variable ``TH_TOOL_BIN``;
    2. the binary that a platform wheel installed into the scripts directory of this Python environment;
    3. ``th-tool`` on ``PATH`` (Homebrew, Scoop, apt, dnf, a JBang app);

    otherwise :class:`ThToolError` with the ways to install it.
    """
    env = os.environ.get("TH_TOOL_BIN", "").strip()
    if env:
        if os.path.isfile(env):
            return env
        if os.path.isdir(env):
            raise ThToolError(_folder_message(env))
        raise ThToolError(f"TH_TOOL_BIN is {env!r}, which is not a file")
    found = _in_scripts_dir() or shutil.which("th-tool")
    if found:
        return found
    raise ThToolError(INSTALL_HINT)


def _folder_message(folder: str) -> str:
    """TH_TOOL_BIN names a folder: right for install.sh of th-tool-native, wrong here."""
    return (f"TH_TOOL_BIN is {folder!r}, which is a folder, not a file: here it is the path of th-tool itself, "
            f"like {os.path.join(folder, _NAMES[0])!r} (for install.sh of th-tool-native the same name is the folder "
            f"to install into)")


def _in_scripts_dir() -> Optional[str]:
    scripts = sysconfig.get_path("scripts")
    if not scripts:
        return None
    for name in _NAMES:
        path = os.path.join(scripts, name)
        if os.path.isfile(path) and os.access(path, os.X_OK):
            return path
    return None
