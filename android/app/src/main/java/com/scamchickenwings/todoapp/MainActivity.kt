package com.scamchickenwings.todoapp

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.scamchickenwings.todoapp.reminder.ReminderLink
import com.scamchickenwings.todoapp.ui.navigation.AppNavHost
import com.scamchickenwings.todoapp.ui.theme.TodoTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    /** D04: from the notification that was tapped, until the app has opened it. */
    private var link by mutableStateOf<ReminderLink?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // After a rotation the back stack is restored, with the link already in it.
        if (savedInstanceState == null) link = ReminderLink.from(intent)
        setContent {
            TodoTheme {
                AppNavHost(link = link, onLinkOpened = { link = null })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        ReminderLink.from(intent)?.let { link = it }
    }
}
