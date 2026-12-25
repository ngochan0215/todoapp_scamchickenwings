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
import com.scamchickenwings.todoapp.ui.components.RootTopBar
import com.scamchickenwings.todoapp.ui.components.SettingsRow
import com.scamchickenwings.todoapp.ui.components.detailCard
import com.scamchickenwings.todoapp.ui.theme.Spacing
import com.scamchickenwings.todoapp.ui.theme.TodoTheme

@Composable
fun SettingsRoute(onOpenCalendar: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val calendar by viewModel.calendar.collectAsStateWithLifecycle()
    SettingsScreen(calendar, onOpenCalendar)
}

/** S06. For now only Google Calendar; the other groups of the design come with step 7 (F10). */
@Composable
fun SettingsScreen(calendar: CalendarStatus?, onOpenCalendar: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.screenMargin)
            .padding(bottom = Spacing.x24),
    ) {
        RootTopBar(stringResource(R.string.nav_settings))
        Column(Modifier.padding(top = Spacing.x8), verticalArrangement = Arrangement.spacedBy(Spacing.x8)) {
            Text(
                stringResource(R.string.settings_your_data).toUpperCase(Locale.current),
                modifier = Modifier.semantics { heading() },
                style = TodoTheme.type.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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
