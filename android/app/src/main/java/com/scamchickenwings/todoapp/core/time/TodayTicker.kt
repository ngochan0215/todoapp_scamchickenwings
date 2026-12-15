package com.scamchickenwings.todoapp.core.time

import java.time.Clock
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onStart

/**
 * F11: today's date as a Flow, so open screens move on to the next day without a restart.
 *
 * It emits today on collection, again at each midnight, and after the clock or time zone changes.
 * "On resume" comes from collection itself: screens collect only while visible
 * (collectAsStateWithLifecycle, then WhileSubscribed), so coming back starts it again with a fresh
 * date. A one-off read for a rule, as in the repositories, stays [TodayProvider.today].
 */
class TodayTicker @Inject constructor(private val clock: Clock, private val changes: TimeChanges) {
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observe(): Flow<LocalDate> =
        changes.observe()
            .onStart { emit(Unit) }
            // A change restarts the wait, because midnight may have moved with the time zone.
            .flatMapLatest {
                flow {
                    while (true) {
                        emit(LocalDate.now(clock))
                        delay(millisUntilNextDay(ZonedDateTime.now(clock)))
                    }
                }
            }
            .distinctUntilChanged()
}

/**
 * Milliseconds from [now] to the start of the next day in its zone, at least 1. A day that starts
 * at 01:00 after a daylight-saving jump is handled by atStartOfDay.
 */
fun millisUntilNextDay(now: ZonedDateTime): Long {
    val next = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)
    return Duration.between(now, next).toMillis().coerceAtLeast(1)
}
