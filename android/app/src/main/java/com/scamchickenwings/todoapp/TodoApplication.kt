package com.scamchickenwings.todoapp

import android.app.Application
import android.util.Log
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.scamchickenwings.todoapp.reminder.ReconcileWorker
import com.scamchickenwings.todoapp.reminder.ReminderSync
import com.scamchickenwings.todoapp.reminder.SystemReminderNotifier
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@HiltAndroidApp
class TodoApplication : Application(), Configuration.Provider {

    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var notifier: SystemReminderNotifier
    @Inject lateinit var reminders: ReminderSync

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    override fun onCreate() {
        super.onCreate()
        notifier.createChannel() // D11 (L05)
        ReconcileWorker.schedule(this) // D09 (L04)
        // A force stop drops every alarm without a broadcast, so each start sets them again.
        scope.launch {
            try {
                reminders.refreshAll()
            } catch (e: Exception) {
                Log.e("Reminders", "Could not refresh reminders at start", e)
            }
        }
    }
}
