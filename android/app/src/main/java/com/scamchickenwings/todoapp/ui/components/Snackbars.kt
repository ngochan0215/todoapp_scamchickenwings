package com.scamchickenwings.todoapp.ui.components

import android.content.Context
import android.view.accessibility.AccessibilityManager
import androidx.compose.material3.SnackbarDuration
import androidx.core.content.getSystemService

/** 4 s, or 10 s while TalkBack is on so there is time to reach Undo (P11). */
fun Context.snackbarDuration(): SnackbarDuration {
    val talkBack = getSystemService<AccessibilityManager>()?.isTouchExplorationEnabled == true
    return if (talkBack) SnackbarDuration.Long else SnackbarDuration.Short
}
