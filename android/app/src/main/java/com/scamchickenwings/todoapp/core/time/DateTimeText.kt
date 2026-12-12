package com.scamchickenwings.todoapp.core.time

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * Date and time formats used when saving to the database and DataStore:
 * dates are yyyy-MM-dd and times are HH:mm, always zero-padded so string comparison gives the right order.
 */
object DateTimeText {
    private val DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    fun formatDate(date: LocalDate): String = date.format(DATE)
    fun parseDate(text: String): LocalDate = LocalDate.parse(text, DATE)

    // Drops seconds: reminders and deadlines only have minute precision
    fun formatTime(time: LocalTime): String = time.format(TIME)
    fun parseTime(text: String): LocalTime = LocalTime.parse(text, TIME)
}
