# CLAUDE.md

Rules for every agent working in this repository. Read this file fully before starting a spec.
If a rule here conflicts with a spec, stop and ask in the PR. Do not pick one yourself.

## What this project is

PopTrace: a task tracker modelled on a program call stack. Users push subtasks (with a time
estimate, expected output, parameters and a mandatory "where was I" note), pop them with a
return value, run parallel stacks, and see their day on a time-based canvas.

- `SPEC.md`: the product spec. Source of truth for behaviour. Never change it without the
  owner's explicit approval.
- `docs/specs/BACKLOG.md`: build order. `docs/specs/NNN-*.md`: one approved spec per item.
- `test-coverage/`: plain-English description of every test (see below).

## How work flows

- One agent, one spec at a time. Two runs a day (morning, evening). The human reviews each PR.
- Planning: `/plan-spec NNN` drafts `docs/specs/NNN-*.md` from the backlog and `SPEC.md`. The
  owner approves it by merging. Never build a spec that is not merged.
- Building: `/start-spec NNN` runs the full TDD flow below.
- Where `SPEC.md` is silent or ambiguous, ask in the PR. Never invent product behaviour.
- Work only on the spec you were given. No drive-by changes outside its scope.
- Branch name: `spec/NNN-short-name`. Open a **draft PR immediately** so CI runs on every push.
- Before your run ends, mark the PR ready and fill in the PR template completely.

## TDD rules (backend, mandatory)

1. **Red.** Write failing tests from the spec's acceptance criteria, and describe each one in
   `test-coverage/<module>.md` (format in `test-coverage/README.md`). Commit them alone,
   touching only `backend/src/test/` and `test-coverage/`. Commit message: `test(NNN): ...`.
2. **Green.** Implement until all tests pass. Commits touch `backend/src/main/` only.
   Commit message: `feat(NNN): ...`.
3. **Refactor.** Clean up with tests still green. Production code only.
4. **Never change a test or its coverage description after implementation has started.** CI
   (`scripts/check-test-lock.sh`) fails the PR if you do. If a test is genuinely wrong, stop, explain why in the PR, and leave
   it for the reviewer. Only the human adds the `test-change-approved` label. Never add it
   yourself, never ask a tool to add it.
5. Never weaken a test to make it pass: no loosened assertions, no `@Disabled`, no mocking the
   class under test, no catching and ignoring exceptions in tests.
6. Every test method must be described in `test-coverage/`, and every description must match a
   real test. CI (`scripts/check-test-coverage-docs.py`) enforces both directions. Write the
   behaviour as given / when / then with the concrete values used, so a non-programmer can
   check it against the spec.
7. Unit tests are `*Test.java` (no Docker, fast). Integration tests are `*IT.java` and use
   `TestcontainersConfiguration` for a real Postgres. Never use H2.

Frontend testing approach is not decided yet. Frontend PRs only need to build and lint.

## Risk tiers

State the tier in every PR. The human reviews by tier.

| Tier | Areas | Review |
|---|---|---|
| HIGH | auth, sessions/JWT, access control (one user must never see another's data), data deletion and export, time accounting, push/pop and active-task rules, Flyway migrations, WebSocket permissions | Human reads every line |
| MEDIUM | other API endpoints, persistence, validation | Human skims, relies on tests and review agent |
| LOW | docs, formatting, config, CSS | Green CI plus review agent |

Code in `dev.poptrace.domain` is HIGH tier and is mutation tested by PIT
(`pit.mutationThreshold` in `pom.xml`). Never lower the threshold to pass a PR.

## Architecture rules

- Java 21, Spring Boot 4.x, Maven, PostgreSQL, Flyway.
- `dev.poptrace.domain`: pure Java. No Spring, JPA, Jackson or web imports. All push/pop and
  time rules live here.
- Persistence and web layers call the domain; never the other way round.
- The server is the single source of truth for which task is active.
- Every query that reads user data is scoped by the authenticated user's id. Add an IT test
  proving user B cannot read user A's data for every new endpoint.
- IDs are UUIDs (client-generated IDs must be accepted later for offline mobile).
- Timestamps are `Instant` in UTC, stored as `timestamptz`.
- Database changes only through new Flyway files `V<n>__description.sql`. Never edit a merged
  migration. `ddl-auto` stays `validate`.
- Errors returned to clients never include stack traces or internal messages.

## Security and secrets (repository is private; treat it as if it were public)

The repository is private on a free GitHub account, so `main` has no enforced branch
protection and CodeQL is not available. The rules below still apply in full: the repo may go
public later, and gitleaks and Semgrep are the only secret and security scans.

- Never commit secrets, tokens, passwords, private keys or real personal data. Use environment
  variables; document new ones in `.env.example` with empty values.
- Never print secrets or tokens in logs or test output.
- Test data is fake. No real names, emails or company data.
- Do not disable or weaken CI gates, SpotBugs, Semgrep or gitleaks. Do not add exclusions to
  make a PR pass. If a finding is a false positive, explain it in the PR.
- Nothing enforces green CI before merge. Never push to `main`; every change goes through a
  PR the human merges.
- Never edit `.github/`, `scripts/` or `.claude/settings.json`. These are the owner's. Propose
  changes in the PR description instead. (`.claude/settings.json` also blocks this.)
- Never merge PRs, add labels, or call the GitHub API directly.

## Dependencies and licensing

- Do **not** add a LICENSE file or any license header. This project is all rights reserved.
- Before adding a dependency, state in the PR: name, version, license, why it is needed.
- Allowed licenses: MIT, Apache-2.0, BSD, EPL-2.0, MPL-2.0, ISC. Anything else (especially
  GPL, AGPL, SSPL) needs human approval first.
- Prefer what Spring Boot already manages over new libraries.

## Code style

- Run `mvn spotless:apply` before committing (Palantir Java Format). CI checks it.
- No emojis in code, comments, log messages or print statements.
- Small classes, clear names, no speculative abstractions. Comment the why, not the what.

## Before marking a PR ready

Run locally from `backend/`:

```
mvn spotless:apply
mvn verify
mvn spotbugs:check
mvn test-compile pitest:mutationCoverage
mvn license:add-third-party
```

and from the repo root:

```
python3 scripts/check-test-coverage-docs.py
bash scripts/check-test-lock.sh origin/main HEAD
```

Then fill the PR template: spec id, risk tier, what you checked (with test names), anything
you could not do, and any decision you need from the human. If you are blocked, say exactly on
what. Do not guess at product decisions.

## Reviews

- Each evening, `/code-review` runs on that day's changes only, with fresh context, before the
  human's night review. Findings on already-merged code go to the top of the next morning's
  queue as "fix first".
- Each weekend, `/weekend-review` runs a full-codebase review that checks: drift from `SPEC.md` and this file, duplication,
  security across the whole app, test quality and PIT scores, unused or outdated dependencies.
  Output is a report plus fix tickets; no automatic changes.
- When the same mistake appears twice, propose a new rule for this file or a new test in the PR.
