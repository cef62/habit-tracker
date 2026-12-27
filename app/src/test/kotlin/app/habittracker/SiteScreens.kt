package app.habittracker

import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import app.habittracker.data.HabitDb
import app.habittracker.data.HabitRepository
import app.habittracker.data.Settings
import app.habittracker.data.TrackerToday
import app.habittracker.domain.Direction
import app.habittracker.domain.Threshold
import app.habittracker.ui.DEFAULT_PALETTE
import app.habittracker.ui.HabitTrackerApp
import app.habittracker.ui.PRESETS
import app.habittracker.widget.previewViews
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.ZonedDateTime

/**
 * Draws the website's pictures from the real screens and widgets, with made-up counts. Skipped unless SITE_SCREENS names
 * the folder to write to (site/README.md has the command).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SiteScreens {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val app = RuntimeEnvironment.getApplication()
    private val folder: String? = System.getenv("SITE_SCREENS")

    @Before
    fun onlyOnRequest() = assumeTrue(folder != null)

    @Test
    @Config(qualifiers = "en-w392dp-h852dp-notnight-xhdpi")
    fun screensByDay() = screens()

    @Test
    @Config(qualifiers = "en-w392dp-h852dp-night-xhdpi")
    fun screensByNight() = screens()

    @Test
    @Config(qualifiers = "en-notnight-xxhdpi")
    fun widgetsByDay() = widgets()

    @Test
    @Config(qualifiers = "en-night-xxhdpi")
    fun widgetsByNight() = widgets()

    private fun screens() {
        val today = ZonedDateTime.parse("2026-12-26T18:20:00+01:00[Europe/Rome]")
        var now = today
        val db =
            Room
                .inMemoryDatabaseBuilder<HabitDb>(app)
                .setDriver(AndroidSQLiteDriver())
                .build()
        val repository = HabitRepository(db, { now }, {})
        app
            .getSharedPreferences("look", 0)
            .edit()
            .clear()
            .commit()
        val settings = Settings(app) {}
        runBlocking {
            val cigarettes = repository.create("Cigarettes", Threshold(10, Direction.LIMIT))
            val water = repository.create("Glasses of water", Threshold(8, Direction.GOAL))
            val coffee = repository.create("Coffee", Threshold(3, Direction.LIMIT))
            val stairs = repository.create("Stairs taken", null)

            suspend fun tap(
                id: Long,
                times: Int,
            ) = repeat(times) {
                now = now.withHour(7 + it * 11 / times).withMinute(5)
                repository.add(id)
            }
            for (ago in 181L downTo 1L) {
                now = today.minusDays(ago)
                // Slowly fewer, with uneven days and weeks.
                val day = listOf(0, 3, 1, 2, 0, 4, 1)[(ago % 7).toInt()]
                val week = listOf(0, 1, 0, 2, 1)[(ago / 7 % 5).toInt()]
                tap(cigarettes, 6 + (ago / 25).toInt() + day + week)
            }
            now = today
            tap(cigarettes, 8)
            tap(water, 5)
            tap(coffee, 3)
            tap(stairs, 6)
            now = today
            settings.select(cigarettes)
        }
        compose.activity.runOnUiThread {
            compose.activity.setContent { HabitTrackerApp(repository, settings, MainScope()) }
        }
        awaitLabel("Show the history of Cigarettes")
        save("dashboard")

        compose.onNodeWithContentDescription("Show the history of Cigarettes").performClick()
        for ((label, name) in listOf("Week" to "week", "6 months" to "6-months")) {
            await(label)
            compose.onNodeWithText(label).performClick()
            awaitLabel("Bar chart, $label", substring = true)
            save("history-$name")
        }

        compose.onNodeWithContentDescription("Back").performClick()
        await("New tracker")
        compose.onNodeWithText("New tracker").performClick()
        await("What do you want to count?")
        compose.onNodeWithText("What do you want to count?").performTextInput("Pages read")
        compose.onNodeWithText("Daily threshold (optional)").performTextInput("20")
        await("Goal")
        compose.onNodeWithText("Goal").performClick()
        save("new-tracker")

        compose.onNodeWithContentDescription("Back").performClick()
        awaitLabel("Colours")
        compose.onNodeWithContentDescription("Colours").performClick()
        await("Create a palette")
        save("colours")
    }

    private fun await(text: String) =
        compose.waitUntil(5_000) { compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }

    private fun awaitLabel(
        label: String,
        substring: Boolean = false,
    ) = compose.waitUntil(5_000) {
        compose.onAllNodes(hasContentDescription(label, substring)).fetchSemanticsNodes().isNotEmpty()
    }

    private fun save(name: String) {
        // Past the animations and the blinking cursor's first half.
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
        compose.runOnUiThread { save(name, compose.activity.window.decorView) }
    }

    private fun widgets() {
        fun widget(
            name: String,
            tracker: TrackerToday,
            width: Float = 160f,
            height: Float = 180f,
            palette: String = DEFAULT_PALETTE.id,
        ) {
            val host = HostedWidget(app, width, height)
            host.update(previewViews(app, tracker, PRESETS.first { it.id == palette }, width, height))
            save("widget-$name", host.view)
        }

        fun limit(count: Int) = TrackerToday(1, "Cigarettes", Threshold(10, Direction.LIMIT), count)

        fun goal(count: Int) = TrackerToday(2, "Water", Threshold(8, Direction.GOAL), count)
        for (count in listOf(3, 8, 10, 13)) widget("limit-$count", limit(count))
        for (count in listOf(0, 3, 6, 8)) widget("goal-$count", goal(count))
        widget("wide", limit(8), 330f, 110f)
        widget("row", goal(6), 330f, 64f)
        // At the limit, where the palettes differ most.
        PRESETS.forEach { widget("palette-${it.id}", limit(10), palette = it.id) }
    }

    private fun save(
        name: String,
        view: View,
    ) {
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val night =
            app.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        val file = File(folder!!, "$name-${if (night) "dark" else "light"}.png")
        file.parentFile!!.mkdirs()
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
