package com.scamchickenwings.todoapp.ui.reminder

import android.Manifest
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.content.PermissionChecker
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.ui.components.InfoDialog

// Only asked for on Android 13 and later: canAskForNotifications().
@SuppressLint("InlinedApi")
private const val NOTIFICATIONS = Manifest.permission.POST_NOTIFICATIONS

/** Asks for the two permissions, each after a dialog that says why (P02, P03). */
class ReminderPermissionFlow(
    /** Android no longer shows its own question, so only the system settings can turn notifications on. */
    val notificationsNeedSettings: Boolean,
    val askNotifications: () -> Unit,
    val askExactAlarms: () -> Unit,
)

@Composable
fun rememberReminderPermissionFlow(onChanged: () -> Unit): ReminderPermissionFlow {
    val context = LocalContext.current
    val activity = LocalActivity.current
    var dialog by rememberSaveable { mutableStateOf<PermissionDialog?>(null) }
    var refused by rememberSaveable { mutableStateOf(false) }

    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        // Refused with "don't ask again" (or the second refusal): asking again would do nothing.
        refused = !granted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && activity != null &&
            !ActivityCompat.shouldShowRequestPermissionRationale(activity, NOTIFICATIONS)
        onChanged()
    }

    when (dialog) {
        PermissionDialog.Notifications -> InfoDialog(
            title = stringResource(R.string.permission_notifications_title),
            body = stringResource(R.string.permission_notifications_body),
            confirm = stringResource(R.string.permission_continue),
            onConfirm = {
                dialog = null
                request.launch(NOTIFICATIONS)
            },
            onDismiss = { dialog = null },
        )
        PermissionDialog.ExactAlarms -> InfoDialog(
            title = stringResource(R.string.permission_exact_title),
            body = stringResource(R.string.permission_exact_body),
            confirm = stringResource(R.string.permission_open_settings),
            onConfirm = {
                dialog = null
                context.openExactAlarmSettings()
            },
            onDismiss = { dialog = null },
        )
        null -> Unit
    }

    // Allowed for the app but still off: the app's or the channel's own switch, which only settings has.
    val needSettings = refused || !context.canAskForNotifications()
    return ReminderPermissionFlow(
        notificationsNeedSettings = needSettings,
        askNotifications = {
            if (needSettings) context.openNotificationSettings() else dialog = PermissionDialog.Notifications
        },
        askExactAlarms = { dialog = PermissionDialog.ExactAlarms },
    )
}

private enum class PermissionDialog { Notifications, ExactAlarms }

private fun Context.canAskForNotifications(): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(this, NOTIFICATIONS) != PermissionChecker.PERMISSION_GRANTED

private fun Context.openNotificationSettings() = open(
    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName),
)

// Only reached when canScheduleExactAlarms() is false, which needs Android 12.
@SuppressLint("InlinedApi")
private fun Context.openExactAlarmSettings() =
    open(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, packageUri()))

/** Some phones leave a settings page out; the app's own page always exists. */
private fun Context.open(intent: Intent) {
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri()))
    }
}

private fun Context.packageUri(): Uri = Uri.fromParts("package", packageName, null)
