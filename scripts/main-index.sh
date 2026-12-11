#!/usr/bin/env bash
# The landing page of the reports of main: <site>/index.html, rendered by th-tool from site/th-templates/main-index.html.th
# with README.md and */build/pages of this build. Both main-pages.yml (https://krm-demo.github.io/core-utils/main/) and
# scripts/site-local.sh (build/site/index.html) call it, after they have put the modules and the demos into <site>.
# From the repo root:
#
#   scripts/main-index.sh <site>                  # the site of GitHub Pages: the commit links to GitHub
#   scripts/main-index.sh --local <site> [opts]   # the local site; any Gradle options go to ./gradlew
#
# Also copies into <site>: krm-kit/ (the header of krm-demo.org) and the pictures that README.md shows by a
# relative path (examples/th-tool/gallery/rendered/parabola.svg ...), so the page shows them without GitHub.
set -euo pipefail
cd "$(dirname "$0")/.."

LOCAL=false
if [ "${1:-}" = --local ]; then LOCAL=true; shift; fi
SITE=${1:?usage: scripts/main-index.sh [--local] <site> [gradle options]}
shift
mkdir -p "$SITE"
SITE=$(cd "$SITE" && pwd)

mkdir -p build/main-index "$SITE/krm-kit"
sha=${GITHUB_SHA:-$(git rev-parse HEAD 2>/dev/null || echo 0000000000000000)}
printf '{"sha": "%s", "site": "%s", "local": %s}\n' "$sha" "$SITE" "$LOCAL" > build/main-index/var-page.json

${GRADLE:-./gradlew} -q :th-tool:run "$@" --args="--var-file page=build/main-index/var-page.json --var-file gradle=gradle.properties \
  process site/th-templates/main-index.html.th --output $SITE/index.html"
grep -q 'id="modules"' "$SITE/index.html"

cp -r site/kit/v1/head.css site/kit/v1/fonts "$SITE/krm-kit/"
# the pictures of README.md: every relative src, and every relative link to a picture
perl -ne 'print "$1\n" while /(?:src|href)="(?![a-z]+:|[#\/])([^"?#]+\.(?:svg|png|gif|jpg))"/g' "$SITE/index.html" \
  | sort -u | while read -r pic; do
      if [ -f "$pic" ]; then mkdir -p "$SITE/$(dirname "$pic")"; cp "$pic" "$SITE/$pic"; fi
    done
echo "main-index: $SITE/index.html"
