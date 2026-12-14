# System

Application startup, database and infrastructure.

## ApplicationStartupIT (integration, real Postgres)

| Test | Behaviour | Covers |
|---|---|---|
| `ApplicationStartupIT#applicationStartsAgainstRealPostgres` | Given a Postgres 17 container, when the application starts, then it can run `SELECT 1` against the database and gets 1. | 001-AC5 |
| `ApplicationStartupIT#flywayAppliedBaselineMigration` | Given a fresh database, when the application starts, then Flyway has recorded migration version 1 as successful. | 001-AC3 |
