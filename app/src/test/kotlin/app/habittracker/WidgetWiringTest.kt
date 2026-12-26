package app.habittracker

import android.app.Activity
import android.app.AlarmManager
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Intent
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.runComposition
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import app.habittracker.domain.nextMidnight
import app.habittracker.widget.CounterWidget
import app.habittracker.widget.CounterWidgetReceiver
import app.habittracker.widget.MidnightReceiver
import app.habittracker.widget.WidgetConfigActivity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import java.time.Duration
import java.time.ZonedDateTime

/** The whole path of a placed widget, through the real receivers, activity, sessions and repository. */
@RunWith(RobolectricTestRunner::class)
class WidgetWiringTest {
    @get:Rule val compose = createEmptyComposeRule()

    private val app = RuntimeEnvironment.getApplication() as HabitApp
    private val widgets = shadowOf(AppWidgetManager.getInstance(app))
    private var now = ZonedDateTime.parse("2026-12-26T12:00:00+01:00[Europe/Rome]")

    @Before
    fun setUp() {
        WorkManagerTestInitHelper.initializeTestWorkManager(app)
        app.clock = { now }
    }

    private var nextId = 1

    // Bound as a launcher does it, then announced to the receiver.
    private fun place(receiver: Class<out android.appwidget.AppWidgetProvider>): Int {
        val id = nextId++
        widgets.addBoundWidget(id, AppWidgetProviderInfo().apply { provider = ComponentName(app, receiver) })
        app.sendBroadcast(
            Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                .setComponent(ComponentName(app, receiver))
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, intArrayOf(id)),
        )
        return id
    }

    private fun choose(
        appWidgetId: Int,
        title: String,
    ) {
        val intent =
            Intent(app, WidgetConfigActivity::class.java).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        val activity = Robolectric.buildActivity(WidgetConfigActivity::class.java, intent).setup().get()
        waitFor {
            compose
                .onAllNodes(
                    androidx.compose.ui.test
                        .hasText(title),
                ).fetchSemanticsNodes()
                .isNotEmpty()
        }
        compose.onNodeWithText(title).performClick()
        waitFor { activity.isFinishing }
        assertEquals(Activity.RESULT_OK, shadowOf(activity).resultCode)
    }

    private fun views(view: View?): List<View> {
        if (view == null) return emptyList()
        val children = (view as? ViewGroup)?.let { group -> (0 until group.childCount).map { group.getChildAt(it) } }
        return listOf(view) + children.orEmpty().flatMap { views(it) }
    }

    private fun texts(view: View?) = views(view).filterIsInstance<TextView>().map { it.text.toString() }

    private fun texts(appWidgetId: Int) = texts(widgets.getViewFor(appWidgetId))

    // Glance works on its own threads, and posts to the main looper with delays that only run when time passes.
    private fun idle() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))

    private fun waitFor(
        what: () -> String = { "" },
        condition: () -> Boolean,
    ) {
        val end = System.currentTimeMillis() + 10_000
        while (!condition()) {
            check(System.currentTimeMillis() < end) { "Timed out. ${what()}" }
            idle()
            Thread.sleep(20)
        }
    }

    private fun waitForText(
        appWidgetId: Int,
        vararg expected: String,
    ) = waitFor({ "Wanted ${expected.toList()}, widget shows ${texts(appWidgetId)}" }) {
        texts(appWidgetId).containsAll(expected.toList())
    }

    private fun tap(appWidgetId: Int) {
        waitFor { views(widgets.getViewFor(appWidgetId)).any { it.hasOnClickListeners() } }
        views(widgets.getViewFor(appWidgetId)).first { it.hasOnClickListeners() }.performClick()
    }

    // Ends the Glance sessions, which would otherwise follow the database on their own.
    private fun endSessions() {
        WorkManager
            .getInstance(app)
            .cancelAllWork()
            .result
            .get()
        idle()
    }

    private fun midnight() {
        now = now.plusDays(1)
        MidnightReceiver().onReceive(app, Intent())
    }

    private fun alarmAt() =
        shadowOf(app.getSystemService(AlarmManager::class.java)).peekNextScheduledAlarm()?.triggerAtMs

    @Test
    fun aPlacedWidgetIsChosenTappedAndRestartedAtMidnight() {
        runBlocking { app.repository.create("Water", null) }
        val widget = place(CounterWidgetReceiver::class.java)
        waitForText(widget, "Choose a tracker")
        choose(widget, "Water")
        waitForText(widget, "Water", "0")

        endSessions()
        tap(widget)
        waitForText(widget, "1")

        // With the session alive, only the refreshed day changes what it shows.
        midnight()
        waitForText(widget, "0")
        assertEquals(nextMidnight(now).toInstant().toEpochMilli(), alarmAt())

        tap(widget)
        waitForText(widget, "1")
        // With the session gone, only the receiver's update does.
        endSessions()
        midnight()
        waitForText(widget, "0")

        // Opening the app repairs a widget whose alarm never came.
        tap(widget)
        waitForText(widget, "1")
        endSessions()
        now = now.plusDays(1)
        app.onCreate()
        waitForText(widget, "0")

        // The very first frame already shows the tracker, not the invitation to choose one.
        assertTrue(firstFrame(widget).toString(), "Water" in firstFrame(widget))
    }

    @OptIn(androidx.glance.ExperimentalGlanceApi::class)
    private fun firstFrame(appWidgetId: Int): List<String> {
        val id = GlanceAppWidgetManager(app).getGlanceIdBy(appWidgetId)
        val frame =
            runBlocking {
                val state = getAppWidgetState(app, PreferencesGlanceStateDefinition, id)
                CounterWidget().runComposition(app, id, state = state).first()
            }
        return texts(frame.apply(app, FrameLayout(app)))
    }
}
