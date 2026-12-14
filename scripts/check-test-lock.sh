#!/usr/bin/env bash
#
# TDD test-lock gate.
#
# Enforces the red/green commit order inside a pull request:
#   1. Tests (and their test-coverage/ descriptions) are written first, in commits that touch
#      test code only.
#   2. Once any commit has changed production code, later commits may NOT change tests.
#   3. A single commit may not change tests and production code together.
#
# Escape hatch: the human reviewer adds the PR label "test-change-approved" in GitHub.
# CI then sets ALLOW_TEST_CHANGES=true and violations are reported as warnings only.
# Agents must never add that label themselves (see CLAUDE.md).
#
# Usage: scripts/check-test-lock.sh <base-sha> <head-sha>
#
# Paths are configurable so the same script can cover the frontend later.

set -euo pipefail

BASE="${1:?base sha required}"
HEAD="${2:?head sha required}"
TEST_PATH_REGEX="${TEST_PATH_REGEX:-^(backend/src/test/|test-coverage/)}"
MAIN_PATH_REGEX="${MAIN_PATH_REGEX:-^backend/src/main/}"
ALLOW_TEST_CHANGES="${ALLOW_TEST_CHANGES:-false}"

impl_seen=false
tests_seen_before_impl=false
violations=0

commits=$(git rev-list --reverse --no-merges "${BASE}..${HEAD}")

if [[ -z "${commits}" ]]; then
  echo "test-lock: no commits to check"
  exit 0
fi

for sha in ${commits}; do
  short=$(git rev-parse --short "${sha}")
  subject=$(git log -1 --format=%s "${sha}")
  files=$(git diff-tree --no-commit-id --name-only -r "${sha}")

  touches_test=false
  touches_main=false
  if grep -Eq "${TEST_PATH_REGEX}" <<<"${files}"; then touches_test=true; fi
  if grep -Eq "${MAIN_PATH_REGEX}" <<<"${files}"; then touches_main=true; fi

  if [[ "${touches_test}" == true && "${touches_main}" == true ]]; then
    echo "FAIL ${short} '${subject}': changes tests and production code in the same commit."
    echo "     Split it: failing tests first, implementation in a later commit."
    violations=$((violations + 1))
  elif [[ "${touches_test}" == true && "${impl_seen}" == true ]]; then
    echo "FAIL ${short} '${subject}': changes tests after implementation has started."
    echo "     If a test is genuinely wrong, stop and flag it in the PR for the reviewer."
    violations=$((violations + 1))
  fi

  if [[ "${touches_test}" == true && "${impl_seen}" == false ]]; then
    tests_seen_before_impl=true
  fi
  if [[ "${touches_main}" == true ]]; then
    impl_seen=true
  fi
done

if [[ "${impl_seen}" == true && "${tests_seen_before_impl}" == false ]]; then
  echo "WARN production code changed but no tests-only commit came first."
  echo "     Fine for config-only changes; otherwise this PR did not follow TDD."
fi

if [[ "${violations}" -gt 0 ]]; then
  if [[ "${ALLOW_TEST_CHANGES}" == true ]]; then
    echo "test-lock: ${violations} violation(s) allowed by reviewer label test-change-approved"
    exit 0
  fi
  echo "test-lock: ${violations} violation(s)"
  exit 1
fi

echo "test-lock: OK"
