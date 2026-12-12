"""The one error of this package."""

from typing import Optional, Sequence


class ThToolError(Exception):
    """th-tool failed, or there is no th-tool to run.

    :ivar returncode: the exit code of th-tool (1: an error while running, a template, a file or data; 2: a wrong
        command line), or ``None`` when th-tool did not run
    :ivar stderr: what th-tool wrote to its standard error: the message, with the line and a caret for a template
    :ivar args_: the command line that was run, or ``None``
    """

    def __init__(self, message: str, returncode: Optional[int] = None, stderr: str = "",
                 args: Optional[Sequence[str]] = None):
        super().__init__(message)
        self.returncode = returncode
        self.stderr = stderr
        self.args_ = list(args) if args is not None else None
