# Spec 004: Stacks and push

Risk tier: HIGH
Needs: 003
Coverage doc: `test-coverage/stack.md`

## Goal

A user can start a stack and push subtasks onto it. Pushing always records a "where was I"
note on the task being left. Rules live in `dev.poptrace.domain` (pure Java, mutation tested).

## Scope

- Domain model in `dev.poptrace.domain`: task, status (`PLANNED`, `ACTIVE`, `SUSPENDED`,
  `DONE`, `DROPPED`), and the rules for creating a stack and pushing. No Spring or JPA types.
- Flyway migration for `task` with the fields from `SPEC.md` section 2 that this spec needs:
  `id, user_id, parent_id, title, estimate_minutes, expected_output, where_was_i_note, status,
  started_at, ended_at, created_at`. `user_id` references `app_user(id)`, `parent_id`
  references `task(id)`. Index on `(user_id, status)`, plus a partial unique index on
  `(user_id) WHERE status = 'ACTIVE'` so the database itself rejects a second ACTIVE task.
- `POST /api/stacks` with `{ id?, title, estimateMinutes?, expectedOutput? }`: creates a root
  task as ACTIVE.
- `POST /api/tasks/push` with `{ id?, parentId, title, estimateMinutes?, expectedOutput?,
  whereWasINote }`: pushes onto the caller's ACTIVE task. `parentId` is the task the client
  believes is active; the server rejects the push if it is not (SPEC.md section 6, stale view).
- Both endpoints return the created task (`id`, `parentId`, `title`, `status`, `startedAt`);
  push also returns `depthWarning`.
- Client-supplied UUIDs are accepted; a duplicate id is rejected with `409`. The response is
  identical whether the existing task belongs to the caller or to another user, so it reveals
  nothing about other users' data.
- Depth: a root is depth 0, its child depth 1, and so on.

## Acceptance criteria

1. Creating a stack makes a root task ACTIVE with `startedAt` set; any previously ACTIVE task
   of the same user becomes SUSPENDED.
2. A user never has more than one ACTIVE task (checked after every operation, and enforced in
   the database).
3. Push with a title and a non-blank note creates a child of the ACTIVE task; the child is
   ACTIVE; the parent is SUSPENDED and stores the note.
4. Push with a missing, empty or whitespace-only note is rejected with `400` and changes
   nothing.
5. Push with no ACTIVE task is rejected with `409` and changes nothing.
6. Push where the new task would be at depth 4 or more (root = 0) succeeds and the response
   includes `depthWarning: true`; pushes to depth 1 to 3 return `depthWarning: false`.
7. Title is required (1 to 200 characters); estimate, if given, is 1 to 1440 minutes; a
   client-supplied `id` must be a valid UUID; invalid input gets `400`.
8. User B cannot push onto or see user A's tasks: a push by B with `parentId` set to A's task
   gets `404`, and A's data is unchanged.
9. All timestamps are UTC and come from an injectable clock so tests are deterministic.
10. Push with `parentId` set to one of the caller's own tasks that is not ACTIVE (stale view)
    is rejected with `409` and changes nothing.
11. Creating a stack or pushing with an `id` that already exists gets `409` and changes
    nothing; the response body is the same when the existing task is the caller's or another
    user's.
12. Inserting a second ACTIVE task for the same user directly in the database fails (the
    partial unique index holds even if application code is wrong).

## Out of scope

Pop (005), play and switching (006), parameters (008), read APIs (007).
