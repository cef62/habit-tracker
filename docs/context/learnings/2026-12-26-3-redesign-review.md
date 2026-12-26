# 2026-12-26 · Step 3 · Redesign review

- Expected: the tests for steady buttons covered every row.
- Happened: the first review round failed. With a two-line title at large text, a row's buttons moved when the status
  words got longer. Rotation lost the place in the list, and split screens left too little room.
- Root cause: the test used one short title, so the row's minimum height hid the change. The screens were looked at in
  whole windows only.
- Rule from now on: test a layout that must not move with content that already exceeds its minimum size, and include a
  rotation and a split screen.
- Estimate vs actual: no estimate was made.
