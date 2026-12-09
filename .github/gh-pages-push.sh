#!/usr/bin/env bash
# Commits what is staged in a checkout of the branch gh-pages and pushes it (issue #108).
#
# pages.yml (the catalog and the docs of releases), main-pages.yml (/main/) and os-matrix.yml (/os-matrix/) each write
# their own part of gh-pages, so they run at the same time, each in a concurrency group of its own. When another one
# pushed in the meantime, the push is rejected: then this script rebases on it and pushes again, a few times.
#
#   cd gh-pages && git add -A main && ../src/.github/gh-pages-push.sh "Reports of main 1a2b3c4d"
set -euo pipefail
message=$1
git config user.name github-actions
git config user.email github-actions@github.com
if git diff --cached --quiet; then
  echo "nothing changed"
  exit 0
fi
git commit -q -m "$message"
for attempt in 1 2 3 4 5 6; do
  if git push -q origin HEAD:gh-pages; then
    echo "pushed: $message"
    exit 0
  fi
  echo "push rejected (attempt $attempt): rebasing on the new gh-pages"
  sleep $((attempt * 3))
  git pull -q --rebase origin gh-pages
done
echo "::error::could not push to gh-pages: $message"
exit 1
