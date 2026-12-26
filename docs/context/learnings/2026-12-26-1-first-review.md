# 2026-12-26 · Step 1 · First review of the app failed

- Expected: the first version would pass its adversarial review, because every review focus point had a test.
- Happened: it failed on a misleading daily average and on widget tests that passed with the widget wiring removed. On
  the phone, choosing a tracker from the widget ended in the app instead of on the home screen.
- Root cause: the average was never defined in the spec. The widget tests called the parts one by one and never
  went through the real path from a tap to the drawn text.
- Rule from now on: define every number shown to the user in the spec. For wiring, keep one test through the whole
  path, and prove it by removing each link in turn.
- Estimate vs actual: no estimate was made.
