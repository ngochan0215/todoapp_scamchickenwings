package com.scamchickenwings.todoapp.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.scamchickenwings.todoapp.MainActivity
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.core.language.inAppLanguage
import com.scamchickenwings.todoapp.data.repository.FocusRepository
import com.scamchickenwings.todoapp.domain.model.FocusPhase
import com.scamchickenwings.todoapp.domain.model.FocusSession
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** G04: the one alarm for the end of the focus timer; a fake in tests. Reminders have their own ([Alarms]). */
interface FocusAlarm {
    fun set(endsAt: Long)

    fun cancel()
}

class SystemFocusAlarm @Inject constructor(
    @ApplicationContext private val context: Context,
    private val permissions: ReminderPermissions,
) : FocusAlarm {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    override fun set(endsAt: Long) = alarmManager.setOnTime(endsAt, operation(), permissions.exactAlarmsAllowed())

    override fun cancel() = alarmManager.cancel(operation())

    private fun operation(): PendingIntent = PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, FocusReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}

@AndroidEntryPoint
class FocusReceiver : BroadcastReceiver() {
    @Inject lateinit var focus: FocusRepository

    override fun onReceive(context: Context, intent: Intent) = runAsync { focus.refresh() }
}

/** Says that a session or its break is over; a fake in tests. */
interface FocusNotifier {
    fun show(session: FocusSession)

    fun cancel()
}

class SystemFocusNotifier @Inject constructor(@ApplicationContext private val context: Context) : FocusNotifier {
    private val manager = NotificationManagerCompat.from(context)

    /** In the language chosen in the app. */
    private val texts get() = context.inAppLanguage()

    override fun show(session: FocusSession) {
        if (!manager.areNotificationsEnabled()) return
        // Its own channel, so the timer can be silenced without the reminders.
        manager.createNotificationChannel(
            NotificationChannelCompat.Builder(CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_HIGH)
                .setName(texts.getString(R.string.focus_title))
                .setDescription(texts.getString(R.string.focus_channel_description))
                .build(),
        )
        val focusOver = session.phase == FocusPhase.FOCUS_OVER
        val text = when {
            !focusOver -> texts.getString(R.string.focus_break_over_body)
            session.count != null && session.targetCount != null ->
                texts.getString(R.string.focus_counted, session.count, session.targetCount)
            else -> texts.getString(R.string.focus_over_body, session.minutes)
        }
        val open = PendingIntent.getActivity(
            context,
            0, // reminder ids start at 1
            ReminderLink.Focus.putInto(Intent(context, MainActivity::class.java))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_clock)
            .setContentTitle(
                if (focusOver) texts.getString(R.string.focus_over_title, session.target.name)
                else texts.getString(R.string.focus_break_over_title),
            )
            .setContentText(text)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        try {
            manager.notify(TAG, 0, notification)
        } catch (_: SecurityException) {
            // The permission was taken away between the check and the call.
        }
    }

    override fun cancel() = manager.cancel(TAG, 0)

    private companion object {
        const val CHANNEL_ID = "focus"

        /** Apart from the reminders, which use their id without a tag. */
        const val TAG = "focus"
    }
}
