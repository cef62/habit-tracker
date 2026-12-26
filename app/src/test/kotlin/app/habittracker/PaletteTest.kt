package app.habittracker

import androidx.compose.ui.graphics.toArgb
import app.habittracker.domain.Direction
import app.habittracker.domain.Threshold
import app.habittracker.ui.CustomPalette
import app.habittracker.ui.DEFAULT_PALETTE
import app.habittracker.ui.PRESETS
import app.habittracker.ui.Palette
import app.habittracker.ui.Shades
import app.habittracker.ui.StateColors
import app.habittracker.ui.Tone
import app.habittracker.ui.contrast
import app.habittracker.ui.oklch
import app.habittracker.ui.shades
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PaletteTest {
    private fun Shades.states() = listOf(plain, far, near, reached, past, goalEmpty, goalPart, goalFull)

    private fun assertReadable(palette: Palette) {
        for (dark in listOf(false, true)) {
            val shades = palette.shades(dark)
            val case = "$palette, dark=$dark"

            fun atLeast(
                least: Double,
                a: androidx.compose.ui.graphics.Color,
                b: androidx.compose.ui.graphics.Color,
                what: String,
            ) = assertTrue("$what, $case: ${contrast(a, b)}", contrast(a, b) >= least)
            for (text in listOf(shades.ink, shades.muted)) {
                atLeast(4.5, text, shades.background, "text on the background")
                atLeast(4.5, text, shades.card, "text on a card")
            }
            shades.states().forEachIndexed { i, state: StateColors ->
                atLeast(4.5, state.on, state.base, "state $i, empty part")
                atLeast(4.5, state.on, state.fill, "state $i, filled part")
                atLeast(4.5, shades.ink, state.gauge, "state $i, title on the gauge")
                atLeast(4.5, shades.muted, state.gauge, "state $i, status on the gauge")
                atLeast(3.0, state.bar, shades.card, "state $i, chart bar")
            }
        }
    }

    @Test
    fun everyPresetIsReadable() = PRESETS.forEach(::assertReadable)

    @Test
    fun everyCustomPaletteIsReadable() {
        // What the screen offers: grey, or any hue at the strength of its row.
        fun tones(chroma: Double) = listOf(Tone(0.0, 0.0)) + (0 until 360 step 20).map { Tone(chroma, it.toDouble()) }
        for (background in tones(0.02)) {
            // Limit and goal never meet in one shade, so they need no combinations of their own.
            tones(0.17).zip(tones(0.13)).forEach { (limit, goal) ->
                assertReadable(CustomPalette("c", "Custom", background, limit, goal).toPalette())
            }
        }
    }

    @Test
    fun knownColoursConvertExactly() {
        assertEquals(0xFFFFFFFF.toInt(), oklch(1.0, Tone(0.0, 0.0)).toArgb())
        assertEquals(0xFF000000.toInt(), oklch(0.0, Tone(0.0, 0.0)).toArgb())
        // sRGB red.
        assertEquals(0xFFFF0000.toInt(), oklch(0.62796, Tone(0.25768, 29.234)).toArgb())
    }

    @Test
    fun eachStateHasItsColours() {
        val shades = DEFAULT_PALETTE.shades(dark = false)
        val limit = Threshold(4, Direction.LIMIT)
        val goal = Threshold(4, Direction.GOAL)
        assertEquals(shades.plain, shades.of(9, null))
        assertEquals(
            listOf(shades.far, shades.far, shades.near, shades.reached, shades.past),
            listOf(0, 2, 3, 4, 5).map { shades.of(it, limit) },
        )
        assertEquals(
            listOf(shades.goalEmpty, shades.goalPart, shades.goalPart, shades.goalFull, shades.goalFull),
            listOf(0, 1, 3, 4, 5).map { shades.of(it, goal) },
        )
    }
}
