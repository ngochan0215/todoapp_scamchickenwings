package com.scamchickenwings.todoapp.reminder

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.scamchickenwings.todoapp.core.time.TodayProvider
import com.scamchickenwings.todoapp.data.repository.SettingsRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.util.concurrent.TimeUnit

/**
 * D09 (L04): compares alarms with the database twice a day, without the app being opened. It repairs
 * what no broadcast reports, such as Android dropping exact alarms when their permission is taken away.
 */
@HiltWorker
class ReconcileWorker
@AssistedInject
constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val reminders: ReminderSync,
    private val settings: SettingsRepository,
    private val todayProvider: TodayProvider,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        reminders.refreshAll()
        settings.setLastReconcileDate(todayProvider.today())
        return Result.success()
    }

    companion object {
        private const val NAME = "reconcile_reminders"

        /** Keeps the run already planned, so opening the app does not push it back. */
        fun schedule(context: Context) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<ReconcileWorker>(12, TimeUnit.HOURS).build(),
            )
        }
    }
}
