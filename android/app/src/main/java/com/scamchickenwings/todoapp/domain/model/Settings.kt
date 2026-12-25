package com.scamchickenwings.todoapp.domain.model

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

/** User settings stored in DataStore (section 5). Defaults match the table in the design doc. */
data class Settings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val notificationsEnabled: Boolean = true,
    val defaultRemindTime: LocalTime? = null,
    val weekStartDay: DayOfWeek = DayOfWeek.MONDAY,
    val demoDataLoaded: Boolean = false,
    val lastReconcileDate: LocalDate? = null,
    val lastExportAt: Long? = null,
    val lastExportFormat: ExportFormat? = null,
    /** G01: the last day the user tore off in the evening, so it is offered once a day. */
    val lastTornDate: LocalDate? = null,
) {
    /** What a new reminder starts with. */
    val remindTimeOrDefault: LocalTime get() = defaultRemindTime ?: FALLBACK_REMIND_TIME

    companion object {
        /** Used while the user has not chosen a default time. */
        val FALLBACK_REMIND_TIME: LocalTime = LocalTime.of(8, 0)
    }
}

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class ExportFormat { JSON, CSV }
