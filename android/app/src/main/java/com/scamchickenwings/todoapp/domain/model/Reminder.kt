package com.scamchickenwings.todoapp.domain.model

import java.io.Serializable
import java.time.LocalDateTime
import java.time.LocalTime

/** D01: a habit is reminded at [time] (local) on each of its habit days. Off keeps the time for later. */
data class HabitReminder(val time: LocalTime, val enabled: Boolean = true) : Serializable

/** D02: a todo is reminded once, at [at] (local, whole minutes). Off keeps the date and time for later. */
data class TodoReminder(val at: LocalDateTime, val enabled: Boolean = true) : Serializable
