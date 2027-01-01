package com.scamchickenwings.todoapp.core.language

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import androidx.core.content.edit
import com.scamchickenwings.todoapp.domain.model.AppLanguage
import java.util.Locale

/**
 * The language chosen in Settings. From Android 13 the system keeps it, so it is also on the app's page
 * in Android's own settings; before that the app keeps it, in preferences because an activity needs it
 * before it can wait for DataStore.
 */
internal fun Context.readAppLanguage(): AppLanguage = AppLanguage.ofTag(
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        getSystemService(LocaleManager::class.java).applicationLocales[0]?.language
    } else {
        preferences().getString(KEY, null)
    },
)

internal fun Context.writeAppLanguage(language: AppLanguage) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        getSystemService(LocaleManager::class.java).applicationLocales =
            language.tag?.let(LocaleList::forLanguageTags) ?: LocaleList.getEmptyLocaleList()
    } else {
        preferences().edit { putString(KEY, language.tag) }
    }
}

/** This context with texts and dates in [language], for what is written outside a screen: notifications, the widget. */
fun Context.inLanguage(language: AppLanguage): Context = createConfigurationContext(localeOverride(localesOf(language)))

/** The same in the language now chosen. Ask for it at each use, because the choice can change. */
fun Context.inAppLanguage(): Context = inLanguage(readAppLanguage())

/** For an activity before Android 13, which does not get the chosen language from the system; null when it needs nothing. */
fun Context.activityLanguageOverride(): Configuration? {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return null
    val language = readAppLanguage()
    return if (language == AppLanguage.SYSTEM) null else localeOverride(localesOf(language))
}

private fun Context.localesOf(language: AppLanguage): LocaleList = when {
    language.tag != null -> LocaleList(Locale.forLanguageTag(language.tag))
    // Not this context's own locales: they may still be those of the language just left.
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> getSystemService(LocaleManager::class.java).systemLocales
    else -> Resources.getSystem().configuration.locales
}

/** Only the locales: everything else, such as the font size (0 is "not set"), keeps following the phone. */
private fun localeOverride(locales: LocaleList) = Configuration().apply {
    fontScale = 0f
    setLocales(locales)
}

private fun Context.preferences() = getSharedPreferences("language", Context.MODE_PRIVATE)

private const val KEY = "language"
