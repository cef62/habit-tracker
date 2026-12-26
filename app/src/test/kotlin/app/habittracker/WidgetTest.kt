package app.habittracker

import android.app.Activity
import android.app.AlarmManager
import android.appwidget.AppWidgetManager
import android.content.Intent
import androidx.glance.GlanceId
import androidx.glance.action.actionParametersOf
import androidx.glance.appwidget.testing.unit.hasStartActivityClickAction
import androidx.glance.appwidget.testing.unit.runGlanceAppWidgetUnitTest
import androidx.glance.testing.unit.hasText
import app.habittracker.widget.AddTapAction
import app.habittracker.widget.MidnightReceiver
import app.habittracker.widget.WidgetConfigActivity
import app.habittracker.widget.WidgetContent
import app.habittracker.widget.trackerIdParameter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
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
            provideComposable { WidgetContent(tracker, configure) }
            onNode(hasText("Choose a tracker")).assertExists()
            onNode(hasStartActivityClickAction(configure)).assertExists()
        }
    }

    @Test
    fun leavingTheChoiceCancels() {
        val intent =
            Intent(app, WidgetConfigActivity::class.java).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 7)
        val activity = Robolectric.buildActivity(WidgetConfigActivity::class.java, intent).setup().get()
        activity.finish()
        assertEquals(Activity.RESULT_CANCELED, shadowOf(activity).resultCode)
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
