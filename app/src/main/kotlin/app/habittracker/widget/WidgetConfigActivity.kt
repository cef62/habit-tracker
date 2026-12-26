package app.habittracker.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import app.habittracker.HabitApp
import app.habittracker.MainActivity
import app.habittracker.R
import app.habittracker.ui.HabitTheme
import kotlinx.coroutines.launch

/** Picks the tracker a widget shows, when it is placed and when it is reconfigured. */
class WidgetConfigActivity : ComponentActivity() {
    @OptIn(ExperimentalMaterial3Api::class)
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
                val glanceId = GlanceAppWidgetManager(this@WidgetConfigActivity).getGlanceIdBy(appWidgetId)
                updateAppWidgetState(this@WidgetConfigActivity, glanceId) { it[trackerIdKey] = trackerId }
                CounterWidget().update(this@WidgetConfigActivity, glanceId)
                setResult(RESULT_OK, result)
                finish()
            }
        }

        setContent {
            HabitTheme {
                val trackers by remember { repository.trackers() }.collectAsStateWithLifecycle(null)
                Scaffold(
                    topBar = { TopAppBar(title = { Text(stringResource(R.string.choose_tracker)) }) },
                ) { padding ->
                    if (trackers?.isEmpty() == true) {
                        Column(
                            Modifier.fillMaxSize().padding(padding).padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            Text(stringResource(R.string.no_trackers))
                            Button(
                                onClick = {
                                    // Its own task: this one is not the app's.
                                    startActivity(
                                        Intent(this@WidgetConfigActivity, MainActivity::class.java)
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                    )
                                },
                            ) {
                                Text(stringResource(R.string.open_app))
                            }
                        }
                    } else {
                        LazyColumn(Modifier.fillMaxSize().padding(padding)) {
                            items(trackers.orEmpty(), key = { it.id }) { tracker ->
                                ListItem(
                                    headlineContent = { Text(tracker.title) },
                                    modifier = Modifier.clickable { choose(tracker.id) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
