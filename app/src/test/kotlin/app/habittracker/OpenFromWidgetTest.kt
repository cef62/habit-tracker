package app.habittracker

import android.content.Intent
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.habittracker.widget.openIntent
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** The widget's open zone, seen from the app. */
@RunWith(RobolectricTestRunner::class)
class OpenFromWidgetTest {
    @get:Rule val compose = createEmptyComposeRule()

    private val app = RuntimeEnvironment.getApplication() as HabitApp

    private fun create(title: String) = runBlocking { app.repository.create(title, null) }

    private fun start(intent: Intent) = Robolectric.buildActivity(MainActivity::class.java, intent).setup()

    private fun await(text: String) =
        compose.waitUntil(5_000) { compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }

    // "Edit" is only on a history screen, "Today" only on the dashboard.
    private fun awaitHistoryOf(title: String) {
        await("Edit")
        await(title)
    }

    @Test
    fun aColdStartOpensTheTrackerAndBackGoesToTheDashboard() {
        start(openIntent(app, create("Water"), 1))
        awaitHistoryOf("Water")
        compose.onNodeWithText("Back").performClick()
        await("Today")
    }

    @Test
    fun anOpenAppMovesToTheOtherTracker() {
        val water = create("Water")
        val tea = create("Tea")
        val activity = start(openIntent(app, water, 1))
        awaitHistoryOf("Water")
        activity.newIntent(openIntent(app, tea, 2))
        awaitHistoryOf("Tea")
    }

    @Test
    fun aRotationDoesNotReopenTheTracker() {
        val activity = start(openIntent(app, create("Water"), 1))
        awaitHistoryOf("Water")
        compose.onNodeWithText("Back").performClick()
        await("Today")
        activity.recreate()
        repeat(10) { compose.waitForIdle() }
        await("Today")
    }

    @Test
    fun aDeletedTrackerLandsOnTheDashboard() {
        val water = create("Water")
        val tea = create("Tea")
        val activity = start(openIntent(app, water, 1))
        awaitHistoryOf("Water")
        runBlocking { app.repository.delete(tea) }
        activity.newIntent(openIntent(app, tea, 2))
        await("Today")
    }
}
