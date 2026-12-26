# Habit tracker implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or
> superpowers:executing-plans to implement this plan task by task.

**Goal:** an installable Android app with daily counters, limits and goals, history and a tap-to-count widget.

**Architecture:** one `:app` module. Pure logic in `domain/`, Room and one repository in `data/`, Compose screens in
`ui/`, Glance in `widget/`. App and widget use the same repository instance, held by the `Application`.

**Tech stack:** AGP 9.5.3 (built-in Kotlin), Kotlin 2.4.21, KSP 2.3.15, Gradle 9.7.0, Compose BOM 2026.12.00,
Material 3, Room 3.0.3, Glance 1.2.0, ktlint-gradle 14.2.0, Robolectric 4.18.1.

**Spec:** `docs/superpowers/specs/2026-12-26-habit-tracker-design.md`

## Global constraints

- Package and application id `app.habittracker`. minSdk 26, targetSdk 36, compileSdk 37.1.
- Builds and tests run on JDK 17 (the Mac's), so Robolectric is pinned to SDK 34.
- Versions only in `gradle/libs.versions.toml`. No dependency beyond those the stack line needs.
- No navigation, DI or chart library. `android:allowBackup="false"`.
- UI strings in `res/values/strings.xml`. Every control has a label and is at least 48 dp. Light and dark themes.

## Review focus

1. Midnight passes while the app or widget is showing: both must show 0 without a tap.
2. A tap on a widget still showing yesterday's count: it counts for today.
3. Fast repeated taps on the widget or plus: none is lost.
4. A tracker is deleted while a widget shows it: the widget offers to choose another and does not crash.
5. Threshold input that is empty, 0, negative or huge: empty means no threshold; otherwise only 1 to 9999 is accepted.

## Task 1: Scaffold and gate

**Files:** Gradle wrapper, `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`,
`gradle/libs.versions.toml`, `app/build.gradle.kts`, manifest, `MainActivity.kt`, `scripts/gate.sh`,
`.github/workflows/ci.yml`, `.github/dependabot.yml`.

- [ ] Adapt the build files from `../tillroll` (read-only) to one Android application module.
- [ ] `scripts/gate.sh` runs `./gradlew --no-daemon check assembleDebug`, then fails if `app/schemas` changed or is not
      committed, then runs the docs check.
- [ ] CI runs the gate on JDK 17 and uploads reports on failure. Dependabot gets the Gradle ecosystem back.
- [ ] Verify: `scripts/gate.sh` ends with `GATE OK`. Commit.

## Task 2: Domain

**Files:** `domain/Threshold.kt`, `domain/History.kt`, tests `ThresholdTest.kt`, `HistoryTest.kt`.

**Produces:**

- `enum class Direction { LIMIT, GOAL }`, `data class Threshold(val value: Int, val direction: Direction)`
- `enum class Level { PLAIN, FAR, NEAR, REACHED, PAST }`, `fun levelOf(count: Int, threshold: Threshold?): Level`
- `fun parseThreshold(text: String): Int?` (null when it is not 1 to 9999)
- `enum class Range { DAY, WEEK, MONTH, SIX_MONTHS }`, `fun Range.firstDay(today: LocalDate): LocalDate`
- `data class HourCount(val day: LocalDate, val hour: Int, val count: Int)`, `data class Bar(val start: LocalDateTime, val count: Int)`
- `fun bars(range: Range, today: LocalDate, counts: List<HourCount>): List<Bar>`, empty slots included as 0

- [ ] Failing tests, then code. Limit 10: 0 and 7 are FAR, 8 and 9 NEAR, 10 REACHED, 11 PAST. Limit 1: 0 FAR, 1 REACHED.
      No threshold: PLAIN. `parseThreshold`: "", "0", "-1", "10000", "a" are null; "1" and "9999" pass.
- [ ] `bars` gives 24, 7, 30 and 26 entries. The last week bar starts on the Monday of the current week. Counts outside
      the range are ignored. The sum of bars equals the sum of counts in range, across a daylight saving change too.
- [ ] Commit.

## Task 3: Data

**Files:** `data/Db.kt` (entities, DAO, database), `data/HabitRepository.kt`, `HabitApp.kt`, test `HabitRepositoryTest.kt`.

**Produces:**

- `tracker(id, title, thresholdValue?, direction?)`; `tap(id, trackerId → tracker ON DELETE CASCADE, at, day, hour)`,
  with `day` as local epoch day, indexed on `(trackerId, day)`. Schema exported to `app/schemas`.
- `data class TrackerToday(val id: Long, val title: String, val threshold: Threshold?, val count: Int)`
- `class HabitRepository(db, clock: () -> ZonedDateTime, onChange: suspend () -> Unit)` with
  `trackers(): Flow<List<TrackerToday>>`, `tracker(id): Flow<TrackerToday?>`, `suspend add(id)`,
  `suspend removeLast(id)`, `suspend create(title, threshold): Long`, `suspend update(id, title, threshold)`,
  `suspend delete(id)`, `history(id, range): Flow<List<Bar>>`, `fun refreshDay()`

- [ ] Failing tests on an in-memory database, then code: 50 concurrent `add` calls give 50; `removeLast` at 0 stays 0 and
      leaves yesterday's taps; when the clock passes midnight and `refreshDay()` runs, the flow emits 0 and history keeps the old
      day; `add` on a deleted tracker does nothing; `delete` removes its taps; `onChange` runs after each write.
- [ ] The day flow also moves by itself at local midnight while collected. Commit.

## Task 4: Dashboard and tracker form

**Files:** `ui/HabitTrackerApp.kt` (saved screen state and Back), `ui/Dashboard.kt`, `ui/TrackerForm.kt`,
`ui/LevelColors.kt`, `ui/Theme.kt`, test `ScreensTest.kt`.

**Produces:** `fun levelColors(count: Int, threshold: Threshold?, dark: Boolean): LevelColors`, with
`LevelColors(container: Color, content: Color)`, used by the widget too.

- [ ] Contrast test: every pair from `levelColors`, light and dark, is at least 4.5:1, for goals at 0, 25, 50, 75 and 100%.
- [ ] Dashboard: an empty state with a create button; a card per tracker with title, large count, "of 10" and
      "+3 over" or a check mark, minus (disabled at 0) and a dominant plus. A tap on the card opens history.
- [ ] Form: title (required, trimmed), optional threshold, and Limit or Goal shown only when a threshold is typed. Also
      edits; delete asks first.
- [ ] Screen tests: create with a title only; plus and minus change the count; an invalid threshold blocks saving. Commit.

## Task 5: History

**Files:** `ui/History.kt`, tests in `ScreensTest.kt`.

- [ ] Four range buttons, total, daily average (not for Day), and a bar chart drawn with Compose. A threshold line on
      Week and Month only, because Day and 6 months do not have one bar per day.
- [ ] The chart has a spoken summary. Top bar: back and edit.
- [ ] Screen test: switching ranges changes the total. Commit.

## Task 6: Widget

**Files:** `widget/CounterWidget.kt`, `widget/WidgetConfigActivity.kt`, `widget/MidnightReceiver.kt`,
`res/xml/counter_widget_info.xml`, manifest, test `WidgetTest.kt`.

- [ ] The configuration activity lists trackers, stores the chosen id in the widget's Glance state, and returns
      `RESULT_CANCELED` if left early. It can be reconfigured.
- [ ] The widget shows title, count and "of 10" in `levelColors`. A tap anywhere runs `add`, then all widgets update.
      A missing tracker shows "Choose a tracker" and opens the configuration.
- [ ] `MidnightReceiver` refreshes the day and all widgets at local midnight with an inexact
      `setAndAllowWhileIdle` alarm, re-armed on each run, at app start, after boot, and on time or time zone changes.
- [ ] Tests: the tap action adds one; a deleted tracker shows the chooser; the next alarm is the next local midnight,
      across a daylight saving change too. Commit.

## Task 7: Finish

- [ ] README install steps, `PROJECT_CONTEXT.md`, AGENTS.md stack section, a learning entry.
- [ ] `scripts/gate.sh` ends with `GATE OK`. Pull request, CI green, adversarial review on Opus.
