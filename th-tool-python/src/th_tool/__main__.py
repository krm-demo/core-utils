"""``python -m th_tool ARGS``: runs th-tool with the standard input, output and error of this process, and exits
with its exit code."""

import subprocess
import sys

from ._binary import find_binary
from ._error import ThToolError


def main() -> int:
    try:
        binary = find_binary()
    except ThToolError as error:
        print(f"error: {error}", file=sys.stderr)
        return 1
    return subprocess.call([binary, *sys.argv[1:]])


if __name__ == "__main__":
    sys.exit(main())
