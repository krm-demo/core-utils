#!/usr/bin/env bash
# The reports of main, as on https://krm-demo.github.io/core-utils/main/ (tests, coverage, JavaDoc, the th-tool demos),
# on your machine in build/site/, to open straight from the disk (file://), with no web server. From the repo root:
#
#   scripts/site-local.sh                       # ./gradlew pages, then build/site
#   scripts/site-local.sh -Pcu.plugins=false    # any Gradle options go to ./gradlew (see settings.gradle.kts)
#   scripts/site-local.sh --no-build            # only build/site, from what an earlier ./gradlew pages left
#   open build/site/index.html                  # Linux: xdg-open, Windows: start
#
# Failing tests do not stop it (-PignoreTestFailures): their reports show them, as on GitHub Pages. What is missing
# (a module left out, a report not built) is left out with a warning. Needs java (21+), perl and base64; nothing is
# downloaded but what ./gradlew itself takes from the repositories. The same steps for GitHub Pages: main-pages.yml.
set -euo pipefail
cd "$(dirname "$0")/.."

BUILD=true
if [ "${1:-}" = --no-build ]; then BUILD=false; shift; fi
warn() { echo "site-local: left out: $*" >&2; }

if $BUILD; then
  ./gradlew pages -PignoreTestFailures "$@"
fi

SITE=build/site
rm -rf "$SITE"
mkdir -p "$SITE/krm-kit"
cp -r site/kit/v1/head.css site/kit/v1/fonts "$SITE/krm-kit/"

commit=$(git rev-parse --short=8 HEAD 2>/dev/null || echo "no git")
when=$(date '+%Y-%m-%d %H:%M')
INDEX="$SITE/index.html"
{
  echo '<!DOCTYPE html><html lang="en"><head><meta charset="utf-8"><title>core-utils: reports of this build</title>'
  echo '<link rel="stylesheet" href="krm-kit/head.css"></head><body>'
  echo '<header class="krm-head"><div class="krm-head-row"><span class="krm-brand"><a class="krm-br" href="https://krm-demo.org/" aria-label="krm-demo.org">[(</a><a class="krm-name" href="https://krm-demo.github.io/core-utils/">core-utils</a><span class="krm-sep" aria-hidden="true">/</span><a class="krm-page" href="index.html">reports of this build</a><a class="krm-br" href="https://krm-demo.org/" aria-hidden="true" tabindex="-1">)]</a></span>'
  echo "<span class=\"krm-aside\">local · $commit · $when</span></div></header><ul>"
} > "$INDEX"

# the message of a shields.io endpoint (badges/tests.json): "123 passed", "87%"
badge() { perl -ne 'print $1 if /"message"\s*:\s*"([^"]*)"/' "$1" 2>/dev/null || true; }

found=false
for pages in */build/pages; do
  [ -d "$pages" ] || continue
  found=true
  module=$(basename "$(dirname "$(dirname "$pages")")")
  cp -r "$pages" "$SITE/$module"
  tests=$(badge "$pages/badges/tests.json")
  coverage=$(badge "$pages/badges/coverage.json")
  docs=""
  if [ -d "$pages/apidocs" ]; then docs=" · <a href=\"$module/apidocs/index.html\">JavaDoc</a>"; fi
  echo "<li><b>$module</b>: <a href=\"$module/tests/index.html\">tests</a> (${tests:-?}) · <a href=\"$module/coverage/index.html\">coverage</a> (${coverage:-?})$docs</li>" >> "$INDEX"
done
$found || { echo "site-local: no */build/pages: run ./gradlew pages first (or this script without --no-build)" >&2; exit 1; }

echo '</ul><h2>th-tool demos</h2><ul>' >> "$INDEX"
# the test site, rendered by th-tool of these sources
if ./gradlew -q :th-tool:run --args="process-dir --input-dir site/th-test-site/original --output-dir $PWD/$SITE/th-test-site/processed --clean-output" "$@"; then
  cp -r site/th-test-site/original "$SITE/th-test-site/original"
  echo '<li><b>test site</b>: <a href="th-test-site/processed/index.html">processed</a> by th-tool from <a href="th-test-site/original/index.html">the original templates</a></li>' >> "$INDEX"
else
  warn "the test site (th-tool process-dir failed)"
fi
if [ -d th-tool/build/headed/gallery ]; then
  cp -r th-tool/build/headed/gallery "$SITE/gallery"
  echo '<li><b>gallery</b>: <a href="gallery/index.html">plots and Euler&#39;s identity</a> from one JSON file</li>' >> "$INDEX"
else
  warn "the gallery (th-tool/build/headed/gallery)"
fi
if [ -d th-tool/build/headed/record ]; then
  cp -r th-tool/build/headed/record "$SITE/record"
  echo '<li><b>th-tool record</b>: <a href="record/git-log.html">git log</a> · <a href="record/gradle-build.html">a Gradle build</a> · <a href="record/ls-color.html">ls --color</a> · <a href="record/gradle-build.gif">a GIF</a></li>' >> "$INDEX"
else
  warn "the recordings (th-tool/build/headed/record)"
fi
# SVG and the viewport (examples/th-tool/viewport, task headViewport): only in a build that has it
if [ -d th-tool/build/headed/viewport ]; then
  cp -r th-tool/build/headed/viewport "$SITE/viewport"
  echo '<li><b>SVG and the viewport</b>: <a href="viewport/index.html">a few SVGs in boxes you resize</a>, with the live size, the breakpoints that match and why (<code>@media</code>, <code>@container</code>, <code>viewBox</code>)</li>' >> "$INDEX"
fi
if [ -d "$SITE/th-tool/demo" ]; then
  echo '<li><b>demo tests</b>: <a href="th-tool/demo/index.html">every picture next to the template, JSON, Java or LaTeX that made it</a></li>' >> "$INDEX"
else
  warn "the demo tests (th-tool/build/pages/demo)"
fi
echo '</ul></body></html>' >> "$INDEX"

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
