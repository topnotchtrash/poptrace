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

Daily flow in Claude Code, from the repo root:

| When | Command | Then |
|---|---|---|
| Before building a spec | `/plan-spec NNN` | Review and merge the spec PR |
| Morning and evening runs | `/start-spec NNN` | Review and merge the build PR |
| Before the night review | `/code-review` (your own skill) on that day's changes | Findings on merged code become "fix first" |
| Weekend | `/weekend-review` | Pick fix tickets for next week |

The first time you open Claude Code here it asks you to trust the folder; the allow rules in
`.claude/settings.json` apply only after that. Deny rules apply immediately.

## One-time GitHub setup

1. Settings > Code security: enable **Secret scanning** and **Push protection**.
2. Settings > Branches: protect `main` and require a pull request. After the first PR has run,
   mark these checks as required: `fast checks (format, compile, unit tests)`,
   `full checks (integration, static analysis, mutation, licenses)`, `TDD test-lock`,
   `test-coverage docs`, `Semgrep`, `gitleaks`. Backend checks only run when `backend/` or `scripts/` change, so a
   docs-only PR will wait on them; merge those with an admin override or leave the backend
   checks optional until the frontend workflow exists.
3. Create the label `test-change-approved` (only you apply it).
4. Optional: add a free NVD API key as the repository secret `NVD_API_KEY` for the weekly
   dependency audit.
5. When the repo goes private: disable `codeql.yml` and re-check Actions minutes.
