package app.habittracker

import android.os.Looper
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import app.habittracker.data.HabitDb
import app.habittracker.data.HabitRepository
import app.habittracker.data.Look
import app.habittracker.data.Settings
import app.habittracker.domain.Direction
import app.habittracker.domain.Threshold
import app.habittracker.ui.HabitTrackerApp
import app.habittracker.ui.Tone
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

    private val app = RuntimeEnvironment.getApplication()

    // Shared preferences can outlive a test in one JVM.
    private val settings =
        app
            .getSharedPreferences("look", 0)
            .edit()
            .clear()
            .commit()
            .let { Settings(app) {} }

    private fun start() = compose.setContent { HabitTrackerApp(repository, settings, MainScope()) }

    private fun openHistory(title: String) {
        await(title)
        compose.onNodeWithText(title).performClick()
        awaitLabel("Show the history of $title")
        compose.onNodeWithContentDescription("Show the history of $title").performClick()
        await("Edit")
    }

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
        await("New tracker")
        compose.onNodeWithText("Create tracker").assertIsNotEnabled()
        compose.onNodeWithText("What do you want to count?").performTextInput("  Water  ")
        compose.onNodeWithText("Create tracker").performClick()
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
        await("of 1, +1 extra")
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
        await("of 1, +1 over")
        assertEquals(before, top("Water") to top("Cigarettes"))
    }

    @Test
    fun anInvalidThresholdBlocksSaving() {
        start()
        await("Create tracker")
        compose.onNodeWithText("Create tracker").performClick()
        compose.onNodeWithText("What do you want to count?").performTextInput("Cigarettes")
        val field = compose.onNodeWithText("Daily threshold (optional)")
        field.performTextInput("0")
        for (bad in listOf("0", "-1", "10000", "abc")) {
            field.performTextReplacement(bad)
            compose.onNodeWithText("Create tracker").assertIsNotEnabled()
        }
        field.performTextReplacement("9999")
        compose.onNodeWithText("Create tracker").performScrollTo().assertIsEnabled()
        field.performTextReplacement("")
        compose.onNodeWithText("Create tracker").assertIsEnabled()
        field.performTextReplacement("10")
        compose.onNodeWithText("Goal").performClick()
        compose.onNodeWithText("Create tracker").performScrollTo().performClick()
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
        await("of 1, +3 over")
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
        openHistory("Water")
        awaitLabel("Bar chart, Day. Total 2, highest bar 2.")
        assertTrue(!exists(hasText("a day on average", substring = true)))
        compose.onNodeWithText("Week").performClick()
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
        openHistory("Water")
        compose.onNodeWithText("Week").performClick()
        await("20.0 a day on average")
    }

    @Test
    fun comingBackFromEditKeepsTheRange() {
        runBlocking { repository.create("Water", null) }
        start()
        openHistory("Water")
        compose.onNodeWithText("Month").performClick()
        compose.onNodeWithText("Edit").performClick()
        await("Edit tracker")
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("Month").assertIsSelected()
    }

    @Test
    fun theDashboardKeepsItsScrollPosition() {
        runBlocking { (1..8).forEach { repository.create("Tracker $it", null) } }
        start()
        await("Tracker 1")
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(7)
        openHistory("Tracker 8")
        compose.onNodeWithContentDescription("Back").performClick()
        await("Tracker 8")
        // The card has the title too; only the row can be selected.
        compose.onNode(hasText("Tracker 8") and isSelectable()).assertIsDisplayed()
    }

    @Test
    fun aFormOpenedAgainStartsEmpty() {
        start()
        await("Create tracker")
        compose.onNodeWithText("Create tracker").performClick()
        compose.onNodeWithText("What do you want to count?").performTextInput("Water")
        compose.onNodeWithContentDescription("Back").performClick()
        await("Create tracker")
        compose.onNodeWithText("Create tracker").performClick()
        await("New tracker")
        compose.onNodeWithText("Create tracker").assertIsNotEnabled()
        assertTrue(!exists(hasText("Water")))
    }

    @Test
    fun theCardStartsClosedAndIsRememberedUntilItIsClosed() {
        runBlocking {
            repository.create("Water", null)
            repository.create("Tea", null)
        }
        start()
        await("Tea")
        assertTrue(!exists(hasContentDescription("Close the card")))
        compose.onNodeWithText("Tea").performClick()
        awaitLabel("Show the history of Tea")
        assertEquals(trackers().last().id, Settings(app) {}.look.value.selected)
        compose.onNodeWithText("Water").performClick()
        awaitLabel("Show the history of Water")
        compose.onNodeWithContentDescription("Close the card").performClick()
        assertTrue(!exists(hasContentDescription("Close the card")))
        assertEquals(null, Settings(app) {}.look.value.selected)
    }

    @Test
    fun aRememberedCardIsOpenAtTheStart() {
        settings.select(runBlocking { repository.create("Water", null) })
        start()
        awaitLabel("Show the history of Water")
    }

    @Test
    fun theCardOfADeletedTrackerIsGone() {
        val id = runBlocking { repository.create("Water", null).also { repository.create("Tea", null) } }
        settings.select(id)
        runBlocking { repository.delete(id) }
        start()
        await("Tea")
        assertTrue(!exists(hasContentDescription("Close the card")))
    }

    @Test
    fun deletingAsksFirst() {
        runBlocking { repository.create("Water", null) }
        start()
        openHistory("Water")
        compose.onNodeWithText("Edit").performClick()
        await("Delete tracker")
        compose.onNodeWithText("Delete tracker").performClick()
        await("Delete this tracker?")
        assertEquals(1, trackers().size)
        compose.onNodeWithText("Delete").performClick()
        await("Nothing to count yet")
        assertEquals(0, trackers().size)
    }

    private fun openColours() {
        runBlocking { repository.create("Coffee", null) }
        start()
        awaitLabel("Colours")
        compose.onNodeWithContentDescription("Colours").performClick()
        await("Mono")
    }

    @Test
    fun aPaletteIsUsedForBothUntilTheWidgetsGetTheirOwn() {
        openColours()
        compose
            .onNodeWithText("Mono")
            .performScrollTo()
            .performClick()
            .assertIsSelected()
        assertEquals("mono" to null, settings.look.value.run { app to widgets })
        compose.onNodeWithText("Use the same colours for widgets").performScrollTo().performClick()
        compose.onNodeWithText("Widgets").performScrollTo().performClick()
        compose
            .onNodeWithText("Signal")
            .performScrollTo()
            .performClick()
            .assertIsSelected()
        assertEquals("mono" to "signal", settings.look.value.run { app to widgets })
        compose.onNodeWithText("App").performScrollTo().performClick()
        compose.onNodeWithText("Mono").assertIsSelected()
        compose.onNodeWithText("Use the same colours for widgets").performScrollTo().performClick()
        assertEquals("mono" to null, settings.look.value.run { app to widgets })
    }

    @Test
    fun aPaletteOfOnesOwnIsMadeUsedAndEdited() {
        openColours()
        compose.onNodeWithText("Create a palette").performScrollTo().performClick()
        await("Your palette")
        compose.onNodeWithText("Name").performTextReplacement("Sunset")
        compose.onNodeWithContentDescription("Limits, Purple").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Goals, hue").performScrollTo().performSemanticsAction(
            SemanticsActions.SetProgress,
        ) { it(120f) }
        compose.onNodeWithText("Save and use").performScrollTo().performClick()
        await("Sunset")
        compose.onNodeWithText("Sunset").performScrollTo().assertIsSelected()
        val made =
            settings.look.value.custom
                .single()
        assertEquals(made.id, settings.look.value.app)
        assertEquals(Tone(0.17, 305.0), made.limit)
        assertEquals(120.0, made.goal.hue, 0.5)

        compose.onNodeWithContentDescription("Edit Sunset").performScrollTo().performClick()
        await("Your palette")
        compose.onNodeWithContentDescription("Limits, Purple").performScrollTo().assertIsSelected()
        compose.onNodeWithText("Name").performScrollTo().performTextReplacement(" ")
        compose.onNodeWithText("Save and use").performScrollTo().performClick()
        await("My palette")
        assertEquals(
            made.copy(name = "My palette"),
            settings.look.value.custom
                .single(),
        )
    }

    @Test
    fun backFromAPaletteSavesNothing() {
        openColours()
        compose.onNodeWithText("Create a palette").performScrollTo().performClick()
        await("Your palette")
        compose.onNodeWithContentDescription("Back").performClick()
        await("Mono")
        assertEquals(Look(), settings.look.value)
        compose.onNodeWithContentDescription("Back").performClick()
        await("Today")
    }
}
