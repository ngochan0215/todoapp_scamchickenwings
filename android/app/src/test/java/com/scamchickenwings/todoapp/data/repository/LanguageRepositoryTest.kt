package com.scamchickenwings.todoapp.data.repository

import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.core.language.activityLanguageOverride
import com.scamchickenwings.todoapp.core.language.inAppLanguage
import com.scamchickenwings.todoapp.core.time.shortDate
import com.scamchickenwings.todoapp.domain.model.AppLanguage
import com.scamchickenwings.todoapp.reminder.NoticeTarget
import com.scamchickenwings.todoapp.reminder.ReminderNotice
import com.scamchickenwings.todoapp.reminder.SystemReminderNotifier
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** The language of S06: kept by the system from Android 13 (sdk 34), by the app before it (sdk 32). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32, 34])
class LanguageRepositoryTest {
    private val app: Application = RuntimeEnvironment.getApplication()
    private val languages = LanguageRepository(app)

    private fun today() = app.inAppLanguage().getString(R.string.nav_today)

    @Test fun `texts follow the choice, and a new start remembers it`() {
        assertEquals("Today", today())
        languages.set(AppLanguage.VIETNAMESE)
        assertEquals("Hôm nay", today())
        assertEquals("vi", languages.currentTag())
        assertEquals(AppLanguage.VIETNAMESE, LanguageRepository(app).language.value)
        languages.set(AppLanguage.ENGLISH)
        assertEquals("Today", today())
        languages.set(AppLanguage.SYSTEM)
        assertEquals("en-US", languages.currentTag())
    }

    @Test @Config(qualifiers = "vi") fun `a phone in Vietnamese gets Vietnamese, unless English is chosen`() {
        assertEquals("Hôm nay", today())
        languages.set(AppLanguage.ENGLISH)
        assertEquals("Today", today())
    }

    @Test fun `a notification is written in the chosen language`() {
        val manager = app.getSystemService(NotificationManager::class.java)
        shadowOf(manager).setNotificationsEnabled(true)
        languages.set(AppLanguage.VIETNAMESE)
        val date = LocalDate.of(2026, 12, 16)
        SystemReminderNotifier(app).show(ReminderNotice(1, "Report", NoticeTarget.Todo(9, date, LocalTime.of(14, 0))))
        val shown = shadowOf(manager).getNotification(1)
        assertEquals("Đánh dấu đã xong", shown.actions[0].title.toString())
        assertEquals("Thời hạn: T4 16/12", shown.extras.getString(Notification.EXTRA_TEXT)!!.substringBeforeLast(","))
    }

    @Test @Config(sdk = [34]) fun `from Android 13 the system tells the activity`() {
        languages.set(AppLanguage.VIETNAMESE)
        assertNull(app.activityLanguageOverride())
    }

    @Test @Config(sdk = [32]) fun `before Android 13 the activity is given only the language`() {
        assertNull(app.activityLanguageOverride())
        languages.set(AppLanguage.VIETNAMESE)
        val override = app.activityLanguageOverride()!!
        assertEquals("vi", override.locales[0].language)
        assertEquals(0f, override.fontScale)
    }

    @Test fun `short dates are as the design writes them`() {
        val vietnamese = Locale.forLanguageTag("vi")
        assertEquals("T5 17/12", shortDate(LocalDate.of(2026, 12, 17), vietnamese))
        assertEquals("CN 3/1/2027", shortDate(LocalDate.of(2027, 1, 3), vietnamese, withYear = true))
    }
}
