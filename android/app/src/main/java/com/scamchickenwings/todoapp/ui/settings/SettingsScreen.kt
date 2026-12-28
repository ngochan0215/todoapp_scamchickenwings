package com.scamchickenwings.todoapp.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.toUpperCase
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.domain.model.CalendarStatus
import com.scamchickenwings.todoapp.domain.model.ThemeMode
import com.scamchickenwings.todoapp.ui.components.RootTopBar
import com.scamchickenwings.todoapp.ui.components.SegmentedChoice
import com.scamchickenwings.todoapp.ui.components.SettingsRow
import com.scamchickenwings.todoapp.ui.components.detailCard
import com.scamchickenwings.todoapp.ui.reminder.ReminderStatusViewModel
import com.scamchickenwings.todoapp.ui.theme.Spacing
import com.scamchickenwings.todoapp.ui.theme.TodoTheme

@Composable
fun SettingsRoute(
    onOpenPermissions: () -> Unit,
    onOpenCalendar: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
    reminderViewModel: ReminderStatusViewModel = hiltViewModel(),
) {
    val calendar by viewModel.calendar.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val reminders by reminderViewModel.status.collectAsStateWithLifecycle()
    SettingsScreen(
        calendar = calendar,
        themeMode = themeMode,
        remindersOn = reminders?.remindersOn,
        onOpenPermissions = onOpenPermissions,
        onOpenCalendar = onOpenCalendar,
        onThemeMode = viewModel::setThemeMode,
    )
}

/** S06. Theme, reminders and Google Calendar so far; the other rows of the design come with step 7 (F10). */
@Composable
fun SettingsScreen(
    calendar: CalendarStatus?,
    themeMode: ThemeMode?,
    remindersOn: Boolean?,
    onOpenPermissions: () -> Unit,
    onOpenCalendar: () -> Unit,
    onThemeMode: (ThemeMode) -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.screenMargin)
            .padding(bottom = Spacing.x24),
    ) {
        RootTopBar(stringResource(R.string.nav_settings))
        Column(Modifier.padding(top = Spacing.x8), verticalArrangement = Arrangement.spacedBy(Spacing.x8)) {
            SectionLabel(stringResource(R.string.settings_appearance))
            Column(Modifier.detailCard().clip(TodoTheme.shapes.page)) {
                ThemeChoice(themeMode, onThemeMode)
            }
        }
        Column(Modifier.padding(top = Spacing.x24), verticalArrangement = Arrangement.spacedBy(Spacing.x8)) {
            SectionLabel(stringResource(R.string.settings_reminders))
            Column(Modifier.detailCard().clip(TodoTheme.shapes.page)) {
                SettingsRow(
                    label = stringResource(R.string.permissions_title),
                    support = when (remindersOn) {
                        true -> stringResource(R.string.setting_on)
                        false -> stringResource(R.string.setting_off)
                        null -> ""
                    },
                    icon = R.drawable.ic_bell,
                    onClick = onOpenPermissions,
                )
            }
        }
        Column(Modifier.padding(top = Spacing.x24), verticalArrangement = Arrangement.spacedBy(Spacing.x8)) {
            SectionLabel(stringResource(R.string.settings_your_data))
            Column(Modifier.detailCard().clip(TodoTheme.shapes.page)) {
                SettingsRow(
                    label = stringResource(R.string.calendar_title),
                    support = when {
                        calendar !is CalendarStatus.Connected ->
                            if (calendar == null) "" else stringResource(R.string.settings_calendar_off)
                        calendar.problem != null -> stringResource(R.string.settings_calendar_problem)
                        else -> stringResource(R.string.settings_calendar_on)
                    },
                    icon = R.drawable.ic_calendar,
                    onClick = onOpenCalendar,
                )
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text.toUpperCase(Locale.current),
        modifier = Modifier.semantics { heading() },
        style = TodoTheme.type.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Figma "Theme": the label over a System / Light / Dark segment. Nothing is selected until the setting is read. */
@Composable
private fun ThemeChoice(themeMode: ThemeMode?, onThemeMode: (ThemeMode) -> Unit) {
    val modes = ThemeMode.entries
    Column(
        Modifier.padding(horizontal = Spacing.x16, vertical = Spacing.x12),
        verticalArrangement = Arrangement.spacedBy(Spacing.x8),
    ) {
        Text(
            stringResource(R.string.settings_theme),
            style = TodoTheme.type.labelDefault,
            color = MaterialTheme.colorScheme.onSurface,
        )
        SegmentedChoice(
            options = modes.map { stringResource(it.label) },
            selectedIndex = themeMode?.let(modes::indexOf) ?: -1,
            onSelect = { onThemeMode(modes[it]) },
        )
    }
}

private val ThemeMode.label: Int
    get() = when (this) {
        ThemeMode.SYSTEM -> R.string.settings_theme_system
        ThemeMode.LIGHT -> R.string.settings_theme_light
        ThemeMode.DARK -> R.string.settings_theme_dark
    }
