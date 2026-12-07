#!/usr/bin/env bash
# Renders a th-tool template and checks the result, so an agent can verify its work.
#
#   check.sh TEMPLATE [th-tool options...]      e.g. check.sh card.svg --var-file data=data.json
#
# Prints th-tool's errors as they are (file:line:col, the line, a caret, a hint) and exits with its exit code.
# On success it prints where the result is, its size, and for an SVG, HTML or XML result whether it is
# well-formed XML (an SVG must be one document) and that it has no <text> and no font: th-tool draws every
# letter as a path.
#
# th-tool is taken from TH_TOOL, else from the PATH, else run with JBang (nothing is installed).
set -uo pipefail

if [ $# -lt 1 ] || [ "$1" = "-h" ] || [ "$1" = "--help" ]; then
  sed -n '2,10p' "$0" | sed 's/^# \{0,1\}//'
  exit 2
fi
template=$1
shift
if [ ! -f "$template" ]; then
  echo "check.sh: no such template: $template" >&2
  exit 2
fi

if [ -n "${TH_TOOL:-}" ]; then
  read -r -a th <<< "$TH_TOOL"
elif command -v th-tool > /dev/null 2>&1; then
  th=(th-tool)
elif command -v jbang > /dev/null 2>&1; then
  th=(jbang th-tool@krm-demo/core-utils)
else
  echo "check.sh: th-tool not found: install it (brew install krm-demo/native/th-tool) or JBang (https://www.jbang.dev)" >&2
  exit 2
fi

name=$(basename "$template")
name=${name%.th}
out=$(mktemp -d)/$name
"${th[@]}" --color never "$@" process "$template" --output "$out"
code=$?
if [ $code -ne 0 ]; then
  echo "check.sh: th-tool failed (exit code $code): fix the error above" >&2
  exit $code
fi
echo "rendered: $out ($(wc -c < "$out" | tr -d ' ') bytes)"

case "$name" in
  *.svg|*.html|*.xml|*.xhtml)
    if command -v python3 > /dev/null 2>&1; then
      if [ "${name##*.}" = "html" ] && ! head -c 200 "$out" | grep -qi '<svg\|<?xml'; then
        :   # an HTML page need not be XML
      elif python3 -c 'import sys, xml.dom.minidom; xml.dom.minidom.parse(sys.argv[1])' "$out" 2> /dev/null; then
        echo "well-formed XML: yes"
      else
        echo "check.sh: $out is not well-formed XML:" >&2
        python3 -c 'import sys, xml.dom.minidom; xml.dom.minidom.parse(sys.argv[1])' "$out" 2>&1 | tail -1 >&2
        exit 1
      fi
    fi
    if [ "${name##*.}" = "svg" ] && grep -q '<text\|font-family\|@font-face' "$out"; then
      echo "note: the SVG has <text> or a font, which viewers draw differently; cu.latex(...).paths(...) and cu.text(...).paths(...) draw letters as paths" >&2
    fi
    ;;
esac
