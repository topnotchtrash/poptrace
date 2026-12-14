# Spec backlog

Build order for V1. One spec per agent run. A spec gets its own detailed file
(`docs/specs/NNN-name.md`) before it is built: the planner drafts it from this line plus
`SPEC.md` (`/plan-spec NNN`), the owner approves it, then it is built (`/start-spec NNN`).

Tiers: H = HIGH, M = MEDIUM, L = LOW (see CLAUDE.md). "Needs" lists specs that must be merged
first. Reorder only at the weekly check-in.

## Backend (TDD)

| # | Spec | Tier | Needs | Status |
|---|---|---|---|---|
| 001 | Backend skeleton and CI | M | - | done |
| 002 | OAuth login (Google, GitHub) and user records | H | 001 | detailed |
| 003 | API tokens (access + refresh), protect `/api/**` | H | 002 | detailed |
| 004 | Stacks and push: create root task, push subtask with mandatory "where was I" | H | 003 | detailed |
| 005 | Pop: DONE/DROPPED with return value, resume parent, show its note | H | 004 | |
| 006 | Single active task and play button (switch task, switch stacks, D1) | H | 005 | |
| 007 | Read APIs: open stacks list, breadcrumb, stack tree | M | 006 | |
| 008 | Parameters: add, edit, reorder, delete | M | 004 | |
| 009 | Sibling passing: return value of B as parameter of C, with source link | M | 008, 005 | |
| 010 | Time segments and own/total time (excluding children) | H | 006 | |
| 011 | Manual time correction (keep original) | H | 010 | |
| 012 | Badges: user-defined, assign to tasks | M | 004 | |
| 013 | Gaps: non-task time blocks with badge | M | 012 | |
| 014 | Move subtask to another parent (cycle prevention) | H | 007 | |
| 015 | Undo (server-side, last 20 actions) | H | 014, 011 | |
| 016 | Inbox: quick capture and triage | M | 004 | |
| 017 | Later list: PLANNED tasks, due date, sketched subtasks, start | M | 016, 006 | |
| 018 | Carry-over of open stacks to the next day | M | 010 | |
| 019 | Overrun detection and per-task nudge mute | M | 010 | |
| 020 | Estimate accuracy statistic (median, minimum 10) | H | 011 | |
| 021 | End-of-day routine API | M | 018, 016 | |
| 022 | Search (titles, parameters, outputs, notes) | M | 009 | |
| 023 | Canvas layout computation (lanes, time positions, edges) | M | 009, 013 | |
| 024 | WebSockets: per-user live updates | H | 007 | |
| 025 | Data export JSON and CSV | H | 022 | |
| 026 | Account deletion | H | 025 | |
| 027 | User settings (time zone, nudge sound, volume) | M | 019 | |

## Frontend (testing approach undecided, build and lint only)

| # | Spec | Tier | Needs | Status |
|---|---|---|---|---|
| 028 | Frontend skeleton (React, TypeScript, Vite), CI build and lint, login flow | M | 003 | |
| 029 | Focus view: breadcrumb, push and pop with "where was I" | M | 028, 007 | |
| 030 | Keyboard shortcuts | M | 029 | |
| 031 | Collapsible sidebar: stacks, inbox, later, quick capture | M | 029, 017 | |
| 032 | Timers, play button, overrun nudge with sound | M | 029, 019 | |
| 033 | Parameters and return values UI | M | 029, 009 | |
| 034 | Time correction, gaps and badges UI | M | 032, 013 | |
| 035 | Canvas: time axis, lanes, zoom and pan | M | 023, 029 | |
| 036 | Canvas: call, return and sibling arrows, parameter popovers | M | 035 | |
| 037 | Live sync client | M | 024, 029 | |
| 038 | End-of-day, carry-over, search and estimate stats UI | M | 021, 022, 020 | |
| 039 | Onboarding, settings, export and delete UI | M | 026, 027 | |
| 040 | Mobile-responsive layout (drawer sidebar, focus default) | M | 031, 035 | |

## Release

| # | Spec | Tier | Needs | Status |
|---|---|---|---|---|
| 041 | Privacy policy and terms pages, pre-release audit fixes | H | all | |
| 042 | UAT deployment | H | 041 | |
