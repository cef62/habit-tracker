package app.habittracker

import app.habittracker.data.Look
import app.habittracker.data.Settings
import app.habittracker.ui.CustomPalette
import app.habittracker.ui.DEFAULT_PALETTE
import app.habittracker.ui.Tone
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class SettingsTest {
    private val app = RuntimeEnvironment.getApplication()
    private var redraws = 0
    private val mine = CustomPalette("c1", "Mine \"1\"", Tone(0.02, 90.0), Tone(0.17, 50.5), Tone(0.13, 195.0))

    private fun settings() = Settings(app) { redraws++ }

    @Before
    fun clear() {
        app
            .getSharedPreferences("look", 0)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun theFirstStartHasNothingSelected() = assertEquals(Look(), settings().look.value)

    @Test
    fun everyChoiceSurvivesARestart() {
        val first = settings()
        first.save(mine)
        first.useForApp("mono")
        first.useForWidgets("c1")
        first.select(7)
        assertEquals(Look("mono", "c1", listOf(mine), 7), settings().look.value)
        first.useForWidgets(null)
        first.select(null)
        assertEquals(Look("mono", null, listOf(mine), null), settings().look.value)
    }

    @Test
    fun savingAgainReplacesThePalette() {
        val settings = settings()
        settings.save(mine)
        settings.save(mine.copy(name = "Renamed"))
        assertEquals(
            listOf("Renamed"),
            settings.look.value.custom
                .map { it.name },
        )
    }

    @Test
    fun widgetsAreRedrawnOnlyWhenTheirColoursChange() {
        val settings = settings()
        settings.select(3)
        settings.save(mine)
        assertEquals(0, redraws)
        settings.useForApp("c1")
        assertEquals(1, redraws)
        settings.save(mine.copy(goal = Tone(0.13, 10.0)))
        assertEquals(2, redraws)
        settings.useForWidgets("mono")
        assertEquals(3, redraws)
        settings.useForApp("ink")
        assertEquals(3, redraws)
    }

    @Test
    fun anUnknownPaletteFallsBackToTheDefault() {
        val settings = settings()
        settings.useForApp("gone")
        assertEquals(DEFAULT_PALETTE, settings.look.value.appPalette)
    }
}
