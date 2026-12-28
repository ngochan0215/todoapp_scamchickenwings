package com.scamchickenwings.todoapp.reminder

import android.app.Notification
import android.app.NotificationManager
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

/** What a notification says and what its taps carry (D04, D11, D13). */
@RunWith(RobolectricTestRunner::class)
class SystemReminderNotifierTest {
    private val app = RuntimeEnvironment.getApplication()
    private val manager = app.getSystemService(NotificationManager::class.java)
    private val notifier = SystemReminderNotifier(app)
    private val day = LocalDate.of(2026, 12, 17)

    @Before fun setUp() = shadowOf(manager).setNotificationsEnabled(true)

    @Test fun `a habit reminder opens the habit and checks in the day it was shown for`() {
        notifier.show(ReminderNotice(5, "Read", NoticeTarget.Habit(3, day, count = 0, targetCount = 1)))

        val shown = shown(5)
        assertNotNull(manager.getNotificationChannel(REMINDER_CHANNEL_ID))
        assertEquals("Read", shown.extras.getString(Notification.EXTRA_TITLE))
        assertEquals(listOf("Check in", "Snooze 10 min"), shown.actions.map { it.title.toString() })
        assertEquals(ReminderLink.Habit(3), ReminderLink.from(shadowOf(shown.contentIntent).savedIntent))
        val complete = shadowOf(shown.actions[0].actionIntent).savedIntent
        assertEquals(ACTION_COMPLETE, complete.action)
        assertEquals(day.toEpochDay(), complete.getLongExtra(EXTRA_LOG_DATE, 0))
        assertEquals(ACTION_SNOOZE, shadowOf(shown.actions[1].actionIntent).savedIntent.action)
    }

    @Test fun `a counted habit offers one more`() {
        notifier.show(ReminderNotice(5, "Water", NoticeTarget.Habit(3, day, count = 5, targetCount = 8)))
        assertEquals("+1 (5 of 8)", shown(5).actions[0].title.toString())
    }

    @Test fun `a todo reminder opens the todo, and goes away when cancelled`() {
        notifier.show(ReminderNotice(6, "Report", NoticeTarget.Todo(9, null, null)))
        assertEquals("Mark as done", shown(6).actions[0].title.toString())
        assertEquals(ReminderLink.Todo(9), ReminderLink.from(shadowOf(shown(6).contentIntent).savedIntent))
        notifier.cancel(6)
        assertNull(shadowOf(manager).getNotification(6))
    }

    @Test fun `nothing is shown while notifications are off`() {
        shadowOf(manager).setNotificationsEnabled(false)
        notifier.show(ReminderNotice(6, "Report", NoticeTarget.Todo(9, null, null)))
        assertNull(shadowOf(manager).getNotification(6))
    }

    private fun shown(id: Int): Notification = shadowOf(manager).getNotification(id)
}
