package app.habittracker.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import app.habittracker.HabitApp
import app.habittracker.R
import app.habittracker.data.TrackerToday
import app.habittracker.domain.goalReached
import app.habittracker.domain.overLimit
import app.habittracker.ui.levelColors
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

val trackerIdKey = longPreferencesKey("trackerId")
val trackerIdParameter = ActionParameters.Key<Long>("trackerId")

class CounterWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CounterWidget()
}

class CounterWidget : GlanceAppWidget() {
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
            if (shown.first == trackerId) WidgetContent(shown.second, configureIntent(context, appWidgetId))
        }
    }
}

internal fun configureIntent(
    context: Context,
    appWidgetId: Int,
) = Intent(context, WidgetConfigActivity::class.java)
    // A fresh task of its own (see its empty taskAffinity), so finishing returns to the home screen.
    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
    // Extras alone do not tell two pending intents apart.
    .setData(Uri.parse("habittracker://widget/$appWidgetId"))

@Composable
fun WidgetContent(
    tracker: TrackerToday?,
    configure: Intent,
) {
    val context = LocalContext.current
    val count = tracker?.count ?: 0
    val light = levelColors(count, tracker?.threshold, dark = false)
    val dark = levelColors(count, tracker?.threshold, dark = true)
    val content = ColorProvider(day = light.content, night = dark.content)
    val threshold = tracker?.threshold
    val over = threshold?.let { overLimit(count, it) } ?: 0
    val reached = threshold?.let { goalReached(count, it) } == true
    val of = threshold?.let { context.getString(R.string.of_threshold, it.value) }
    val status =
        when {
            over > 0 -> context.getString(R.string.over_limit, over)
            reached -> "✓"
            else -> null
        }
    val spokenStatus = if (reached) context.getString(R.string.goal_reached) else status
    val label = TextStyle(color = content, fontSize = 14.sp, textAlign = TextAlign.Center)

    Column(
        modifier =
            GlanceModifier
                .fillMaxSize()
                .appWidgetBackground()
                .background(ColorProvider(day = light.container, night = dark.container))
                .cornerRadius(24.dp)
                .padding(8.dp)
                .clickable(
                    if (tracker == null) {
                        actionStartActivity(configure)
                    } else {
                        actionRunCallback<AddTapAction>(actionParametersOf(trackerIdParameter to tracker.id))
                    },
                ).semantics {
                    contentDescription =
                        if (tracker == null) {
                            context.getString(R.string.choose_tracker)
                        } else {
                            listOfNotNull(
                                context.getString(R.string.add_one, tracker.title),
                                tracker.count.toString(),
                                of,
                                spokenStatus,
                            ).joinToString(" ")
                        }
                },
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (tracker == null) {
            Text(context.getString(R.string.choose_tracker), style = label)
        } else {
            Text(tracker.title, style = label, maxLines = 1)
            Text(
                tracker.count.toString(),
                style = TextStyle(color = content, fontSize = 40.sp, fontWeight = FontWeight.Bold),
            )
            of?.let { Text(listOfNotNull(it, status).joinToString("  "), style = label, maxLines = 1) }
        }
    }
}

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
