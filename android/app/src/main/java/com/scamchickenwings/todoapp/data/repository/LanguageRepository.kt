package com.scamchickenwings.todoapp.data.repository

import android.content.Context
import com.scamchickenwings.todoapp.core.language.inAppLanguage
import com.scamchickenwings.todoapp.core.language.readAppLanguage
import com.scamchickenwings.todoapp.core.language.writeAppLanguage
import com.scamchickenwings.todoapp.domain.model.AppLanguage
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The app's language (S06). It belongs to this phone, so unlike the other settings it is not in a backup. */
@Singleton
class LanguageRepository @Inject constructor(@ApplicationContext private val context: Context) {
    private val _language = MutableStateFlow(context.readAppLanguage())
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    fun set(language: AppLanguage) {
        context.writeAppLanguage(language)
        _language.value = language
    }

    /** Reads it again, because it can also be changed in Android's own settings. */
    fun refresh() {
        _language.value = context.readAppLanguage()
    }

    /** What the app is shown in now, such as "vi" or "en-US", for the planner. */
    fun currentTag(): String = context.inAppLanguage().resources.configuration.locales[0].toLanguageTag()
}
