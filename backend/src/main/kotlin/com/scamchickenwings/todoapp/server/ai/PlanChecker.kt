package com.scamchickenwings.todoapp.server.ai

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeParseException

/**
 * Makes the AI's answer fit the app's own rules (TodoDraft and HabitDraft there). Something small is
 * corrected, such as a title that is too long; a wrong date is taken away, not guessed; an item that
 * makes no sense without the wrong part is dropped.
 */
object PlanChecker {
    const val MAX_TODOS = 15
    const val MAX_HABITS = 5
    private const val MAX_ASSUMPTIONS = 3
    private const val MAX_TITLE = 100
    private const val MAX_NAME = 50
    private const val MAX_DESCRIPTION = 200
    private const val MAX_TIMES_PER_DAY = 99
    private const val MAX_YEARS_AHEAD = 5L
    private const val DEFAULT_ICON = "star"
    private val ICONS = setOf(
        "book-open", "dumbbell", "droplets", "languages", DEFAULT_ICON, "moon", "notebook-pen", "flame",
        "list-checks", "clock", "house", "chart-column",
    )

    /** Throws [PlanException] when nothing usable is left. */
    fun check(raw: RawPlan, today: LocalDate): PlanDraft {
        val todos = raw.todos.mapNotNull { it.check(today) }.distinctBy { it.title.lowercase() }.take(MAX_TODOS)
        val habits = raw.habits.mapNotNull { it.check() }.distinctBy { it.name.lowercase() }.take(MAX_HABITS)
        if (todos.isEmpty() && habits.isEmpty()) {
            val question = raw.question?.clean(MAX_DESCRIPTION)
            throw PlanException(if (question != null) PlanError.GOAL_TOO_VAGUE else PlanError.AI_UNAVAILABLE, question)
        }
        return PlanDraft(
            category = if (todos.isEmpty()) null else PlanCategory(
                name = raw.category?.name?.clean(MAX_NAME) ?: todos.first().title.cut(MAX_NAME),
                icon = icon(raw.category?.icon),
            ),
            assumptions = raw.assumptions.mapNotNull { it.clean(MAX_DESCRIPTION) }.take(MAX_ASSUMPTIONS),
            todos = todos,
            habits = habits,
        )
    }

    private fun RawTodo.check(today: LocalDate): PlanTodo? {
        val date = dueDate.parse(LocalDate::parse)?.takeIf { it >= today && it <= today.plusYears(MAX_YEARS_AHEAD) }
        return PlanTodo(
            title = title.clean(MAX_TITLE) ?: return null,
            description = description?.clean(MAX_DESCRIPTION),
            dueDate = date,
            // The app counts in minutes. A time that has already passed today is for the app to notice.
            dueTime = if (date == null) null else dueTime.parse(LocalTime::parse)?.withSecond(0)?.withNano(0),
            priority = PlanPriority.entries.firstOrNull { it.name == priority } ?: PlanPriority.medium,
        )
    }

    private fun RawHabit.check(): PlanHabit? {
        val days = weekdays.filter { it in 1..7 }.distinct().sorted()
        if (days.isEmpty()) return null
        return PlanHabit(
            name = name.clean(MAX_NAME) ?: return null,
            description = description?.clean(MAX_DESCRIPTION),
            icon = icon(icon),
            weekdays = days,
            timesPerDay = timesPerDay.coerceIn(1, MAX_TIMES_PER_DAY),
        )
    }

    private fun icon(key: String?) = key?.takeIf { it in ICONS } ?: DEFAULT_ICON

    private fun <T> String?.parse(read: (CharSequence) -> T): T? = try {
        this?.let { read(it.trim()) }
    } catch (_: DateTimeParseException) {
        null
    }

    /** On one line, at most [max] characters; null when nothing is left. */
    private fun String.clean(max: Int): String? = replace(WHITESPACE, " ").trim().ifEmpty { null }?.cut(max)

    /** Cut after a whole word, with "…". */
    private fun String.cut(max: Int): String {
        if (length <= max) return this
        val room = take(max - 1).let { if (it.last().isHighSurrogate()) it.dropLast(1) else it }
        val lastSpace = room.lastIndexOf(' ')
        return (if (lastSpace > max / 2) room.take(lastSpace) else room).trimEnd() + "…"
    }

    private val WHITESPACE = Regex("\\s+")
}
