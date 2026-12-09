#!/usr/bin/env bash
# The report of one system of the workflow os-matrix, as Markdown: what th-tool sees there (environment.md of
# ThToolEnvironmentIT), th-tool record in each shell (record.md of ThToolRecordIT) and how many tests ran and failed. The summary page of the run shows it, and the page
# https://krm-demo.github.io/core-utils/os-matrix/ shows the reports of all systems (th-tool renders it).
#
#   .github/os-matrix-summary.sh LABEL [DIR]    DIR: where the build directories are (default: .)
set -euo pipefail
label=$1
dir=${2:-.}
report=$dir/th-tool/build/reports/th-tool-environment/environment.md
if [ -f "$report" ]; then
  cat "$report"
else
  printf '## th-tool on %s\n\nNo environment report: the tests did not get that far.\n\n' "$label"
fi
# th-tool record at the end of a pipe in each shell, with its pictures (ThToolRecordIT)
record=$dir/th-tool/build/reports/th-tool-environment/record.md
if [ -s "$record" ]; then
  cat "$record"
fi
for f in "$dir"/th-tool/build/test-results/cliExamplesTest/*.xml \
         "$dir"/core-utils/build/test-results/test/*.xml \
         "$dir"/th-tool/build/test-results/test/*.xml; do
  [ -f "$f" ] || continue
  sed -n 's/.*<testsuite name="\([^"]*\)" tests="\([0-9]*\)" skipped="\([0-9]*\)" failures="\([0-9]*\)" errors="\([0-9]*\)".*/\1 \2 \3 \4 \5/p' "$f"
done | awk 'BEGIN { print "| tests | run | skipped | failed |"; print "|---|--:|--:|--:|" }
            { n = split($1, p, "."); if (p[n] ~ /IT$/) { print "| " p[n] " (through JBang) | " $2 " | " $3 " | " $4 + $5 " |" }
              else if ($1 ~ /krmdemo\.thtool/) { tt += $2; ts += $3; tf += $4 + $5 } else { t += $2; s += $3; f += $4 + $5 } }
            END { if (t) print "| core-utils (unit) | " t " | " s " | " f " |"
                  if (tt) print "| th-tool (unit) | " tt " | " ts " | " tf " |" }'
