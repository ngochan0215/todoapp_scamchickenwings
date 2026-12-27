package com.scamchickenwings.todoapp.data.calendar

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.scamchickenwings.todoapp.data.repository.CalendarRepository
import com.scamchickenwings.todoapp.data.repository.CalendarSyncResult
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/** Sends pending todo changes to Google Calendar (G07). The rules are in [CalendarRepository.sync]. */
@HiltWorker
class CalendarSyncWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val repository: CalendarRepository,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = when (repository.sync()) {
        CalendarSyncResult.DONE -> Result.success()
        CalendarSyncResult.RETRY -> Result.retry()
        CalendarSyncResult.STOPPED -> Result.failure()
    }
}
