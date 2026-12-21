#!/usr/bin/env bash
# Blocks edits to test files when TDD_PHASE=green (set via: export TDD_PHASE=green)
set -euo pipefail
[[ "${TDD_PHASE:-}" != "green" ]] && exit 0

# Extract tool_input.file_path from the hook JSON on stdin without jq.
# file_path is the first "file_path" key in PreToolUse input for Edit and Write.
input=$(cat)
file=""
if [[ "$input" =~ \"file_path\"[[:space:]]*:[[:space:]]*\"(([^\"\\]|\\.)*)\" ]]; then
  file=${BASH_REMATCH[1]}
fi

# Normalize Windows paths: JSON-escaped backslashes (\\) and plain backslashes become /.
file=${file//\\//}
while [[ "$file" == *//* ]]; do file=${file//\/\//\/}; done

if [[ "$file" =~ (src/test/|\.spec\.ts$|\.test\.ts$|/e2e/) ]]; then
  echo "Blocked: '$file' is a test file and TDD_PHASE=green. Tests are the committed contract. \
If you believe the test is wrong, stop and explain why to the developer." >&2
  exit 2
fi
exit 0
