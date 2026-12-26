package app.habittracker

import app.habittracker.domain.HourCount
import app.habittracker.domain.Range
import app.habittracker.domain.bars
import app.habittracker.domain.dailyAverage
import app.habittracker.domain.firstDay
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class HistoryTest {
    // A Wednesday, a few days after Europe moved its clocks forward on 2026-03-29.
    private val today = LocalDate.of(2026, 4, 1)

    @Test
    fun slotsAreAlwaysFilled() {
        assertEquals(listOf(24, 7, 30, 26), Range.entries.map { bars(it, today, emptyList()).size })
        Range.entries.forEach { range -> assertEquals(0, bars(range, today, emptyList()).sumOf { it.count }) }
    }

    @Test
    fun lastWeekBarStartsOnMonday() {
        val last = bars(Range.SIX_MONTHS, today, emptyList()).last()
        assertEquals(LocalDate.of(2026, 3, 30).atStartOfDay(), last.start)
    }

    @Test
    fun sumsOnlyWhatIsInRange() {
        for (range in Range.entries) {
            val first = range.firstDay(today)
            val inside =
                listOf(
                    HourCount(first, 0, 1),
                    HourCount(today, 2, 3),
                    HourCount(today, 23, 5),
                )
            val outside = listOf(HourCount(first.minusDays(1), 23, 100), HourCount(today.plusDays(1), 0, 100))
            assertEquals("$range", 9, bars(range, today, inside + outside).sumOf { it.count })
        }
    }

    @Test
    fun theAverageStartsAtTheFirstTap() {
        val weekStart = Range.WEEK.firstDay(today)
        assertEquals(0.0, dailyAverage(0, weekStart, null, today), 0.0)
        assertEquals(20.0, dailyAverage(20, weekStart, today, today), 0.0)
        assertEquals(5.0, dailyAverage(20, weekStart, today.minusDays(3), today), 0.0)
        assertEquals(2.0, dailyAverage(14, weekStart, today.minusYears(1), today), 0.0)
    }

    @Test
    fun sumHoldsAcrossDaylightSaving() {
        val change = LocalDate.of(2026, 3, 29)
        val counts = (0..23).map { HourCount(change, it, 1) }
        assertEquals(24, bars(Range.DAY, change, counts).sumOf { it.count })
        assertEquals(24, bars(Range.WEEK, today, counts).sumOf { it.count })
        assertEquals(24, bars(Range.SIX_MONTHS, today, counts).sumOf { it.count })
    }
}
