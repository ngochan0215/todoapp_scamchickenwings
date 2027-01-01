package com.scamchickenwings.todoapp.reminder

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.text.format.DateFormat
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.scamchickenwings.todoapp.MainActivity
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.core.language.inAppLanguage
import com.scamchickenwings.todoapp.core.time.shortDate
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

internal const val REMINDER_CHANNEL_ID = "reminders"

/** One reminder to show: the habit's name or the todo's title, and what it is about. */
data class ReminderNotice(val reminderId: Int, val title: String, val target: NoticeTarget)

sealed interface NoticeTarget {
    /** [date] is the day it was shown for: "Check in" only counts for that day (D13). */
    data class Habit(val id: Long, val date: LocalDate, val count: Int, val targetCount: Int) : NoticeTarget
    data class Todo(val id: Long, val dueDate: LocalDate?, val dueTime: LocalTime?) : NoticeTarget
}

/** Shows and removes reminder notifications; a fake in tests. */
interface ReminderNotifier {
    fun show(notice: ReminderNotice)

    fun cancel(reminderId: Int)
}

/** N01. The reminder id is the notification id, so a reminder never shows twice at once. */
class SystemReminderNotifier @Inject constructor(@ApplicationContext private val context: Context) : ReminderNotifier {
    private val manager = NotificationManagerCompat.from(context)

    /** In the language chosen in the app. */
    private val texts get() = context.inAppLanguage()

    /** D11: without a channel Android 8+ shows nothing. Creating it again changes nothing. */
    fun createChannel() {
        manager.createNotificationChannel(
            NotificationChannelCompat.Builder(REMINDER_CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_HIGH)
                .setName(texts.getString(R.string.reminder_channel))
                .setDescription(texts.getString(R.string.reminder_channel_description))
                .build(),
        )
    }

    override fun show(notice: ReminderNotice) {
        if (!manager.areNotificationsEnabled()) return
        createChannel()
        val target = notice.target
        val done = when (target) {
            is NoticeTarget.Habit ->
                if (target.targetCount > 1) texts.getString(R.string.habit_add_one, target.count, target.targetCount)
                else texts.getString(R.string.check_in_action)
            is NoticeTarget.Todo -> texts.getString(R.string.todo_mark_done)
        }
        val notification = NotificationCompat.Builder(context, REMINDER_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_bell)
            .setContentTitle(notice.title)
            .setContentText(text(target))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openIntent(notice))
            .addAction(0, done, actionIntent(ACTION_COMPLETE, notice))
            .addAction(0, texts.getString(R.string.reminder_snooze), actionIntent(ACTION_SNOOZE, notice))
            .build()
        try {
            manager.notify(notice.reminderId, notification)
        } catch (_: SecurityException) {
            // The permission was taken away between the check and the call.
        }
    }

    override fun cancel(reminderId: Int) = manager.cancel(reminderId)

    private fun text(target: NoticeTarget): String = when (target) {
        is NoticeTarget.Habit -> texts.getString(R.string.reminder_habit_text)
        is NoticeTarget.Todo -> {
            val today = LocalDate.now()
            val date = target.dueDate
            val time = target.dueTime?.let { it.format(DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a", locale)) }
            when {
                date == null -> texts.getString(R.string.reminder_todo_text)
                date == today && time != null -> texts.getString(R.string.reminder_due, texts.getString(R.string.todo_due_today_at, time))
                date == today -> texts.getString(R.string.reminder_due, texts.getString(R.string.todo_due_today))
                else -> {
                    val day = shortDate(date, locale)
                    texts.getString(
                        R.string.reminder_due,
                        if (time == null) day else texts.getString(R.string.todo_due_on_at, day, time),
                    )
                }
            }
        }
    }

    private val locale: Locale get() = texts.resources.configuration.locales[0]

    /** D04: the notification opens S07 or S10; [MainActivity] puts Today under it. */
    private fun openIntent(notice: ReminderNotice): PendingIntent = PendingIntent.getActivity(
        context,
        notice.reminderId,
        ReminderLink.of(notice.target).putInto(Intent(context, MainActivity::class.java))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun actionIntent(action: String, notice: ReminderNotice): PendingIntent {
        val intent = Intent(context, ReminderActionReceiver::class.java)
            .setAction(action)
            .putExtra(EXTRA_REMINDER_ID, notice.reminderId)
        when (val target = notice.target) {
            is NoticeTarget.Habit -> intent
                .putExtra(EXTRA_HABIT_ID, target.id)
                .putExtra(EXTRA_LOG_DATE, target.date.toEpochDay())
            is NoticeTarget.Todo -> intent.putExtra(EXTRA_TODO_ID, target.id)
        }
        return PendingIntent.getBroadcast(
            context,
            notice.reminderId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
