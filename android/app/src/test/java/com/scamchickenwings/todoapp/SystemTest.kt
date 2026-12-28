package com.scamchickenwings.todoapp

import android.app.AlarmManager
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import android.net.ConnectivityManager
import android.os.Looper
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.scamchickenwings.todoapp.core.time.SystemTimeChanges
import com.scamchickenwings.todoapp.data.calendar.CalendarSyncWorker
import com.scamchickenwings.todoapp.data.calendar.WorkManagerCalendarSyncScheduler
import com.scamchickenwings.todoapp.data.local.AppDatabase
import com.scamchickenwings.todoapp.data.repository.InMemoryDataStore
import com.scamchickenwings.todoapp.data.prefs.SettingsDataStore
import com.scamchickenwings.todoapp.domain.model.CalendarActivity
import com.scamchickenwings.todoapp.domain.model.CalendarLink
import com.scamchickenwings.todoapp.domain.model.HabitDraft
import com.scamchickenwings.todoapp.domain.model.HabitReminder
import com.scamchickenwings.todoapp.domain.model.TodoDraft
import com.scamchickenwings.todoapp.domain.model.TodoReminder
import com.scamchickenwings.todoapp.reminder.ReconcileWorker
import com.scamchickenwings.todoapp.reminder.ReminderActionReceiver
import com.scamchickenwings.todoapp.reminder.ReminderPermissions
import com.scamchickenwings.todoapp.reminder.ReminderReceiver
import com.scamchickenwings.todoapp.reminder.ReminderRestoreReceiver
import com.scamchickenwings.todoapp.reminder.SystemAlarms
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager

/** What Android starts in the background, in the real app with its own database: receivers, alarms and workers. */
@RunWith(RobolectricTestRunner::class)
@Config(application = TodoApplication::class)
class SystemTest {
    private val app get() = RuntimeEnvironment.getApplication() as TodoApplication
    private val notifications get() = shadowOf(app.getSystemService(NotificationManager::class.java))
    private val alarms get() = shadowOf(app.getSystemService(AlarmManager::class.java)).scheduledAlarms
    private val workManager get() = WorkManager.getInstance(app)

    /** Injected by its first broadcast, which carries no action, so its repositories can be used here. */
    private val injected = ReminderActionReceiver()

    @Before fun inject() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        injected.onReceive(app, Intent())
    }

    /** WorkManager keeps its one instance in a static field, which would still belong to this test's app in the next. */
    @After fun forgetWorkManager() {
        for (name in listOf("sDelegatedInstance", "sDefaultInstance")) {
            Class.forName("androidx.work.impl.WorkManagerImpl").getDeclaredField(name).apply { isAccessible = true }.set(null, null)
        }
    }

    private fun waitUntil(what: String, condition: () -> Boolean) {
        val end = System.nanoTime() + 5_000_000_000
        while (true) {
            shadowOf(Looper.getMainLooper()).idleFor(5, TimeUnit.MILLISECONDS)
            if (condition()) return
            check(System.nanoTime() < end) { "Timed out: $what" }
            Thread.sleep(5)
        }
    }

    private fun sql(statement: String) =
        SQLiteDatabase.openDatabase(app.getDatabasePath(AppDatabase.NAME).path, null, SQLiteDatabase.OPEN_READWRITE)
            .use { it.execSQL(statement) }

    private fun habit(target: Int = 1): Long = runBlocking {
        injected.habits.create(
            HabitDraft(
                name = "Read", icon = "star", color = "#FF5C93", startDate = LocalDate.now(), targetCount = target,
                reminder = HabitReminder(LocalTime.MIDNIGHT),
            ),
        )
    }

    private fun todo(): Long = runBlocking {
        val at = LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES).plusHours(2)
        injected.todos.create(TodoDraft(title = "Call", dueDate = at.toLocalDate().plusDays(1), reminder = TodoReminder(at)))
    }

    /** The one alarm that is set goes off, a second after its time. */
    private fun ring() {
        sql("UPDATE reminders SET next_trigger_at = ${System.currentTimeMillis() / 60_000 * 60_000}")
        app.sendBroadcast(shadowOf(alarms.single().operation).savedIntent)
        waitUntil("the notification") { notifications.size() == 1 }
    }

    private fun tap(action: Int) {
        val notification = notifications.allNotifications.single()
        app.sendBroadcast(shadowOf(notification.actions[action].actionIntent).savedIntent)
        waitUntil("the notification goes") { notifications.size() == 0 }
    }

    /** Without a constraint, work runs at once in the app's main process, which this one is made to look like. */
    private fun runNow(request: OneTimeWorkRequest) {
        // The first instance has finished its own start by the time it answers.
        workManager.getWorkInfosForUniqueWork("reconcile_reminders").get()
        forgetWorkManager()
        app.applicationInfo.processName = Application.getProcessName()
        workManager.enqueue(request)
        waitUntil("the worker") { workManager.getWorkInfoById(request.id).get()?.state == WorkInfo.State.SUCCEEDED }
    }

    private fun logs(id: Long) = runBlocking { injected.habits.observeLogsOf(id).first() }

    @Test fun `the first start makes the channel and plans the daily check`() {
        assertEquals("reminders", notifications.notificationChannels.filterIsInstance<NotificationChannel>().single().id)
        val planned = workManager.getWorkInfosForUniqueWork("reconcile_reminders").get().single()
        assertEquals(WorkInfo.State.ENQUEUED, planned.state)
    }

    @Test fun `a habit reminder rings once, and Check in counts and clears it`() {
        val id = habit()
        ring()
        tap(0)
        waitUntil("the check-in") { logs(id).size == 1 }
        assertEquals(LocalDate.now(), logs(id).single().date)
        // Tomorrow's is set already.
        assertTrue(alarms.single().triggerAtTime > System.currentTimeMillis())
    }

    @Test fun `Check in on yesterday's notification changes nothing`() {
        val id = habit()
        ring()
        val intent = Intent(shadowOf(notifications.allNotifications.single().actions[0].actionIntent).savedIntent)
            .putExtra("log_date", LocalDate.now().minusDays(1).toEpochDay())
        app.sendBroadcast(intent)
        waitUntil("the notification goes") { notifications.size() == 0 }
        Thread.sleep(100)
        assertTrue(logs(id).isEmpty())
    }

    @Test fun `a todo reminder rings, is snoozed ten minutes, and Mark as done finishes it`() {
        val id = todo()
        ring()
        tap(1)
        waitUntil("the snooze") { alarms.singleOrNull()?.let { it.triggerAtTime - System.currentTimeMillis() in 9 * 60_000L..11 * 60_000L } == true }
        ring()
        tap(0)
        waitUntil("done") { runBlocking { injected.todos.observeTodo(id).first() }?.isDone == true }
        waitUntil("no alarm left") { alarms.isEmpty() }
    }

    @Test fun `Mark as done on a deleted todo changes nothing`() {
        val id = todo()
        ring()
        val intent = shadowOf(notifications.allNotifications.single().actions[0].actionIntent).savedIntent
        runBlocking { injected.todos.delete(id) }
        waitUntil("deleting clears the notification") { notifications.size() == 0 }
        app.sendBroadcast(intent)
        shadowOf(Looper.getMainLooper()).idle()
        assertNull(runBlocking { injected.todos.observeTodo(id).first() })
    }

    @Test fun `alarms come back after a reboot, an update and a clock change, and not for other news`() {
        todo()
        val manager = app.getSystemService(AlarmManager::class.java)
        for (action in listOf(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED, Intent.ACTION_TIMEZONE_CHANGED)) {
            manager.cancel(alarms.single().operation!!)
            assertTrue(alarms.isEmpty())
            app.sendBroadcast(Intent(app, ReminderRestoreReceiver::class.java).setAction(action))
            waitUntil("$action sets the alarm") { alarms.size == 1 }
        }
        manager.cancel(alarms.single().operation!!)
        app.sendBroadcast(Intent(app, ReminderRestoreReceiver::class.java).setAction(Intent.ACTION_BATTERY_LOW))
        shadowOf(Looper.getMainLooper()).idle()
        Thread.sleep(100)
        assertTrue(alarms.isEmpty())
    }

    @Test fun `the daily check repairs a lost alarm`() {
        todo()
        app.getSystemService(AlarmManager::class.java).cancel(alarms.single().operation!!)
        runNow(OneTimeWorkRequestBuilder<ReconcileWorker>().build())
        assertEquals(1, alarms.size)
    }

    @Test fun `the calendar worker has nothing to do while not connected`() {
        runNow(OneTimeWorkRequestBuilder<CalendarSyncWorker>().build())
    }

    @Test fun `alarms are exact only when Android allows it`() {
        val system = SystemAlarms(app, ReminderPermissions(app))
        val at = System.currentTimeMillis() + 60_000
        system.set(7, at)
        assertEquals(at, alarms.single().triggerAtTime)
        assertEquals(0L, alarms.single().windowLengthMs)
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        system.set(7, at + 1)
        assertEquals(at + 1, alarms.single().triggerAtTime)
        assertTrue(alarms.single().windowLengthMs != 0L)
        system.cancel(7)
        assertTrue(alarms.isEmpty())
        // An alarm of a reminder that no longer exists does nothing.
        app.sendBroadcast(Intent(app, ReminderReceiver::class.java).putExtra("reminder_id", 7))
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(0, notifications.size())
    }

    @Test fun `a sync waits for a network and only while connected`() = runBlocking {
        val store = SettingsDataStore(InMemoryDataStore())
        val scheduler = WorkManagerCalendarSyncScheduler(app, store)
        suspend fun activity(expected: CalendarActivity) = withTimeout(5_000) { scheduler.observeActivity().first { it == expected } }
        scheduler.requestSync()
        assertTrue(workManager.getWorkInfosForUniqueWork("calendar_sync").get().isEmpty())
        activity(CalendarActivity.IDLE)
        store.setCalendarLink(CalendarLink(enabled = true, calendarId = "c"))
        scheduler.requestSync()
        scheduler.requestSync() // replaces the first
        assertEquals(1, workManager.getWorkInfosForUniqueWork("calendar_sync").get().count { !it.state.isFinished })
        activity(CalendarActivity.SYNCING)
        shadowOf(app.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager).setDefaultNetworkActive(false)
        shadowOf(app.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager).setActiveNetworkInfo(null)
        activity(CalendarActivity.OFFLINE)
        scheduler.cancel()
        activity(CalendarActivity.IDLE)
        assertFalse(workManager.getWorkInfosForUniqueWork("calendar_sync").get().any { !it.state.isFinished })
    }

    @Test fun `a clock or zone change is noticed while someone listens`() {
        fun receivers() = shadowOf(app).registeredReceivers.count { it.intentFilter.hasAction(Intent.ACTION_DATE_CHANGED) }
        // The widget's updates listen as well, from the start of the app.
        waitUntil("the widget listens") { receivers() == 1 }
        var changes = 0
        val listener = CoroutineScope(Dispatchers.Main).launch { SystemTimeChanges(app).observe().collect { changes++ } }
        waitUntil("listening") { receivers() == 2 }
        app.sendBroadcast(Intent(Intent.ACTION_TIME_CHANGED))
        waitUntil("the change") { changes == 1 }
        listener.cancel()
        waitUntil("not listening") { receivers() == 1 }
    }
}
