# Spec 001: Backend skeleton and CI

Risk tier: MEDIUM (no user data yet; sets up the gates every later spec relies on)
Status: delivered as the initial commit

## Goal

A Spring Boot backend that starts against real Postgres, plus the CI gates that every later
spec must pass.

## Acceptance criteria

1. `docker compose up -d` starts Postgres 17 bound to localhost only.
2. The app starts with `mvn spring-boot:run` using values from `.env`.
3. Flyway applies `V1__baseline.sql` on startup; `ddl-auto` is `validate`.
4. `GET /actuator/health` returns `UP`; no other actuator endpoint is exposed.
5. `ApplicationStartupIT` passes against a Testcontainers Postgres.
6. CI on every PR to `main` runs: formatting, unit tests, integration tests, SpotBugs, PIT on
   `dev.poptrace.domain`, license check, TDD test-lock, Semgrep, gitleaks, CodeQL.
7. The test-lock gate fails a PR that changes tests after production code, or both in one
   commit, unless the human adds the `test-change-approved` label.
8. Dependabot opens weekly update PRs for Maven, GitHub Actions and Docker Compose.
9. No LICENSE file exists; `.env` is git-ignored.

## Out of scope

Auth (spec 002), any tables (002 onward), frontend.
