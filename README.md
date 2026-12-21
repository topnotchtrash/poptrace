# PopTrace

A task tracker that works like a program call stack: push a subtask when you get pulled
away, pop it with a result when you are done, and see your whole day as a timeline.

Copyright (c) 2026. All rights reserved. This repository is publicly visible for development
convenience only; no license is granted to use, copy, modify or distribute the code.

## Local setup

Requirements: Java 21, Maven 3.9+, Docker.

```bash
cp .env.example .env               # then fill in values
docker compose up -d               # local Postgres on 127.0.0.1:5432
git config core.hooksPath .githooks   # local secret scan (needs gitleaks)

cd backend
mvn verify                         # unit + integration tests (Docker must be running)
set -a; source ../.env; set +a
mvn spring-boot:run                # http://localhost:8080/actuator/health
```

Optional: generate the Maven wrapper once with `mvn wrapper:wrapper` and commit it.

## Checks (same as CI)

From `backend/`:

| Command | What it checks |
|---|---|
| `mvn spotless:apply` | formats code (CI runs `spotless:check`) |
| `mvn test` | unit tests (`*Test.java`) |
| `mvn verify` | unit + integration tests (`*IT.java`, real Postgres) |
| `mvn spotbugs:check` | static analysis |
| `mvn test-compile pitest:mutationCoverage` | mutation testing on `dev.poptrace.domain` |
| `mvn license:add-third-party` | blocks GPL/AGPL/SSPL dependencies |

## How work happens

- `SPEC.md`: the product spec. `docs/specs/BACKLOG.md`: build order.
- `CLAUDE.md`: agent rules (TDD, risk tiers, secrets, coverage docs).
- `test-coverage/`: every test described in plain English; CI keeps it in sync.
- `.claude/settings.json`: what Claude Code may do without asking, and what it may never do.

Daily flow in Claude Code, from the repo root. One spec per day, started by you:

| When | Command | Then |
|---|---|---|
| Start of the day | Review yesterday's build PR, merge it, then `git switch main && git pull` | The merged spec shows "done" in `BACKLOG.md` |
| Next spec has no detailed file yet | `/plan-spec NNN` (NNN = first backlog row not done) | Review and merge the spec PR |
| Build | `/start-spec NNN` in a fresh session | Come back when the PR is marked ready |
| Before you review the build PR | `/code-review` on that PR | Findings on merged code become "fix first" |
| Weekend | `/weekend-review` | Pick fix tickets for next week |

The first time you open Claude Code here it asks you to trust the folder; the allow rules in
`.claude/settings.json` apply only after that. Deny rules apply immediately.

## One-time GitHub setup

The repository is private on a free personal account. That means branch protection,
rulesets, CodeQL and GitHub secret scanning are not available. Secrets are covered by
gitleaks (CI on every push and PR, plus the local pre-commit hook).

1. Actions > `codeql` > "..." > **Disable workflow** (CodeQL needs a paid add-on on private
   repositories).
2. No enforced protection on `main`, so the merge rule is yours to keep: merge a PR only when
   these checks are green: `fast checks (format, compile, unit tests)`,
   `full checks (integration, static analysis, mutation, licenses)`, `TDD test-lock`,
   `test-coverage docs`, `Semgrep`, `gitleaks`. Backend checks only run when `backend/`,
   `scripts/` or `test-coverage/` change, so a docs-only PR shows only `gitleaks`. Agents
   cannot push to `main` or merge (denied in `.claude/settings.json`).
3. Create the label `test-change-approved` (only you apply it).
4. Optional: add a free NVD API key as the repository secret `NVD_API_KEY` for the weekly
   dependency audit.
5. Watch Actions minutes: private repositories on the free plan have a monthly limit
   (Settings > Billing). The `full checks` job (Testcontainers and PIT) is the main cost.
6. If you upgrade to GitHub Pro or make the repo public: protect `main`, mark the checks above
   as required, and (public only) re-enable `codeql` plus secret scanning and push protection.
