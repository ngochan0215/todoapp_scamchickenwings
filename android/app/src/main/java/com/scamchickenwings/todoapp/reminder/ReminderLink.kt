package com.scamchickenwings.todoapp.reminder

import android.content.Intent

internal const val EXTRA_HABIT_ID = "habit_id"
internal const val EXTRA_TODO_ID = "todo_id"
private const val EXTRA_FOCUS = "focus"

/** D04: the habit or todo a tapped notification opens, or the focus timer (G04). */
sealed interface ReminderLink {
    data class Habit(val id: Long) : ReminderLink
    data class Todo(val id: Long) : ReminderLink
    data object Focus : ReminderLink

    fun putInto(intent: Intent): Intent = when (this) {
        is Habit -> intent.putExtra(EXTRA_HABIT_ID, id)
        is Todo -> intent.putExtra(EXTRA_TODO_ID, id)
        Focus -> intent.putExtra(EXTRA_FOCUS, true)
    }

    companion object {
        fun of(target: NoticeTarget): ReminderLink = when (target) {
            is NoticeTarget.Habit -> Habit(target.id)
            is NoticeTarget.Todo -> Todo(target.id)
        }

        /** Null for a normal start, and when the app is reopened from Recents with an old notification's intent. */
        fun from(intent: Intent?): ReminderLink? = when {
            intent == null || intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0 -> null
            intent.hasExtra(EXTRA_HABIT_ID) -> Habit(intent.getLongExtra(EXTRA_HABIT_ID, 0))
            intent.hasExtra(EXTRA_TODO_ID) -> Todo(intent.getLongExtra(EXTRA_TODO_ID, 0))
            intent.hasExtra(EXTRA_FOCUS) -> Focus
            else -> null
        }
    }
}
