package app.habittracker

import android.app.Activity
import android.app.AlarmManager
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.compose.ui.graphics.toArgb
import app.habittracker.data.TrackerToday
import app.habittracker.domain.Direction
import app.habittracker.domain.Threshold
import app.habittracker.ui.DEFAULT_PALETTE
import app.habittracker.ui.shades
import app.habittracker.widget.CounterWidgetReceiver
import app.habittracker.widget.CounterWidgets
import app.habittracker.widget.MidnightReceiver
import app.habittracker.widget.TapReceiver
import app.habittracker.widget.WidgetConfigActivity
import app.habittracker.widget.configureIntent
import app.habittracker.widget.openIntent
import app.habittracker.widget.sizedViews
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers
import java.time.Duration
import java.time.ZonedDateTime
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
class WidgetTest {
    private val app = RuntimeEnvironment.getApplication() as HabitApp

    // The chosen palette is saved in preferences, which can outlive a test.
    @Before
    fun defaultLook() {
        app
            .getSharedPreferences("look", 0)
            .edit()
            .clear()
            .commit()
    }

    private fun idle() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(20))

    private fun waitFor(condition: () -> Boolean) {
        val end = System.currentTimeMillis() + 10_000
        while (!condition()) {
            check(System.currentTimeMillis() < end) { "Timed out" }
            idle()
            Thread.sleep(10)
        }
    }

    private fun count(id: Long) =
        runBlocking {
            app.repository
                .tracker(id)
                .first()
                ?.count
        }

    private fun create(title: String) = runBlocking { app.repository.create(title, null) }

    private fun tap(
        action: String,
        id: Long,
    ) = TapReceiver.intent(app, action, id, 1).send()

    private fun bind(appWidgetId: Int) =
        shadowOf(AppWidgetManager.getInstance(app)).addBoundWidget(
            appWidgetId,
            AppWidgetProviderInfo().apply { provider = ComponentName(app, CounterWidgetReceiver::class.java) },
        )

    @Test
    fun everyQuickTapAddsOne() {
        val id = create("Water")
        repeat(20) { tap(TapReceiver.ADD, id) }
        waitFor { count(id) == 20 }
        tap(TapReceiver.REMOVE, id)
        waitFor { count(id) == 19 }
    }

    // Refreshes that run at once never leave an older count on screen.
    @Test
    fun manyRefreshesAtOnceEndOnTheLatestCount() {
        val id = create("Water")
        bind(41)
        val manager = shadowOf(AppWidgetManager.getInstance(app))
        CounterWidgets.choose(app, 41, id)
        repeat(20) { tap(TapReceiver.ADD, id) }
        waitFor { count(id) == 20 }
        waitFor { "20" in texts(manager.getViewFor(41)) }
        repeat(20) {
            idle()
            Thread.sleep(10)
        }
        assertTrue("20" in texts(manager.getViewFor(41)))
    }

    // Without this a slow refresh could draw the count it read before a later one.
    @Test
    fun aRefreshWaitsForTheOneBeforeIt() {
        bind(43)
        CounterWidgets.choose(app, 43, create("Water"))
        repeat(10) { idle() }
        val reads = AtomicInteger()
        val gate = CountDownLatch(1)
        // Each read of the tracker asks the clock, so the first one can be held open here.
        app.clock = {
            if (reads.incrementAndGet() == 1) gate.await(10, TimeUnit.SECONDS)
            ZonedDateTime.now()
        }
        val first = app.scope.launch { CounterWidgets.updateAll(app) }
        waitFor { reads.get() == 1 }
        val second = app.scope.launch { CounterWidgets.updateAll(app) }
        repeat(30) {
            idle()
            Thread.sleep(10)
        }
        val whileHeld = reads.get()
        gate.countDown()
        waitFor { first.isCompleted && second.isCompleted }
        assertEquals(1, whileHeld)
        // At least: on a slow machine the refresh of the app's start can still be waiting its turn too.
        assertTrue(reads.get() >= 2)
    }

    @Test
    fun theWidgetHasItsDayAndNightColours() = assertColours()

    @Test
    @Config(sdk = [30])
    fun anOlderPhoneHasThemToo() = assertColours()

    private fun assertColours() {
        for (night in listOf(false, true)) {
            RuntimeEnvironment.setQualifiers(if (night) "+night" else "+notnight")
            val widget = hosted(180f, 180f, TrackerToday(1, "Water", Threshold(4, Direction.LIMIT), 7))
            val expected = DEFAULT_PALETTE.shades(night).of(7, Threshold(4, Direction.LIMIT))
            val count = widget.view.findViewById<TextView>(R.id.count)
            val shape = widget.view.findViewById<ImageView>(R.id.shape)
            assertEquals("night $night", expected.on.toArgb(), count.currentTextColor)
            assertEquals("night $night", expected.base.toArgb(), tint(shape))
            for (id in listOf(R.id.minus, R.id.plus)) {
                assertEquals("night $night", expected.on.toArgb(), tint(widget.view.findViewById(id)))
            }
        }
    }

    private fun tint(view: ImageView) = ReflectionHelpers.callInstanceMethod<Int>(view.colorFilter, "getColor")

    @Test
    fun theFillRisesWithTheCountUpToTheThreshold() {
        val limit = Threshold(4, Direction.LIMIT)
        // Far, reached, past, and nothing to measure against.
        val cases =
            listOf(
                Triple(1, limit, 2500),
                Triple(4, limit, 10_000),
                Triple(9, limit, 10_000),
                Triple(3, null, 0),
            )
        for ((count, threshold, level) in cases) {
            val widget = hosted(180f, 180f, TrackerToday(1, "Water", threshold, count))
            val fill = widget.view.findViewById<ImageView>(R.id.fill)
            val case = "$count of ${threshold?.value}"
            assertEquals(case, level, fill.drawable.level)
            assertEquals(
                case,
                DEFAULT_PALETTE
                    .shades(false)
                    .of(count, threshold)
                    .fill
                    .toArgb(),
                tint(fill),
            )
        }
    }

    @Test
    fun atZeroTheMinusIsDimmed() {
        fun alpha(count: Int) =
            hosted(180f, 180f, TrackerToday(1, "Water", null, count))
                .view
                .findViewById<ImageView>(R.id.minus)
                .imageAlpha
        assertTrue(alpha(0) < 128)
        assertEquals(255, alpha(1))
    }

    // A restore gives new ids, which can be the old ids of other widgets.
    @Test
    fun aRestoredWidgetKeepsItsTracker() {
        CounterWidgets.choose(app, 5, 50)
        CounterWidgets.choose(app, 6, 60)
        CounterWidgetReceiver().onReceive(
            app,
            Intent(AppWidgetManager.ACTION_APPWIDGET_RESTORED)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_OLD_IDS, intArrayOf(5, 6))
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, intArrayOf(6, 7)),
        )
        val prefs = app.getSharedPreferences("widgets", 0)
        assertEquals(mapOf("6" to 50L, "7" to 60L), prefs.all.filterKeys { it in setOf("5", "6", "7") })
    }

    @Test
    fun anOutsideAppCannotTap() {
        assertFalse(app.packageManager.getReceiverInfo(ComponentName(app, TapReceiver::class.java), 0).exported)
    }

    @Test
    fun twoWidgetsAndActionsHaveTheirOwnTaps() {
        fun intent(
            action: String,
            widget: Int,
        ) = shadowOf(TapReceiver.intent(app, action, 1, widget)).savedIntent
        assertFalse(intent(TapReceiver.ADD, 1).filterEquals(intent(TapReceiver.ADD, 2)))
        assertFalse(intent(TapReceiver.ADD, 1).filterEquals(intent(TapReceiver.REMOVE, 1)))
    }

    private fun texts(view: View?) = allViews(view).filterIsInstance<TextView>().map { it.text.toString() }

    // View.isShown needs a window, which a hosted view in a test does not have.
    private fun View.shownIn(root: View): Boolean =
        visibility == View.VISIBLE && (this === root || (parent as View).shownIn(root))

    private fun zone(
        root: View,
        spoken: String,
    ) = allViews(root).firstOrNull { it.contentDescription?.toString() == spoken && it.shownIn(root) }

    private fun hosted(
        width: Float,
        height: Float,
        tracker: TrackerToday?,
    ) = HostedWidget(app, width, height).apply { update(sizedViews(app, 1, tracker)) }

    // One size for each layout with an open zone: tall, wide, narrow and low.
    private val sizes = listOf(160f to 150f, 220f to 105f, 150f to 105f, 220f to 68f)

    // A redraw lands while the next press is down: the views must stay, or the press is lost.
    @Test
    fun anUpdateDuringAPressDoesNotLoseTheTap() {
        for ((width, height) in sizes + (110f to 50f)) {
            val id = create("Water")
            val tracker = TrackerToday(id, "Water", Threshold(4, Direction.LIMIT), 3)
            val widget = hosted(width, height, tracker)
            for ((spoken, expected) in listOf("Add one to Water 3 of 4 1 left" to 1, "Remove one from Water" to 0)) {
                val zone = checkNotNull(zone(widget.view, spoken)) { "$spoken at $width x $height" }
                var x = zone.width / 2f
                var y = zone.height / 2f
                generateSequence<View>(zone) { it.parent as? View }.takeWhile { it !== widget.view }.forEach {
                    x += it.left
                    y += it.top
                }
                val down = SystemClock.uptimeMillis()

                fun touch(action: Int) =
                    widget.view.dispatchTouchEvent(
                        MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, x, y, 0),
                    )
                val before = allViews(widget.view)
                touch(MotionEvent.ACTION_DOWN)
                idle()
                widget.update(sizedViews(app, 1, tracker))
                val after = allViews(widget.view)
                assertEquals(before.size, after.size)
                before.zip(after).forEach { (old, new) -> assertSame(old, new) }
                touch(MotionEvent.ACTION_UP)
                waitFor { count(id) == expected }
            }
        }
    }

    @Test
    fun aDeletedTrackerAsksForAnother() {
        val id = create("Water")
        CounterWidgets.choose(app, 1, id)
        runBlocking { app.repository.delete(id) }
        // A tap on the not yet updated widget.
        tap(TapReceiver.ADD, id)
        repeat(10) { idle() }
        val widget = HostedWidget(app, 180f, 180f)
        widget.update(runBlocking { CounterWidgets.views(app, 1) })
        zone(widget.view, "Choose a tracker")!!.performClick()
        waitFor { shadowOf(app).peekNextStartedActivity() != null }
        assertEquals(WidgetConfigActivity::class.java.name, shadowOf(app).nextStartedActivity.component?.className)
    }

    @Test
    fun aRemovedWidgetForgetsItsTracker() {
        CounterWidgets.choose(app, 5, 1)
        CounterWidgetReceiver().onDeleted(app, intArrayOf(5))
        assertFalse(app.getSharedPreferences("widgets", 0).contains("5"))
    }

    // Before Android 12 there is one frame per orientation, chosen from the launcher's options.
    @Test
    @Config(sdk = [30])
    fun anOlderPhoneDrawsEachOrientationItsOwnSize() {
        bind(42)
        CounterWidgets.choose(app, 42, create("Water"))
        // Narrow and tall in portrait, wide and low in landscape.
        val options = Bundle()
        options.putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 180)
        options.putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 200)
        options.putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 300)
        options.putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 60)
        AppWidgetManager.getInstance(app).updateAppWidgetOptions(42, options)

        // Of these two sizes only the tall layout shows the threshold itself.
        fun isTall(orientation: String): Boolean {
            RuntimeEnvironment.setQualifiers(orientation)
            val widget = HostedWidget(app, 180f, 200f)
            widget.update(runBlocking { CounterWidgets.views(app, 42) })
            return widget.view.findViewById<View>(R.id.of) != null
        }
        assertTrue(isTall("+port"))
        assertFalse(isTall("+land"))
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

    @Test
    fun aCountPastItsLimitSaysByHowMuch() {
        val widget = hosted(180f, 180f, TrackerToday(1, "Cigarettes", Threshold(4, Direction.LIMIT), 7))
        assertTrue(texts(widget.view).containsAll(listOf("of 4", "+3 over")))
        assertNotNull(zone(widget.view, "Add one to Cigarettes 7 of 4 +3 over"))
    }

    @Test
    fun aReachedGoalIsTicked() {
        val widget = hosted(180f, 180f, TrackerToday(1, "Water", Threshold(2, Direction.GOAL), 2))
        assertTrue("✓ Reached" in texts(widget.view))
        assertNotNull(zone(widget.view, "Add one to Water 2 of 2 Reached"))
    }

    @Test
    fun everyLayoutAddsRemovesAndOpens() {
        val id = create("Water")
        for ((width, height) in sizes) {
            val widget = hosted(width, height, TrackerToday(id, "Water", null, 3))
            val start = count(id)!!
            zone(widget.view, "Add one to Water 3")!!.performClick()
            waitFor { count(id) == start + 1 }
            zone(widget.view, "Remove one from Water")!!.performClick()
            waitFor { count(id) == start }
            zone(widget.view, "Open Water")!!.performClick()
            waitFor { shadowOf(app).peekNextStartedActivity() != null }
            assertEquals(id, shadowOf(app).nextStartedActivity.getLongExtra(MainActivity.EXTRA_TRACKER_ID, 0))
        }
    }

    @Test
    fun atZeroTheMinusDoesNothing() {
        val id = create("Water")
        for ((width, height) in sizes + (110f to 50f)) {
            val widget = hosted(width, height, TrackerToday(id, "Water", null, 0))
            zone(widget.view, "Nothing to remove from Water")!!.performClick()
            repeat(10) { idle() }
            assertEquals(0, count(id))
            assertNull(shadowOf(app).nextStartedActivity)
        }
    }

    // The widget may still show 0 when the tap before the minus is already saved.
    @Test
    fun aMinusOnAStaleZeroStillRemoves() {
        val id = create("Water")
        val widget = hosted(180f, 180f, TrackerToday(id, "Water", null, 0))
        zone(widget.view, "Add one to Water 0")!!.performClick()
        zone(widget.view, "Nothing to remove from Water")!!.performClick()
        waitFor { count(id) == 0 }
        repeat(10) {
            idle()
            Thread.sleep(10)
        }
        assertEquals(0, count(id))
    }

    @Test
    fun withoutRoomForThreeZonesOnlyOpenIsDropped() {
        val widget = hosted(110f, 50f, TrackerToday(1, "Water", Threshold(4, Direction.LIMIT), 7))
        assertNotNull(zone(widget.view, "Add one to Water 7 of 4 +3 over"))
        assertNotNull(zone(widget.view, "Remove one from Water"))
        assertNull(zone(widget.view, "Open Water"))
        // The state stays, in words; the title has no room.
        val shown = texts(widget.view)
        assertTrue("+3 over" in shown)
        assertFalse("Water" in shown)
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
