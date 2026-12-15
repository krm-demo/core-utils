#!/usr/bin/env bash
# The reports of main, as on https://krm-demo.github.io/core-utils/main/ (tests, coverage, JavaDoc, the th-tool demos),
# on your machine in build/site/, to open straight from the disk (file://), with no web server. From the repo root:
#
#   scripts/site-local.sh                       # ./gradlew pages, then build/site
#   scripts/site-local.sh -Pcu.plugins=true     # any Gradle options go to Gradle (see settings.gradle.kts)
#   GRADLE=gradle scripts/site-local.sh         # an installed Gradle instead of ./gradlew
#   scripts/site-local.sh --no-build            # only build/site, from what an earlier ./gradlew pages left
#   open build/site/index.html                  # Linux: xdg-open, Windows: start
#
# Failing tests do not stop it (-PignoreTestFailures): their reports show them, as on GitHub Pages. What is missing
# (a module left out, a report not built) is left out with a warning. Needs java (21+), perl and base64; nothing is
# downloaded but what ./gradlew itself takes from the repositories. The same steps for GitHub Pages: main-pages.yml.
set -euo pipefail
cd "$(dirname "$0")/.."

BUILD=true
GRADLE=${GRADLE:-./gradlew}
export GRADLE
if [ "${1:-}" = --no-build ]; then BUILD=false; shift; fi
warn() { echo "site-local: left out: $*" >&2; }

if $BUILD; then
  $GRADLE pages -PignoreTestFailures "$@"
fi

SITE=build/site
rm -rf "$SITE"
mkdir -p "$SITE"

found=false
for pages in */build/pages; do
  [ -d "$pages" ] || continue
  found=true
  module=$(basename "$(dirname "$(dirname "$pages")")")
  cp -r "$pages" "$SITE/$module"
done
$found || { echo "site-local: no */build/pages: run ./gradlew pages first (or this script without --no-build)" >&2; exit 1; }

# the test site, rendered by th-tool of these sources
if $GRADLE -q :th-tool:run --args="process-dir --input-dir site/th-test-site/original --output-dir $PWD/$SITE/th-test-site/processed --clean-output" "$@"; then
  cp -r site/th-test-site/original "$SITE/th-test-site/original"
else
  warn "the test site (th-tool process-dir failed)"
fi
for demo in gallery record viewport; do   # viewport (examples/th-tool/viewport, task headViewport): only in a build that has it
  if [ -d "th-tool/build/headed/$demo" ]; then cp -r "th-tool/build/headed/$demo" "$SITE/$demo"; else warn "th-tool/build/headed/$demo"; fi
done
cp -r site/redirects/plot-steps "$SITE/plot-steps"   # the five steps are in the gallery: old addresses lead there
[ -d "$SITE/th-tool/demo" ] || warn "the demo tests (th-tool/build/pages/demo)"

# the landing page: README.md, the modules with their tests and coverage, the demos that are here (as on /main/)
scripts/main-index.sh --local "$SITE" "$@"

# From the disk a browser shows a folder as a file listing, so every relative link to a folder ("x/", "./", "../")
# gets its index.html. Absolute links (https:, the header's krm-demo.org) stay as they are.
find "$SITE" -name '*.html' -print0 | xargs -0 perl -pi -e \
  's{((?:href|src)=")((?:\.\.?/|[\w.-]+/)(?:[\w.-]+/)*|\./|\.\./|\.)(")}{$1 . ($2 eq "." ? "./" : $2) . "index.html" . $3}ge'

# Chrome loads no font from file:// (CORS, origin "null"): the fonts of the header go into every head.css as data: URLs.
# JavaDoc of JDK 21 puts head.css at its root but the fonts into resource-files/ (JDK 22+: both there).
find "$SITE" -name head.css | while read -r css; do
  dir=$(dirname "$css")
  perl -pi -e 's{url\("(fonts/[^"]+\.woff)"\)}{
      my ($f) = grep { -f } ("'"$dir"'/$1", "'"$dir"'/resource-files/$1");
      $f ? do { my $b = `base64 < "$f" | tr -d "\\n"`; "url(\"data:font/woff;base64,$b\")" } : $&
    }ge' "$css"
done

echo "done: open $SITE/index.html"
