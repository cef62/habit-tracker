# 2026-12-26 · Step 0 · Project setup

- Expected: Tillroll's setup could be copied as a whole.
- Happened: its gate, CI and contribution rules name Gradle modules, receipt data and device tests that do not exist
  here, so those parts were cut or left for the scaffold.
- Root cause: Tillroll's process files mix the general process with product-specific checks.
- Rule from now on: after copying a file from Tillroll, search it for `tillroll`, `receipt`, `:shared` and `:data`
  before committing.
- Estimate vs actual: no estimate was made.
