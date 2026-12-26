package app.habittracker.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

enum class Range { DAY, WEEK, MONTH, SIX_MONTHS }

fun Range.firstDay(today: LocalDate): LocalDate =
    when (this) {
        Range.DAY -> today
        Range.WEEK -> today.minusDays(6)
        Range.MONTH -> today.minusDays(29)
        // 26 calendar weeks, the current one included.
        Range.SIX_MONTHS -> today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(25)
    }

data class HourCount(
    val day: LocalDate,
    val hour: Int,
    val count: Int,
)

data class Bar(
    val start: LocalDateTime,
    val count: Int,
)

fun bars(
    range: Range,
    today: LocalDate,
    counts: List<HourCount>,
): List<Bar> {
    val first = range.firstDay(today)
    val starts =
        when (range) {
            // Wall-clock hours, not instants: a day has 24 slots even when the clocks change.
            Range.DAY -> (0..23).map { today.atTime(it, 0) }
            Range.SIX_MONTHS -> (0L..25L).map { first.plusWeeks(it).atStartOfDay() }
            else ->
                generateSequence(first) { it.plusDays(1) }
                    .takeWhile { it <= today }
                    .map { it.atStartOfDay() }
                    .toList()
        }
    val sums = IntArray(starts.size)
    for (c in counts) {
        if (c.day < first || c.day > today) continue
        val at = if (range == Range.DAY) c.day.atTime(c.hour, 0) else c.day.atStartOfDay()
        sums[starts.indexOfLast { it <= at }] += c.count
    }
    return starts.mapIndexed { i, start -> Bar(start, sums[i]) }
}

// Start of the next day, which is not 00:00 where the clocks jump over midnight.
fun nextMidnight(now: ZonedDateTime): ZonedDateTime = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)

// Days before the first tap ever are not days of this habit, so they do not water the average down.
fun dailyAverage(
    total: Int,
    rangeStart: LocalDate,
    firstTap: LocalDate?,
    today: LocalDate,
): Double {
    if (firstTap == null) return 0.0
    val days = ChronoUnit.DAYS.between(maxOf(rangeStart, firstTap), today) + 1
    // A clock set back can leave the first tap in the future.
    return total.toDouble() / days.coerceAtLeast(1)
}
