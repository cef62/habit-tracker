# 0004. The widget uses RemoteViews and XML layouts

- Status: accepted
- Date: 2026-12-26
- Step: 1
- Supersedes: 0002 (only the choice of Glance for the widget)

## Context

ADR 0002 chose Glance for the widget. On a Pixel 9 Pro XL (Android 17), with presses of 70 ms, the Glance widget lost
5 to 27% of the taps, even 0.3 s apart and with the click on the root view. A tap's own redraw arrived while the next
press was down and replaced the pressed view, so its click never fired.

## Options considered

1. Keep Glance.
2. A classic `AppWidgetProvider` with `RemoteViews` and one stable XML layout per shape, so the host reapplies an
   update onto the existing views.

## Decision

Option 2. This supersedes only the Glance part of ADR 0002; the rest of it stands.

An update never adds, removes or re-inflates a view. The layout changes only when the size changes or a tracker is
chosen or deleted.

## Consequences

With the same presses the widget lost no tap: 90 on add and 60 on minus. Layout choices that Glance made in code are
now XML plus visibility. Below Android 12 the day or night colours follow a theme change only at the next redraw.
