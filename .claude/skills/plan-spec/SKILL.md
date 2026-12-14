---
name: plan-spec
description: Draft the detailed spec file for one backlog item so the owner can approve it before it is built.
argument-hint: "[spec-number]"
disable-model-invocation: true
---

Draft the detailed spec for backlog item $ARGUMENTS.

1. Read `CLAUDE.md`, `SPEC.md`, `docs/specs/BACKLOG.md` and every spec file listed as a
   dependency of $ARGUMENTS.
2. If `docs/specs/$ARGUMENTS-*.md` already exists, stop and say so.
3. Check that every dependency in the backlog's "Needs" column is marked done. If not, stop and
   list what is missing.
4. Write `docs/specs/$ARGUMENTS-<short-name>.md` following the shape of
   `docs/specs/004-stacks-and-push.md`: risk tier, needs, coverage doc file, goal, scope,
   numbered acceptance criteria, out of scope.
   - Every acceptance criterion must be testable as written (a concrete input and expected
     result). Include the access-control criterion (user B cannot read or change user A's data)
     for anything that touches user data.
   - Stay inside `SPEC.md`. Where `SPEC.md` is silent or ambiguous, do not invent behaviour:
     add a "Questions for the owner" section instead. Where an open decision (D1-D6) applies,
     use its default and say so.
   - Size: the spec must be buildable in about half a day. If it is bigger, propose a split.
5. Do not write code or tests. Do not change `SPEC.md`.
6. Commit only the new spec file on a branch `plan/$ARGUMENTS`, open a draft PR titled
   "Spec $ARGUMENTS: <name>" and report the PR link plus any questions for the owner.
