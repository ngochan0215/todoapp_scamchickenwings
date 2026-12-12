package com.scamchickenwings.todoapp.core.util

import java.time.DayOfWeek

/** 7-bit mask of weekdays: bit 0 = Monday … bit 6 = Sunday (matches DayOfWeek.value - 1). */
object DaysMask {
    const val EVERY_DAY = 127

    fun bitOf(day: DayOfWeek): Int = 1 shl (day.value - 1)

    fun contains(mask: Int, day: DayOfWeek): Boolean = mask and bitOf(day) != 0

    fun of(days: Collection<DayOfWeek>): Int = days.fold(0) { mask, day -> mask or bitOf(day) }

    fun toDays(mask: Int): Set<DayOfWeek> = DayOfWeek.entries.filterTo(LinkedHashSet()) { contains(mask, it) }

    fun isValid(mask: Int): Boolean = mask in 1..EVERY_DAY
}
