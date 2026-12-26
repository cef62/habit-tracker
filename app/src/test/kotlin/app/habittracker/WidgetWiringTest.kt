package app.habittracker

import android.app.Activity
import android.app.AlarmManager
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Intent
import android.os.Looper
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.habittracker.domain.nextMidnight
import app.habittracker.ui.DEFAULT_PALETTE
import app.habittracker.ui.PRESETS
import app.habittracker.ui.Palette
import app.habittracker.ui.shades
import app.habittracker.widget.CounterWidgetReceiver
import app.habittracker.widget.CounterWidgets
import app.habittracker.widget.SmallCounterWidgetReceiver
import app.habittracker.widget.WidgetConfigActivity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.util.ReflectionHelpers
import java.time.Duration
import java.time.ZonedDateTime

/** The whole path of a placed widget, through the real receivers, activity and repository. */
@RunWith(RobolectricTestRunner::class)
class WidgetWiringTest {
    @get:Rule val compose = createEmptyComposeRule()

    private val app = RuntimeEnvironment.getApplication() as HabitApp
    private val widgets = shadowOf(AppWidgetManager.getInstance(app))
    private var now = ZonedDateTime.parse("2026-12-26T12:00:00+01:00[Europe/Rome]")

    @Before
    fun setUp() {
        app.clock = { now }
        // The chosen palette is saved in preferences, which can outlive a test.
        app
            .getSharedPreferences("look", 0)
            .edit()
            .clear()
            .commit()
    }

    // Shared preferences can outlive a test in one JVM, so an id is never used twice.
    private companion object {
        var nextId = 1
    }

    // Bound as a launcher does it, then announced to the receiver.
    private fun place(receiver: Class<out android.appwidget.AppWidgetProvider>): Int {
        val id = nextId++
        val oneRow = receiver == SmallCounterWidgetReceiver::class.java
        widgets.addBoundWidget(
            id,
            // Sizes in dp and px alike: the test screen is mdpi.
            AppWidgetProviderInfo().apply {
                provider = ComponentName(app, receiver)
                minWidth = 220
                minHeight = if (oneRow) 68 else 180
            },
        )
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

    private fun texts(view: View?) = allViews(view).filterIsInstance<TextView>().map { it.text.toString() }

    private fun texts(appWidgetId: Int) = texts(widgets.getViewFor(appWidgetId))

    // The work is on other threads and posts back to the main looper.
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

    private fun zone(
        root: View?,
        spoken: String,
    ) = allViews(root).firstOrNull { it.contentDescription?.startsWith(spoken) == true }

    private fun waitForZone(
        appWidgetId: Int,
        spoken: String,
    ) = waitFor({ "No zone $spoken" }) { zone(widgets.getViewFor(appWidgetId), spoken) != null }

    // As a finger would: the click lands on the zone or on what holds it.
    private fun click(view: View) =
        generateSequence(view) { it.parent as? View }.first { it.hasOnClickListeners() }.performClick()

    // Clicks the zone a screen reader would call [spoken].
    private fun tap(
        appWidgetId: Int,
        spoken: String = "Add one to",
    ) {
        waitForZone(appWidgetId, spoken)
        click(zone(widgets.getViewFor(appWidgetId), spoken)!!)
    }

    // Fires the alarm that was set, as the system does, so it has to reach its receiver and set the next one.
    private fun midnight() {
        val alarm = checkNotNull(shadowOf(app.getSystemService(AlarmManager::class.java)).nextScheduledAlarm)
        now = now.plusDays(1)
        checkNotNull(alarm.operation).send()
        val next = nextMidnight(now).toInstant().toEpochMilli()
        waitFor({ "No alarm for the next midnight, but ${alarmAt()}" }) { alarmAt() == next }
    }

    private fun alarmAt() =
        shadowOf(app.getSystemService(AlarmManager::class.java)).peekNextScheduledAlarm()?.triggerAtMs

    @Test
    fun aPlacedWidgetIsChosenTappedAndRestartedAtMidnight() = wholePath(CounterWidgetReceiver::class.java)

    @Test
    fun theOneRowWidgetGoesTheSamePath() = wholePath(SmallCounterWidgetReceiver::class.java)

    @Test
    fun minusAndOpenWorkOnAPlacedWidget() {
        val water = runBlocking { app.repository.create("Water", null) }
        val widget = place(SmallCounterWidgetReceiver::class.java)
        waitForText(widget, "Choose a tracker")
        choose(widget, "Water")
        waitForText(widget, "0")

        // Nothing is added, removed or opened by a disabled minus.
        tap(widget, "Nothing to remove")
        repeat(10) { idle() }
        assertEquals(
            0,
            runBlocking {
                app.repository
                    .tracker(water)
                    .first()
                    ?.count
            },
        )
        assertNull(shadowOf(app).nextStartedActivity)

        tap(widget)
        waitForText(widget, "1")
        tap(widget, "Remove one from")
        waitForText(widget, "0")

        // The open zone needs a wider widget than the test host shows.
        click(zone(frame(widget), "Open Water")!!)
        waitFor { shadowOf(app).peekNextStartedActivity() != null }
        val started = shadowOf(app).nextStartedActivity
        assertEquals(MainActivity::class.java.name, started.component?.className)
        assertEquals(water, started.getLongExtra(MainActivity.EXTRA_TRACKER_ID, 0))
    }

    // The alarm never came and the process is still alive, so only opening the app can tell the widget.
    @Test
    fun openingTheAppRefreshesTheWidgets() {
        runBlocking { app.repository.create("Water", null) }
        val widget = place(CounterWidgetReceiver::class.java)
        waitForText(widget, "Choose a tracker")
        choose(widget, "Water")
        waitForText(widget, "0")
        tap(widget)
        waitForText(widget, "1")
        now = now.plusDays(1)
        Robolectric.buildActivity(MainActivity::class.java).setup()
        waitForText(widget, "0")
    }

    @Test
    fun theWidgetFollowsTheChosenWidgetPalette() {
        runBlocking { app.repository.create("Water", null) }
        val widget = place(CounterWidgetReceiver::class.java)
        waitForText(widget, "Choose a tracker")
        choose(widget, "Water")
        waitForText(widget, "0")

        fun drawn() =
            widgets.getViewFor(widget).findViewById<ImageView>(R.id.shape).colorFilter?.let {
                ReflectionHelpers.callInstanceMethod<Int>(it, "getColor")
            }

        fun base(palette: Palette) =
            palette
                .shades(false)
                .plain.base
                .toArgb()
        val mono = PRESETS.first { it.id == "mono" }
        assertEquals(base(DEFAULT_PALETTE), drawn())
        app.settings.useForWidgets(mono.id)
        waitFor({ "Still ${drawn()}" }) { drawn() == base(mono) }
    }

    private fun wholePath(receiver: Class<out android.appwidget.AppWidgetProvider>) {
        runBlocking { app.repository.create("Water", null) }
        val widget = place(receiver)
        waitForText(widget, "Choose a tracker")
        choose(widget, "Water")
        // The test host shows the smallest layout, which has no visible title: the add zone says it.
        waitForZone(widget, "Add one to Water 0")

        tap(widget)
        waitForText(widget, "1")

        midnight()
        waitForText(widget, "0")

        tap(widget)
        waitForText(widget, "1")
        midnight()
        waitForText(widget, "0")

        // Opening the app repairs a widget whose alarm never came.
        tap(widget)
        waitForText(widget, "1")
        now = now.plusDays(1)
        app.onCreate()
        waitForText(widget, "0")

        // What is sent shows the tracker, not the invitation to choose one.
        assertTrue(texts(frame(widget)).toString(), "Water" in texts(frame(widget)))
    }

    // What a widget of 220 by 68 dp is sent.
    private fun frame(appWidgetId: Int): View {
        val hosted = HostedWidget(app, 220f, 68f)
        hosted.update(runBlocking { CounterWidgets.views(app, appWidgetId) })
        return hosted.view
    }
}
