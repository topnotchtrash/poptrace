## Spec

Spec: `docs/specs/NNN-name.md`
Risk tier: HIGH / MEDIUM / LOW

## What changed

<!-- 2-5 lines. What the code does now that it did not before. -->

## Evidence

- [ ] Red commit(s) contain tests and `test-coverage/` descriptions only, written from the acceptance criteria
- [ ] Every acceptance criterion is covered by at least one test (table below)
- [ ] Green commit(s) contain production code only; no test changed after implementation started
- [ ] `mvn verify` passes locally
- [ ] `mvn spotbugs:check` passes
- [ ] PIT mutation score (domain): __%
- [ ] Every new endpoint has an IT proving one user cannot read another user's data (or: no new endpoints)

Acceptance criteria to tests:

| Criterion | Test(s) |
|---|---|
| | |

## Dependencies added

<!-- name, version, license, why. Or "none". -->

## Not done / needs a human decision

<!-- Anything skipped, any test that looks wrong, any product question. Or "none". -->
