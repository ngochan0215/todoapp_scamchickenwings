package com.scamchickenwings.todoapp.ui.reminder

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.ui.components.Banner
import com.scamchickenwings.todoapp.ui.components.BannerTone
import com.scamchickenwings.todoapp.ui.components.SwitchRow
import com.scamchickenwings.todoapp.ui.theme.Spacing

/**
 * The reminder part of the habit and todo forms (S08, S11): the switch, then [fields] and whatever
 * keeps the reminder from showing while it is on. Turning it on asks for notifications if needed (D06).
 */
@Composable
fun ReminderFields(
    on: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ReminderStatusViewModel = hiltViewModel(),
    fields: @Composable ColumnScope.() -> Unit,
) {
    val status by viewModel.status.collectAsStateWithLifecycle()
    val permissions = rememberReminderPermissionFlow(onChanged = viewModel::recheck)
    LifecycleResumeEffect(viewModel) {
        viewModel.recheck()
        onPauseOrDispose {}
    }
    ReminderFields(
        on = on,
        onChange = {
            onChange(it)
            if (it && status?.notificationsAllowed == false && !permissions.notificationsNeedSettings) {
                permissions.askNotifications()
            }
        },
        status = status,
        permissions = permissions,
        onTurnOnAll = { viewModel.setRemindersOn(true) },
        modifier = modifier,
        fields = fields,
    )
}

@Composable
private fun ReminderFields(
    on: Boolean,
    onChange: (Boolean) -> Unit,
    status: ReminderStatus?,
    permissions: ReminderPermissionFlow,
    onTurnOnAll: () -> Unit,
    modifier: Modifier,
    fields: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.x16)) {
        SwitchRow(
            label = stringResource(R.string.reminder),
            checked = on,
            onCheckedChange = onChange,
            icon = R.drawable.ic_bell,
            onForm = true,
        )
        if (!on) return@Column
        fields()
        // One at a time, the one that blocks most first.
        when {
            status == null -> Unit
            !status.remindersOn -> Banner(
                stringResource(R.string.reminder_all_off),
                BannerTone.Info,
                action = stringResource(R.string.reminder_turn_on),
                onAction = onTurnOnAll,
            )
            !status.notificationsAllowed -> Banner(
                stringResource(R.string.reminder_notifications_off),
                BannerTone.Warning,
                action = stringResource(
                    if (permissions.notificationsNeedSettings) R.string.permission_settings else R.string.permission_allow,
                ),
                onAction = permissions.askNotifications,
            )
            !status.exactAlarmsAllowed -> Banner(
                stringResource(R.string.reminder_may_be_late),
                BannerTone.Warning,
                action = stringResource(R.string.permission_allow),
                onAction = permissions.askExactAlarms,
            )
        }
    }
}
