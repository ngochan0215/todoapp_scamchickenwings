package com.scamchickenwings.todoapp.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.ui.components.BackTopBar
import com.scamchickenwings.todoapp.ui.components.SwitchRow
import com.scamchickenwings.todoapp.ui.components.TextActionButton
import com.scamchickenwings.todoapp.ui.components.detailCard
import com.scamchickenwings.todoapp.ui.reminder.ReminderPermissionFlow
import com.scamchickenwings.todoapp.ui.reminder.ReminderStatus
import com.scamchickenwings.todoapp.ui.reminder.ReminderStatusViewModel
import com.scamchickenwings.todoapp.ui.reminder.rememberReminderPermissionFlow
import com.scamchickenwings.todoapp.ui.theme.Spacing
import com.scamchickenwings.todoapp.ui.theme.TodoTheme

/** S13 (F04): the master switch for reminders (D05) and the two permissions they need (D06, D10). */
@Composable
fun PermissionsRoute(onBack: () -> Unit, viewModel: ReminderStatusViewModel = hiltViewModel()) {
    val status by viewModel.status.collectAsStateWithLifecycle()
    val permissions = rememberReminderPermissionFlow(onChanged = viewModel::recheck)
    LifecycleResumeEffect(viewModel) {
        viewModel.recheck()
        onPauseOrDispose {}
    }
    PermissionsScreen(status, permissions, onBack, viewModel::setRemindersOn)
}

@Composable
fun PermissionsScreen(
    status: ReminderStatus?,
    permissions: ReminderPermissionFlow,
    onBack: () -> Unit,
    onRemindersOn: (Boolean) -> Unit,
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        // The app's Scaffold already pads for the system bars.
        contentWindowInsets = WindowInsets(0),
        topBar = { BackTopBar(onBack = onBack, title = stringResource(R.string.permissions_title)) },
    ) { padding ->
        if (status == null) return@Scaffold
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.screenMargin, vertical = Spacing.x8),
            verticalArrangement = Arrangement.spacedBy(Spacing.x16),
        ) {
            SwitchRow(
                label = stringResource(R.string.permissions_all_reminders),
                checked = status.remindersOn,
                onCheckedChange = onRemindersOn,
                icon = R.drawable.ic_bell,
                support = stringResource(
                    if (status.remindersOn) R.string.permissions_all_on else R.string.permissions_all_off,
                ),
            )
            PermissionCard(
                title = R.string.permissions_notifications,
                body = R.string.permissions_notifications_body,
                allowed = status.notificationsAllowed,
                action = if (permissions.notificationsNeedSettings) R.string.permission_open_settings else R.string.permission_allow_notifications,
                onAction = permissions.askNotifications,
            )
            PermissionCard(
                title = R.string.permissions_exact,
                body = R.string.permissions_exact_body,
                allowed = status.exactAlarmsAllowed,
                action = R.string.permission_allow_exact,
                onAction = permissions.askExactAlarms,
            )
        }
    }
}

/** One permission: what it is for, "Allowed" or "Not allowed" with an icon, and the way to allow it. */
@Composable
private fun PermissionCard(
    @StringRes title: Int,
    @StringRes body: Int,
    allowed: Boolean,
    @StringRes action: Int,
    onAction: () -> Unit,
) {
    val color = if (allowed) TodoTheme.colors.doneFg else TodoTheme.colors.attentionFg
    Column(
        Modifier
            .detailCard()
            .padding(horizontal = Spacing.x16)
            .padding(top = Spacing.x16, bottom = if (allowed) Spacing.x16 else Spacing.x4),
        verticalArrangement = Arrangement.spacedBy(Spacing.x4),
    ) {
        Column(Modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(Spacing.x4)) {
            Text(stringResource(title), style = TodoTheme.type.headingSection, color = MaterialTheme.colorScheme.onSurface)
            Row(
                Modifier.fillMaxWidth().heightIn(min = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(Spacing.x8),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painterResource(if (allowed) R.drawable.ic_check else R.drawable.ic_triangle_alert),
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    stringResource(if (allowed) R.string.permission_allowed else R.string.permission_not_allowed),
                    style = TodoTheme.type.labelDefault,
                    color = color,
                )
            }
            Text(stringResource(body), style = TodoTheme.type.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (!allowed) TextActionButton(stringResource(action), onAction)
    }
}
