#!/usr/bin/env bash
# The macOS watchdog of the workflow os-matrix. GitHub's macOS runners are sometimes not available for many minutes, and
# a job has no queue timeout (timeout-minutes counts only once it runs). So macOS runs in its own workflow,
# os-matrix-macos.yml, and this script, in a job of os-matrix on Ubuntu, watches its run for the same commit:
#   - no runner has started the macOS job within LIMIT minutes: the run is cancelled, a warning is written,
#     and the watchdog succeeds (macOS skipped; it is checked on the owner's Mac anyway);
#   - the job started: the watchdog waits for it and ends as it ended (a failed macOS is a red os-matrix);
#   - the run was cancelled by a newer commit, or there is no run at all: a warning, and success.
# LIMIT: the repository variable MACOS_QUEUE_LIMIT_MINUTES (default 10); 0 skips macOS at once.
#
#   .github/os-matrix-macos-watchdog.sh SHA EVENT      (GH_TOKEN, GITHUB_REPOSITORY; GITHUB_OUTPUT, GITHUB_STEP_SUMMARY)
# Outputs: conclusion (success, failure, skipped, cancelled, missing), run-id, note.
set -euo pipefail
sha=$1
event=$2
limit=${MACOS_QUEUE_LIMIT_MINUTES:-10}
[[ $limit =~ ^[0-9]+$ ]] || { echo "::error::MACOS_QUEUE_LIMIT_MINUTES must be a whole number of minutes, not '$limit'"; exit 1; }
repo=$GITHUB_REPOSITORY
out=${GITHUB_OUTPUT:-/dev/null}
summary=${GITHUB_STEP_SUMMARY:-/dev/null}

finish() {  # conclusion, note
  echo "conclusion=$1" >> "$out"
  echo "note=$2" >> "$out"
  echo "macOS: $2" >> "$summary"
  echo "macOS: $2"
}

# the run of os-matrix-macos for this commit and event: both workflows start at the same moment
run_id=""
for _ in $(seq 1 36); do
  run_id=$(gh api "repos/$repo/actions/workflows/os-matrix-macos.yml/runs?head_sha=$sha&event=$event&per_page=1" \
    --jq '.workflow_runs[0].id // empty')
  [ -n "$run_id" ] && break
  sleep 5
done
if [ -z "$run_id" ]; then
  echo "::warning title=macOS::no run of os-matrix-macos for ${sha:0:8} ($event) within 3 min"
  finish missing "no run of os-matrix-macos for this commit"
  exit 0
fi
echo "run-id=$run_id" >> "$out"
url="https://github.com/$repo/actions/runs/$run_id"
echo "watching $url, the limit for a runner is $limit min"

created=$(gh api "repos/$repo/actions/runs/$run_id" --jq '.created_at')
created_s=$(date -d "$created" +%s)
deadline=$(( created_s + limit * 60 ))
started=""
while true; do
  read -r status conclusion < <(gh api "repos/$repo/actions/runs/$run_id" --jq '"\(.status) \(.conclusion // "-")"')
  if [ "$status" = completed ]; then
    break
  fi
  if [ -z "$started" ]; then
    # a job is "in_progress" once a runner takes it ("queued", "waiting", "pending" before); only the macOS job
    # ("macos / tests") counts: the run also has the job "changes" (CI fast path), which finishes at once on Ubuntu
    job_status=$(gh api "repos/$repo/actions/runs/$run_id/jobs" \
      --jq 'if any(.jobs[]; (.name | startswith("macos")) and (.status == "in_progress" or .status == "completed")) then "started" else "waiting" end')
    if [ "$job_status" = started ] && [ "$limit" -gt 0 ]; then
      started=$(date +%s)
      echo "a runner started macOS $(( started - created_s )) s after the run was created"
    elif [ "$limit" -eq 0 ] || [ "$(date +%s)" -ge "$deadline" ]; then
      gh api -X POST "repos/$repo/actions/runs/$run_id/cancel" > /dev/null || true
      note="skipped, no runner within $limit min"
      [ "$limit" -eq 0 ] && note="skipped (MACOS_QUEUE_LIMIT_MINUTES=0)"
      echo "::warning title=macOS::$note; the run $url is cancelled"
      finish skipped "$note"
      exit 0
    fi
  fi
  sleep 15
done

case $conclusion in
  success)
    finish success "every test passed ($url)" ;;
  cancelled)
    echo "::warning title=macOS::the run $url was cancelled (a newer commit?)"
    finish cancelled "cancelled ($url)" ;;
  *)
    echo "::error title=macOS::the tests on macOS ended with $conclusion: $url"
    finish "$conclusion" "the tests ended with $conclusion ($url)"
    exit 1 ;;
esac
