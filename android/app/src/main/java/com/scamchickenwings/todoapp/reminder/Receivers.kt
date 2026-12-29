package com.scamchickenwings.todoapp.reminder

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.scamchickenwings.todoapp.data.repository.FocusRepository
import com.scamchickenwings.todoapp.data.repository.HabitRepository
import com.scamchickenwings.todoapp.data.repository.TodoRepository
import com.scamchickenwings.todoapp.domain.model.HabitRuleException
import com.scamchickenwings.todoapp.domain.model.TodoRuleException
import dagger.hilt.android.AndroidEntryPoint
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

internal const val ACTION_COMPLETE = "com.scamchickenwings.todoapp.reminder.COMPLETE"
internal const val ACTION_SNOOZE = "com.scamchickenwings.todoapp.reminder.SNOOZE"
internal const val EXTRA_LOG_DATE = "log_date"

/** D03, D12: the alarm of one reminder. */
@AndroidEntryPoint
class ReminderReceiver : BroadcastReceiver() {
    @Inject lateinit var scheduler: ReminderScheduler

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra(EXTRA_REMINDER_ID, 0)
        runAsync { scheduler.onAlarm(id) }
    }
}

/**
 * Sets every alarm again when Android has dropped them or their times have moved: after a reboot or an
 * app update (D08), a clock or time zone change (D14), and when exact alarms are allowed (D15).
 */
@AndroidEntryPoint
class ReminderRestoreReceiver : BroadcastReceiver() {
    @Inject lateinit var scheduler: ReminderScheduler
    @Inject lateinit var focus: FocusRepository

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action in ACTIONS) {
            runAsync {
                scheduler.refreshAll()
                focus.refresh()
            }
        }
    }

    private companion object {
        // Only compared by name: older versions never send the exact alarm action.
        @SuppressLint("InlinedApi")
        val ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
        )
    }
}

/** D13: the notification's "Check in" or "Mark as done", and "Snooze 10 min". */
@AndroidEntryPoint
class ReminderActionReceiver : BroadcastReceiver() {
    @Inject lateinit var scheduler: ReminderScheduler
    @Inject lateinit var notifier: ReminderNotifier
    @Inject lateinit var habits: HabitRepository
    @Inject lateinit var todos: TodoRepository

    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.getIntExtra(EXTRA_REMINDER_ID, 0)
        // At once, so a second tap has nothing to hit.
        notifier.cancel(reminderId)
        when (intent.action) {
            ACTION_SNOOZE -> runAsync { scheduler.snooze(reminderId) }
            ACTION_COMPLETE -> runAsync { complete(intent) }
        }
    }

    private suspend fun complete(intent: Intent) {
        try {
            if (intent.hasExtra(EXTRA_HABIT_ID)) {
                // The repository refuses any day but today, so yesterday's notification checks in nothing.
                val date = LocalDate.ofEpochDay(intent.getLongExtra(EXTRA_LOG_DATE, 0))
                habits.checkIn(intent.getLongExtra(EXTRA_HABIT_ID, 0), date)
            } else {
                todos.setDone(intent.getLongExtra(EXTRA_TODO_ID, 0), true)
            }
        } catch (_: HabitRuleException) {
            // Another day, deleted or no longer due: the notification is gone and nothing changes.
        } catch (_: TodoRuleException) {
            // Deleted in the meantime.
        }
    }
}

/** Keeps the process alive until [block] ends; a failure is logged, and the daily check sets things right. */
internal fun BroadcastReceiver.runAsync(block: suspend () -> Unit) {
    val pending = goAsync()
    CoroutineScope(Dispatchers.Default).launch {
        try {
            block()
        } catch (e: Exception) {
            Log.e("Reminders", "Reminder broadcast failed", e)
        } finally {
            pending.finish()
        }
    }
}
