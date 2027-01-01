package com.scamchickenwings.todoapp.ui.settings

import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import com.scamchickenwings.todoapp.data.calendar.AccessResult
import com.scamchickenwings.todoapp.data.demo.DemoContent
import com.scamchickenwings.todoapp.data.repository.BackupRepository
import com.scamchickenwings.todoapp.data.repository.LanguageRepository
import com.scamchickenwings.todoapp.data.repository.UserDataRepository
import com.scamchickenwings.todoapp.domain.model.AppLanguage
import com.scamchickenwings.todoapp.domain.model.AppStyle
import com.scamchickenwings.todoapp.domain.model.BackupError
import com.scamchickenwings.todoapp.domain.model.CalendarStatus
import com.scamchickenwings.todoapp.domain.model.ExportFormat
import com.scamchickenwings.todoapp.domain.model.ThemeMode
import com.scamchickenwings.todoapp.domain.model.TodoDraft
import com.scamchickenwings.todoapp.domain.model.TodoReminder
import com.scamchickenwings.todoapp.reminder.ReminderPermissions
import com.scamchickenwings.todoapp.ui.reminder.ReminderStatus
import com.scamchickenwings.todoapp.ui.reminder.ReminderStatusViewModel
import com.scamchickenwings.todoapp.ui.settings.backup.BackupEvent
import com.scamchickenwings.todoapp.ui.settings.backup.BackupViewModel
import com.scamchickenwings.todoapp.ui.settings.calendar.GoogleCalendarEvent
import com.scamchickenwings.todoapp.ui.settings.calendar.GoogleCalendarViewModel
import java.io.File
import java.time.DayOfWeek
import java.time.LocalTime
import com.scamchickenwings.todoapp.ui.ViewModelTest
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowAlarmManager

/** S06, S13, S14 and S17 from tap to storage and back. */
class SettingsViewModelsTest : ViewModelTest() {
    private val app: Application = RuntimeEnvironment.getApplication()

    private val languages = LanguageRepository(app)

    private fun userData() =
        UserDataRepository(db, reminders.settings, reminders.repository, calendar, sync, DemoContent(app), focus.repository, languages, clock)

    // S06

    @Test fun `settings are written and read back`() {
        val vm = SettingsViewModel(calendar, settings, languages, userData(), breaks, ticker)
        val state = vm.settings.watch()
        assertEquals(CalendarStatus.NotConnected, vm.calendar.watch().await { it != null })
        vm.setThemeMode(ThemeMode.DARK)
        vm.setStyle(AppStyle.SEN)
        vm.setWeekStart(DayOfWeek.SUNDAY)
        vm.setDefaultRemindTime(LocalTime.of(5, 45))
        val saved = state.await { it?.defaultRemindTime == LocalTime.of(5, 45) && it?.style == AppStyle.SEN }!!
        assertEquals(ThemeMode.DARK, saved.themeMode)
        assertEquals(DayOfWeek.SUNDAY, saved.weekStartDay)
    }

    @Test fun `the language is the phone's until one is chosen, and again after everything is deleted`() {
        val vm = SettingsViewModel(calendar, settings, languages, userData(), breaks, ticker)
        assertEquals(AppLanguage.SYSTEM, vm.language.value)
        vm.setLanguage(AppLanguage.VIETNAMESE)
        assertEquals(AppLanguage.VIETNAMESE, vm.language.value)
        val events = vm.events.record()
        vm.deleteAll(deleteCalendar = false)
        assertEquals(SettingsEvent.ALL_DELETED, events.next())
        assertEquals(AppLanguage.SYSTEM, vm.language.value)
    }

    @Test fun `demo data goes in once, however often it is tapped, and everything can be deleted`() {
        val vm = SettingsViewModel(calendar, settings, languages, userData(), breaks, ticker)
        val state = vm.settings.watch()
        val events = vm.events.record()
        vm.loadDemoData()
        assertTrue(vm.busy.value)
        vm.loadDemoData()
        assertEquals(SettingsEvent.DEMO_LOADED, events.next())
        assertFalse(vm.busy.value)
        assertEquals(1, events.all.size)
        state.await { it?.demoDataLoaded == true }
        assertTrue(await { habits.observeHabits().first() }.isNotEmpty())

        vm.deleteAll(deleteCalendar = false)
        assertEquals(SettingsEvent.ALL_DELETED, events.next())
        state.await { it?.demoDataLoaded == false }
        assertTrue(await { habits.observeHabits().first() }.isEmpty())
    }

    @Test fun `delete all says when the Google calendar stayed, and when the database refused`() {
        val vm = SettingsViewModel(calendar, settings, languages, userData(), breaks, ticker)
        val events = vm.events.record()
        assertTrue(await { calendar.connect(AccessResult.Granted("good"), "Todo App") })
        google.offline = true
        vm.deleteAll(deleteCalendar = true)
        assertEquals(SettingsEvent.CALENDAR_NOT_DELETED, events.next())
        breakTable("habits")
        vm.loadDemoData()
        assertEquals(SettingsEvent.FAILED, events.next())
        assertFalse(vm.busy.value)
    }

    // S14

    @Test fun `a backup is exported, checked, cancelled, confirmed and restored`() {
        newHabit("Kept")
        val vm = BackupViewModel(
            BackupRepository(app, db, reminders.settings, reminders.repository, sync, focus.repository, clock), settings, today,
        )
        val state = vm.state.watch()
        val events = vm.events.record()
        val file = File(app.cacheDir, "backup.json").apply { createNewFile() }
        assertNull(state.await { it.loaded }.lastExportAt)
        vm.export(Uri.fromFile(file), ExportFormat.JSON)
        vm.export(Uri.fromFile(file), ExportFormat.CSV) // the first is still running
        assertEquals(BackupEvent.Exported, events.next())
        assertEquals(ExportFormat.JSON, state.await { it.lastExportAt == clock.millis() && !it.busy }.lastExportFormat)
        assertEquals(monday, vm.today())

        newHabit("Added later")
        vm.restore() // nothing chosen yet
        vm.open(Uri.fromFile(file))
        assertEquals(1, state.await { it.toRestore != null && !it.busy }.toRestore!!.habits)
        vm.cancelRestore()
        state.await { it.toRestore == null }
        vm.open(Uri.fromFile(file))
        state.await { it.toRestore != null && !it.busy }
        vm.restore()
        assertEquals(BackupEvent.Restored, events.next())
        assertEquals(listOf("Kept"), await { habits.observeHabits().first() }.map { it.name })

        file.writeText("not json")
        state.await { !it.busy }
        vm.open(Uri.fromFile(file))
        assertEquals(BackupEvent.Failed(BackupError.NOT_A_BACKUP), events.next())
        state.await { !it.busy }
        vm.open(Uri.fromFile(File(app.cacheDir, "missing.json")))
        assertEquals(BackupEvent.Failed(BackupError.FILE_ACCESS), events.next())
        breakTable("habits")
        state.await { !it.busy }
        vm.export(Uri.fromFile(file), ExportFormat.JSON)
        assertEquals(BackupEvent.Failed(null), events.next())
    }

    // S17

    @Test fun `Google Calendar connects, asks for consent, and says what failed`() {
        val vm = GoogleCalendarViewModel(calendar)
        val state = vm.state.watch()
        val events = vm.events.record()
        assertEquals(CalendarStatus.NotConnected, state.await { it.status != null }.status)

        val consent = PendingIntent.getActivity(app, 0, Intent(), PendingIntent.FLAG_IMMUTABLE)
        access.answer = AccessResult.NeedsConsent(consent)
        vm.connect("Todo App")
        assertEquals(GoogleCalendarEvent.AskConsent(consent), events.next())
        state.await { !it.busy }
        access.answer = AccessResult.Cancelled
        vm.onConsent(null, "Todo App")
        state.await { !it.busy }
        access.answer = AccessResult.Failed
        vm.connect("Todo App")
        assertEquals(GoogleCalendarEvent.ConnectFailed, events.next())
        state.await { !it.busy }
        access.answer = AccessResult.Granted("good")
        google.offline = true
        vm.connect("Todo App")
        assertEquals(GoogleCalendarEvent.ConnectFailed, events.next())
        state.await { !it.busy }
        google.offline = false
        vm.onConsent(null, "Todo App")
        vm.connect("Todo App") // busy: does nothing
        state.await { it.status is CalendarStatus.Connected && !it.busy }
        assertEquals(1, google.calendars.size)

        val before = sync.requests
        vm.retry()
        waitUntil("a sync") { sync.requests > before }
        google.offline = true
        vm.disconnect(deleteCalendar = true)
        assertEquals(GoogleCalendarEvent.DisconnectFailed, events.next())
        state.await { !it.busy }
        google.offline = false
        vm.disconnect(deleteCalendar = true)
        state.await { it.status == CalendarStatus.NotConnected }
        assertTrue(google.calendars.isEmpty())
    }

    @Test fun `a database error while disconnecting is said, not thrown`() {
        val vm = GoogleCalendarViewModel(calendar)
        assertTrue(await { calendar.connect(AccessResult.Granted("good"), "Todo App") })
        breakTable("calendar_events")
        vm.disconnect(deleteCalendar = true)
        assertEquals(GoogleCalendarEvent.DisconnectFailed, vm.events.record().next())
        waitUntil("free again") { !vm.state.value.busy }
    }

    // S13

    @Test fun `the reminder screen follows the switch and both permissions`() {
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        val vm = ReminderStatusViewModel(ReminderPermissions(app), settings, reminders.scheduler)
        val status = vm.status.watch()
        assertEquals(ReminderStatus(true, true, false), status.await { it != null })
        vm.setRemindersOn(false)
        status.await { it?.remindersOn == false }
        vm.setRemindersOn(true)
        status.await { it?.remindersOn == true }

        await {
            todos.create(TodoDraft("A", dueDate = monday, reminder = TodoReminder(monday.atTime(12, 0))))
        }
        reminders.alarms.clear()
        shadowOf(app.getSystemService(NotificationManager::class.java)).setNotificationsEnabled(false)
        vm.recheck()
        status.await { it?.notificationsAllowed == false }
        assertTrue(reminders.alarms.isEmpty())
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        vm.recheck()
        status.await { it?.exactAlarmsAllowed == true }
        waitUntil("alarms set again") { reminders.alarms.size == 1 }
        assertTrue(app.getSystemService(AlarmManager::class.java).canScheduleExactAlarms())
    }
}
