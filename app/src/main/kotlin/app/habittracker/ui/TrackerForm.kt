package app.habittracker.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldLabelPosition
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.habittracker.R
import app.habittracker.data.TrackerToday
import app.habittracker.domain.Direction
import app.habittracker.domain.Threshold
import app.habittracker.domain.parseThreshold

@Composable
fun TrackerForm(
    initial: TrackerToday?,
    onBack: () -> Unit,
    onSave: (String, Threshold?) -> Unit,
    onDelete: () -> Unit,
) {
    val title = rememberTextFieldState(initial?.title.orEmpty())
    val threshold = rememberTextFieldState(initial?.threshold?.let { "${it.value}" }.orEmpty())
    var direction by rememberSaveable { mutableStateOf(initial?.threshold?.direction ?: Direction.LIMIT) }
    var confirmingDelete by rememberSaveable { mutableStateOf(false) }

    val typed = threshold.text.toString().trim()
    val value = parseThreshold(typed)
    val thresholdIsValid = typed.isEmpty() || value != null

    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
        val screen = maxHeight
        Column(Modifier.fillMaxSize()) {
            Header(stringResource(if (initial == null) R.string.new_tracker else R.string.edit_tracker), onBack)
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    // The action sits at the bottom while everything fits, and after the rest when it does not.
                    .heightIn(min = screen - 64.dp)
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                    LabelledField(
                        title,
                        stringResource(R.string.title),
                        20.sp,
                        KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    )
                    LabelledField(
                        threshold,
                        stringResource(R.string.threshold),
                        28.sp,
                        KeyboardOptions(keyboardType = KeyboardType.Number),
                        help =
                            stringResource(
                                if (thresholdIsValid) R.string.threshold_help else R.string.threshold_error,
                            ),
                        isError = !thresholdIsValid,
                    )
                    if (value != null) Kinds(direction) { direction = it }
                    if (initial != null) {
                        TextAction(
                            stringResource(R.string.delete),
                            { confirmingDelete = true },
                            style = TextStyle(textDecoration = TextDecoration.Underline),
                        )
                    }
                }
                MainButton(
                    stringResource(if (initial == null) R.string.create_tracker else R.string.save),
                    { onSave(title.text.toString().trim(), value?.let { Threshold(it, direction) }) },
                    enabled = title.text.isNotBlank() && thresholdIsValid,
                )
            }
        }
    }

    if (confirmingDelete) DeleteSheet(onDelete) { confirmingDelete = false }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LabelledField(
    state: TextFieldState,
    label: String,
    size: TextUnit,
    keyboard: KeyboardOptions,
    help: String? = null,
    isError: Boolean = false,
) {
    val shades = LocalShades.current
    OutlinedTextField(
        state = state,
        modifier = Modifier.fillMaxWidth(),
        textStyle = LocalTextStyle.current.copy(fontSize = size),
        labelPosition = TextFieldLabelPosition.Above(),
        label = { Text(label, fontSize = 16.sp, fontWeight = FontWeight.Medium) },
        supportingText = help?.let { { Text(it, fontSize = 14.sp) } },
        isError = isError,
        keyboardOptions = keyboard,
        lineLimits = TextFieldLineLimits.SingleLine,
        shape = RoundedCornerShape(20.dp),
        colors =
            OutlinedTextFieldDefaults.colors(
                focusedContainerColor = shades.card,
                unfocusedContainerColor = shades.card,
                errorContainerColor = shades.card,
                focusedLabelColor = shades.ink,
                unfocusedLabelColor = shades.ink,
                errorLabelColor = shades.ink,
                // The border has the error colour; as text it would be hard to read in some palettes.
                errorSupportingTextColor = shades.ink,
            ),
    )
}

@Composable
private fun Kinds(
    selected: Direction,
    onSelect: (Direction) -> Unit,
) {
    val shades = LocalShades.current
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Direction.entries.forEach { option ->
            val limit = option == Direction.LIMIT
            val states =
                with(shades) { if (limit) listOf(far, near, reached, past) else listOf(goalEmpty, goalPart, goalFull) }
            val shape = RoundedCornerShape(22.dp)
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(shape)
                    .background(shades.card)
                    .border(2.5.dp, if (option == selected) shades.ink else Color.Transparent, shape)
                    .selectable(option == selected, role = Role.RadioButton) { onSelect(option) }
                    .heightIn(min = 132.dp)
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.padding(bottom = 12.dp)) {
                    Text(
                        stringResource(if (limit) R.string.limit else R.string.goal),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        stringResource(if (limit) R.string.limit_help else R.string.goal_help),
                        color = shades.muted,
                        fontSize = 15.sp,
                    )
                }
                Strip(states.map { it.fill }, Modifier.fillMaxWidth().height(20.dp))
            }
        }
    }
}

/** Colours side by side, as a sample of a palette. */
@Composable
internal fun Strip(
    colours: List<Color>,
    modifier: Modifier,
) = Row(modifier.clip(RoundedCornerShape(10.dp))) {
    colours.forEach { Box(Modifier.weight(1f).fillMaxHeight().background(it)) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeleteSheet(
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val shades = LocalShades.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 40.dp, topEnd = 40.dp),
        containerColor = shades.card,
        contentColor = shades.ink,
        dragHandle = null,
    ) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, top = 28.dp, end = 24.dp, bottom = 12.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                stringResource(R.string.delete_title),
                Modifier.semantics { heading() },
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                stringResource(R.string.delete_body),
                Modifier.padding(bottom = 14.dp),
                fontSize = 17.sp,
                lineHeight = 24.sp,
            )
            MainButton(
                stringResource(R.string.confirm_delete),
                onDelete,
                container = shades.past.fill,
                content = shades.past.on,
            )
            TextAction(stringResource(R.string.cancel), onDismiss, Modifier.fillMaxWidth())
        }
    }
}
