package com.scamchickenwings.todoapp.ui.components

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.ui.theme.StickerColor

/**
 * The twelve icons a habit can have (P05), in sheet order. `habits.icon` stores [key], the Lucide
 * name. The house, list-checks and chart-column drawables are shared with the navigation bar.
 */
enum class HabitIcon(val key: String, @DrawableRes val drawable: Int, @StringRes val label: Int) {
    Book("book-open", R.drawable.ic_book_open, R.string.icon_book),
    Dumbbell("dumbbell", R.drawable.ic_dumbbell, R.string.icon_dumbbell),
    Water("droplets", R.drawable.ic_droplets, R.string.icon_water),
    Languages("languages", R.drawable.ic_languages, R.string.icon_languages),
    Star("star", R.drawable.ic_star, R.string.icon_star),
    Moon("moon", R.drawable.ic_moon, R.string.icon_moon),
    Notebook("notebook-pen", R.drawable.ic_notebook_pen, R.string.icon_notebook),
    Flame("flame", R.drawable.ic_flame, R.string.icon_flame),
    Checklist("list-checks", R.drawable.ic_nav_todos, R.string.icon_checklist),
    Clock("clock", R.drawable.ic_clock, R.string.icon_clock),
    House("house", R.drawable.ic_nav_today, R.string.icon_house),
    Chart("chart-column", R.drawable.ic_nav_report, R.string.icon_chart);

    companion object {
        /** The database default is "star"; an unknown key (imported data) also shows the star. */
        val Default = Star

        fun fromKey(key: String): HabitIcon = entries.firstOrNull { it.key == key } ?: Default
    }
}

/** Spoken and written name of a sticker colour, as on the form's "Icon and colour" row. */
@get:StringRes
val StickerColor.label: Int
    get() = when (this) {
        StickerColor.Pink -> R.string.colour_pink
        StickerColor.Orange -> R.string.colour_orange
        StickerColor.Lime -> R.string.colour_lime
        StickerColor.Teal -> R.string.colour_teal
        StickerColor.Sky -> R.string.colour_sky
        StickerColor.Violet -> R.string.colour_violet
        StickerColor.Orchid -> R.string.colour_orchid
        StickerColor.Pebble -> R.string.colour_pebble
    }
