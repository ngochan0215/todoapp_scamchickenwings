package com.scamchickenwings.todoapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import com.scamchickenwings.todoapp.data.calendar.CalendarSyncScheduler
import com.scamchickenwings.todoapp.ui.navigation.AppNavHost
import com.scamchickenwings.todoapp.ui.theme.TodoTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var calendarSync: CalendarSyncScheduler

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Catches up with a time zone change, or a sync the last run did not get to ask for (G07)
        if (savedInstanceState == null) lifecycleScope.launch { calendarSync.requestSync() }
        setContent {
            TodoTheme {
                AppNavHost()
            }
        }
    }
}
