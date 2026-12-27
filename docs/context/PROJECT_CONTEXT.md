# Project context

The current truth about Habit tracker, kept under 2 pages. Update the parts your change affects.

## What it is

An Android app that counts how often a habit is repeated each day. The first use is cigarettes smoked per day.

- The dashboard lists the counters and creates new ones. A tracker needs a title; a daily threshold is optional.
- A threshold is a limit to stay under (worse as you get nearer) or a goal to reach (better as you get nearer). The
  counter changes visually when it is far from, near or past the threshold.
- A row of the dashboard fills like a gauge. Tapping it opens a large card at the bottom, and the app remembers which.
- Six ready palettes and ones made from three colour choices, for the app and the widgets together or apart.
- History of one tracker over day, week, month and 6 months.
- A home screen widget shows one tracker. It adds one, removes today's latest, or opens the tracker in the app. The
  picker offers it at 2 x 2 and at 3 x 1; the layout follows the size.
- Android only, installed over adb or from an APK on a few phones. No store release.
- The repository is public, under the MIT License (ADR 0007). The Rubik font keeps its own.

## Status

The first version works, and its redesign (step 3) is built: Focus dashboard, Level widget, palettes. The design is in
`docs/superpowers/specs/`, the plan in `docs/superpowers/plans/`.

## Code

One module, `:app`, package and application id `app.habittracker`. minSdk 26, targetSdk 36, compileSdk 37.1.

| Package | What lives there |
|---|---|
| `domain/` | Pure logic: thresholds and levels, history ranges and bars, the next local midnight |
| `data/` | Room 3 database and `HabitRepository`, the only way to read or change counts. Schema in `app/schemas/`. `Settings` keeps the palettes and the selected tracker in shared preferences (ADR 0005) |
| `ui/` | Compose screens. `Palette.kt` derives every colour of the app and the widget, `Status.kt` their status texts; `Parts.kt` has the shared controls. The font is Rubik (`res/font/rubik.ttf`, licence in `assets/`), set in `Theme.kt` |
| `widget/` | RemoteViews widget, its tap receiver, configuration activity and the midnight refresh |

`HabitApp` holds the one repository and the one `Settings`. Every write updates all widgets, and so does starting the app. Both widget
receivers draw the same widget (`CounterWidgets`). An update must never add or remove a view, or a press in progress is
lost (ADR 0004). Widget tests must let time pass on the main looper (`idleFor`), and use `HostedWidget`, the
framework's own host: Robolectric's picks no size.

## Website

`site/` is a static Astro site (Home and Guide) in the style of hop and velo, at https://cef62.github.io/habit-tracker/
(ADR 0006). It describes the app as it is, so a change to what users see changes the site too. Its pictures are drawn by
the test class `SiteScreens`, which is skipped without `SITE_SCREENS`; `site/README.md` has the commands.

## Commands

| Task | Command |
|---|---|
| Quality gate (before every finishing commit) | `scripts/gate.sh` → must end with `GATE OK` |
| Tests only | `./gradlew testDebugUnitTest` |
| Format Kotlin | `./gradlew ktlintFormat` |
| Debug APK | `./gradlew assembleDebug` → `app/build/outputs/apk/debug/app-debug.apk` |
| Install on a phone (USB debugging on) | `./gradlew installDebug` |
| Website, locally | `cd site && pnpm install && pnpm dev` |
| Docs and retro shape | `scripts/check-docs.sh` |

`.github/workflows/ci.yml` runs the gate on every PR. `.github/workflows/pr-retro.yml` checks the docs shape and fails a PR whose body has no `## Retro` section.
`.github/workflows/pages.yml` builds the website on PRs that touch it, and publishes it from `main`.

## Conventions

- A tap is stored with its local day and hour, so a later time zone change does not move it.
- A schema change needs a new database version and a migration: phones hold data. Stage `app/schemas` before the gate.
- Tests run on Robolectric with SDK 34, because later SDKs need Java 21.
- APKs for phones are built on the owner's Mac. They are signed with its `~/.config/.android/debug.keystore`
  (not the one in `~/.android`; `./gradlew signingReport` names it); an APK signed with
  another key does not install over them, and uninstalling deletes the data. Keep a backup of that file.
- GitHub Actions pinned by commit SHA with the version in a comment.
- Agent rules: `AGENTS.md` (mirrored for other tools in `.github/` and `.opencode/`). Process:
  `CONTRIBUTING.md`.

## Environment quirks

- The owner's Mac has JDK 17 and the Android SDK from Homebrew in `/opt/homebrew/share/android-commandlinetools`
  (platforms 34 to 37.1, no emulator). `JAVA_HOME` and `ANDROID_HOME` are not set, and `java` is not on the PATH, so export both first (README).
