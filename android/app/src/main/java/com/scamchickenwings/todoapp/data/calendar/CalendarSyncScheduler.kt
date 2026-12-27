package com.scamchickenwings.todoapp.data.calendar

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import androidx.core.content.getSystemService
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.scamchickenwings.todoapp.data.prefs.SettingsDataStore
import com.scamchickenwings.todoapp.domain.model.CalendarActivity
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first

/** Runs the calendar sync in the background, once there is a network. */
interface CalendarSyncScheduler {
    /** Does nothing while Google Calendar is not connected. */
    suspend fun requestSync()

    fun cancel()

    fun observeActivity(): Flow<CalendarActivity>
}

class WorkManagerCalendarSyncScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val store: SettingsDataStore,
) : CalendarSyncScheduler {
    // Looked up late: WorkManager is configured by TodoApplication, which may still be starting
    private val workManager get() = WorkManager.getInstance(context)

    override suspend fun requestSync() {
        if (!store.calendarLink.first().enabled) return
        val request = OneTimeWorkRequestBuilder<CalendarSyncWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        // REPLACE: a sync always compares everything, so a new one also covers what the old one had left
        workManager.enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.REPLACE, request)
    }

    override fun cancel() {
        workManager.cancelUniqueWork(WORK_NAME)
    }

    override fun observeActivity(): Flow<CalendarActivity> =
        combine(workManager.getWorkInfosForUniqueWorkFlow(WORK_NAME), observeOnline()) { infos, online ->
            val unfinished = infos.firstOrNull { !it.state.isFinished }
            when {
                unfinished == null -> CalendarActivity.IDLE
                !online -> CalendarActivity.OFFLINE
                // Waiting for its next try: the problem is shown instead
                unfinished.state == WorkInfo.State.ENQUEUED && unfinished.runAttemptCount > 0 -> CalendarActivity.IDLE
                else -> CalendarActivity.SYNCING
            }
        }.distinctUntilChanged()

    private fun observeOnline(): Flow<Boolean> = callbackFlow {
        val manager = context.getSystemService<ConnectivityManager>()
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(true)
            }

            override fun onLost(network: Network) {
                trySend(false)
            }
        }
        // Without a network the callback stays silent, so say so first
        trySend(manager?.activeNetwork != null)
        manager?.registerDefaultNetworkCallback(callback)
        awaitClose { manager?.unregisterNetworkCallback(callback) }
    }

    private companion object {
        const val WORK_NAME = "calendar_sync"
    }
}
