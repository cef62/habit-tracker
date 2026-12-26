# 0003. Refresh the widget at midnight with an exact alarm

- Status: accepted
- Date: 2026-12-26
- Step: 1

## Context

The widget must restart at zero at local midnight without a tap. The build plan named an inexact alarm, which Android
may deliver late.

## Options considered

1. Inexact alarm: no permission, but the widget can show yesterday's count for a while after midnight.
2. Exact alarm with `USE_EXACT_ALARM` (Android 13 and later) and `SCHEDULE_EXACT_ALARM` (up to Android 12L).

## Decision

Option 2, falling back to an inexact alarm when the system refuses exact ones. The alarm does not wake a sleeping phone.

## Consequences

Google Play restricts `USE_EXACT_ALARM` to alarm and calendar apps, so a store release would need option 1. A tap on a
widget that still shows yesterday always counts for the new day, whatever the alarm does.
