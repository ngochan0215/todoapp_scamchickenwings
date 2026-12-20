package com.scamchickenwings.todoapp.ui.todo

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import com.scamchickenwings.todoapp.ui.habit.currentLocale
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** A deadline as the design writes it, "Thu 17 Dec", in the phone's language; with the year when it is not this year. */
@Composable
fun formatDueDate(date: LocalDate, today: LocalDate): String {
    val locale = currentLocale()
    val skeleton = if (date.year == today.year) "EEEdMMM" else "EEEdMMMyyyy"
    return date.format(DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale))
}
