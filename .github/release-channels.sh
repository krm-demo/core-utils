#!/usr/bin/env bash
# Waits until every channel serves th-tool <version>, and writes when each one first did (release-public.yml):
#   .github/release-channels.sh <version> <timeout-minutes> <out.tsv>
# The channels: the public GitHub release of krm-demo/th-tool-native, Homebrew, Scoop, apt (amd64, arm64),
# dnf (x86_64, aarch64), PyPI and npm. npm counts only once it has a real release (its placeholder is 0.0.0).
# <out.tsv>: "channel <tab> UTC time it first served <version> (or 'not yet')". Exit 1 when the time runs out.
set -euo pipefail
VERSION=$1
TIMEOUT_MIN=$2
OUT=$3

RAW=https://raw.githubusercontent.com/krm-demo
PAGES=https://krm-demo.github.io/linux-native
get() { curl -fsSL --retry 2 "$@" 2>/dev/null; }
has() { grep -qx "$VERSION"; }

probe() {
  case $1 in
    native)   get https://api.github.com/repos/krm-demo/th-tool-native/releases/latest | jq -r .tag_name | has ;;
    homebrew) get "$RAW/homebrew-native/main/Formula/th-tool.rb" | sed -n 's/^  version "\(.*\)"$/\1/p' | has ;;
    scoop)    get "$RAW/scoop-native/main/bucket/th-tool.json" | jq -r .version | has ;;
    apt-*)    get "$PAGES/apt/dists/stable/main/binary-${1#apt-}/Packages" | sed -n 's/^Version: \(.*\)-1$/\1/p' | has ;;
    dnf-*)
      local primary
      primary=$(get "$PAGES/rpm/repodata/repomd.xml" | sed -n 's|.*href="\(repodata/[^"]*-primary\.xml\.[a-z]*\)".*|\1|p')
      [ -n "$primary" ] || return 1
      get "$PAGES/rpm/$primary" | case $primary in *.zst) zstd -dc ;; *.gz) gunzip -c ;; *.xz) xz -dc ;; esac \
        | tr '<' '\n' | grep -x "arch>${1#dnf-}" -A3 | sed -n 's|^version .*ver="\([^"]*\)".*|\1|p' | has ;;
    pypi)     get "https://pypi.org/pypi/th-tool/$VERSION/json" > /dev/null ;;
    npm)      get "https://registry.npmjs.org/th-tool/$VERSION" > /dev/null ;;
  esac
}

channels=(native homebrew scoop apt-amd64 apt-arm64 dnf-x86_64 dnf-aarch64 pypi)
npm_latest=$(get https://registry.npmjs.org/th-tool/latest | jq -r '.version // empty' || true)
if [ -n "$npm_latest" ] && [ "$npm_latest" != 0.0.0 ]; then channels+=(npm)
else echo "npm: only the placeholder 0.0.0 is there (publishing is off): not waited for"; fi

declare -A seen
deadline=$(( $(date -u +%s) + TIMEOUT_MIN * 60 ))
while :; do
  left=0
  for c in "${channels[@]}"; do
    [ -n "${seen[$c]:-}" ] && continue
    if probe "$c"; then seen[$c]=$(date -u +%H:%M:%S); echo "${seen[$c]} $c serves $VERSION"
    else left=$((left + 1)); fi
  done
  [ "$left" -eq 0 ] && break
  [ "$(date -u +%s)" -ge "$deadline" ] && break
  sleep 60
done

: > "$OUT"
for c in "${channels[@]}"; do printf '%s\t%s\n' "$c" "${seen[$c]:-not yet}" >> "$OUT"; done
cat "$OUT"
[ "$left" -eq 0 ]
