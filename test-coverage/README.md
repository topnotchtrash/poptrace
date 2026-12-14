# Test coverage docs

Every backend test is described here in plain English, so the owner can review **behaviour**
before reading code. One file per module (for example `auth.md`, `stack.md`,
`time-accounting.md`). `scripts/check-test-coverage-docs.py` runs in CI and fails the PR if:

- a test method in `backend/src/test/java` is not listed in any file here, or
- a file here lists a test that no longer exists.

## When to write it

In the **red** commit, together with the failing tests. The owner can read the coverage doc
and confirm the behaviour matches the spec before any implementation exists. After
implementation starts, these files are locked the same way tests are (see CLAUDE.md).

## Format

One table per test class. The test id is written exactly as `ClassName#methodName` inside
backticks. For tests in a `@Nested` class use `Outer.Inner#methodName`. Parameterized tests are
listed once.

```markdown
## StackServiceTest (unit)

| Test | Behaviour | Covers |
|---|---|---|
| `StackServiceTest#pushSuspendsParentAndStoresNote` | Given an ACTIVE task A, when the user pushes B with note "halfway through email", then B is ACTIVE under A, A is SUSPENDED and A's note is "halfway through email". | 004-AC3 |
```

- **Behaviour**: Given / when / then, in words a non-programmer can check. Name the concrete
  values the test uses.
- **Covers**: the acceptance criteria it proves, as `<spec>-AC<n>`. A test that covers nothing
  in a spec is a smell; say why it exists.
