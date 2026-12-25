package com.scamchickenwings.todoapp.ui.habit.archived

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.domain.model.Habit
import com.scamchickenwings.todoapp.ui.components.BackTopBar
import com.scamchickenwings.todoapp.ui.components.DangerDialog
import com.scamchickenwings.todoapp.ui.components.EmptyState
import com.scamchickenwings.todoapp.ui.components.HabitIcon
import com.scamchickenwings.todoapp.ui.components.IconTile
import com.scamchickenwings.todoapp.ui.components.TextActionButton
import com.scamchickenwings.todoapp.ui.components.detailCard
import com.scamchickenwings.todoapp.ui.components.snackbarDuration
import com.scamchickenwings.todoapp.ui.theme.Spacing
import com.scamchickenwings.todoapp.ui.theme.StickerColor
import com.scamchickenwings.todoapp.ui.theme.TodoTheme
import com.scamchickenwings.todoapp.ui.habit.currentLocale
import android.text.format.DateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun ArchivedHabitsRoute(onBack: () -> Unit, viewModel: ArchivedHabitsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val context = LocalContext.current
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            val message = when (event) {
                is ArchivedEvent.Restored -> resources.getString(R.string.archived_restored, event.name)
                ArchivedEvent.Failed -> resources.getString(R.string.error_generic)
            }
            snackbar.showSnackbar(message, duration = context.snackbarDuration())
        }
    }
    ArchivedHabitsScreen(state, snackbar, onBack, viewModel::restore, viewModel::delete)
}

/** S09: archived habits with Restore and Delete (Figma "Archived habits"). */
@Composable
fun ArchivedHabitsScreen(
    state: ArchivedState,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onRestore: (Habit) -> Unit,
    onDelete: (Habit) -> Unit,
) {
    var confirmDelete by rememberSaveable { mutableStateOf<Long?>(null) }
    val loaded = state as? ArchivedState.Loaded

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            BackTopBar(onBack = onBack, title = stringResource(R.string.archived_title))
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.screenMargin)
                .padding(bottom = Spacing.x24),
            verticalArrangement = Arrangement.spacedBy(Spacing.x16),
        ) {
            when (state) {
                ArchivedState.Loading -> Unit
                ArchivedState.Failed -> EmptyState(
                    title = stringResource(R.string.archived_title),
                    body = stringResource(R.string.error_generic),
                )
                is ArchivedState.Loaded -> if (state.habits.isEmpty()) {
                    EmptyState(
                        title = stringResource(R.string.archived_empty_title),
                        body = stringResource(R.string.archived_empty_body),
                    )
                } else {
                    Text(
                        stringResource(R.string.archived_intro),
                        style = TodoTheme.type.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Column(Modifier.detailCard()) {
                        state.habits.forEachIndexed { index, habit ->
                            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            ArchivedRow(habit, onRestore = { onRestore(habit) }, onDelete = { confirmDelete = habit.id })
                        }
                    }
                }
            }
        }
    }

    val toDelete = loaded?.habits?.firstOrNull { it.id == confirmDelete }
    if (toDelete != null) {
        DangerDialog(
            title = stringResource(R.string.habit_delete_title),
            body = stringResource(R.string.habit_delete_body, toDelete.name),
            confirm = stringResource(R.string.habit_delete_confirm),
            onConfirm = {
                confirmDelete = null
                onDelete(toDelete)
            },
            onDismiss = { confirmDelete = null },
        )
    }
}

@Composable
private fun ArchivedRow(habit: Habit, onRestore: () -> Unit, onDelete: () -> Unit) {
    val archivedOn = Instant.ofEpochMilli(habit.updatedAt).atZone(ZoneId.systemDefault()).toLocalDate()
    Row(
        Modifier.fillMaxWidth().heightIn(min = Spacing.minTouchTarget).padding(Spacing.x16),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(HabitIcon.fromKey(habit.icon), StickerColor.fromHex(habit.color))
        Spacer(Modifier.width(Spacing.x12))
        Column(Modifier.weight(1f)) {
            Text(
                habit.name,
                style = TodoTheme.type.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                stringResource(R.string.archived_on, formatShortDate(archivedOn)),
                style = TodoTheme.type.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(Spacing.x8))
        TextActionButton(stringResource(R.string.archived_restore), onClick = onRestore)
        IconButton(onClick = onDelete) {
            Icon(
                painterResource(R.drawable.ic_trash_2),
                contentDescription = stringResource(R.string.archived_delete, habit.name),
                tint = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

/** "2 Nov" in the phone's language, as the design writes the archive date. */
@Composable
private fun formatShortDate(date: LocalDate): String {
    val locale = currentLocale()
    return date.format(DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "dMMM"), locale))
}
