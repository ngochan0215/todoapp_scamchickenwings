package com.scamchickenwings.todoapp

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.scamchickenwings.todoapp.core.language.activityLanguageOverride
import com.scamchickenwings.todoapp.data.calendar.CalendarSyncScheduler
import com.scamchickenwings.todoapp.data.repository.LanguageRepository
import com.scamchickenwings.todoapp.data.repository.SettingsRepository
import com.scamchickenwings.todoapp.domain.model.ThemeMode
import com.scamchickenwings.todoapp.reminder.ReminderLink
import com.scamchickenwings.todoapp.ui.navigation.AppNavHost
import com.scamchickenwings.todoapp.ui.theme.TodoTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var calendarSync: CalendarSyncScheduler
    @Inject lateinit var settingsRepository: SettingsRepository
    @Inject lateinit var languages: LanguageRepository

    /** D04: from the notification that was tapped, until the app has opened it. */
    private var link by mutableStateOf<ReminderLink?>(null)

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase)
        newBase.activityLanguageOverride()?.let(::applyOverrideConfiguration)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        languages.refresh()
        // From Android 13 the system restarts the activity when the language changes.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            lifecycleScope.launch { languages.language.drop(1).collect { recreate() } }
        }
        enableEdgeToEdge()
        // After a rotation the back stack is restored, with the link already in it.
        if (savedInstanceState == null) link = ReminderLink.from(intent)
        // Catches up with a time zone change, or a sync the last run did not get to ask for (G07)
        if (savedInstanceState == null) lifecycleScope.launch { calendarSync.requestSync() }
        setContent {
            // Null until DataStore is read: drawing nothing for that moment avoids a flash of the wrong theme
            val themeMode by settingsRepository.themeMode.collectAsStateWithLifecycle(initialValue = null)
            val savedStyle by settingsRepository.style.collectAsStateWithLifecycle(initialValue = null)
            val mode = themeMode ?: return@setContent
            val style = savedStyle ?: return@setContent
            val dark = when (mode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            // Status and navigation bar icons follow the app's theme, not the system's (F10)
            DisposableEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(TRANSPARENT, TRANSPARENT) { dark },
                    navigationBarStyle = SystemBarStyle.auto(LIGHT_SCRIM, DARK_SCRIM) { dark },
                )
                onDispose {}
            }
            TodoTheme(darkTheme = dark, style = style) {
                AppNavHost(link = link, onLinkOpened = { link = null })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        ReminderLink.from(intent)?.let { link = it }
    }

    private companion object {
        const val TRANSPARENT = android.graphics.Color.TRANSPARENT
        // The defaults enableEdgeToEdge() uses for three-button navigation
        val LIGHT_SCRIM = android.graphics.Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
        val DARK_SCRIM = android.graphics.Color.argb(0x80, 0x1b, 0x1b, 0x1b)
    }
}
