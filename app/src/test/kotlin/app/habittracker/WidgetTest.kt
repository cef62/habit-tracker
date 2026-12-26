package app.habittracker

import android.app.Activity
import android.app.AlarmManager
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.action.actionParametersOf
import androidx.glance.appwidget.testing.unit.GlanceAppWidgetUnitTest
import androidx.glance.appwidget.testing.unit.hasRunCallbackClickAction
import androidx.glance.appwidget.testing.unit.hasStartActivityClickAction
import androidx.glance.appwidget.testing.unit.runGlanceAppWidgetUnitTest
import androidx.glance.testing.unit.hasContentDescription
import androidx.glance.testing.unit.hasText
import app.habittracker.data.TrackerToday
import app.habittracker.domain.Direction
import app.habittracker.domain.Threshold
import app.habittracker.widget.AddTapAction
import app.habittracker.widget.CounterWidgetReceiver
import app.habittracker.widget.MidnightReceiver
import app.habittracker.widget.NoAction
import app.habittracker.widget.RemoveTapAction
import app.habittracker.widget.WidgetConfigActivity
import app.habittracker.widget.WidgetContent
import app.habittracker.widget.configureIntent
import app.habittracker.widget.openIntent
import app.habittracker.widget.trackerIdParameter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
class WidgetTest {
    private val app = RuntimeEnvironment.getApplication() as HabitApp

    private suspend fun tap(id: Long) =
        AddTapAction().onAction(app, object : GlanceId {}, actionParametersOf(trackerIdParameter to id))

    @Test
    fun everyQuickTapAddsOne() =
        runBlocking {
            val id = app.repository.create("Water", null)
            tap(id)
            assertEquals(
                1,
                app.repository
                    .tracker(id)
                    .first()
                    ?.count,
            )
            (1..20).map { async(Dispatchers.Default) { tap(id) } }.awaitAll()
            assertEquals(
                21,
                app.repository
                    .tracker(id)
                    .first()
                    ?.count,
            )
        }

    @Test
    fun aDeletedTrackerAsksForAnother() {
        val tracker =
            runBlocking {
                val id = app.repository.create("Water", null)
                app.repository.delete(id)
                // A tap on the not yet updated widget.
                tap(id)
                app.repository.tracker(id).first()
            }
        val configure = Intent(app, WidgetConfigActivity::class.java)
        runGlanceAppWidgetUnitTest {
            setContext(app)
            provideComposable { WidgetContent(tracker, configure, Intent()) }
            onNode(hasText("Choose a tracker")).assertExists()
            onNode(hasStartActivityClickAction(configure)).assertExists()
        }
    }

    private fun config(appWidgetId: Int) =
        Intent(app, WidgetConfigActivity::class.java).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)

    @Test
    fun anUnknownWidgetIsRefused() {
        val activity = Robolectric.buildActivity(WidgetConfigActivity::class.java, config(7)).setup().get()
        assertTrue(activity.isFinishing)
        assertEquals(Activity.RESULT_CANCELED, shadowOf(activity).resultCode)
    }

    // Its own task, so finishing returns to the home screen and not to the app left open behind.
    @Test
    fun theChoiceIsNotPartOfTheAppsTask() {
        val info = app.packageManager.getActivityInfo(ComponentName(app, WidgetConfigActivity::class.java), 0)
        assertTrue(info.taskAffinity.isNullOrEmpty())
    }

    @Test
    fun theWidgetOpensTheChoiceInATaskOfItsOwn() {
        val flags = configureIntent(app, 7).flags
        val own = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        assertEquals(own, flags and own)
    }

    @Test
    fun leavingTheChoiceCancels() {
        val widgets = shadowOf(AppWidgetManager.getInstance(app))
        widgets.addBoundWidget(
            7,
            AppWidgetProviderInfo().apply { provider = ComponentName(app, CounterWidgetReceiver::class.java) },
        )
        val intent = config(7)
        val activity = Robolectric.buildActivity(WidgetConfigActivity::class.java, intent).setup().get()
        assertFalse(activity.isFinishing)
        activity.finish()
        assertEquals(Activity.RESULT_CANCELED, shadowOf(activity).resultCode)
    }

    private val tall = DpSize(160.dp, 150.dp)
    private val row = DpSize(220.dp, 68.dp)
    private val narrowRow = DpSize(110.dp, 50.dp)
    private val open = Intent(app, MainActivity::class.java).setData(Uri.parse("habittracker://tracker/1/1"))

    private fun widget(
        size: DpSize,
        tracker: TrackerToday,
        check: GlanceAppWidgetUnitTest.() -> Unit,
    ) = runGlanceAppWidgetUnitTest {
        setContext(app)
        setAppWidgetSize(size)
        provideComposable { WidgetContent(tracker, Intent(), open) }
        check()
    }

    private val id = actionParametersOf(trackerIdParameter to 1L)

    @Test
    fun aCountPastItsLimitSaysByHowMuch() =
        widget(tall, TrackerToday(1, "Cigarettes", Threshold(4, Direction.LIMIT), 7)) {
            onNode(hasText("of 4  +3 over")).assertExists()
            onNode(hasContentDescription("Add one to Cigarettes 7 of 4 +3 over")).assertExists()
        }

    @Test
    fun aReachedGoalIsTicked() =
        widget(row, TrackerToday(1, "Water", Threshold(2, Direction.GOAL), 2)) {
            onNode(hasText("of 2 ✓")).assertExists()
            onNode(hasContentDescription("Add one to Water 2 of 2 Goal reached")).assertExists()
        }

    @Test
    fun bothLayoutsAddRemoveAndOpen() {
        for (size in listOf(tall, row)) {
            widget(size, TrackerToday(1, "Water", null, 3)) {
                onNode(hasContentDescription("Add one to Water 3"))
                    .assert(hasRunCallbackClickAction<AddTapAction>(id))
                onNode(hasContentDescription("Remove one from Water"))
                    .assert(hasRunCallbackClickAction<RemoveTapAction>(id))
                onNode(hasContentDescription("Open Water")).assert(hasStartActivityClickAction(open))
            }
        }
    }

    @Test
    fun atZeroTheMinusDoesNothing() {
        for (size in listOf(tall, row, narrowRow)) {
            widget(size, TrackerToday(1, "Water", null, 0)) {
                onNode(hasContentDescription("Nothing to remove from Water"))
                    .assert(hasRunCallbackClickAction<NoAction>())
            }
        }
    }

    @Test
    fun withoutRoomForThreeZonesOnlyOpenIsDropped() =
        widget(narrowRow, TrackerToday(1, "Water", Threshold(4, Direction.LIMIT), 7)) {
            onNode(hasContentDescription("Add one to Water 7 of 4 +3 over")).assertExists()
            onNode(hasContentDescription("Remove one from Water")).assertExists()
            onNode(hasContentDescription("Open Water")).assertDoesNotExist()
            onNode(hasText("+3 over")).assertDoesNotExist()
        }

    @Test
    fun twoWidgetsOpenTheirOwnTracker() {
        assertFalse(openIntent(app, 1, 1).filterEquals(openIntent(app, 2, 2)))
        assertFalse(openIntent(app, 1, 1).filterEquals(openIntent(app, 1, 2)))
    }

    @Test
    fun theAlarmIsSetForTheNextLocalMidnight() {
        val alarms = shadowOf(app.getSystemService(AlarmManager::class.java))
        // The nights before and after the clocks change in Rome, and a midnight that does not exist in Santiago.
        val expected =
            mapOf(
                "2026-03-28T23:59:00+01:00[Europe/Rome]" to "2026-03-29T00:00:00+01:00[Europe/Rome]",
                "2026-03-29T00:00:00+01:00[Europe/Rome]" to "2026-03-30T00:00:00+02:00[Europe/Rome]",
                "2026-10-25T00:30:00+02:00[Europe/Rome]" to "2026-10-26T00:00:00+01:00[Europe/Rome]",
                "2026-09-05T12:00:00-04:00[America/Santiago]" to "2026-09-06T01:00:00-03:00[America/Santiago]",
            )
        expected.forEach { (now, midnight) ->
            MidnightReceiver.schedule(app, ZonedDateTime.parse(now))
            assertEquals(
                now,
                ZonedDateTime.parse(midnight).toInstant().toEpochMilli(),
                alarms.peekNextScheduledAlarm()?.triggerAtMs,
            )
        }
    }
}
