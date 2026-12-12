package com.scamchickenwings.todoapp.data.local

import androidx.room.TypeConverter
import com.scamchickenwings.todoapp.core.time.DateTimeText
import java.time.LocalDate
import java.time.LocalTime

/** Room stores LocalDate and LocalTime as TEXT in the DateTimeText formats. */
class Converters {
    @TypeConverter fun dateToText(date: LocalDate?): String? = date?.let(DateTimeText::formatDate)
    @TypeConverter fun textToDate(text: String?): LocalDate? = text?.let(DateTimeText::parseDate)
    @TypeConverter fun timeToText(time: LocalTime?): String? = time?.let(DateTimeText::formatTime)
    @TypeConverter fun textToTime(text: String?): LocalTime? = text?.let(DateTimeText::parseTime)
}
