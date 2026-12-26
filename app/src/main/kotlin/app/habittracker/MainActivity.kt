package app.habittracker

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.habittracker.ui.HabitTrackerApp
import app.habittracker.widget.CounterWidgets
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    // The tracker a widget asked for, until the app has shown it.
    private var requested by mutableStateOf<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // After a rotation, or from recents, the intent is an old one: the saved screen wins.
        if (savedInstanceState == null && intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0) {
            read(intent)
        }
        val app = application as HabitApp
        setContent {
            HabitTrackerApp(app.repository, app.settings, app.scope, requested, onRequestShown = {
                requested =
                    null
            })
        }
    }

    // The process may have outlived a midnight whose alarm never came.
    override fun onStart() {
        super.onStart()
        val app = application as HabitApp
        app.scope.launch { CounterWidgets.updateAll(app) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        read(intent)
    }

    private fun read(intent: Intent) {
        requested = intent.getLongExtra(EXTRA_TRACKER_ID, 0).takeIf { it != 0L }
    }

    companion object {
        const val EXTRA_TRACKER_ID = "trackerId"
    }
}
