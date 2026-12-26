package app.habittracker.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import app.habittracker.domain.Direction
import app.habittracker.domain.Level
import app.habittracker.domain.Threshold
import app.habittracker.domain.levelOf

data class LevelColors(
    val container: Color,
    val content: Color,
)

private class OldPalette(
    val plain: LevelColors,
    val far: LevelColors,
    val near: LevelColors,
    val reached: LevelColors,
    val past: LevelColors,
    val goal: LevelColors,
)

private fun colors(
    container: Long,
    content: Long,
) = LevelColors(Color(container), Color(content))

private val light =
    OldPalette(
        plain = colors(0xFFE4E9E7, 0xFF17201E),
        far = colors(0xFFD3EFD8, 0xFF0F3D1C),
        near = colors(0xFFFFDF9E, 0xFF3D2A00),
        reached = colors(0xFFFFCBC4, 0xFF5C0D08),
        past = colors(0xFFB3261E, 0xFFFFFFFF),
        goal = colors(0xFFA9E2B4, 0xFF0B3317),
    )

private val dark =
    OldPalette(
        plain = colors(0xFF252C2A, 0xFFE3E8E6),
        far = colors(0xFF143D23, 0xFFC6F0CF),
        near = colors(0xFF4A3600, 0xFFFFE2A8),
        reached = colors(0xFF5C1A15, 0xFFFFDAD5),
        past = colors(0xFFF2766B, 0xFF2B0200),
        goal = colors(0xFF17572F, 0xFFE3F8E7),
    )

/** The one colour rule, shared by the app and the widget. */
fun levelColors(
    count: Int,
    threshold: Threshold?,
    dark: Boolean,
): LevelColors {
    val palette = if (dark) app.habittracker.ui.dark else light
    if (threshold?.direction == Direction.GOAL) {
        // A goal turns greener with every step instead of jumping between levels.
        val done = (count.toFloat() / threshold.value).coerceAtMost(1f)
        if (done == 0f) return palette.plain
        return LevelColors(lerp(palette.plain.container, palette.goal.container, done), palette.goal.content)
    }
    return when (levelOf(count, threshold)) {
        Level.PLAIN -> palette.plain
        Level.FAR -> palette.far
        Level.NEAR -> palette.near
        Level.REACHED -> palette.reached
        Level.PAST -> palette.past
    }
}
