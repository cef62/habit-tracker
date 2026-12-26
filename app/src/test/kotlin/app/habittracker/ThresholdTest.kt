package app.habittracker

import app.habittracker.domain.Direction
import app.habittracker.domain.Level
import app.habittracker.domain.Threshold
import app.habittracker.domain.levelOf
import app.habittracker.domain.parseThreshold
import org.junit.Assert.assertEquals
import org.junit.Test

class ThresholdTest {
    @Test
    fun levels() {
        val ten = Threshold(10, Direction.LIMIT)
        val expected =
            mapOf(
                0 to Level.FAR,
                7 to Level.FAR,
                8 to Level.NEAR,
                9 to Level.NEAR,
                10 to Level.REACHED,
                11 to Level.PAST,
            )
        expected.forEach { (count, level) -> assertEquals("$count of 10", level, levelOf(count, ten)) }

        val one = Threshold(1, Direction.LIMIT)
        assertEquals(Level.FAR, levelOf(0, one))
        assertEquals(Level.REACHED, levelOf(1, one))
        assertEquals(Level.PLAIN, levelOf(5, null))
    }

    @Test
    fun thresholdInput() {
        listOf("", "0", "-1", "10000", "99999999999999999999", "a").forEach {
            assertEquals("'$it'", null, parseThreshold(it))
        }
        assertEquals(1, parseThreshold("1"))
        assertEquals(9999, parseThreshold("9999"))
    }
}
