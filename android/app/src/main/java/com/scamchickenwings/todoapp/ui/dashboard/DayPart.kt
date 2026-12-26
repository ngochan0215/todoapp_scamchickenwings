package com.scamchickenwings.todoapp.ui.dashboard

import androidx.annotation.StringRes
import com.scamchickenwings.todoapp.R

/** C01: the part of the day the Today greeting names. */
enum class DayPart(@StringRes val greeting: Int) {
    MORNING(R.string.today_greeting_morning),
    AFTERNOON(R.string.today_greeting_afternoon),
    EVENING(R.string.today_greeting_evening);

    companion object {
        /** Morning from 5:00, afternoon from 12:00, evening from 18:00 until 5:00 the next day. */
        fun of(hour: Int): DayPart = when (hour) {
            in 5..11 -> MORNING
            in 12..17 -> AFTERNOON
            else -> EVENING
        }
    }
}
