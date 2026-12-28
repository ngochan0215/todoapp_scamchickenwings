package com.scamchickenwings.todoapp.ui

import android.database.SQLException
import android.util.Log
import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.onStart

/**
 * F12: reads a screen's state from the database so that an error becomes the screen's Failed state
 * instead of a crash, and "Try again" ([retry]) reads it afresh.
 */
class DataLoader {
    private val attempts = MutableStateFlow(0)

    fun retry() {
        attempts.value++
    }

    /** A retry shows [loading] again until the first answer. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun <T> load(loading: T, failed: T, source: () -> Flow<T>): Flow<T> =
        attempts.flatMapLatest { attempt ->
            source()
                .onStart { if (attempt > 0) emit(loading) }
                .catch { emit(failed) }
        }
}

/**
 * F12: runs a call to a repository. A database error (a full disk, a damaged file) or a settings file that can't be
 * written gives [failed] instead of a crash; broken rules still go to the caller.
 */
suspend fun <T> dataCall(failed: T, block: suspend () -> T): T =
    try {
        block()
    } catch (e: SQLException) {
        Log.e(TAG, "Database call failed", e)
        failed
    } catch (e: IOException) {
        Log.e(TAG, "Storage call failed", e)
        failed
    }

private const val TAG = "DataCall"
