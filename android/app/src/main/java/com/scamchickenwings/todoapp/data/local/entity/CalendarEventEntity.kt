package com.scamchickenwings.todoapp.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate
import java.time.LocalTime

/**
 * Table calendar_events (G07, G08): which Google Calendar event shows which todo or habit. Exactly one
 * of habit_id and todo_id is non-NULL.
 *
 * There are no foreign keys on purpose: the row must outlive a deleted todo until its event is deleted
 * from Google Calendar too.
 */
@Entity(
    tableName = "calendar_events",
    indices = [
        Index(value = ["todo_id"], unique = true),
        Index(value = ["habit_id"]), // not unique: a schedule change ends one event and starts another (G08)
    ],
)
data class CalendarEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "habit_id") val habitId: Long? = null,
    @ColumnInfo(name = "todo_id") val todoId: Long? = null,
    /** Made by the app, so sending an event again after a lost answer cannot create a second one. */
    @ColumnInfo(name = "google_event_id") val googleEventId: String,
    /**
     * The event as Google last confirmed it. NULL: never confirmed, but it may have arrived. A
     * difference from the todo as it is now is a change still to send.
     */
    @ColumnInfo(name = "sent_content") val sentContent: String? = null,
    /**
     * G08, for habits only: the repeating event as it should be. Kept here because the habit itself only
     * knows its present days and times, and an event that has ended must stay as it was.
     */
    val title: String? = null,
    @ColumnInfo(name = "start_date") val startDate: LocalDate? = null,
    /** The last day it repeats; NULL while it goes on. */
    @ColumnInfo(name = "until_date") val untilDate: LocalDate? = null,
    @ColumnInfo(name = "days_mask") val daysMask: Int? = null,
    @ColumnInfo(name = "start_time") val startTime: LocalTime? = null,
    @ColumnInfo(name = "end_time") val endTime: LocalTime? = null,
)
