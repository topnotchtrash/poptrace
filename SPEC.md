# PopTrace product spec

Version: V1 draft, 2026-12-13. Owner: the human reviewer. Agents read this; they do not change
it without approval in a PR.

## 1. What PopTrace is

A task tracker modelled on a program call stack, built for people who switch context often
(including people with ADHD). When you get pulled away from a task, you **push** a subtask.
When you finish it, you **pop** back to where you were, carrying a result (the **return
value**). Your whole day is shown as a timeline of these call trees.

Positioning rule: PopTrace never claims to treat, diagnose or manage ADHD or any condition.
Use wording like "built for people who context-switch".

## 2. Core concepts

| Concept | Meaning |
|---|---|
| Task | A unit of work. Has a title and optional details (below). |
| Stack | A root task and everything pushed under it. A user can have several open stacks in parallel. |
| Push | Start a subtask under the current task. The current task is suspended. |
| Pop | Finish the current task (DONE) or abandon it (DROPPED) and resume its parent. |
| Return value | The actual output recorded when a task is popped. Shown on the arrow back to its parent. |
| Expected output | What the user expects the task to produce, entered when it is created. |
| Parameters | Named notes passed into a subtask, usually findings from the parent (e.g. "dep name", "point of contact"). |
| "Where was I" note | Mandatory note saved on the parent at push time, shown first when the user pops back to it. |
| Active task | The one task whose timer is running. At most one per user, across all stacks. |

### Task fields

- `id` (UUID, may be client-generated), `userId`, `parentId` (null for a root)
- `title` (required), `estimateMinutes` (optional), `expectedOutput` (optional)
- `actualOutput` (set on pop), `whereWasINote` (set on the task being left when pushing)
- `status`: `PLANNED`, `ACTIVE`, `SUSPENDED`, `DONE`, `DROPPED`
- `startedAt`, `endedAt` (UTC instants), `dueDate` (optional, PLANNED tasks only)
- `badges` (zero or more), `parameters` (zero or more, ordered)
- time segments (see section 5)

### Status rules

- `PLANNED`: in the Later list, never started, not on the canvas. May already have subtasks
  (a sketched plan), which are also PLANNED.
- `ACTIVE`: the single running task for this user.
- `SUSPENDED`: started, not finished, not currently running.
- `DONE` / `DROPPED`: closed. `DROPPED` means abandoned, not failed; it is shown neutrally.
- Closing a task that still has open (ACTIVE or SUSPENDED) descendants is not allowed. The
  user must pop or drop the descendants first, or confirm "drop all open subtasks".

## 3. Behaviour

### 3.1 Starting work
- Create a new stack: creates a root task, makes it ACTIVE, suspends the previously active task
  (if any) in whatever stack it was in.
- Start a PLANNED task from Later: the user chooses "new stack" (it becomes a root at the
  current time) or "push onto current" (it becomes a subtask of the active task). Its planned
  subtasks keep their structure and stay PLANNED until started.

### 3.2 Push
- Requires: an ACTIVE task, a title for the new subtask, and a non-empty "where was I" note
  for the task being left. Estimate, expected output and parameters are optional.
- The note must be fast to give: one line, submitted with Enter, plus quick options such as
  "just started" and "almost done".
- Effect: the current task becomes SUSPENDED (with its note), the new subtask becomes ACTIVE
  under it.
- Depth warning: when the new subtask would sit 4 or more levels below its root, the response
  includes a warning flag. Pushing is still allowed.

### 3.3 Pop
- Pop the ACTIVE task as DONE (with an optional actual output) or DROPPED (with an optional
  reason).
- Effect: the task closes; its parent becomes ACTIVE and its "where was I" note is returned
  so the client can show it first. Popping a root closes the stack; nothing becomes active.

### 3.4 Play button (switching the active task)
- Every started, open task has a play button. Pressing play on a task makes it ACTIVE and
  suspends the previously active task.
- Pressing play on a task in another stack switches stacks.
- Pressing play on an ancestor in the same stack is allowed: open descendants stay SUSPENDED
  and visible ("left open"). See open decision D1.

### 3.5 Parameters and sibling passing
- Parameters are named notes on a task: `name` (short, shown on the node) and `value`
  (details, shown on hover or click). Add, edit, reorder and delete at any time.
- Shown like a function signature: `Task B -> expected output (dep name, point of contact)`.
- Sibling passing: when task B is DONE, its actual output can be added as a parameter of a
  sibling C (`c(b())`). The parameter keeps a link to B so the canvas can draw an arrow B -> C.
  Editing B's output later does not silently change C's parameter; the link shows "source
  changed".

### 3.6 Moving a subtask to another parent
- A task (with its subtree) can be moved to a different parent in the same or another stack,
  or made a root. Moving a task under its own descendant is rejected.

### 3.7 Undo
- The user can undo their last actions (push, pop, drop, play/switch, move, edit, delete,
  time correction). At least the last 20 actions per user are undoable, most recent first.
- Undo is server-side so every device sees the same result.

### 3.8 Inbox and Later
- **Inbox**: unsorted quick captures, title only, created with one shortcut and one text box,
  even while the sidebar is closed. Not tasks yet.
- Triage (normally during end-of-day): each inbox item is started (new stack or push onto
  current), moved to Later (becomes a PLANNED task), or deleted.
- **Later**: PLANNED tasks, optional due date, optional sketched subtasks.

### 3.9 Carry-over
- An open stack from a previous day can be carried over to today. It keeps its history and is
  labelled "carried over from <date>".
- Default: on today's canvas it sits at the time it is first resumed (see open decision D2).

### 3.10 End-of-day routine
- Lists open stacks; for each the user parks it with a note, carries it over, or closes it.
- Shows inbox items for triage.

### 3.11 Overrun nudge
- When the ACTIVE task's own time passes its estimate, the client shows a gentle nudge with a
  sound ("C was 15 min, now at 25. Keep going, or pop?").
- Settings: sound on/off, volume, mute nudges for a specific task.
- No inactivity detection. A user not touching the app is probably focused on the task.

### 3.12 Search
- Search across task titles, parameter names and values, expected and actual outputs, and
  "where was I" notes. Results link to the task on its day.

## 4. Views

### 4.1 Canvas (time axis)
- Y axis is time: a task sits at the height of its start time. X axis is stacks: lanes ordered
  left to right by root start time. Subtasks sit below their parent at their own start time,
  indented slightly right inside the lane.
- Layout is automatic; tasks are not dragged to arbitrary positions.
- Arrows: call arrow parent -> child labelled with expected output; return arrow child ->
  parent labelled with actual output, drawn only once the child is DONE (dashed and grey when
  DROPPED); sibling arrow B -> C for passed outputs.
- Parameters appear as names on the node; details on hover or click.
- Gaps (non-task blocks) appear on the time axis with their badge colour.
- Infinite zoom and pan, like draw.io or Obsidian's graph view.

### 4.2 Focus view (tab)
- One stack shown alone, like a tab: breadcrumb `A > B > C`, the active task, its parameters,
  timer, and the stack's subtasks. Available on web; the default view on mobile.

### 4.3 Sidebar (collapsible)
- Sections: Stacks (switch between open stacks), Inbox (with count), Later.
- One shortcut toggles it. Collapsed, it shows a thin strip with the inbox count.
- Each section collapses separately; the open/closed state is remembered.
- On mobile the sidebar is a drawer.

### 4.4 Keyboard first (web)
- Single-key or short shortcuts for push, pop (done), drop, play/pause, quick capture, toggle
  sidebar, switch view, search, undo. Every action is reachable without the mouse.

### 4.5 Onboarding
- First screen shows how to start the first stack in one step, not an empty canvas.

## 5. Time accounting

- Time is recorded as segments: each time a task becomes ACTIVE a segment opens; when it stops
  being ACTIVE the segment closes. A task's **own time** is the sum of its segments.
  Time spent in subtasks is never counted in the parent's own time.
- **Total time** of a task = own time + total time of its descendants.
- **Manual correction**: the user can set a corrected own time for any task. The original
  recorded value is kept; displays and statistics use the corrected value when present.
- **Gaps**: the user can add blocks of time that are not tasks (rest, lunch, personal), each
  with a badge.
- **Badges**: user-defined labels with a colour (examples: Rest, Personal, Meeting, Deep Work).
  Can be put on tasks and gaps.
- **Estimate accuracy** ("you tend to underestimate by about 1.6x"):
  - uses own time only (corrected when present)
  - only DONE tasks that had an estimate (exclude DROPPED and tasks without an estimate)
  - ratio per task = own time / estimate; statistic = median ratio
  - shown only when at least 10 qualifying tasks exist
- All instants are UTC; days are computed in the user's time zone (stored per user).

## 6. Sync

- Server is the single source of truth for task state and the active task.
- WebSockets push changes to every open client of the same user (several tabs, phone and
  laptop). A client never receives another user's events.
- Conflicts: last write wins on plain fields; state transitions (push, pop, play) are validated
  on the server and rejected if the client's view was stale.

## 7. Accounts, privacy, legal

- Sign in with Google or GitHub (OAuth). No passwords stored.
- The backend issues its own tokens so the future mobile app uses the same API.
- Data export: all of a user's data as JSON and CSV (required). PDF reports optional, later.
- Account deletion: deletes all of the user's data; required in-app (also an App Store rule).
- Privacy policy and terms of service pages exist before anyone other than the owner uses the
  app. No analytics SDK receives task content.
- Accessibility: WCAG 2.1 AA basics (contrast, keyboard access, focus visible, labels).

## 8. Platforms

- V1: web app (React) against a Spring Boot + PostgreSQL backend. Mobile follows, using the
  same API, with the focus view as default and the canvas optional.

## 9. Out of scope for V1 (V2)

- AI features of any kind.
- Voice input and transcription.
- Collaboration: sharing stacks with other users. V1 is strictly single-user; every task is
  visible only to its owner.
- Design note: keep "create task" and "add parameter" as plain API calls so V2 voice or AI
  input can reuse them.

## 10. Open decisions (defaults apply until the owner decides)

| Id | Question | Default |
|---|---|---|
| D1 | Play on an ancestor while descendants are open | Allowed; descendants stay SUSPENDED and are marked "left open" |
| D2 | Where a carried-over stack sits on today's canvas | At the time it is first resumed today |
| D3 | Where canvas layout is computed | Backend domain code (logical lane and time), so it is covered by TDD; the client maps it to pixels |
| D4 | PDF export | Not in V1; JSON and CSV only |
| D5 | Undo depth and window | Last 20 actions per user, no time limit |
| D6 | Frontend testing approach | Undecided; frontend PRs must build and lint |
