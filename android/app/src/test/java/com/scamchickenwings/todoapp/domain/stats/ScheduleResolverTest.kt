package com.scamchickenwings.todoapp.domain.stats

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduleResolverTest {
    private val first = schedule(dec(1), MON_WED_FRI)
    private val second = schedule(dec(14))
    private val resolver = ScheduleResolver(listOf(second, first))

    @Test
    fun `each date uses the latest row that started on or before it`() {
        assertNull(resolver.on(dec(1).minusDays(1)))
        assertEquals(first, resolver.on(dec(1)))
        assertEquals(first, resolver.on(dec(13)))
        assertEquals(second, resolver.on(dec(14)))
        assertEquals(second, resolver.on(dec(31)))
    }

    @Test
    fun `scheduled days follow the row in effect`() {
        assertFalse(resolver.isScheduled(dec(8))) // Tuesday under Mon/Wed/Fri
        assertTrue(resolver.isScheduled(dec(9))) // Wednesday
        assertTrue(resolver.isScheduled(dec(15))) // Tuesday under every day
    }

    @Test
    fun `byHabit splits the rows of many habits`() {
        val other = schedule(dec(5), habitId = 2)
        val byHabit = ScheduleResolver.byHabit(listOf(first, other, second))
        assertEquals(second, byHabit.getValue(1).on(dec(20)))
        assertEquals(other, byHabit.getValue(2).on(dec(20)))
    }
}
