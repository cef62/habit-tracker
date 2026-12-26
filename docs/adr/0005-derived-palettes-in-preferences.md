# 0005. Palettes are derived from a few tones and kept in shared preferences

- Status: accepted
- Date: 2026-12-26
- Step: 3
- Supersedes: none

## Context

The app and the widgets need several palettes in light and dark, and people can make their own from a few colour
choices. Text must stay readable in all of them. The choice of palette and the last selected tracker must survive a
restart, and the widget must be able to read them while the app is closed.

## Options considered

1. Write out every colour of every palette by hand.
2. Derive every shade from a few tones (chroma and hue) in OKLCH, and move a shade's lightness until its contrast is
   sufficient.
3. Store the settings in Room, in DataStore or in shared preferences.

## Decision

Option 2 for the colours: a custom palette is three tones, and both kinds go through the same rule. Shared preferences
for the settings: they are a handful of values, the widget reads them without waiting, and they need no new dependency
and no database migration.

## Consequences

A test checks the contrast of the ready palettes and of a grid of custom ones, so a new palette needs no checking by
eye. A custom palette cannot set one shade directly. A selected tracker that is deleted simply no longer matches, and
the card stays closed. Settings are not part of the database, so a future export has to include them separately.
