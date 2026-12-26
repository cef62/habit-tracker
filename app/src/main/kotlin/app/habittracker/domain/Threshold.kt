package app.habittracker.domain

enum class Direction { LIMIT, GOAL }

data class Threshold(
    val value: Int,
    val direction: Direction,
)

enum class Level { PLAIN, FAR, NEAR, REACHED, PAST }

fun levelOf(
    count: Int,
    threshold: Threshold?,
): Level =
    when {
        threshold == null -> Level.PLAIN
        count > threshold.value -> Level.PAST
        count == threshold.value -> Level.REACHED
        // Near from 75% of the threshold, in integers.
        count * 4 >= threshold.value * 3 -> Level.NEAR
        else -> Level.FAR
    }

fun parseThreshold(text: String): Int? = text.toIntOrNull()?.takeIf { it in 1..9999 }
