package app.habittracker.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.RemoteViews
import app.habittracker.HabitApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** The placed widgets of both picker entries: which tracker each one shows, and drawing them. */
object CounterWidgets {
    private val receivers = listOf(CounterWidgetReceiver::class.java, SmallCounterWidgetReceiver::class.java)
    private val drawing = Mutex()

    private fun choices(context: Context) = context.getSharedPreferences("widgets", Context.MODE_PRIVATE)

    fun choose(
        context: Context,
        appWidgetId: Int,
        trackerId: Long,
    ) = choices(context).edit().putLong("$appWidgetId", trackerId).apply()

    fun forget(
        context: Context,
        appWidgetIds: IntArray,
    ) = choices(context).edit().apply { appWidgetIds.forEach { remove("$it") } }.apply()

    // All read before any write, since a new id can be the old id of another widget.
    fun move(
        context: Context,
        oldIds: IntArray,
        newIds: IntArray,
    ) {
        val choices = choices(context)
        val trackers = oldIds.map { choices.getLong("$it", 0) }
        choices
            .edit()
            .apply {
                oldIds.forEach { remove("$it") }
                newIds.zip(trackers).forEach { (id, tracker) -> if (tracker != 0L) putLong("$id", tracker) }
            }.apply()
    }

    // Reading and drawing are one step under the lock, so an older count never lands after a newer one. All of it
    // stays off the main thread, which a caller may be blocking.
    suspend fun updateAll(context: Context) =
        withContext(Dispatchers.Default) {
            drawing.withLock {
                val manager = AppWidgetManager.getInstance(context)
                receivers
                    .flatMap { manager.getAppWidgetIds(ComponentName(context, it)).toList() }
                    .forEach { manager.updateAppWidget(it, views(context, it)) }
            }
        }

    /** What a widget shows now, at every size it can have. */
    internal suspend fun views(
        context: Context,
        appWidgetId: Int,
    ): RemoteViews {
        val trackerId = choices(context).getLong("$appWidgetId", 0)
        val tracker =
            (context.applicationContext as HabitApp)
                .repository
                .tracker(trackerId)
                .first()
        return sizedViews(context, appWidgetId, tracker)
    }
}

/** Runs [block] past the end of onReceive, keeping the process alive for it. */
internal fun BroadcastReceiver.inBackground(
    context: Context,
    block: suspend (HabitApp) -> Unit,
) {
    val app = context.applicationContext as HabitApp
    val pending = goAsync()
    app.scope.launch {
        try {
            block(app)
        } finally {
            pending?.finish()
        }
    }
}

open class CounterWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) = inBackground(context) { CounterWidgets.updateAll(it) }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) = inBackground(context) { CounterWidgets.updateAll(it) }

    override fun onDeleted(
        context: Context,
        appWidgetIds: IntArray,
    ) = CounterWidgets.forget(context, appWidgetIds)

    // onUpdate follows with the new ids and draws them.
    override fun onRestored(
        context: Context,
        oldWidgetIds: IntArray,
        newWidgetIds: IntArray,
    ) = CounterWidgets.move(context, oldWidgetIds, newWidgetIds)
}

class CounterWidgetReceiver : CounterWidgetProvider()

/** The one-row entry of the widget picker. Same widget: only its default size differs. */
class SmallCounterWidgetReceiver : CounterWidgetProvider()

internal const val UNIQUE = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

/** A tap on add or minus. Not exported: only this app's widgets can send it. */
class TapReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val id = intent.getLongExtra(TRACKER, 0)
        when (intent.action) {
            ADD -> inBackground(context) { it.repository.add(id) }
            REMOVE -> inBackground(context) { it.repository.removeLast(id) }
        }
    }

    companion object {
        const val ADD = "app.habittracker.ADD"
        const val REMOVE = "app.habittracker.REMOVE"
        private const val TRACKER = "trackerId"

        fun intent(
            context: Context,
            action: String,
            trackerId: Long,
            appWidgetId: Int,
        ): PendingIntent =
            PendingIntent.getBroadcast(
                context,
                0,
                Intent(context, TapReceiver::class.java)
                    .setAction(action)
                    // The data keeps the pending intents of two widgets apart.
                    .setData(Uri.parse("habittracker://tap/$appWidgetId"))
                    .putExtra(TRACKER, trackerId)
                    .addFlags(Intent.FLAG_RECEIVER_FOREGROUND),
                UNIQUE,
            )
    }
}
