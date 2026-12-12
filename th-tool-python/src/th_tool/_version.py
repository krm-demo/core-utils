"""The version of this package, as it was installed (setup.py works it out: see there)."""

from importlib.metadata import PackageNotFoundError, version

try:
    __version__ = version("th-tool")
except PackageNotFoundError:  # run from the sources, not installed
    __version__ = "0+unknown"
