---
name: weekend-review
description: Full-codebase review run each weekend. Produces a report and fix tickets; changes no code.
disable-model-invocation: true
context: fork
---

Review the whole repository on `main` with fresh eyes. Do not modify any code, test or
config. Output a report and fix tickets only.

Read first: `CLAUDE.md`, `SPEC.md`, `docs/specs/BACKLOG.md`, every merged spec, and
`test-coverage/`.

Check, in this order:

1. **Security (most important)**
   - Every query and endpoint that touches user data is scoped to the authenticated user, and
     has an IT proving another user cannot read or change it.
   - Auth and token handling match specs 002 and 003; nothing logs tokens or secrets.
   - WebSocket subscriptions are restricted to the user's own channel (once they exist).
   - Error responses leak no stack traces or internal messages.
   - Nothing that looks like a secret, key or real personal data is committed.
2. **Drift**: code that no longer matches `SPEC.md`, merged specs or `CLAUDE.md` rules
   (for example Spring or JPA types inside `dev.poptrace.domain`).
3. **Test quality**: weak assertions, tests that mock the thing under test, missing edge
   cases for acceptance criteria, coverage docs that describe behaviour the test does not
   actually check. Run `mvn test-compile pitest:mutationCoverage` from `backend/` and report
   the score and the surviving mutants in HIGH-tier code.
4. **Consistency and duplication**: the same thing done two ways across specs built on
   different days; copy-pasted logic.
5. **Dependencies**: unused, outdated, or with a license outside the allowed list.
6. **Time accounting correctness**: own vs total time, corrected time, estimate statistics.

Write the report to `docs/reviews/<YYYY-MM-DD>-weekend.md`:
- Summary (5 lines max) and overall health: green / yellow / red.
- Findings table: id, severity (critical / high / medium / low), file and line, what is wrong,
  why it matters, suggested fix.
- Fix tickets: one line each, sized for one agent run, ordered by severity, ready to paste
  into `docs/specs/BACKLOG.md` or the "fix first" queue.
- Proposed new `CLAUDE.md` rules for any mistake that appeared twice or more.

Commit only the report on a branch `review/<YYYY-MM-DD>` and open a PR. Report the PR link and
the critical and high findings.
