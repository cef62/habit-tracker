# Habit tracker design

Approved by the owner on 2026-12-26. Items marked "builder's call" were filled in afterwards.

**Why:** see at a glance how often a habit was repeated today, first of all cigarettes, and count one more with a tap.

## Behaviour

- **Tracker:** a title, and an optional daily threshold that is a *limit* (stay under) or a *goal* (reach).
- **Limit:** green when far, amber when near, red at the limit. Past it: solid red and "+3 over".
- **Goal:** neutral at zero, greener as it gets nearer, a check mark once reached, still green past it.
- **No threshold:** a plain counter.
- **Counting:** each tap is saved with its time. The count restarts at local midnight and history is kept. Minus
  removes today's latest tap and never goes below zero.
- **Dashboard:** the start screen. Shows the counters with plus and minus, and creates new ones.
- **History:** day by hour, week and month by day, 6 months by week, for one tracker.
- **Widget:** one tracker per widget, chosen when it is placed. Same colours. Three tap zones: add (the count and
  everything else), minus (today's latest tap) and open (the title, to the tracker's history). Offered at 2 x 2 and in
  one row at 3 x 1; the layout follows the size, and a narrow one-row widget drops the open zone.
- **Widget text:** the count is never cut; the other texts shrink or go first. The threshold is shown from 110 x 120 dp,
  also at double text size. A widget lower than 120 dp drops the threshold when it is also lower than 68 dp, unless it
  is at least 220 dp wide and the count has one or two digits. The title goes from a widget narrower than 160 dp and
  lower than 120 dp when both it and the count do not fit.
- **Editing:** rename a tracker, change its threshold, or delete it with its history after a confirmation.

## Builder's calls

- "Near" starts at 75% of a limit.
- Day is today. Week is the last 7 days, month the last 30, 6 months the last 26 weeks (Monday to Sunday). Each ends today.
- A tap belongs to the local date and hour at the moment it was made, so travel does not move old taps.
- Colour is never the only signal: the count and threshold are always shown as text.
- Opening a tracker from the widget leaves an unsaved form without saving it.
- There is no cloud backup. Android 12 and later may still copy the data in a direct phone-to-phone transfer.
- The daily average counts the days from the later of the range's first day and the tracker's first tap ever, to today.
  Today alone counts as one day, and a tracker never tapped averages 0.

## Out of scope

Backup, export, reminders, store release, iOS, editing past days.

## Approaches

Kotlin, Expo and Compose Multiplatform were compared. The owner picked Kotlin with Compose (ADR 0002).
