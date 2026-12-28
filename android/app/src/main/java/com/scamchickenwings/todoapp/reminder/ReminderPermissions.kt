package com.scamchickenwings.todoapp.reminder

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** What the phone lets reminders do right now. The user can change both in system settings at any time. */
class ReminderPermissions @Inject constructor(@ApplicationContext private val context: Context) {

    /** D06: the notification permission (Android 13+), the app's switch and the reminder channel's switch. */
    fun notificationsAllowed(): Boolean {
        val manager = NotificationManagerCompat.from(context)
        val channel = manager.getNotificationChannel(REMINDER_CHANNEL_ID)
        return manager.areNotificationsEnabled() && channel?.importance != NotificationManager.IMPORTANCE_NONE
    }

    /** D10: denied by default on Android 14+; always allowed before Android 12. */
    fun exactAlarmsAllowed(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
}
