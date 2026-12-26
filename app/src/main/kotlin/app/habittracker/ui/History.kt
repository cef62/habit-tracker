package app.habittracker.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.habittracker.R
import app.habittracker.data.HabitRepository

@Composable
fun History(
    repository: HabitRepository,
    id: Long,
    onBack: () -> Unit,
    onEdit: () -> Unit,
) {
    Scaffold { padding ->
        TextButton(onClick = onBack, modifier = Modifier.padding(padding)) { Text(stringResource(R.string.back)) }
    }
}
