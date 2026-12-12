"""The version of the package th-tool; everything else is in pyproject.toml.

core-utils commits no version at a release: the version lives in the git tag (21.52.1), and gradle.properties says
the line (version=21.52-SNAPSHOT). The first of these wins:

1. TH_TOOL_VERSION: the Gradle build (the version it builds, 21.52.1 in a release) and the channel pypi-native;
2. the tag of the checkout, when HEAD is exactly a release: pip install "git+https://...core-utils@21.52.1#subdirectory=th-tool-python";
3. gradle.properties of the checkout: 21.52-SNAPSHOT becomes the PEP 440 version 21.52.dev0;
4. PKG-INFO of a source distribution, which keeps the version it was made with.
"""

import os
import re
import subprocess

from setuptools import setup

HERE = os.path.dirname(os.path.abspath(__file__))
RELEASE = re.compile(r"\d+\.\d+\.\d+")


def pep440(version: str) -> str:
    """21.52.1 stays 21.52.1; 21.52-SNAPSHOT becomes 21.52.dev0"""
    version = version.strip()
    if version.endswith("-SNAPSHOT"):
        return version[: -len("-SNAPSHOT")] + ".dev0"
    return version


def from_tag():
    try:
        tag = subprocess.run(["git", "describe", "--tags", "--exact-match", "HEAD"], cwd=HERE, capture_output=True,
                             text=True, timeout=10).stdout.strip()
    except (OSError, subprocess.SubprocessError):
        return None
    return tag if RELEASE.fullmatch(tag) else None


def from_file(path, pattern):
    try:
        with open(path, encoding="utf-8") as file:
            match = re.search(pattern, file.read(), re.MULTILINE)
    except OSError:
        return None
    return match.group(1) if match else None


def version() -> str:
    return pep440(os.environ.get("TH_TOOL_VERSION", "").strip()
                  or from_tag()
                  or from_file(os.path.join(HERE, "..", "gradle.properties"), r"^version=(\S+)")
                  or from_file(os.path.join(HERE, "PKG-INFO"), r"^Version: (\S+)")
                  or "0.dev0")


# setuptools writes its metadata (th_tool.egg-info) into build/, not next to the sources
os.makedirs(os.path.join(HERE, "build"), exist_ok=True)
setup(version=version(), options={"egg_info": {"egg_base": "build"}})
