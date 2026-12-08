#!/usr/bin/env bash
# Uploads a bundle to the Maven Central Publisher API and waits until it is published.
#
#   .github/central-publish.sh <bundle.zip> <deployment name> [--validate-only]
#
# With --validate-only the bundle is uploaded for validation only (publishingType=USER_MANAGED), checked by
# Maven Central (signatures, checksums, POM fields, sources and javadoc jars) and then dropped: nothing is published.
# Internal releases use it, so a public release never meets a surprise.
#
# Needs MAVEN_CENTRAL_USERNAME and MAVEN_CENTRAL_PASSWORD (a user token of https://central.sonatype.com).
# Exits with 1 when Central rejects the bundle (its errors are printed) or when it takes longer than 60 minutes.
# See https://central.sonatype.org/publish/publish-portal-api/
set -euo pipefail
BUNDLE="$1"
NAME="${2:-$(basename "$BUNDLE")}"
MODE="${3:-}"
TYPE=AUTOMATIC
[ "$MODE" = "--validate-only" ] && TYPE=USER_MANAGED
: "${MAVEN_CENTRAL_USERNAME:?not set}" "${MAVEN_CENTRAL_PASSWORD:?not set}"
API=https://central.sonatype.com/api/v1/publisher
AUTH="Authorization: Bearer $(printf '%s:%s' "$MAVEN_CENTRAL_USERNAME" "$MAVEN_CENTRAL_PASSWORD" | base64 -w0)"
SUMMARY="${GITHUB_STEP_SUMMARY:-/dev/null}"

ID=$(curl -sS --fail-with-body -X POST -H "$AUTH" \
  -F "bundle=@$BUNDLE;type=application/zip" \
  "$API/upload?publishingType=$TYPE&name=$(jq -rn --arg n "$NAME" '$n|@uri')")
echo "deployment id: $ID"
echo "- Maven Central deployment \`$ID\`" >> "$SUMMARY"

for i in $(seq 1 360); do
  STATUS=$(curl -sS --fail-with-body -X POST -H "$AUTH" "$API/status?id=$ID")
  STATE=$(echo "$STATUS" | jq -r .deploymentState)
  echo "$(date -u +%H:%M:%S) $STATE"
  case "$STATE" in
    VALIDATED)
      if [ "$TYPE" = USER_MANAGED ]; then
        echo "- validated by Maven Central (not published); dropping the deployment" >> "$SUMMARY"
        curl -sS --fail-with-body -X DELETE -H "$AUTH" "$API/deployment/$ID" || true
        exit 0
      fi ;;
    PUBLISHED)
      echo "- published: $(echo "$STATUS" | jq -r '.purls | join(", ")')" >> "$SUMMARY"
      exit 0 ;;
    FAILED)
      echo "$STATUS" | jq .
      { echo "- **FAILED**:"; echo '```json'; echo "$STATUS" | jq .errors; echo '```'; } >> "$SUMMARY"
      exit 1 ;;
  esac
  sleep 10
done
echo "Maven Central did not finish within 60 minutes; the last state was $STATE" | tee -a "$SUMMARY"
if [ "$STATE" = PUBLISHING ]; then
  echo "It is still publishing: when the version is on https://repo1.maven.org, run release-public again with the" \
    "same version; it skips the upload and does the rest." | tee -a "$SUMMARY"
fi
exit 1
