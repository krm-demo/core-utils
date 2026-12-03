#!/usr/bin/env bash
# End-to-end tests of the published artifacts with JBang.
#
#   .github/jbang-it.sh <version> [--remote]
#
# Without --remote the artifacts come from the local Maven repository (~/.m2, after `./gradlew publishToMavenLocal`);
# with --remote JBang downloads them from Maven Central, which is how a release is verified after publishing.
set -euo pipefail
VERSION="$1"
cd "$(dirname "$0")/.."
export JBANG_NO_VERSION_CHECK=1
FRESH=""
[ "${2:-}" = "--remote" ] && FRESH="--fresh"

echo "== core-utils: smoke test of the library"
jbang $FRESH -Dcu.version="$VERSION" examples/jbang/SmokeTest.java

echo "== core-utils: dump example"
echo '{"name":"core-utils","tags":["json","yaml"],"yes":"yes"}' > build/jbang-it-input.json
OUT=$(jbang -Dcu.version="$VERSION" examples/jbang/DumpJson.java build/jbang-it-input.json --yaml)
echo "$OUT"
[ "$OUT" = $'name: core-utils\ntags:\n- json\n- yaml\n"yes": "yes"' ] || { echo "unexpected YAML"; exit 1; }

echo "== th-tool: run the published jar by its coordinates"
RESULT=$(jbang $FRESH "io.github.krm-demo:th-tool:$VERSION" eval "'th-tool says ' + (1 + 1)")
echo "$RESULT"
[[ "$RESULT" == *"th-tool says 2"* ]] || { echo "unexpected th-tool output"; exit 1; }

echo "== th-tool: dump helper"
RESULT=$(jbang "io.github.krm-demo:th-tool:$VERSION" eval "cu.yaml(#{'a': 1}).text()")
echo "$RESULT"
[ "$RESULT" = "a: 1" ] || { echo "unexpected th-tool dump output"; exit 1; }

echo "all JBang end-to-end tests passed for $VERSION"
