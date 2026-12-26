# Habit tracker design

Approved by the owner on 2026-12-26. Items marked "builder's call" were filled in afterwards. The look was redesigned and
approved the same day (step 3).

**Why:** see at a glance how often a habit was repeated today, first of all cigarettes, and count one more with a tap.

## Behaviour

- **Tracker:** a title, and an optional daily threshold that is a *limit* (stay under) or a *goal* (reach).
- **Limit:** a colour for far, near, at the limit and past it, each stronger than the one before, with "2 left", "At limit" or
  "+3 over" in words.
- **Goal:** faint at zero, fuller as it gets nearer, solid once reached and past it, with "3 to go", "Reached" or "+1 extra".
- **No threshold:** a plain counter.
- **Counting:** each tap is saved with its time. The count restarts at local midnight and history is kept. Minus
  removes today's latest tap and never goes below zero.
- **Dashboard:** the start screen. Shows the counters with plus and minus, and creates new ones. Each row's background
  fills from the start as a gauge of its threshold. The card at the bottom shows the row selected last, large; it is
  closed until one is selected, can be closed again, and is remembered when the app restarts. In a window under 480 dp high it has only
  the title and the buttons, unless it fits beside the list.
- **Colours:** six palettes from one colour to many, and palettes of one's own made from a background, a limit and a goal
  colour. The widgets use the app's palette or one of their own. Shades are adjusted so text stays readable.
- **Font:** Rubik in the app. The widgets keep the phone's font, since a home screen does not load fonts from an app.
- **History:** day by hour, week and month by day, 6 months by week, for one tracker.
- **Widget:** one tracker per widget, chosen when it is placed. It fills from the bottom as its
  threshold is used. Three tap zones: add (the count and
  everything else), minus (today's latest tap) and open (the title, to the tracker's history). Offered at 2 x 2 and in
  one row at 3 x 1; the layout follows the size, and a narrow one-row widget drops the open zone.
- **Widget text:** the count is never cut; the other texts shrink, and only a long title ends in dots. From 144 dp high
  the title, the count and the minus have a row each. From 96 dp add has the right side (200 dp wide or more) or the
  lower right (narrower). Lower than that it is one row: three zones from 180 dp wide, and no open zone or title when
  narrower. The status in words is always shown; "of 10" only in the two larger layouts.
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
