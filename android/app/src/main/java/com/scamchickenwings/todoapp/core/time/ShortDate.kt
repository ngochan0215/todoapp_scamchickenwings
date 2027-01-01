package com.scamchickenwings.todoapp.core.time

import android.text.format.DateFormat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** "Thu 17 Dec" in the order of [locale]. In Vietnamese "T5 17/12", as the design writes it: Android's own "Th 5, 17 thg 12" is long for a tag. */
fun shortDate(date: LocalDate, locale: Locale, withYear: Boolean = false): String {
    if (locale.language == "vi") {
        val weekday = if (date.dayOfWeek == DayOfWeek.SUNDAY) "CN" else "T${date.dayOfWeek.value + 1}"
        return "$weekday ${date.dayOfMonth}/${date.monthValue}" + if (withYear) "/${date.year}" else ""
    }
    val skeleton = if (withYear) "EEEdMMMyyyy" else "EEEdMMM"
    return date.format(DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale))
}
