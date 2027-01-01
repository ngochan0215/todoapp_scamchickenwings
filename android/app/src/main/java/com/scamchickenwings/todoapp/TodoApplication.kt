package com.scamchickenwings.todoapp

import android.app.Application
import android.content.res.Configuration as SystemConfiguration
import android.util.Log
import androidx.glance.appwidget.updateAll
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.scamchickenwings.todoapp.data.repository.FocusRepository
import com.scamchickenwings.todoapp.data.repository.LanguageRepository
import com.scamchickenwings.todoapp.reminder.ReconcileWorker
import com.scamchickenwings.todoapp.reminder.ReminderSync
import com.scamchickenwings.todoapp.reminder.SystemReminderNotifier
import com.scamchickenwings.todoapp.ui.widget.TodayWidget
import com.scamchickenwings.todoapp.ui.widget.WidgetSource
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

@HiltAndroidApp
class TodoApplication : Application(), Configuration.Provider {

    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var notifier: SystemReminderNotifier
    @Inject lateinit var reminders: ReminderSync
    @Inject lateinit var focus: FocusRepository
    @Inject lateinit var widget: WidgetSource
    @Inject lateinit var languages: LanguageRepository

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
                focus.refresh()
            } catch (e: Exception) {
                Log.e("Reminders", "Could not refresh reminders at start", e)
            }
        }
        // F14: any change to today's habits, the date, the theme or the language redraws the widget; without one it does nothing.
        scope.launch {
            widget.observe().collectLatest {
                try {
                    TodayWidget().updateAll(this@TodoApplication)
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    Log.e("Widget", "Could not update the widget", e)
                }
            }
        }
        // The channel's name is shown in Android's settings.
        scope.launch { languages.language.drop(1).collect { notifier.createChannel() } }
    }

    /** The phone's language changed, or the app's in Android's own settings. */
    override fun onConfigurationChanged(newConfig: SystemConfiguration) {
        super.onConfigurationChanged(newConfig)
        languages.refresh()
        notifier.createChannel()
    }
}
