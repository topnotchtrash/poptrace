---
name: start-spec
description: Build one approved spec end to end with strict TDD (red commit, green commit, refactor) and open a PR with evidence.
argument-hint: "[spec-number]"
disable-model-invocation: true
---

Build spec $ARGUMENTS. Follow `CLAUDE.md` exactly; it wins over anything here.

## 0. Preconditions (stop and report if any fails)
- `docs/specs/$ARGUMENTS-*.md` exists and is merged on `main` (the owner approved it).
- All its dependencies are done in `docs/specs/BACKLOG.md`.
- Any "fix first" item from the last review is already handled.
- `git status` is clean and `main` is up to date (`git switch main`, `git pull --ff-only origin main`).

## 1. Branch and draft PR
- `git switch -c spec/$ARGUMENTS-<short-name>`
- Push, then open a draft PR with the PR template filled in as far as possible.

## 2. Red
- Write failing tests for every acceptance criterion. Unit tests `*Test.java` for domain
  rules; integration tests `*IT.java` (Testcontainers) for endpoints, persistence and access
  control.
- Describe every new test in `test-coverage/<module>.md` (format in `test-coverage/README.md`),
  mapping each to the acceptance criteria it covers. Every criterion must be covered.
- Run `mvn verify` and confirm the new tests fail for the right reason (not compile errors in
  unrelated code).
- Commit tests and coverage docs only: `test($ARGUMENTS): <summary>`. Push.

## 3. Green
- Implement in `backend/src/main/` only until `mvn verify` passes. Never touch test files or
  `test-coverage/` from here on. If a test is wrong, stop and explain it in the PR.
- Commit: `feat($ARGUMENTS): <summary>`. Push.

## 4. Refactor
- Clean up with tests green, production code only. Commit: `refactor($ARGUMENTS): <summary>`.

## 5. Local gates (all must pass)
From `backend/`: `mvn spotless:apply`, `mvn verify`, `mvn spotbugs:check`,
`mvn test-compile pitest:mutationCoverage`, `mvn license:add-third-party`.
From the repo root: `python3 scripts/check-test-coverage-docs.py` and
`bash scripts/check-test-lock.sh origin/main HEAD`.
Commit any formatting changes as `style($ARGUMENTS): format`.

## 6. Finish
- In `docs/specs/BACKLOG.md`, set this spec's Status to `done` (merging the PR is what makes
  it true). Commit alone: `docs($ARGUMENTS): mark done in backlog`. Push.
- Complete the PR template: risk tier, the criterion-to-test table, PIT score, dependencies
  added, anything not done or needing a decision.
- `gh pr ready`, then report: PR link, what was built, what the owner should look at first.
