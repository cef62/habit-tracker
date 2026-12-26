# Project context

The current truth about Habit tracker, kept under 2 pages. Update the parts your change affects.

## What it is

An Android app that counts how often a habit is repeated each day. The first use is cigarettes smoked per day.

- The dashboard lists the counters and creates new ones. A tracker needs a title; a daily threshold is optional.
- A threshold is a limit to stay under (worse as you get nearer) or a goal to reach (better as you get nearer). The
  counter changes visually when it is far from, near or past the threshold.
- History of one tracker over day, week, month and 6 months.
- A home screen widget shows one tracker, and a tap adds one. Removing one is possible only in the app.
- Android only, installed over adb or from an APK on a few phones. No store release.

## Status

The agent and git setup is in place (ADR 0001). The stack is not decided and there is no app code.

## Commands

| Task | Command |
|---|---|
| Quality gate (before every finishing commit) | `scripts/gate.sh` → must end with `GATE OK` |
| Docs and retro shape | `scripts/check-docs.sh` |

`.github/workflows/pr-retro.yml` checks the docs shape and fails a PR whose body has no `## Retro` section.

## Conventions

- GitHub Actions pinned by commit SHA with the version in a comment.
- Agent rules: `AGENTS.md` (mirrored for other tools in `.github/`, `.cursor/`, `.clinerules/`, `.windsurf/`,
  `.opencode/`). Process: `CONTRIBUTING.md`.

## Environment quirks

- The owner's Mac has JDK 17 and the Android SDK from Homebrew in `/opt/homebrew/share/android-commandlinetools`
  (platforms 34 to 37.0, no emulator). `JAVA_HOME` and `ANDROID_HOME` are not set, and `java` is not on the PATH.
