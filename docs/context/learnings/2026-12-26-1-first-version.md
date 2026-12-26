# 2026-12-26 · Step 1 · First version

- Expected: the plan could be built as written.
- Happened: three points changed. The midnight alarm became exact (ADR 0003). Room 3 needed an explicit SQLite driver,
  and the platform one was chosen because the bundled one does not load on Robolectric. The threshold status text pushed
  the buttons down, so a quick second tap missed plus; it now shares a line with the threshold.
- Root cause: the plan did not check alarm timing or Room 3's driver requirement, and the layout shift only shows when
  the count passes the threshold between two taps.
- Rule from now on: controls that are tapped repeatedly must not move when the count changes.
- Estimate vs actual: no estimate was made.
