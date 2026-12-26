package app.habittracker

import android.os.Looper
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import app.habittracker.data.HabitDb
import app.habittracker.data.HabitRepository
import app.habittracker.domain.Direction
import app.habittracker.domain.Threshold
import app.habittracker.ui.HabitTrackerApp
import app.habittracker.ui.levelColors
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
class ScreensTest {
    @get:Rule val compose = createComposeRule()

    // Never closed: a flow still collected would fail on the closed pool.
    private val db =
        Room
            .inMemoryDatabaseBuilder<HabitDb>(RuntimeEnvironment.getApplication())
            .setDriver(AndroidSQLiteDriver())
            .build()
    private var now = ZonedDateTime.parse("2026-12-26T12:00:00+01:00[Europe/Rome]")
    private val repository = HabitRepository(db, { now }, {})

    private fun start() = compose.setContent { HabitTrackerApp(repository, MainScope()) }

    // Room answers on its own threads, which Compose's idle check does not wait for.
    private fun await(text: String) = compose.waitUntil(5_000) { exists(hasText(text)) }

    private fun awaitLabel(label: String) = compose.waitUntil(5_000) { exists(hasContentDescription(label)) }

    private fun exists(matcher: androidx.compose.ui.test.SemanticsMatcher) =
        compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()

    // The write resumes on the main looper, which a condition that only reads the database never runs.
    private fun awaitStored(condition: () -> Boolean) =
        compose.waitUntil(5_000) {
            shadowOf(Looper.getMainLooper()).idle()
            condition()
        }

    private fun trackers() = runBlocking { repository.trackers().first() }

    @Test
    fun createWithATitleOnly() {
        start()
        await("Create tracker")
        compose.onNodeWithText("Create tracker").performClick()
        compose.onNodeWithText("Save").assertIsNotEnabled()
        compose.onNodeWithText("Title").performTextInput("  Water  ")
        compose.onNodeWithText("Save").performClick()
        await("Water")
        assertEquals(null, trackers().single().threshold)
        assertEquals("Water", trackers().single().title)
    }

    @Test
    fun plusAndMinusChangeTheCount() {
        runBlocking { repository.create("Water", Threshold(1, Direction.GOAL)) }
        start()
        awaitLabel("Add one to Water")
        compose.onNodeWithContentDescription("Remove one from Water").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Add one to Water").performClick()
        compose.onNodeWithContentDescription("Add one to Water").performClick()
        awaitStored { trackers().single().count == 2 }
        awaitLabel("Goal reached")
        compose.onNodeWithContentDescription("Remove one from Water").assertIsEnabled().performClick()
        awaitStored { trackers().single().count == 1 }
    }

    // A status that added a line would move the button out from under a quick second tap.
    @Test
    fun theButtonsStayPutWhenTheThresholdIsCrossed() {
        runBlocking {
            repository.create("Water", Threshold(1, Direction.GOAL))
            repository.create("Cigarettes", Threshold(1, Direction.LIMIT))
        }
        start()
        awaitLabel("Add one to Cigarettes")

        fun top(name: String) = compose.onNodeWithContentDescription("Add one to $name").getBoundsInRoot().top
        val before = top("Water") to top("Cigarettes")
        runBlocking { trackers().forEach { tracker -> repeat(2) { repository.add(tracker.id) } } }
        await("+1 over")
        assertEquals(before, top("Water") to top("Cigarettes"))
    }

    @Test
    fun anInvalidThresholdBlocksSaving() {
        start()
        await("Create tracker")
        compose.onNodeWithText("Create tracker").performClick()
        compose.onNodeWithText("Title").performTextInput("Cigarettes")
        val field = compose.onNodeWithText("Daily threshold (optional)")
        field.performTextInput("0")
        for (bad in listOf("0", "-1", "10000", "abc")) {
            field.performTextReplacement(bad)
            compose.onNodeWithText("Save").assertIsNotEnabled()
        }
        field.performTextReplacement("9999")
        compose.onNodeWithText("Save").performScrollTo().assertIsEnabled()
        field.performTextReplacement("")
        compose.onNodeWithText("Save").assertIsEnabled()
        field.performTextReplacement("10")
        compose.onNodeWithText("Goal: reach it").performClick()
        compose.onNodeWithText("Save").performScrollTo().performClick()
        awaitStored { trackers().isNotEmpty() }
        assertEquals(Threshold(10, Direction.GOAL), trackers().single().threshold)
    }

    @Test
    fun aCountPastItsLimitSaysByHowMuch() {
        runBlocking {
            val id = repository.create("Cigarettes", Threshold(1, Direction.LIMIT))
            repeat(4) { repository.add(id) }
        }
        start()
        await("+3 over")
    }

    @Test
    fun switchingRangesChangesTheTotal() {
        runBlocking {
            val id = repository.create("Water", Threshold(8, Direction.GOAL))
            val today = now
            now = today.minusDays(3)
            repository.add(id)
            now = today
            repository.add(id)
            repository.add(id)
        }
        start()
        await("Water")
        compose.onNodeWithText("Water").performClick()
        await("Total 2")
        assertTrue(!exists(hasText("a day on average", substring = true)))
        compose.onNodeWithText("Week").performClick()
        await("Total 3")
        // Two taps today and one three days ago: the average starts at the first tap, four days back.
        await("0.8 a day on average")
        awaitLabel("Bar chart, Week. Total 3, highest bar 2. Dashed line: the daily threshold, 8.")
        compose.onNodeWithText("6 months").performClick()
        awaitLabel("Bar chart, 6 months. Total 3, highest bar 3.")
    }

    @Test
    fun aShownCountRestartsAfterMidnight() {
        runBlocking { repository.add(repository.create("Water", null)) }
        start()
        await("1")
        now = now.plusDays(1)
        repository.refreshDay()
        await("0")
    }

    @Test
    fun aNewTrackerIsAveragedOverOneDay() {
        runBlocking {
            val id = repository.create("Water", null)
            repeat(20) { repository.add(id) }
        }
        start()
        await("Water")
        compose.onNodeWithText("Water").performClick()
        compose.onNodeWithText("Week").performClick()
        await("20.0 a day on average")
    }

    @Test
    fun comingBackFromEditKeepsTheRange() {
        runBlocking { repository.create("Water", null) }
        start()
        await("Water")
        compose.onNodeWithText("Water").performClick()
        compose.onNodeWithText("Month").performClick()
        compose.onNodeWithText("Edit").performClick()
        await("Edit tracker")
        compose.onNodeWithText("Back").performClick()
        compose.onNodeWithText("Month").assertIsSelected()
    }

    @Test
    fun theDashboardKeepsItsScrollPosition() {
        runBlocking { (1..8).forEach { repository.create("Tracker $it", null) } }
        start()
        await("Tracker 1")
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(7)
        compose.onNodeWithText("Tracker 8").performClick()
        await("Back")
        compose.onNodeWithText("Back").performClick()
        await("Tracker 8")
        compose.onNodeWithText("Tracker 8").assertIsDisplayed()
    }

    @Test
    fun aFormOpenedAgainStartsEmpty() {
        start()
        await("Create tracker")
        compose.onNodeWithText("Create tracker").performClick()
        compose.onNodeWithText("Title").performTextInput("Water")
        compose.onNodeWithText("Back").performClick()
        await("Create tracker")
        compose.onNodeWithText("Create tracker").performClick()
        compose.onNodeWithText("Save").assertIsNotEnabled()
        assertTrue(!exists(hasText("Water")))
    }

    @Test
    fun levelColoursAreReadable() {
        val thresholds = listOf(null, Threshold(4, Direction.LIMIT), Threshold(4, Direction.GOAL))
        for (dark in listOf(false, true)) {
            for (threshold in thresholds) {
                for (count in 0..5) {
                    val colors = levelColors(count, threshold, dark)
                    val (low, high) = listOf(colors.container.luminance(), colors.content.luminance()).sorted()
                    val contrast = (high + 0.05f) / (low + 0.05f)
                    assertTrue("$count of $threshold, dark=$dark: $contrast", contrast >= 4.5f)
                }
            }
        }
    }
}
