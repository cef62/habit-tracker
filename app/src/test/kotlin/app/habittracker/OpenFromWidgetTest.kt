package app.habittracker

import android.content.ComponentName
import android.content.Intent
import android.content.pm.ActivityInfo
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.habittracker.widget.openIntent
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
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
        compose.onNodeWithContentDescription("Back").performClick()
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
        compose.onNodeWithContentDescription("Back").performClick()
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

    @Test
    fun aTrackerLeftForAnotherOneStartsFreshNextTime() {
        val water = create("Water")
        val tea = create("Tea")
        val activity = start(openIntent(app, water, 1))
        awaitHistoryOf("Water")
        compose.onNodeWithText("Month").performClick().assertIsSelected()
        activity.newIntent(openIntent(app, tea, 2))
        awaitHistoryOf("Tea")
        compose.onNodeWithContentDescription("Back").performClick()
        await("Today")
        // The list loads after the title.
        await("Water")
        compose.onNodeWithText("Water").performClick()
        compose.onNodeWithContentDescription("Show the history of Water").performClick()
        awaitHistoryOf("Water")
        compose.onNodeWithText("Day").assertIsSelected()
    }

    // A launch from recents carries the old intent again.
    @Test
    fun aLaunchFromRecentsDoesNotReopenTheTracker() {
        val intent = openIntent(app, create("Water"), 1).addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY)
        start(intent)
        repeat(10) { compose.waitForIdle() }
        await("Today")
    }

    @Test
    fun theSameTrackerCanBeOpenedTwiceInARow() {
        val water = create("Water")
        val activity = start(openIntent(app, water, 1))
        awaitHistoryOf("Water")
        compose.onNodeWithContentDescription("Back").performClick()
        await("Today")
        activity.newIntent(openIntent(app, water, 1))
        awaitHistoryOf("Water")
    }

    // Otherwise the app icon stacks a second copy on the one a widget opened.
    @Test
    fun theAppHasOneMainScreen() {
        val info = app.packageManager.getActivityInfo(ComponentName(app, MainActivity::class.java), 0)
        assertEquals(ActivityInfo.LAUNCH_SINGLE_TOP, info.launchMode)
    }
}
