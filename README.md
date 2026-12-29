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

The repository is public, so branch protection, CodeQL, secret scanning and Actions minutes
are free.

1. Settings > Code security: enable **Secret scanning** and **Push protection**, and use
   **CodeQL default setup**. Keep the `codeql.yml` workflow disabled (Actions > `codeql` >
   "..." > Disable workflow); running both conflicts.
2. Settings > Branches: protect `main` and require a pull request. Mark `gitleaks` as a
   required check. The backend checks (`fast checks (format, compile, unit tests)`,
   `full checks (integration, static analysis, mutation, licenses)`, `TDD test-lock`,
   `test-coverage docs`, `Semgrep`) only run when `backend/`, `scripts/` or `test-coverage/`
   change, so a docs-only PR would wait on them forever if they were required. Until the
   frontend workflow exists, leave them optional and merge only when they are green. Agents
   cannot push to `main` or merge (denied in `.claude/settings.json`).
3. Create the label `test-change-approved` (only you apply it).
4. Add a free NVD API key (request one at nvd.nist.gov) as the repository secret
   `NVD_API_KEY`. Without it the weekly dependency audit is rate limited and fails.
5. Settings > General: enable **Automatically delete head branches**.
6. Settings > Emails: enable **Block command line pushes that expose my email**, and use your
   GitHub noreply address for commits in this repository.
