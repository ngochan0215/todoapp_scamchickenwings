package com.scamchickenwings.todoapp.core.time

import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

/** The only source of today's date, so tests can set it. F11 will add a Flow that updates at midnight. */
class TodayProvider @Inject constructor(private val clock: Clock) {
    fun today(): LocalDate = LocalDate.now(clock)
}
