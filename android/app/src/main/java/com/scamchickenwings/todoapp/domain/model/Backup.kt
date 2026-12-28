package com.scamchickenwings.todoapp.domain.model

import java.time.Instant

/** F13: what a chosen backup holds, shown before it replaces anything. */
data class BackupSummary(val habits: Int, val todos: Int, val categories: Int, val exportedAt: Instant?)

enum class BackupError {
    /** Some other file, or one too large to be a backup. */
    NOT_A_BACKUP,

    /** Made by a newer version of the app, with data this one does not know. */
    NEWER_VERSION,

    /** A backup with parts missing or changed. */
    DAMAGED,

    /** The file could not be opened, read or written. */
    FILE_ACCESS,
}

/** Thrown by BackupRepository; nothing in the app has changed. */
class BackupException(val error: BackupError, cause: Throwable? = null) : Exception("Backup failed: $error", cause)
