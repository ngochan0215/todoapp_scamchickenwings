package com.scamchickenwings.todoapp.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.toUpperCase
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.domain.model.AppLanguage
import com.scamchickenwings.todoapp.domain.model.AppStyle
import com.scamchickenwings.todoapp.domain.model.CalendarStatus
import com.scamchickenwings.todoapp.domain.model.HabitBreak
import com.scamchickenwings.todoapp.domain.model.Settings
import com.scamchickenwings.todoapp.domain.model.ThemeMode
import com.scamchickenwings.todoapp.ui.components.CheckRow
import com.scamchickenwings.todoapp.ui.components.DangerDialog
import com.scamchickenwings.todoapp.ui.components.InfoDialog
import com.scamchickenwings.todoapp.ui.components.RootTopBar
import com.scamchickenwings.todoapp.ui.components.SegmentedChoice
import com.scamchickenwings.todoapp.ui.components.SettingsRow
import com.scamchickenwings.todoapp.ui.components.TextActionButton
import com.scamchickenwings.todoapp.ui.components.TodoTimePickerDialog
import com.scamchickenwings.todoapp.ui.components.detailCard
import com.scamchickenwings.todoapp.ui.components.snackbarDuration
import com.scamchickenwings.todoapp.ui.habit.formatMoment
import com.scamchickenwings.todoapp.ui.habit.formatTime
import com.scamchickenwings.todoapp.ui.habit.rest.breakRange
import com.scamchickenwings.todoapp.ui.reminder.ReminderStatusViewModel
import com.scamchickenwings.todoapp.ui.theme.Spacing
import com.scamchickenwings.todoapp.ui.theme.TodoTheme
import java.time.DayOfWeek
import java.time.LocalTime

@Composable
fun SettingsRoute(
    onOpenPermissions: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenArchived: () -> Unit,
    onOpenBreak: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
    reminderViewModel: ReminderStatusViewModel = hiltViewModel(),
) {
    val calendar by viewModel.calendar.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val language by viewModel.language.collectAsStateWithLifecycle()
    val habitBreak by viewModel.habitBreak.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val reminders by reminderViewModel.status.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val context = LocalContext.current
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            val message = when (event) {
                SettingsEvent.DEMO_LOADED -> R.string.demo_loaded
                SettingsEvent.ALL_DELETED -> R.string.delete_all_done
                SettingsEvent.CALENDAR_NOT_DELETED -> R.string.delete_all_calendar_failed
                SettingsEvent.FAILED -> R.string.error_generic
            }
            snackbar.showSnackbar(resources.getString(message), duration = context.snackbarDuration())
        }
    }
    SettingsScreen(
        calendar = calendar,
        settings = settings,
        language = language,
        habitBreak = habitBreak,
        remindersOn = reminders?.remindersOn,
        busy = busy,
        snackbar = snackbar,
        actions = SettingsActions(
            openPermissions = onOpenPermissions,
            openCalendar = onOpenCalendar,
            openBackup = onOpenBackup,
            openArchived = onOpenArchived,
            openBreak = onOpenBreak,
            themeMode = viewModel::setThemeMode,
            style = viewModel::setStyle,
            language = viewModel::setLanguage,
            weekStart = viewModel::setWeekStart,
            defaultRemindTime = viewModel::setDefaultRemindTime,
            loadDemoData = viewModel::loadDemoData,
            deleteAll = viewModel::deleteAll,
        ),
    )
}

class SettingsActions(
    val openPermissions: () -> Unit,
    val openCalendar: () -> Unit,
    val openBackup: () -> Unit,
    val openArchived: () -> Unit,
    val openBreak: () -> Unit,
    val themeMode: (ThemeMode) -> Unit,
    val style: (AppStyle) -> Unit,
    val language: (AppLanguage) -> Unit,
    val weekStart: (DayOfWeek) -> Unit,
    val defaultRemindTime: (LocalTime) -> Unit,
    val loadDemoData: () -> Unit,
    val deleteAll: (deleteCalendar: Boolean) -> Unit,
)

private enum class SettingsDialog { RemindTime, Demo, DeleteAll }

/** S06 (F10). */
@Composable
fun SettingsScreen(
    calendar: CalendarStatus?,
    settings: Settings?,
    language: AppLanguage,
    habitBreak: HabitBreak?,
    remindersOn: Boolean?,
    busy: Boolean,
    snackbar: SnackbarHostState,
    actions: SettingsActions,
) {
    var dialog by rememberSaveable { mutableStateOf<SettingsDialog?>(null) }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        // The app's Scaffold already pads for the system bars and the bottom bar.
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.screenMargin)
                .padding(bottom = Spacing.x24),
            verticalArrangement = Arrangement.spacedBy(Spacing.x24),
        ) {
            RootTopBar(stringResource(R.string.nav_settings))
            SettingsGroup(stringResource(R.string.settings_appearance)) {
                ThemeChoice(settings?.themeMode, actions.themeMode)
                RowDivider()
                StyleChoice(settings?.style, actions.style)
                RowDivider()
                LanguageChoice(language, actions.language)
                RowDivider()
                WeekStartChoice(settings?.weekStartDay, actions.weekStart)
            }
            SettingsGroup(stringResource(R.string.settings_reminders)) {
                SettingsRow(
                    label = stringResource(R.string.permissions_title),
                    support = when (remindersOn) {
                        true -> stringResource(R.string.setting_on)
                        false -> stringResource(R.string.setting_off)
                        null -> ""
                    },
                    icon = R.drawable.ic_bell,
                    onClick = actions.openPermissions,
                )
                RowDivider()
                SettingsRow(
                    label = stringResource(R.string.settings_remind_time),
                    support = settings?.let {
                        stringResource(R.string.settings_remind_time_support, formatTime(it.remindTimeOrDefault))
                    }.orEmpty(),
                    icon = R.drawable.ic_clock,
                    onClick = { dialog = SettingsDialog.RemindTime },
                    enabled = settings != null,
                )
            }
            SettingsGroup(stringResource(R.string.nav_habits)) {
                SettingsRow(
                    label = stringResource(R.string.break_title),
                    support = habitBreak?.let { breakRange(it) } ?: stringResource(R.string.settings_break_none),
                    icon = R.drawable.ic_moon,
                    onClick = actions.openBreak,
                )
            }
            SettingsGroup(stringResource(R.string.settings_your_data)) {
                SettingsRow(
                    label = stringResource(R.string.calendar_title),
                    support = when {
                        calendar !is CalendarStatus.Connected ->
                            if (calendar == null) "" else stringResource(R.string.settings_calendar_off)
                        calendar.problem != null -> stringResource(R.string.settings_calendar_problem)
                        else -> stringResource(R.string.settings_calendar_on)
                    },
                    icon = R.drawable.ic_calendar,
                    onClick = actions.openCalendar,
                )
                RowDivider()
                SettingsRow(
                    label = stringResource(R.string.backup_title),
                    support = when {
                        settings == null -> ""
                        settings.lastExportAt == null -> stringResource(R.string.backup_never)
                        else -> stringResource(R.string.backup_last, formatMoment(settings.lastExportAt))
                    },
                    icon = R.drawable.ic_database_backup,
                    onClick = actions.openBackup,
                )
                RowDivider()
                SettingsRow(
                    label = stringResource(R.string.archived_title),
                    support = stringResource(R.string.settings_archived_support),
                    icon = R.drawable.ic_archive,
                    onClick = actions.openArchived,
                )
                RowDivider()
                SettingsRow(
                    label = stringResource(R.string.demo_title),
                    support = stringResource(
                        if (settings?.demoDataLoaded == true) R.string.demo_support_loaded else R.string.demo_support,
                    ),
                    icon = R.drawable.ic_flask_conical,
                    onClick = { dialog = SettingsDialog.Demo },
                    enabled = !busy,
                )
                RowDivider()
                SettingsRow(
                    label = stringResource(R.string.delete_all_title),
                    support = stringResource(R.string.delete_all_support),
                    icon = R.drawable.ic_trash_2,
                    onClick = { dialog = SettingsDialog.DeleteAll },
                    danger = true,
                    enabled = !busy,
                )
            }
            SettingsGroup(stringResource(R.string.settings_about)) {
                SettingsRow(
                    label = stringResource(R.string.settings_version),
                    support = appVersion(),
                    icon = R.drawable.ic_info,
                    onClick = null,
                )
            }
        }
    }

    val close = { dialog = null }
    when (dialog) {
        null -> Unit
        SettingsDialog.RemindTime -> TodoTimePickerDialog(
            selected = settings?.remindTimeOrDefault ?: Settings.FALLBACK_REMIND_TIME,
            onPick = { actions.defaultRemindTime(it); close() },
            onDismiss = close,
        )
        SettingsDialog.Demo -> InfoDialog(
            title = stringResource(R.string.demo_confirm_title),
            body = stringResource(
                if (settings?.demoDataLoaded == true) R.string.demo_confirm_again_body else R.string.demo_confirm_body,
            ),
            confirm = stringResource(R.string.demo_confirm),
            onConfirm = { close(); actions.loadDemoData() },
            onDismiss = close,
            dismiss = stringResource(R.string.action_cancel),
        )
        SettingsDialog.DeleteAll -> DeleteAllDialog(
            calendarConnected = calendar is CalendarStatus.Connected,
            onConfirm = { close(); actions.deleteAll(it) },
            onExportFirst = { close(); actions.openBackup() },
            onDismiss = close,
        )
    }
}

/** P10. Offers a backup first, because this can't be undone. The Google calendar stays unless its box is ticked. */
@Composable
private fun DeleteAllDialog(
    calendarConnected: Boolean,
    onConfirm: (deleteCalendar: Boolean) -> Unit,
    onExportFirst: () -> Unit,
    onDismiss: () -> Unit,
) {
    var deleteCalendar by rememberSaveable { mutableStateOf(false) }
    DangerDialog(
        title = stringResource(R.string.delete_all_confirm_title),
        body = stringResource(R.string.delete_all_confirm_body),
        confirm = stringResource(R.string.delete_all_confirm),
        onConfirm = { onConfirm(calendarConnected && deleteCalendar) },
        onDismiss = onDismiss,
        extra = {
            if (calendarConnected) {
                CheckRow(
                    text = stringResource(R.string.calendar_disconnect_delete, stringResource(R.string.calendar_name)),
                    checked = deleteCalendar,
                    onCheckedChange = { deleteCalendar = it },
                )
            }
            TextActionButton(stringResource(R.string.delete_all_export_first), onClick = onExportFirst)
        },
    )
}

@Composable
private fun appVersion(): String {
    val context = LocalContext.current
    return remember(context) { context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty() }
}

@Composable
private fun SettingsGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.x8)) {
        SectionLabel(title)
        Column(Modifier.detailCard().clip(TodoTheme.shapes.page), content = content)
    }
}

@Composable
private fun RowDivider() = HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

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
    LabelledSegment(
        label = stringResource(R.string.settings_theme),
        options = modes.map { stringResource(it.label) },
        selectedIndex = themeMode?.let(modes::indexOf) ?: -1,
        onSelect = { onThemeMode(modes[it]) },
    )
}

/** Not in Figma: follows "Theme". Each language is written in itself, so it can be found from any other. */
@Composable
private fun LanguageChoice(language: AppLanguage, onLanguage: (AppLanguage) -> Unit) {
    val languages = AppLanguage.entries
    LabelledSegment(
        label = stringResource(R.string.settings_language),
        options = languages.map { stringResource(it.label) },
        selectedIndex = languages.indexOf(language),
        onSelect = { onLanguage(languages[it]) },
    )
}

/** The two first days in use; the week rows, the calendars and the report follow it. */
@Composable
private fun WeekStartChoice(weekStart: DayOfWeek?, onWeekStart: (DayOfWeek) -> Unit) {
    val days = listOf(DayOfWeek.MONDAY, DayOfWeek.SUNDAY)
    val names = stringArrayResource(R.array.weekday_names)
    LabelledSegment(
        label = stringResource(R.string.settings_week_start),
        options = days.map { names[it.value - 1] },
        selectedIndex = weekStart?.let(days::indexOf) ?: -1,
        onSelect = { onWeekStart(days[it]) },
    )
}

/** G12, G13 */
@Composable
private fun StyleChoice(style: AppStyle?, onStyle: (AppStyle) -> Unit) {
    val styles = listOf(AppStyle.BASIC, AppStyle.TET, AppStyle.SEN)
    LabelledSegment(
        label = stringResource(R.string.settings_style),
        options = listOf(R.string.settings_style_basic, R.string.settings_style_tet, R.string.settings_style_sen).map { stringResource(it) },
        selectedIndex = style?.let(styles::indexOf) ?: -1,
        onSelect = { onStyle(styles[it]) },
    )
}

@Composable
private fun LabelledSegment(label: String, options: List<String>, selectedIndex: Int, onSelect: (Int) -> Unit) {
    Column(
        Modifier.padding(horizontal = Spacing.x16, vertical = Spacing.x12),
        verticalArrangement = Arrangement.spacedBy(Spacing.x8),
    ) {
        Text(label, style = TodoTheme.type.labelDefault, color = MaterialTheme.colorScheme.onSurface)
        SegmentedChoice(options, selectedIndex, onSelect)
    }
}

private val ThemeMode.label: Int
    get() = when (this) {
        ThemeMode.SYSTEM -> R.string.settings_theme_system
        ThemeMode.LIGHT -> R.string.settings_theme_light
        ThemeMode.DARK -> R.string.settings_theme_dark
    }

private val AppLanguage.label: Int
    get() = when (this) {
        AppLanguage.SYSTEM -> R.string.settings_language_system
        AppLanguage.ENGLISH -> R.string.settings_language_english
        AppLanguage.VIETNAMESE -> R.string.settings_language_vietnamese
    }
