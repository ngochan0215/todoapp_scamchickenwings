package com.scamchickenwings.todoapp.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.ui.theme.StickerColor
import com.scamchickenwings.todoapp.ui.theme.TodoTheme

/** One habit's sticker on a day: its colour and its icon. */
data class DaySticker(val icon: HabitIcon, val color: StickerColor)

enum class StickerDayState {
    /** Nothing was due. */
    Plain,
    /** Something was due and nothing was done: a grey ×, never red. */
    Missed,
    Today,
    Future,
}

private const val MAX_STICKERS = 4

/**
 * One day of the sticker page (G09): the date and up to four small stickers in rows of two; with more,
 * the last place counts the rest ("+2"). [selected] gets the Schedule Blue outline of the design's
 * selected heatmap square. The caller adds the click and what TalkBack says.
 */
@Composable
fun StickerDayCell(
    day: Int,
    state: StickerDayState,
    stickers: List<DaySticker>,
    selected: Boolean,
    modifier: Modifier = Modifier,
) {
    val shape = TodoTheme.shapes.dayCell
    val blue = TodoTheme.colors.scheduleFg
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val outline = when {
        selected -> Modifier.border(2.dp, blue, shape)
        state == StickerDayState.Today -> Modifier.dashedOutline(blue, 10.dp)
        else -> Modifier
    }
    Column(
        modifier.heightIn(min = 62.dp).then(outline).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            day.toString(),
            style = TodoTheme.type.labelSmall,
            color = when {
                state == StickerDayState.Today -> blue
                state == StickerDayState.Future -> TodoTheme.colors.textDisabled
                stickers.isNotEmpty() -> MaterialTheme.colorScheme.onSurface
                else -> muted
            },
        )
        if (stickers.isEmpty()) {
            if (state == StickerDayState.Missed) Tick(muted, 14.dp, R.drawable.ic_x)
        } else {
            val shown = if (stickers.size > MAX_STICKERS) stickers.take(MAX_STICKERS - 1) else stickers
            val more = stickers.size - shown.size
            // The "+2" takes the last place, so it is laid out with the stickers.
            (shown + if (more > 0) listOf(null) else emptyList()).chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                    row.forEach { sticker ->
                        if (sticker != null) {
                            SmallSticker(sticker, 17.dp)
                        } else {
                            Text(
                                stringResource(R.string.sticker_day_more, more),
                                style = TodoTheme.type.labelSmall,
                                color = muted,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** A die-cut sticker small enough for a calendar day: white edge, habit colour, ink icon, a slight tilt. */
@Composable
fun SmallSticker(sticker: DaySticker, size: Dp, modifier: Modifier = Modifier) {
    val shape = TodoTheme.shapes.smallSticker
    val shadow = TodoTheme.colors.stickerShadow
    Box(
        modifier
            .size(size)
            .rotate(SMALL_TILT)
            .shadow(2.dp, shape, ambientColor = shadow, spotColor = shadow)
            .background(TodoTheme.colors.stickerEdge, shape)
            .padding(1.dp)
            .clip(shape)
            .background(sticker.color.color),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(sticker.icon.drawable), null, tint = TodoTheme.colors.stickerOn, modifier = Modifier.size(size * 0.65f))
    }
}
