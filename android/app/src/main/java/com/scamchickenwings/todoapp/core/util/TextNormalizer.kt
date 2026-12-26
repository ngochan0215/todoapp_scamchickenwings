package com.scamchickenwings.todoapp.core.util

import java.text.Normalizer

/**
 * Text for todos.title_search and for search queries (B09), so "hoc" finds "Học tiếng Anh": trimmed,
 * lowercase, without diacritics. Both sides must go through [normalize] to match.
 */
object TextNormalizer {
    private val combiningMarks = Regex("\\p{Mn}+")

    fun normalize(text: String): String =
        Normalizer.normalize(text.trim().lowercase(), Normalizer.Form.NFD)
            .replace(combiningMarks, "")
            // đ is a letter of its own, not d plus a mark, so NFD leaves it alone
            .replace('đ', 'd')
}
