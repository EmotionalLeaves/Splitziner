#!/bin/sh
# Waits (up to ~9 min) for the newest CI run and prints its result and the device test summary.
cd "$(dirname "$0")/.."
for i in $(seq 1 27); do
  st=$(gh api "repos/EmotionalLeaves/Splitziner/actions/runs?per_page=1" --jq '.workflow_runs[0] | "\(.status) \(.conclusion) \(.head_sha[0:7])"')
  case "$st" in completed*) break;; esac; sleep 20
done
echo "$st"
sha=$(echo "$st" | awk '{print $3}')
gh api "repos/EmotionalLeaves/Splitziner/commits/$sha/comments" --jq '.[].body' | grep -E "CI |Device|FAIL|Assertion|e: " | head -20
