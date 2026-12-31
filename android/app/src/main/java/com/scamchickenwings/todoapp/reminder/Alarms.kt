package com.scamchickenwings.todoapp.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** The alarm clock behind [ReminderScheduler]; a fake in tests. Nothing else sets alarms. */
interface Alarms {
    /** One alarm per reminder: setting it again replaces the one before. */
    fun set(reminderId: Int, triggerAt: Long)

    fun cancel(reminderId: Int)
}

/** D03: AlarmManager, exact when allowed and close to the time when not (D10). */
class SystemAlarms @Inject constructor(
    @ApplicationContext private val context: Context,
    private val permissions: ReminderPermissions,
) : Alarms {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    override fun set(reminderId: Int, triggerAt: Long) =
        alarmManager.setOnTime(triggerAt, operation(reminderId), permissions.exactAlarmsAllowed())

    override fun cancel(reminderId: Int) = alarmManager.cancel(operation(reminderId))

    // The reminder id is the request code, so each reminder has its own PendingIntent (section 4).
    private fun operation(reminderId: Int): PendingIntent = PendingIntent.getBroadcast(
        context,
        reminderId,
        Intent(context, ReminderReceiver::class.java).putExtra(EXTRA_REMINDER_ID, reminderId),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}

/** Exact when [exact] alarms are allowed, close to [triggerAt] when not. */
internal fun AlarmManager.setOnTime(triggerAt: Long, operation: PendingIntent, exact: Boolean) {
    if (exact) {
        try {
            setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, operation)
            return
        } catch (_: SecurityException) {
            // The permission was taken away between the check and the call.
        }
    }
    setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, operation)
}

internal const val EXTRA_REMINDER_ID = "reminder_id"
