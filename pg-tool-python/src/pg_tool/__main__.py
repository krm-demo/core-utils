"""python -m pg_tool ARGS: pg-tool ARGS, with its output and exit code."""

import subprocess
import sys

from . import find_binary

if __name__ == "__main__":
    sys.exit(subprocess.call([find_binary(), *sys.argv[1:]]))
