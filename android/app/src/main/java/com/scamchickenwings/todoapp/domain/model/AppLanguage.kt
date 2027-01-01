package com.scamchickenwings.todoapp.domain.model

/** The languages the app is written in; SYSTEM follows the phone. Keep the tags in step with `res/xml/locales_config.xml`. */
enum class AppLanguage(val tag: String?) {
    SYSTEM(null),
    ENGLISH("en"),
    VIETNAMESE("vi"),
    ;

    companion object {
        fun ofTag(tag: String?): AppLanguage = entries.firstOrNull { it.tag == tag } ?: SYSTEM
    }
}
