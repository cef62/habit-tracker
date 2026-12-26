# Widget taps must be measured with real press lengths

- Expected: a widget that passed its tests and `adb shell input tap` counts every tap.
- Happened: with finger presses it lost 5 to 27% of them.
- Root cause: `input tap` presses for 0 ms, so no redraw ever landed during a press.
- Rule from now on: measure widget taps on a phone with presses of real length (`adb shell input swipe x y x y 70`)
  at several gaps, and count the saved rows.
- Estimate vs actual: no estimate for the widget rewrite; it was not planned.
