#!/usr/bin/env python3
"""The timeline of a public release (release-public.yml, job "timeline"): a table and a Mermaid chart.

    .github/release-timeline.py <jobs.json> <channels.tsv or -> <version>

<jobs.json>: `gh api repos/<repo>/actions/runs/<id>/jobs` of the run; <channels.tsv>: from release-channels.sh
("channel <tab> HH:MM:SS UTC when it first served the version, or 'not yet'"). Prints Markdown; exit 1 when a stage
failed or a channel never served the version.
"""
import json
import sys
from datetime import datetime, timedelta, timezone

STAGES = {  # job name -> what it is, in this order
    "version": "which version",
    "promote": "Maven Central (upload and publish)",
    "verify": "JBang and the plugins from Maven Central",
    "gradle-plugin-portal": "Gradle Plugin Portal",
    "native": "native binaries: build, draft, gate, public",
    "channels": "channels: started and waited for",
}
CHANNELS = {
    "native": "th-tool-native release public", "homebrew": "Homebrew", "scoop": "Scoop",
    "apt-amd64": "apt amd64", "apt-arm64": "apt arm64", "dnf-x86_64": "dnf x86_64", "dnf-aarch64": "dnf aarch64",
    "pypi": "PyPI", "npm": "npm",
}


def ts(s):
    return datetime.fromisoformat(s.replace("Z", "+00:00")) if s else None


def dur(a, b):
    m, s = divmod(int((b - a).total_seconds()), 60)
    h, m = divmod(m, 60)
    return f"{h} h {m:02d} min" if h else f"{m} min {s:02d} s"


def main(jobs_file, channels_file, version):
    jobs = {j["name"]: j for j in json.load(open(jobs_file))["jobs"]}
    rows, bad = [], []
    for name, what in STAGES.items():
        j = jobs.get(name)
        if not j or not j.get("started_at"):
            continue
        start, end = ts(j["started_at"]), ts(j.get("completed_at")) or datetime.now(timezone.utc)
        result = j.get("conclusion") or "running"
        if result in ("failure", "cancelled", "timed_out"):
            bad.append(f"{name}: {result}")
        rows.append(("core-utils", what, start, end, result))

    chan_start = ts(jobs["channels"]["started_at"]) if jobs.get("channels", {}).get("started_at") else None
    if channels_file != "-" and chan_start:
        for line in open(channels_file):
            key, when = line.rstrip("\n").split("\t")
            if when == "not yet":
                bad.append(f"{key}: does not serve {version}")
                rows.append(("channels", CHANNELS.get(key, key), chan_start, chan_start, "not yet"))
                continue
            t = datetime.combine(chan_start.date(), datetime.strptime(when, "%H:%M:%S").time(), timezone.utc)
            if t < chan_start - timedelta(minutes=5):
                t += timedelta(days=1)                  # past midnight
            rows.append(("channels", CHANNELS.get(key, key), chan_start, max(t, chan_start), "success"))

    if not rows:
        print("no stages yet")
        return 1
    t0 = min(r[2] for r in rows)
    t1 = max(r[3] for r in rows)
    print(f"### Timeline of the public release {version}: {dur(t0, t1)}")
    print()
    print("| Stage | Start (UTC) | End | Took | From the start | Result |")
    print("|---|---|---|---|---|---|")
    for _, what, a, b, result in rows:
        mark = {"success": "✅", "skipped": "⏭️", "not yet": "❌ not yet"}.get(result, f"❌ {result}")
        print(f"| {what} | {a:%H:%M:%S} | {b:%H:%M:%S} | {dur(a, b)} | +{dur(t0, b)} | {mark} |")
    print()
    print("```mermaid")
    print("gantt")
    print(f"  title Public release {version} (UTC)")
    print("  dateFormat HH:mm:ss")
    print("  axisFormat %H:%M")
    section = None
    for i, (sec, what, a, b, result) in enumerate(rows):
        if sec != section:
            print(f"  section {sec}")
            section = sec
        tag = "done" if result in ("success", "skipped") else "crit"
        b = max(b, a + timedelta(seconds=30))           # a bar of zero length does not show
        print(f"  {what.replace(':', ' -')} :{tag}, s{i}, {a:%H:%M:%S}, {b:%H:%M:%S}")
    print("```")
    if bad:
        print()
        print("**Not done:** " + "; ".join(bad))
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main(*sys.argv[1:4]))
