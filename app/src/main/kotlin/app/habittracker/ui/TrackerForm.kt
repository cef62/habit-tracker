package app.habittracker.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.habittracker.R
import app.habittracker.data.TrackerToday
import app.habittracker.domain.Direction
import app.habittracker.domain.Threshold
import app.habittracker.domain.parseThreshold

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackerForm(
    initial: TrackerToday?,
    onBack: () -> Unit,
    onSave: (String, Threshold?) -> Unit,
    onDelete: () -> Unit,
) {
    var title by rememberSaveable { mutableStateOf(initial?.title.orEmpty()) }
    var threshold by rememberSaveable {
        mutableStateOf(
            initial
                ?.threshold
                ?.value
                ?.toString()
                .orEmpty(),
        )
    }
    var direction by rememberSaveable { mutableStateOf(initial?.threshold?.direction ?: Direction.LIMIT) }
    var confirmingDelete by rememberSaveable { mutableStateOf(false) }

    val typed = threshold.trim()
    val value = parseThreshold(typed)
    val thresholdIsValid = typed.isEmpty() || value != null

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(stringResource(if (initial == null) R.string.new_tracker else R.string.edit_tracker))
                },
                navigationIcon = { TextButton(onClick = onBack) { Text(stringResource(R.string.back)) } },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.title)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )
            OutlinedTextField(
                value = threshold,
                onValueChange = { threshold = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.threshold)) },
                singleLine = true,
                isError = !thresholdIsValid,
                supportingText =
                    if (thresholdIsValid) {
                        null
                    } else {
                        { Text(stringResource(R.string.threshold_error)) }
                    },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            if (typed.isNotEmpty()) {
                Column(Modifier.selectableGroup()) {
                    Direction.entries.forEach { option ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .selectable(direction == option, role = Role.RadioButton) { direction = option },
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = direction == option, onClick = null)
                            Text(
                                stringResource(if (option == Direction.LIMIT) R.string.limit else R.string.goal),
                            )
                        }
                    }
                }
            }
            Button(
                onClick = { onSave(title.trim(), value?.let { Threshold(it, direction) }) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                enabled = title.isNotBlank() && thresholdIsValid,
            ) {
                Text(stringResource(R.string.save))
            }
            if (initial != null) {
                TextButton(onClick = { confirmingDelete = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    if (confirmingDelete) {
        AlertDialog(
            onDismissRequest = { confirmingDelete = false },
            title = { Text(stringResource(R.string.delete_title)) },
            text = { Text(stringResource(R.string.delete_body)) },
            confirmButton = {
                TextButton(onClick = onDelete) { Text(stringResource(R.string.confirm_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmingDelete = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}
