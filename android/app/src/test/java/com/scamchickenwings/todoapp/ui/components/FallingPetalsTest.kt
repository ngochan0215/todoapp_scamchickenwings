package com.scamchickenwings.todoapp.ui.components

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** G12, G13 */
class FallingPetalsTest {
    @Test fun `each petal falls once from top to bottom, then starts again`() {
        for (petal in Petals) {
            val steps = List(1_000) { petal.fallen(it / 1_000f) }
            assertTrue(steps.all { it in 0f..1f })
            assertEquals(1, steps.zipWithNext().count { (a, b) -> b < a })
        }
    }

    @Test fun `the loop has no jump, except at the top where the petal is out of sight`() {
        for (petal in Petals) {
            val end = petal.fallen(0.9999f)
            val again = petal.fallen(0f)
            assertEquals(end, again, 0.001f)
            assertEquals(petal.swayDp(end), petal.swayDp(again), 0.1f)
            assertEquals(petal.turn(end), petal.turn(again), 0.5f)
        }
    }

    @Test fun `petals are spread out`() {
        val starts = Petals.map { it.start }.sorted()
        assertTrue(starts.zipWithNext().all { (a, b) -> abs(b - a) >= 0.05f })
    }
}
