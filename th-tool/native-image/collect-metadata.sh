#!/usr/bin/env bash
# Collects what th-tool reaches by reflection, resources and proxies while it runs every example of its help,
# with the tracing agent of GraalVM, into
#   th-tool/src/main/resources/META-INF/native-image/io.github.krm-demo/th-tool-agent/reachability-metadata.json
# Run it from the root of the repository after a change that uses a new library or a new part of one:
#   GRAALVM_HOME=/path/to/graalvm-25 th-tool/native-image/collect-metadata.sh
set -euo pipefail
: "${GRAALVM_HOME:?GRAALVM_HOME must point to GraalVM 25}"
runs="$PWD/th-tool/build/native-image-agent"
out=th-tool/src/main/resources/META-INF/native-image/io.github.krm-demo/th-tool-agent/reachability-metadata.json
rm -rf "$runs"
# the launcher of installDist runs on JAVA_HOME with TH_TOOL_OPTS: one directory of metadata per run of th-tool
JAVA_HOME="$GRAALVM_HOME" \
TH_TOOL_OPTS="-agentlib:native-image-agent=config-output-dir=$runs/run-{pid}-{datetime}" \
  ./gradlew --no-watch-fs :th-tool:cliExamplesTest
python3 "$(dirname "$0")/merge-metadata.py" "$runs"/*/reachability-metadata.json > "$out"
echo "$(ls "$runs" | wc -l | tr -d ' ') runs of th-tool -> $out"
git diff --stat -- "$out"
