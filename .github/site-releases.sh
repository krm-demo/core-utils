#!/usr/bin/env bash
# The release folders of GitHub Pages (#270), run by pages.yml in the checkout of gh-pages:
#   .github/site-releases.sh <gh-pages dir> <gh release list --json tagName,isPrerelease>
#
# - keeps the folders of the 10 newest releases (each ~48 MB: docs, coverage, tests, gallery, demo tests), and always
#   those of the latest public and the latest internal release; the catalog keeps a row for every release, with
#   Maven Central and javadoc.io for the folders that went (GitHub Pages allows 1 GB a site);
# - writes the stable addresses, small pages that redirect, so a page of an old release never links to a stale one:
#     latest/<page>           the latest public release (Maven Central)
#     latest-internal/<page>  the latest internal release (the newest one built and tested)
#   for every page that a release has: the JavaDoc, tests and coverage of core-utils and th-tool, the gallery, the
#   recordings' section, the viewport demo and the demo tests.
set -euo pipefail
site=$1
releases=$2
KEEP=10

cd "$site"
newest() { sort -V | tail -1; }
latest_public=$(jq -r '.[] | select(.isPrerelease == false) | .tagName' "$releases" | grep -E '^[0-9]+\.[0-9]+\.[0-9]+$' | newest || true)
latest_internal=$(jq -r '.[].tagName' "$releases" | grep -E '^[0-9]+\.[0-9]+\.[0-9]+$' | newest || true)
echo "latest public: ${latest_public:-none}, latest internal: ${latest_internal:-none}"

# the newest folders stay, and the two latest whatever their age
mapfile -t folders < <(ls -1d 21.* 2>/dev/null | grep -E '^[0-9]+\.[0-9]+\.[0-9]+$' | sort -V || true)
count=${#folders[@]}
for i in "${!folders[@]}"; do
  dir=${folders[$i]}
  if [ $((count - i)) -le "$KEEP" ] || [ "$dir" = "$latest_public" ] || [ "$dir" = "$latest_internal" ]; then continue; fi
  echo "removed: $dir (older than the $KEEP newest releases)"
  rm -rf "$dir"
done

# the pages of a release, relative to its folder, and the folder that must exist for each
pages=(
  core-utils/index.html core-utils/test-report/index.html core-utils/coverage/index.html
  th-tool/index.html th-tool/test-report/index.html th-tool/coverage/index.html
  gallery/index.html viewport/index.html th-tool/demo/index.html
)
redirects() {   # <alias> <version> <what it is>
  local alias=$1 version=$2 what=$3
  rm -rf "$alias"
  [ -n "$version" ] && [ -d "$version" ] || return 0
  for page in "${pages[@]}"; do
    local dir up to
    dir=$(dirname "$page")
    up=$(printf '%s' "$alias/$dir" | sed 's|[^/]*|..|g')
    # a page that this release does not have (the gallery before 21.64) leads to its row in the catalog
    if [ -f "$version/$page" ]; then to="$version/$page"; else to="releases/index.html#v$version"; fi
    mkdir -p "$alias/$dir"
    cat > "$alias/$page" <<EOF
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8">
<title>core-utils $version: the $what</title>
<meta http-equiv="refresh" content="0; url=$up/$to">
<link rel="canonical" href="https://krm-demo.github.io/core-utils/$to">
</head>
<body>
<p>The $what is <a href="$up/$to">core-utils $version</a>.</p>
</body>
</html>
EOF
  done
  echo "$alias/ -> $version"
}
redirects latest "$latest_public" "latest public release"
redirects latest-internal "$latest_internal" "latest internal release"

# any deeper address under latest/ or latest-internal/ (a class of the JavaDoc, a file of the gallery) is not a page of
# its own: GitHub Pages answers it with 404.html, which sends it to the same path in that release (a script file of
# its own, latest.js; without scripts the page names both releases)
cat > latest.js <<JS
// written by .github/site-releases.sh of core-utils: the releases behind the stable addresses
(function () {
  var to = { "latest-internal/": "${latest_internal}/", "latest/": "${latest_public}/" };
  var base = "/core-utils/", path = location.pathname;
  if (path.indexOf(base) !== 0) return;
  var rest = path.substring(base.length);
  for (var alias in to) {
    if (rest.indexOf(alias) === 0 && to[alias] !== "/") {
      location.replace(base + to[alias] + rest.substring(alias.length) + location.search + location.hash);
      return;
    }
  }
})();
JS
cat > 404.html <<HTML
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>core-utils: no such page</title>
<script src="/core-utils/latest.js"></script>
</head>
<body>
<p>No such page on the site of core-utils. An address under <code>latest/</code> leads to the latest public release
(${latest_public:-none}), one under <code>latest-internal/</code> to the latest internal release
(${latest_internal:-none}).</p>
<p><a href="https://krm-demo.github.io/core-utils/index.html">The site map</a> · <a href="https://krm-demo.github.io/core-utils/releases/index.html">the release catalog</a></p>
</body>
</html>
HTML
