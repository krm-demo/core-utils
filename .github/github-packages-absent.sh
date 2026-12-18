#!/usr/bin/env bash
# Checks that no module of a release is in GitHub Packages yet, before anything is uploaded there.
#
#   .github/github-packages-absent.sh <staging dir>
#
# The staging dir (build/staging-deploy) has the Maven layout of exactly what goes to GitHub Packages, so every
# *.pom in it is looked up at the same path of https://maven.pkg.github.com/krm-demo/core-utils (HEAD: 200 = there,
# 404 = not there). GitHub Packages never accepts a version twice: after a partial upload (#195) a new run of the
# same version would fail with 409 Conflict in the middle of the upload. This check fails first, with the list of
# packages to delete (see the recovery steps at the top of release-internal.yml).
#
# Needs GITHUB_PACKAGES_TOKEN (the GITHUB_TOKEN of the job, packages: read). Exits with 1 when a module is there
# or when GitHub Packages gives another answer than 200 or 404.
set -euo pipefail
STAGING="$1"
: "${GITHUB_PACKAGES_TOKEN:?not set}"
BASE=https://maven.pkg.github.com/krm-demo/core-utils
FOUND=()
UNKNOWN=()
while IFS= read -r pom; do
  path="${pom#"$STAGING"/}"
  # --retry: 429, 5xx and timeouts are asked again (HEAD changes nothing), up to 5 minutes for one module
  code=$(curl -s -I -o /dev/null -w '%{http_code}' --retry 8 --retry-delay 5 --retry-max-time 300 \
           -u "x:$GITHUB_PACKAGES_TOKEN" "$BASE/$path")
  case "$code" in
    404) ;;
    200) FOUND+=("$path") ;;
    *)   UNKNOWN+=("$path (HTTP $code)") ;;
  esac
done < <(find "$STAGING" -type f -name '*.pom' | sort)

if [ ${#FOUND[@]} -gt 0 ]; then
  echo "::error::already in GitHub Packages (a partial upload of an earlier run?): ${#FOUND[@]} module(s)"
  printf '  %s\n' "${FOUND[@]}"
  echo "Delete these versions (Packages of krm-demo/core-utils, or gh api -X DELETE .../versions/<id>), then run again."
  exit 1
fi
if [ ${#UNKNOWN[@]} -gt 0 ]; then
  echo "::error::GitHub Packages gave an unexpected answer:"
  printf '  %s\n' "${UNKNOWN[@]}"
  exit 1
fi
echo "none of $(find "$STAGING" -type f -name '*.pom' | wc -l | tr -d ' ') modules is in GitHub Packages yet"
