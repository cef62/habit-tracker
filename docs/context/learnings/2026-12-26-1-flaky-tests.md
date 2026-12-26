# CI is slower than this Mac, and some tests only pass on a fast machine

- Expected: tests that pass on every local run also pass in CI.
- Happened: CI failed twice. One test closed the in-memory database while a query was still running. Another counted
  refreshes and also counted the one that `HabitApp.onCreate` starts.
- Root cause: CI has fewer cores, so background work that is long finished on a Mac is still running there.
- Rule from now on: a test never closes what background work may still use, and never asserts an exact count of work
  the app also starts by itself. Run a new test that waits or counts repeatedly with the processor busy.
- Estimate vs actual: no estimate; it took two extra fix commits.
