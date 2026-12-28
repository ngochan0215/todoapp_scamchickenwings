package com.scamchickenwings.todoapp.reminder

import com.scamchickenwings.todoapp.data.local.AppDatabase
import com.scamchickenwings.todoapp.data.prefs.SettingsDataStore
import com.scamchickenwings.todoapp.data.repository.InMemoryDataStore
import com.scamchickenwings.todoapp.data.repository.ReminderRepository
import java.time.Clock

/** The real scheduler and repository over a fake alarm clock and a fake notification shade. */
internal class FakeReminders(db: AppDatabase, clock: Clock) {
    /** Reminder id to trigger time, like AlarmManager keeps them. */
    val alarms = mutableMapOf<Int, Long>()

    /** What is in the notification shade now, by reminder id. */
    val visible = mutableMapOf<Int, ReminderNotice>()

    /** Everything shown so far, in order. */
    val shown = mutableListOf<ReminderNotice>()

    val settings = SettingsDataStore(InMemoryDataStore())

    val notifier = object : ReminderNotifier {
        override fun show(notice: ReminderNotice) {
            visible[notice.reminderId] = notice
            shown += notice
        }

        override fun cancel(reminderId: Int) {
            visible -= reminderId
        }
    }

    val scheduler = ReminderScheduler(
        db,
        settings,
        object : Alarms {
            override fun set(reminderId: Int, triggerAt: Long) {
                alarms[reminderId] = triggerAt
            }

            override fun cancel(reminderId: Int) {
                alarms -= reminderId
            }
        },
        notifier,
        clock,
    )

    val repository = ReminderRepository(db, scheduler, clock)
}
