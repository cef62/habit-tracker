package app.habittracker.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.currentState
import androidx.glance.state.PreferencesGlanceStateDefinition
import app.habittracker.HabitApp
import app.habittracker.MainActivity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

val trackerIdKey = longPreferencesKey("trackerId")
val trackerIdParameter = ActionParameters.Key<Long>("trackerId")

class CounterWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CounterWidget()
}

/** The one-row entry of the widget picker. Same widget: only its default size differs. */
class SmallCounterWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CounterWidget()
}

class CounterWidget : GlanceAppWidget() {
    // The layouts decide on these steps, so a resized widget changes layout without running anything.
    override val sizeMode =
        SizeMode.Responsive(
            listOf(110, 160, 220)
                .flatMap { width -> listOf(50, 68, 120, 150).map { DpSize(width.dp, it.dp) } }
                .toSet(),
        )

    override suspend fun provideGlance(
        context: Context,
        id: GlanceId,
    ) {
        val repository = (context.applicationContext as HabitApp).repository

        fun tracker(trackerId: Long?) =
            (trackerId?.let { repository.tracker(it) } ?: flowOf(null)).map { trackerId to it }

        // Loaded before the first frame, so a placed widget never flashes "Choose a tracker".
        val initialId = getAppWidgetState(context, PreferencesGlanceStateDefinition, id)[trackerIdKey]
        val initial = tracker(initialId).first()
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)

        provideContent {
            val trackerId = currentState<Preferences>()[trackerIdKey]
            val shown by remember(trackerId) { tracker(trackerId) }.collectAsState(initial)
            // Blank for the moment between a new choice and its first read.
            if (shown.first == trackerId) {
                val tracker = shown.second
                WidgetContent(
                    tracker,
                    configureIntent(context, appWidgetId),
                    openIntent(context, tracker?.id ?: 0, appWidgetId),
                )
            }
        }
    }
}

// Opens the app on this tracker's history. The data keeps the pending intents of two widgets apart.
internal fun openIntent(
    context: Context,
    trackerId: Long,
    appWidgetId: Int,
) = Intent(context, MainActivity::class.java)
    .addFlags(
        Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP,
    ).putExtra(MainActivity.EXTRA_TRACKER_ID, trackerId)
    .setData(Uri.parse("habittracker://tracker/$trackerId/$appWidgetId"))

internal fun configureIntent(
    context: Context,
    appWidgetId: Int,
) = Intent(context, WidgetConfigActivity::class.java)
    // A fresh task of its own (see its empty taskAffinity), so finishing returns to the home screen.
    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
    // Extras alone do not tell two pending intents apart.
    .setData(Uri.parse("habittracker://widget/$appWidgetId"))

/** Every tap is its own broadcast and its own insert, so quick taps are all counted, each for the day it is made. */
class AddTapAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val id = parameters[trackerIdParameter] ?: return
        (context.applicationContext as HabitApp).repository.add(id)
    }
}

class RemoveTapAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val id = parameters[trackerIdParameter] ?: return
        (context.applicationContext as HabitApp).repository.removeLast(id)
    }
}

/** Takes the tap on a disabled minus, which would otherwise fall through to the widget and add one. */
class NoAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) = Unit
}
