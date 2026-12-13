package com.scamchickenwings.todoapp.core.time

import java.time.Clock
import java.time.Instant
import java.time.ZoneId

/** Clock.systemDefaultZone() keeps the zone it was created with; this one follows time zone changes while the app runs. */
object SystemClock : Clock() {
    override fun getZone(): ZoneId = ZoneId.systemDefault()
    override fun withZone(zone: ZoneId): Clock = system(zone)
    override fun instant(): Instant = Instant.now()
}
