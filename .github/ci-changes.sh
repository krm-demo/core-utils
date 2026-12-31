#!/usr/bin/env bash
# CI fast path (CLAUDE.md, "CI fast path"): does this pull request need the full pipeline (build, every test, JBang,
# the OS matrix), or does it change only Markdown text that nothing builds, tests or renders, such as a typo in a README?
# Called by the reusable workflow changes.yml, which build.yml, os-matrix.yml and os-matrix-macos.yml run first.
#
#   .github/ci-changes.sh BASE HEAD      (GITHUB_OUTPUT, GITHUB_STEP_SUMMARY when in Actions)
# Output: code=true (the full pipeline) or code=false (the fast path).
#
# Conservative on purpose: a file takes the fast path only when it is on the list below, and every other file, or a
# changed line that a test or a page reads, takes the full path. When in doubt, add a file to the full path, never the
# other way round. Both paths check the links of the added Markdown lines (a relative link must point to a file of
# the commit); a broken one fails this step.
set -euo pipefail
base=$1
head=$2
out=${GITHUB_OUTPUT:-/dev/null}
summary=${GITHUB_STEP_SUMMARY:-/dev/null}

# 1. files that may take the fast path: Markdown that no build step, test or page reads
fast_file() {
  case $1 in
    # generated sections, checked word for word by ThToolDocsTest (./gradlew :th-tool:updateDocs)
    th-tool/README.md|docs/jbang-installation.md|docs/th-tool-everywhere.md|docs/ansi-escape-sequences.md) return 1 ;;
    # inputs of tests, of the gallery and of the sites; the skill of th-tool has evals; the READMEs of th-tool-python
    # and th-tool-node (and of pg-tool-python and pg-tool-node) are the pages of their packages (pip install and npm
    # pack read them); CuReportsPluginTest reads
    # the snippets of the README of the Gradle plugin
    site/*|skills/*|examples/th-tool/*|th-tool-python/*|th-tool-node/*|pg-tool-python/*|pg-tool-node/*|*/src/*|.github/*) return 1 ;;
    cu-reports-gradle-plugin/README.md) return 1 ;;
    *.md) return 0 ;;
  esac
  return 1
}

# 2. in some fast files, lines that a test or a page reads: a change of such a line takes the full path
risky_lines() {
  case $1 in
    # the landing page /main/ (site/th-templates/main-index.html.th) is README.md cut at its first <h2>, with its
    # pictures copied; ThToolDocsTest checks every "jbang th-tool@..." line
    README.md)          echo '^#|<|!\[|^```|jbang ' ;;
    examples/README.md) echo '^```|jbang ' ;;
    *)                  echo '' ;;
  esac
}

reasons=()
fast=()
lint=()
full() { reasons+=("$1"); }

if ! changes=$(git diff --name-status -M "$base" "$head"); then
  echo "::warning::git diff failed: the full pipeline"
  echo "code=true" >> "$out"
  exit 0
fi

while IFS=$'\t' read -r status path1 path2; do
  [ -n "$status" ] || continue
  paths=("$path1"); [ -n "${path2:-}" ] && paths+=("$path2")
  for p in "${paths[@]}"; do
    if ! fast_file "$p"; then full "$p"; continue; fi
    pattern=$(risky_lines "$p")
    if [ -n "$pattern" ] && git diff -U0 "$base" "$head" -- "$p" | grep -E '^[+-]' | grep -vE '^(\+\+\+|---) ' \
         | cut -c2- | grep -qE "$pattern"; then
      full "$p (a changed line that a test or a page reads)"
      continue
    fi
    fast+=("$p")
  done
  final=${path2:-$path1}
  case $status in D) ;; *) [[ $final == *.md ]] && lint+=("$final") ;; esac
done <<< "$changes"

# the added lines of a Markdown file at HEAD, without those in fenced code (``` or ~~~, closed by a fence of the same
# character at least as long): a link there is text, like the template of the gallery quoted in the skill of th-tool
added_text() {
  local hunks
  hunks=$(git diff -U0 "$base" "$head" -- "$1" | sed -nE 's/^@@ [^+]*\+([0-9]+)(,([0-9]+))? @@.*/\1 \3/p')
  git show "$head:$1" | HUNKS=$hunks awk '
    BEGIN {
      n = split(ENVIRON["HUNKS"], h, "\n")
      for (i = 1; i <= n; i++) {
        split(h[i], p, " "); c = p[2] == "" ? 1 : p[2] + 0
        for (j = 0; j < c; j++) added[p[1] + j] = 1
      }
    }
    {
      marker = ""
      if (match($0, /^ *(```+|~~~+)/)) { marker = substr($0, RSTART, RLENGTH); sub(/^ +/, "", marker) }
      if (fence == "" && marker != "") { fence = marker; next }
      if (fence != "") {
        if (marker != "" && substr(marker, 1, 1) == substr(fence, 1, 1) && length(marker) >= length(fence) \
            && $0 ~ /^ *(`+|~+) *$/) fence = ""
        next
      }
      if (added[NR]) print
    }'
}

# the links of the added lines: a relative link must point to a file of the commit
broken=()
for f in "${lint[@]+"${lint[@]}"}"; do
  dir=$(dirname "$f")
  while IFS= read -r target; do
    t=${target%%#*}; t=${t%% *}
    case $t in ''|*:*|/*|*'{'*) continue ;; esac
    p=$(realpath -m --relative-to=. "$dir/$t")
    git cat-file -e "$head:$p" 2>/dev/null || broken+=("$f: $target")
  done < <(added_text "$f" | grep -oE '\]\([^)]+\)' | sed -E 's/^\]\((.*)\)$/\1/' || true)
done

if [ ${#reasons[@]} -eq 0 ]; then
  echo "code=false" >> "$out"
  echo "CI fast path: only Markdown text changed (${#fast[@]} files), the build, the tests and the OS matrix are skipped"
  printf '  %s\n' "${fast[@]+"${fast[@]}"}"
  { echo "### CI fast path"; echo "Only Markdown text changed: the build, the tests and the OS matrix are skipped."
    printf -- '- `%s`\n' "${fast[@]+"${fast[@]}"}"; } >> "$summary"
else
  echo "code=true" >> "$out"
  echo "the full pipeline, because of:"
  printf '  %s\n' "${reasons[@]}" | head -20
  { echo "### Full pipeline"; echo "Changed files that the build, a test or a page reads:"
    printf -- '- `%s`\n' "${reasons[@]}" | head -20; } >> "$summary"
fi

if [ ${#broken[@]} -gt 0 ]; then
  printf '::error::a broken relative link in %s\n' "${broken[@]}"
  exit 1
fi
