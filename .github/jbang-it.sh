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

echo "== core-utils: a recorded workload replayed in time (TimedReplay.java), and the same without core-utils"
EXPECTED_IDS=$'{"id":1}\n{"id":2}\n{"id":3}\n{"id":2}\n{"id":1}'
for SCRIPT in TimedReplay TimedReplayPlain; do
  OUT=$(jbang -Dcu.version="$VERSION" "examples/jbang/$SCRIPT.java" examples/jbang/orders.jsonl 100)
  echo "$OUT"
  IDS=$(echo "$OUT" | grep -o '{"id":[0-9]*}')
  [ "$IDS" = "$EXPECTED_IDS" ] || { echo "unexpected order of events from $SCRIPT"; exit 1; }
done

echo "== core-utils: a value later (ValueLater.java)"
OUT=$(jbang -Dcu.version="$VERSION" examples/jbang/ValueLater.java)
echo "$OUT"
echo "$OUT" | grep -q 'calls with cache() *1$' || { echo "cache() did not share the value"; exit 1; }
echo "$OUT" | grep -q 'calls without it *2$' || { echo "the lazy Mono did not run again"; exit 1; }
echo "$OUT" | grep -q 'blocking call *boundedElastic' || { echo "the blocking call did not run on boundedElastic"; exit 1; }

echo "== core-utils: retries, backoff and timeouts (Retries.java)"
OUT=$(jbang -Dcu.version="$VERSION" examples/jbang/Retries.java)
echo "$OUT"
[ "$(echo "$OUT" | grep -c ' attempt$')" = "7" ] || { echo "expected 4 + 3 attempts"; exit 1; }
echo "$OUT" | grep -q 'answer: ready$' || { echo "no answer after the backoff"; exit 1; }
echo "$OUT" | grep -q 'gave up: TimeoutException$' || { echo "no TimeoutException"; exit 1; }

echo "== th-tool: run the published jar by its coordinates"
RESULT=$(jbang $FRESH "io.github.krm-demo:th-tool:$VERSION" eval "6 * 7")
echo "$RESULT"
[ "$RESULT" = "42" ] || { echo "unexpected th-tool output"; exit 1; }

echo "== th-tool: dump helper"
RESULT=$(jbang "io.github.krm-demo:th-tool:$VERSION" eval "cu.yaml(#{'a': 1}).text()")
echo "$RESULT"
[ "$RESULT" = "a: 1" ] || { echo "unexpected th-tool dump output"; exit 1; }

echo "== th-tool: one variable 'cu' for core-utils, the JDK and Apache Commons"
RESULT=$(jbang "io.github.krm-demo:th-tool:$VERSION" eval "cu.splitWordsList('ab cd')")
echo "$RESULT"
[ "$RESULT" = $'ab\ncd' ] || { echo "unexpected cu (core-utils) output (a list: one item per line)"; exit 1; }
RESULT=$(jbang "io.github.krm-demo:th-tool:$VERSION" eval "cu.StringUtils.capitalize('hello') + cu.Math.max(3, 7)")
echo "$RESULT"
[ "$RESULT" = "Hello7" ] || { echo "unexpected cu (JDK/Commons) output"; exit 1; }

echo "== th-tool: Java API from a script (PlotSvg.java): a cubic with its roots and extrema"
jbang -Dcu.version="$VERSION" examples/jbang/PlotSvg.java "x^3 - 3x" build/jbang-cubic.svg > /dev/null
grep -q '<svg' build/jbang-cubic.svg || { echo "no SVG"; exit 1; }
grep -q '(1, −2)' build/jbang-cubic.svg || { echo 'no minimum (1, −2)'; exit 1; }
echo "build/jbang-cubic.svg: $(wc -c < build/jbang-cubic.svg) bytes"

echo "== db-tool: a query on H2 in memory, by its coordinates"
OUT=$(jbang $FRESH "io.github.krm-demo:db-tool:$VERSION" query --url jdbc:h2:mem: "select x as n, x*x as square from system_range(1, 3)")
echo "$OUT"
echo "$OUT" | grep -q '(3 rows' || { echo "no table from db-tool"; exit 1; }
echo "$OUT" | grep -q '│ 3 │      9 │' || { echo "not the squares"; exit 1; }

echo "== pg-tool: PostgreSQL only, another URL names db-tool (exit 2)"
set +e
OUT=$(jbang $FRESH "io.github.krm-demo:pg-tool:$VERSION" query --url jdbc:h2:mem: "select 1" 2>&1)
CODE=$?
set -e
echo "$OUT"
[ "$CODE" = 2 ] || { echo "pg-tool took jdbc:h2: (exit $CODE)"; exit 1; }
echo "$OUT" | grep -q 'use db-tool' || { echo "pg-tool did not name db-tool"; exit 1; }

echo "== core-utils: tunnels between ten cities inside a turning globe (GlobeTunnels.java)"
OUT=$(jbang -Dcu.version="$VERSION" examples/jbang/GlobeTunnels.java build/jbang-globe.svg)
echo "$OUT"
echo "$OUT" | grep -q '43,434 km of tunnels' || { echo "not the shortest network"; exit 1; }
grep -q '@keyframes' build/jbang-globe.svg || { echo "no animated SVG"; exit 1; }
jbang -Dcu.version="$VERSION" examples/jbang/GlobeTunnels.java --frames=360 build/jbang-globe-smooth.svg > /dev/null
[ "$(grep -o '<g class="f f[0-9]*"' build/jbang-globe-smooth.svg | sort -u | wc -l | tr -d ' ')" = 360 ] || { echo "not 360 frames"; exit 1; }
echo "build/jbang-globe.svg: $(wc -c < build/jbang-globe.svg) bytes, build/jbang-globe-smooth.svg: $(wc -c < build/jbang-globe-smooth.svg) bytes"

echo "== core-utils: the shortest network of a cube (CubeNetwork.java)"
OUT=$(jbang -Dcu.version="$VERSION" examples/jbang/CubeNetwork.java build/jbang-cube.svg build/jbang-cubes.svg)
echo "$OUT"
echo "$OUT" | grep -q 'network 1 of 12: 6.1962' || { echo "not the shortest network"; exit 1; }

echo "== core-utils: a chain hanging over a gorge (HangingChain.java)"
OUT=$(jbang -Dcu.version="$VERSION" examples/jbang/HangingChain.java build/jbang-chain.svg)
echo "$OUT"
echo "$OUT" | grep -q 'a = 36.913, sag = 39.853' || { echo "not the catenary"; exit 1; }
grep -q 'aria-label="45°"' build/jbang-chain.svg || { echo "no marks"; exit 1; }

echo "== core-utils: four days of a year from the Sun (GlobeSeasons.java)"
mkdir -p build/jbang-seasons
(cd build/jbang-seasons && jbang -Dcu.version="$VERSION" ../../examples/jbang/GlobeSeasons.java)
grep -q '@keyframes' build/jbang-seasons/globe-06-21.svg || { echo "no animated SVG"; exit 1; }

echo "all JBang end-to-end tests passed for $VERSION"
