package com.scamchickenwings.todoapp.ui

import android.os.Bundle
import androidx.core.os.BundleCompat
import androidx.lifecycle.SavedStateHandle
import java.io.Serializable

private const val KEPT = "kept_form"
private const val FORM = "form"

/**
 * Keeps what was typed when Android stops the app in the background. [current] is asked for the form
 * then, null when nothing has changed. Returns the form kept last time, if there is one.
 */
internal fun <T : Serializable> SavedStateHandle.keepForm(type: Class<T>, current: () -> T?): T? {
    val kept = get<Bundle>(KEPT)?.let { BundleCompat.getSerializable(it, FORM, type) }
    setSavedStateProvider(KEPT) { Bundle().apply { putSerializable(FORM, current()) } }
    return kept
}
