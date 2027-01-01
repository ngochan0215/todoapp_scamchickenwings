package com.scamchickenwings.todoapp.data.demo

import android.content.Context
import androidx.annotation.StringRes
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.core.language.inAppLanguage
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** The demo's texts, in the app's language. */
class DemoContent @Inject constructor(@ApplicationContext private val context: Context) {
    fun text(@StringRes id: Int): String = context.inAppLanguage().getString(id)

    val university get() = text(R.string.demo_category_university)
    val trip get() = text(R.string.demo_category_trip)
}
