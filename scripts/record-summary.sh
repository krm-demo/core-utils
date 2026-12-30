#!/usr/bin/env bash
# Records real builds of examples/cu-reports/sample that end with the console summary of cu-reports (#286), into
# examples/th-tool/record (summary-gradle, summary-maven, summary-failed). From the repo root:
#
#   scripts/record-summary.sh            # publishes cu-reports and both plugins to ~/.m2, then records the three builds
#   TH_TOOL=/path/to/th-tool scripts/record-summary.sh   # another th-tool than the one on the PATH
#
# Then render them again (RecordExampleTest renders every .cast the same way) and copy the pictures next to them:
#   ./gradlew :th-tool:test --tests '*RecordExampleTest*' --rerun; cp th-tool/build/examples/record/summary-* examples/th-tool/record/
#
# th-tool record reads a pipe, so each build is told to keep its colors: Gradle --console=colored (colors without the
# progress area, which a pipe never clears), Maven -Dstyle.color=always. The first line of each recording is the
# command, as typed. The builds run in a copy of the sample in /tmp/cu-sample, so that the links they print name no
# home directory.
set -euo pipefail
cd "$(dirname "$0")/.."
ROOT=$PWD
TH_TOOL=${TH_TOOL:-th-tool}
GRADLE=${GRADLE:-$ROOT/gradlew}
MVN=${MVN:-mvn}
OUT=$ROOT/examples/th-tool/record
XML=$ROOT/examples/cu-reports/recorded   # the XML of the recorded Gradle builds: ConsoleSummaryRecordingTest reads it
SAMPLE=/tmp/cu-sample
M2=/tmp/cu-m2   # Maven's own repository for the recording: the JaCoCo agent prints its path (kept between runs)
VERSION=$(sed -n 's/^version=//p' gradle.properties)

"$GRADLE" --no-watch-fs -q -Pcu.plugins=true \
  :cu-reports:publishToMavenLocal :cu-reports-gradle-plugin:publishToMavenLocal :cu-reports-maven-plugin:publishToMavenLocal

rm -rf "$SAMPLE"
cp -R examples/cu-reports/sample "$SAMPLE"
rm -rf "$SAMPLE/build" "$SAMPLE/target" "$SAMPLE/.gradle"
mkdir -p "$M2/io/github"
rm -rf "$M2/io/github/krm-demo"
cp -R "${MAVEN_LOCAL:-$HOME/.m2/repository}/io/github/krm-demo" "$M2/io/github/"
cd "$SAMPLE"
# downloads the plugins of Maven before the recording (quietly), so that the recording shows the build
MAVEN_OPTS="${MAVEN_OPTS:-} --sun-misc-unsafe-memory-access=allow" \
  "$MVN" -q -B -Dmaven.repo.local="$M2" -Dcu.version="$VERSION" verify >/dev/null 2>&1 || true
# the version of the plugins: the one just published (the sample builds name 21.100-SNAPSHOT when run by hand)
"$GRADLE" -q -Dcu.version="$VERSION" help >/dev/null   # starts the daemon, so the recording shows the build, not that

# the XML that the summary was made of, without the name of this machine: $1 the folder for the JUnit XML
keep_xml() {
  rm -rf "${XML:?}/$1"; mkdir -p "$XML/$1"
  for f in build/test-results/test/TEST-*.xml; do
    sed -E 's/ hostname="[^"]*"/ hostname="localhost"/' "$f" > "$XML/$1/$(basename "$f")"
  done
  sed -E 's/<sessioninfo id="[^"]*"/<sessioninfo id="localhost"/g' build/reports/jacoco/test/jacocoTestReport.xml > "$XML/jacoco.xml"
}

# $1 name, $2 the command as shown, then the command itself
record() {
  local name=$1 shown=$2; shift 2
  { printf '\033[1;32m$\033[0m \033[1m%s\033[0m\n' "$shown"; "$@" 2>&1 || true; } \
    | "$TH_TOOL" record --dir "$OUT" --name "$name" --skin macos --theme light --cols 120 --rows 40 -t "$ ~/sample: $shown"
}

record summary-gradle "./gradlew --console=colored test jacocoTestReport" \
  "$GRADLE" --console=colored --no-watch-fs -Dcu.version="$VERSION" test jacocoTestReport --rerun-tasks
keep_xml passed
# Maven 3.9 on JDK 24+ warns about sun.misc.Unsafe (in Guice) and names the path of Maven: not part of the story
MAVEN_OPTS="${MAVEN_OPTS:-} --sun-misc-unsafe-memory-access=allow" record summary-maven "mvn -Dstyle.color=always verify" \
  "$MVN" -Dstyle.color=always --no-transfer-progress -Dmaven.repo.local="$M2" -Dcu.version="$VERSION" clean verify
SAMPLE_FAIL=true record summary-failed "SAMPLE_FAIL=true ./gradlew --console=colored test jacocoTestReport --continue" \
  "$GRADLE" --console=colored --no-watch-fs -Dcu.version="$VERSION" test jacocoTestReport --continue --rerun-tasks
keep_xml failed
cd "$ROOT"
rm -rf "$SAMPLE"
echo "record-summary: done; now render them (see the top of this script)"
