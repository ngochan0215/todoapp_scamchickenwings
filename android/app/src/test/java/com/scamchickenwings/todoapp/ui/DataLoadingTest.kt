package com.scamchickenwings.todoapp.ui

import android.database.sqlite.SQLiteException
import com.scamchickenwings.todoapp.domain.model.TodoError
import com.scamchickenwings.todoapp.domain.model.TodoRuleException
import java.io.IOException
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** F12 */
@RunWith(RobolectricTestRunner::class)
class DataLoadingTest {
    @Test fun `a read that fails gives the failed state, and trying again reads afresh`() = runBlocking {
        val loader = DataLoader()
        var broken = true
        val states = mutableListOf<String>()
        val job = launch {
            loader.load("loading", "failed") {
                flow {
                    if (broken) throw SQLiteException("disk I/O error")
                    emit("data")
                }
            }.take(3).toList(states)
        }
        while (states.isEmpty()) yield()
        broken = false
        loader.retry()
        job.join()
        assertEquals(listOf("failed", "loading", "data"), states)
    }

    @Test fun `a failed write gives its answer instead of a crash`() = runBlocking {
        assertEquals("failed", dataCall("failed") { throw SQLiteException("database or disk is full") })
        assertEquals("failed", dataCall("failed") { throw IOException() })
        assertEquals("saved", dataCall("failed") { "saved" })
    }

    @Test fun `a broken rule still reaches the caller`() {
        assertThrows(TodoRuleException::class.java) {
            runBlocking { dataCall("failed") { throw TodoRuleException(TodoError.NOT_FOUND) } }
        }
    }
}
