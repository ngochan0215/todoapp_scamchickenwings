package com.scamchickenwings.todoapp.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.core.time.LunarCalendar
import com.scamchickenwings.todoapp.core.time.LunarDate
import com.scamchickenwings.todoapp.ui.dashboard.FrameState
import com.scamchickenwings.todoapp.ui.dashboard.WeekFrameDay
import com.scamchickenwings.todoapp.ui.habit.currentLocale
import com.scamchickenwings.todoapp.ui.theme.Spacing
import com.scamchickenwings.todoapp.ui.theme.StickerColor
import com.scamchickenwings.todoapp.ui.theme.TodoTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle

// The blue Today header (Figma "Sticker header"): the date sticker, the headline and a status line,
// then the week strip. Electric Field Blue, or the field of the chosen style (G12, G13), is allowed here
// and on the active tab only.

private const val DATE_TILT = -4f

/** Figma "Peeled corner" (G01) is 26 × 26. */
private val PEELED_CORNER = 26.dp
private const val FRAME_TILT = 8f
private const val TODAY_FRAME_TILT = -6f

/**
 * The header. [greeting] (C01) sits above the headline in the status line's style. [topInset] is the status bar height: the field runs up behind it, as in the design.
 * [week] is null while loading or after an error, which draws blank frames around today.
 * [behind] draws between the field and the text (the falling petals of a style).
 * [onTearOff] is set in the evening (G01): the sticker's corner peels and a tap opens "Wrap up today".
 */
@Composable
fun TodayHeader(
    today: LocalDate,
    greeting: String,
    headline: String,
    status: String,
    week: List<WeekFrameDay>?,
    topInset: Dp,
    modifier: Modifier = Modifier,
    onTearOff: (() -> Unit)? = null,
    behind: @Composable BoxScope.() -> Unit = {},
) {
    Box(modifier.fillMaxWidth().clip(TodoTheme.shapes.header).background(TodoTheme.colors.brandField)) {
        behind()
        StyleCorner(Modifier.align(Alignment.TopEnd).padding(top = topInset))
        HeaderContent(today, greeting, headline, status, week, topInset, onTearOff)
    }
}

@Composable
private fun HeaderContent(
    today: LocalDate,
    greeting: String,
    headline: String,
    status: String,
    week: List<WeekFrameDay>?,
    topInset: Dp,
    onTearOff: (() -> Unit)?,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(PaddingValues(start = Spacing.x20, end = Spacing.x20, top = topInset + Spacing.x12, bottom = 22.dp)),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            DateSticker(today, Modifier.padding(start = Spacing.x8), onTearOff = onTearOff)
            Spacer(Modifier.width(18.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.x4)) {
                Text(greeting, style = TodoTheme.type.statusLine, color = TodoTheme.colors.onBrandField)
                Text(
                    headline,
                    modifier = Modifier.semantics { heading() },
                    style = TodoTheme.type.headingScreen,
                    color = TodoTheme.colors.onBrandField,
                )
                Text(status, style = TodoTheme.type.statusLine, color = TodoTheme.colors.onBrandField)
            }
        }
        WeekStrip(today, week)
    }
}

/**
 * Today as a page torn from a lịch bloc wall calendar (Figma "Date sticker"), tilted −4°, with the
 * lunar date at the foot (G02). With [onTearOff] the bottom-right corner is peeled (Figma "Peeled
 * corner") and the sticker is a button.
 */
@Composable
fun DateSticker(date: LocalDate, modifier: Modifier = Modifier, onTearOff: (() -> Unit)? = null) {
    val locale = currentLocale()
    val shape = TodoTheme.shapes.dateSticker
    val ink = TodoTheme.colors.stickerInkBlue
    val lunar = remember(date) { LunarCalendar.fromSolar(date) }
    val lunarMonth = if (lunar.isLeapMonth) stringResource(R.string.lunar_month_leap, lunar.month) else lunar.month.toString()
    val lunarSpoken = when {
        lunar.isFullMoon -> stringResource(R.string.lunar_spoken_full_moon, lunarMonth)
        lunar.isNewMoon -> stringResource(R.string.lunar_spoken_new_moon, lunarMonth)
        else -> stringResource(R.string.lunar_spoken, lunar.day, lunarMonth)
    }
    val solarSpoken = date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale))
    val spoken = stringResource(R.string.date_sticker_spoken, solarSpoken, lunarSpoken)
    val tearLabel = stringResource(R.string.tear_off_open)
    val action = if (onTearOff != null) {
        Modifier.clickable(onClickLabel = tearLabel, role = Role.Button, onClick = onTearOff)
    } else {
        Modifier
    }
    Box(
        modifier
            .width(116.dp.withFontScale())
            .clearAndSetSemantics {
                contentDescription = spoken
                if (onTearOff != null) {
                    role = Role.Button
                    onClick(label = tearLabel) { onTearOff(); true }
                }
            }
            .rotate(DATE_TILT)
            .then(action),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .shadow(10.dp, shape, ambientColor = TodoTheme.colors.stickerShadow, spotColor = TodoTheme.colors.stickerShadow)
                .background(TodoTheme.colors.stickerEdge, shape)
                .padding(4.dp)
                .clip(TodoTheme.shapes.sticker)
                .background(TodoTheme.colors.stickerEdge)
                // Peeled, the page keeps the corner's height free so the fold never covers text (Figma G02).
                .padding(bottom = if (onTearOff != null) PEELED_CORNER else 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier.fillMaxWidth().background(TodoTheme.colors.calendarStrip).padding(vertical = 5.dp),
                contentAlignment = Alignment.Center,
            ) {
                val month = date.month.getDisplayName(TextStyle.SHORT, locale).trimEnd('.')
                Text(
                    stringResource(R.string.date_sticker_month, month, date.year, date.monthValue).uppercase(locale),
                    style = TodoTheme.type.stickerMonth,
                    color = TodoTheme.colors.onCalendarStrip,
                    maxLines = 1,
                )
            }
            Perforation()
            Text(date.dayOfMonth.toString(), style = TodoTheme.type.stickerNumeral, color = ink)
            Text(
                date.dayOfWeek.getDisplayName(TextStyle.FULL, locale).replaceFirstChar { it.titlecase(locale) },
                style = TodoTheme.type.tileTitle,
                color = ink,
                maxLines = 1,
            )
            LunarLine(lunar, lunarMonth)
        }
        if (onTearOff != null) PeeledCorner(Modifier.align(Alignment.BottomEnd))
    }
}

/**
 * The page lifting at its bottom-right corner (Figma "Peeled corner", 26 × 26): the header's blue
 * shows where the paper came away, and the fold shows the paper's back with a soft shadow.
 */
@Composable
private fun PeeledCorner(modifier: Modifier = Modifier) {
    val field = TodoTheme.colors.brandField
    val fold = TodoTheme.colors.stickerFold
    val shadow = TodoTheme.colors.stickerShadow
    Canvas(modifier.size(PEELED_CORNER)) {
        val w = size.width
        val h = size.height
        drawPath(Path().apply { moveTo(w, 0f); lineTo(w, h); lineTo(0f, h); close() }, field)
        // Figma: drop shadow −1, −1, blur 3, at 25 %.
        val d = 1.dp.toPx()
        drawPath(Path().apply { moveTo(-d, -d); lineTo(w - d, -d); lineTo(-d, h - d); close() }, shadow, alpha = 0.25f)
        drawPath(Path().apply { moveTo(0f, 0f); lineTo(w, 0f); lineTo(0f, h); close() }, fold)
    }
}

/** Figma "Lunar": a short rule, then "Lunar 9/11", with a moon on day 15 (filled) and day 1 (outlined). */
@Composable
private fun LunarLine(lunar: LunarDate, month: String) {
    val ink = TodoTheme.colors.stickerInkBlue
    Column(Modifier.padding(top = Spacing.x4), horizontalAlignment = Alignment.CenterHorizontally) {
        // Paper/300, the same light line colour as the binding holes.
        Box(Modifier.width(72.dp).height(1.dp).background(TodoTheme.colors.perforation))
        Row(
            Modifier.padding(top = Spacing.x4),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.x4),
        ) {
            if (lunar.isFullMoon || lunar.isNewMoon) {
                val stroke = with(LocalDensity.current) { 1.5.dp.toPx() }
                Canvas(Modifier.size(9.dp)) {
                    if (lunar.isFullMoon) {
                        drawCircle(ink)
                    } else {
                        drawCircle(ink, radius = size.minDimension / 2 - stroke / 2, style = Stroke(stroke))
                    }
                }
            }
            val text = when {
                lunar.isFullMoon -> stringResource(R.string.lunar_full_moon, lunar.day, month)
                lunar.isNewMoon -> stringResource(R.string.lunar_new_moon, lunar.day, month)
                else -> stringResource(R.string.lunar_date, lunar.day, month)
            }
            Text(text, style = TodoTheme.type.stickerLabel, color = ink, maxLines = 1)
        }
    }
}

/** The binding holes under the month strip: decoration only. */
@Composable
private fun Perforation() {
    val color = TodoTheme.colors.perforation
    Row(Modifier.padding(top = Spacing.x4), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(9) { Canvas(Modifier.size(5.dp)) { drawCircle(color) } }
    }
}

/** Seven frames, one per day of this week (Figma "Week strip"). */
@Composable
private fun WeekStrip(today: LocalDate, week: List<WeekFrameDay>?) {
    val first = today.minusDays((today.dayOfWeek.value - 1).toLong())
    val days = week ?: List(7) { i ->
        val date = first.plusDays(i.toLong())
        WeekFrameDay(date, if (date == today) FrameState.Today else FrameState.Future, null, 0, 0)
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        days.forEach { WeekFrame(it, showCount = week != null, modifier = Modifier.weight(1f)) }
    }
}

/**
 * One day: past days are tinted frames holding the first sticker earned and "done/due"; today is a
 * white frame with a dashed blue edge; days ahead are blank. [showCount] is false while nothing is known.
 */
@Composable
private fun WeekFrame(day: WeekFrameDay, showCount: Boolean, modifier: Modifier = Modifier) {
    val shape = TodoTheme.shapes.weekFrame
    val isToday = day.state == FrameState.Today
    val text = if (isToday) TodoTheme.colors.stickerInkBlue else TodoTheme.colors.onBrandField
    val index = day.date.dayOfWeek.value - 1
    val name = stringArrayResource(R.array.weekday_names)[index]
    val spoken = when {
        !showCount || day.state == FrameState.Future -> name
        day.due == 0 && day.done == 0 -> stringResource(R.string.week_frame_nothing_due, name)
        isToday -> pluralStringResource(R.plurals.week_frame_today, day.due, name, day.done, day.due)
        else -> pluralStringResource(R.plurals.week_frame_progress, day.due, name, day.done, day.due)
    }
    val frame = when (day.state) {
        FrameState.Today -> Modifier
            .background(TodoTheme.colors.stickerEdge, shape)
            .dashedOutline(TodoTheme.colors.stickerInkBlue, 12.dp, width = 2.dp)
        FrameState.Future -> Modifier.background(TodoTheme.colors.weekFrameFuture, shape)
        else -> Modifier.background(TodoTheme.colors.weekFrame, shape)
    }
    Column(
        modifier
            .height(70.dp.withFontScale())
            .then(frame)
            .clearAndSetSemantics { contentDescription = spoken }
            .padding(top = Spacing.x4, bottom = 5.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Label(stringArrayResource(R.array.weekday_letters)[index], text)
        FrameSticker(day, showCount)
        Label(if (showCount && day.state != FrameState.Future && day.due + day.done > 0) "${day.done}/${day.due}" else "", text)
    }
}

@Composable
private fun ColumnScope.FrameSticker(day: WeekFrameDay, showCount: Boolean) {
    val shape = TodoTheme.shapes.cell
    val box = Modifier.size(22.dp)
    val colour = day.stickerColor
    when {
        colour != null && day.state != FrameState.Future -> Box(
            box.rotate(if (day.state == FrameState.Today) TODAY_FRAME_TILT else FRAME_TILT)
                .shadow(2.dp, shape, ambientColor = TodoTheme.colors.stickerShadow, spotColor = TodoTheme.colors.stickerShadow)
                .background(TodoTheme.colors.stickerEdge, shape)
                .padding(2.5.dp)
                .clip(shape)
                .background(StickerColor.fromHex(colour).color),
        )
        // Today's empty slot, waiting for its first sticker.
        day.state == FrameState.Today -> Box(box.dashedOutline(TodoTheme.colors.stickerInkBlue, 7.dp, width = 2.dp, dash = 3.dp))
        // Habits were due and none was done: an empty dashed slot, never red.
        showCount && day.state == FrameState.Missed ->
            Box(box.dashedOutline(TodoTheme.colors.onBrandField, 7.dp, width = 1.5.dp, dash = 3.dp))
        else -> Spacer(box)
    }
}

@Composable
private fun Label(text: String, color: Color) {
    Text(text, style = TodoTheme.type.stickerLabel, color = color, maxLines = 1)
}
