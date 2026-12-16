#!/usr/bin/env python3
"""Checks that the coverage reports made by a release equal those of the CI build whose results it reused (#132).

    python3 -I .github/coverage-same.py <dir of the CI artifact> [<repo root>]

For every module with both files, the totals of <module>/build/reports/jacoco/test/jacocoTestReport.xml (INSTRUCTION,
BRANCH, LINE, METHOD, CLASS: missed and covered) must be the same in the CI artifact and in the release.
JaCoCo matches its execution data to the classes by their checksums: classes that differ from those the CI build
tested would silently count as not covered. Exits with 1 on any difference, or when no module was compared.
"""
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

REPORT = Path("build/reports/jacoco/test/jacocoTestReport.xml")


def totals(path):
    # the report has a DOCTYPE; ElementTree does not fetch it
    root = ET.parse(path).getroot()
    return {c.get("type"): (int(c.get("missed")), int(c.get("covered"))) for c in root.findall("counter")}


def main():
    ci_dir = Path(sys.argv[1])
    root = Path(sys.argv[2]) if len(sys.argv) > 2 else Path(".")
    compared, differ = 0, 0
    for ci_report in sorted(ci_dir.glob(f"*/{REPORT}")):
        module = ci_report.relative_to(ci_dir).parts[0]
        own = root / module / REPORT
        if not own.is_file():
            continue        # this release did not make the coverage report of this module
        ci, rel = totals(ci_report), totals(own)
        compared += 1
        if ci == rel:
            print(f"{module}: same coverage as the CI build ({_short(ci)})")
        else:
            differ += 1
            print(f"::error::{module}: the coverage differs from the CI build")
            print(f"  CI:      {_short(ci)}")
            print(f"  release: {_short(rel)}")
    if compared == 0:
        print("::error::no coverage report to compare: the release made none, or the CI artifact has none")
        return 1
    return 1 if differ else 0


def _short(t):
    return ", ".join(f"{k} {c}/{m + c}" for k, (m, c) in sorted(t.items()))


if __name__ == "__main__":
    sys.exit(main())
