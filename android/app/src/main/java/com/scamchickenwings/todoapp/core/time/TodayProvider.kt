package com.scamchickenwings.todoapp.core.time

import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import javax.inject.Inject

/** The only source of today's date, so tests can set it. Screens that stay open use [TodayTicker]. */
class TodayProvider @Inject constructor(private val clock: Clock) {
    fun today(): LocalDate = LocalDate.now(clock)

    fun now(): LocalDateTime = LocalDateTime.now(clock)
}
