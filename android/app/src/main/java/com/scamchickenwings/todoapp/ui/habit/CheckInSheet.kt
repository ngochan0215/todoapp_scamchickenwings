package com.scamchickenwings.todoapp.ui.habit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.domain.model.HabitDraft
import com.scamchickenwings.todoapp.ui.components.PrimaryButton
import com.scamchickenwings.todoapp.ui.components.SecondaryButton
import com.scamchickenwings.todoapp.ui.components.TodoTextField
import com.scamchickenwings.todoapp.ui.theme.Spacing
import com.scamchickenwings.todoapp.ui.theme.TodoTheme

/**
 * P04: check in today with an optional note (A14), or skip today (A13). [subtitle] is the line under
 * the name, e.g. "Today, Thu 17 Dec · 9-day streak". Both buttons close the sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CheckInSheet(
    name: String,
    subtitle: String,
    onCheckIn: (note: String) -> Unit,
    onSkip: (note: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var note by rememberSaveable { mutableStateOf("") }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = TodoTheme.shapes.sheet.copy(bottomStart = ZeroCorner, bottomEnd = ZeroCorner),
        // The M3 default (surfaceContainerLow) is the sunken tone here: sheets sit above the page.
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            Modifier
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.screenMargin)
                .padding(bottom = Spacing.x16),
            verticalArrangement = Arrangement.spacedBy(Spacing.x16),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.x4)) {
                Text(
                    name,
                    modifier = Modifier.semantics { heading() },
                    style = TodoTheme.type.headingSection,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(subtitle, style = TodoTheme.type.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TodoTextField(
                value = note,
                onValueChange = { note = it },
                label = stringResource(R.string.check_in_note),
                maxLength = HabitDraft.MAX_NOTE_LENGTH,
                placeholder = stringResource(R.string.check_in_note_hint),
                singleLine = false,
            )
            PrimaryButton(stringResource(R.string.check_in_action), onClick = { onCheckIn(note) })
            SecondaryButton(stringResource(R.string.habit_skip_today), onClick = { onSkip(note) })
            Text(
                stringResource(R.string.check_in_skip_hint),
                style = TodoTheme.type.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private val ZeroCorner = CornerSize(0.dp)
