package app.habittracker.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import app.habittracker.HabitApp
import app.habittracker.MainActivity
import app.habittracker.R
import app.habittracker.data.TrackerToday
import app.habittracker.ui.HabitTheme
import app.habittracker.ui.Invitation
import app.habittracker.ui.LocalShades
import app.habittracker.ui.TrackerSummary
import app.habittracker.ui.line
import kotlinx.coroutines.launch

/** Picks the tracker a widget shows, when it is placed and when it is reconfigured. */
class WidgetConfigActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val appWidgetId =
            intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val result = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        // Leaving without a choice cancels placing the widget.
        setResult(RESULT_CANCELED, result)
        // Null for no id and for one that is not ours: the activity is exported for the launcher.
        if (AppWidgetManager.getInstance(this).getAppWidgetInfo(appWidgetId) == null) {
            finish()
            return
        }
        enableEdgeToEdge()
        val repository = (application as HabitApp).repository

        fun choose(trackerId: Long) {
            lifecycleScope.launch {
                CounterWidgets.choose(this@WidgetConfigActivity, appWidgetId, trackerId)
                CounterWidgets.updateAll(this@WidgetConfigActivity)
                setResult(RESULT_OK, result)
                finish()
            }
        }

        setContent {
            val look by (application as HabitApp).settings.look.collectAsStateWithLifecycle()
            HabitTheme(look.appPalette) {
                val trackers by remember { repository.trackers() }.collectAsStateWithLifecycle(null)
                if (trackers?.isEmpty() == true) {
                    Invitation(stringResource(R.string.no_trackers), stringResource(R.string.open_app)) {
                        // Its own task: this one is not the app's.
                        startActivity(
                            Intent(this@WidgetConfigActivity, MainActivity::class.java)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                } else {
                    TrackerChoice(trackers.orEmpty(), ::choose)
                }
            }
        }
    }
}

@Composable
private fun TrackerChoice(
    trackers: List<TrackerToday>,
    onChoose: (Long) -> Unit,
) {
    val shades = LocalShades.current
    LazyColumn(
        Modifier.fillMaxSize().safeDrawingPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Text(
                stringResource(R.string.choose_tracker),
                Modifier.padding(horizontal = 8.dp, vertical = 12.dp).semantics { heading() },
                fontSize = 28.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        items(trackers, key = { it.id }) { tracker ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(shades.card)
                    .clickable(role = Role.Button) { onChoose(tracker.id) }
                    .heightIn(min = 84.dp)
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TrackerSummary(
                    tracker.count,
                    tracker.title,
                    tracker.line(),
                    shades.of(tracker.count, tracker.threshold),
                )
            }
        }
    }
}
