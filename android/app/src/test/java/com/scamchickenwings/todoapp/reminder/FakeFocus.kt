package com.scamchickenwings.todoapp.reminder

import com.scamchickenwings.todoapp.data.prefs.SettingsDataStore
import com.scamchickenwings.todoapp.data.repository.FocusRepository
import com.scamchickenwings.todoapp.data.repository.HabitRepository
import com.scamchickenwings.todoapp.domain.model.FocusSession
import java.time.Clock

/** The real focus repository over a fake alarm and a fake notification. */
internal class FakeFocus(store: SettingsDataStore, habits: HabitRepository, clock: Clock) {
    var alarmAt: Long? = null
    val shown = mutableListOf<FocusSession>()

    /** Whether the last one shown is still in the notification shade. */
    var visible = false

    val repository = FocusRepository(
        store,
        habits,
        object : FocusAlarm {
            override fun set(endsAt: Long) {
                alarmAt = endsAt
            }

            override fun cancel() {
                alarmAt = null
            }
        },
        object : FocusNotifier {
            override fun show(session: FocusSession) {
                shown += session
                visible = true
            }

            override fun cancel() {
                visible = false
            }
        },
        clock,
    )
}
