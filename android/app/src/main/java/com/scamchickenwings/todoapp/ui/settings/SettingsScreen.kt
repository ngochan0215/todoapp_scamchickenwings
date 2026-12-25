package com.scamchickenwings.todoapp.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.ui.components.PickerField
import com.scamchickenwings.todoapp.ui.components.RootTopBar
import com.scamchickenwings.todoapp.ui.reminder.ReminderStatusViewModel
import com.scamchickenwings.todoapp.ui.theme.Spacing

/** S06, for now only the way to S13. The other settings come with F10. */
@Composable
fun SettingsRoute(onOpenPermissions: () -> Unit, viewModel: ReminderStatusViewModel = hiltViewModel()) {
    val status by viewModel.status.collectAsStateWithLifecycle()
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.screenMargin),
    ) {
        RootTopBar(title = stringResource(R.string.nav_settings))
        PickerField(
            icon = R.drawable.ic_bell,
            label = stringResource(R.string.permissions_title),
            value = when (status?.remindersOn) {
                true -> stringResource(R.string.setting_on)
                false -> stringResource(R.string.setting_off)
                null -> ""
            },
            onClick = onOpenPermissions,
        )
    }
}
