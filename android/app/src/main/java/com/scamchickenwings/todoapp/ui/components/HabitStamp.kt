package com.scamchickenwings.todoapp.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.ui.habit.StampState
import com.scamchickenwings.todoapp.ui.habit.WeekMarkState
import com.scamchickenwings.todoapp.ui.theme.Motion
import com.scamchickenwings.todoapp.ui.theme.Spacing
import com.scamchickenwings.todoapp.ui.theme.TodoTheme

// Stickers are the only things that tilt or cast a shadow (DESIGN.md). A done sticker sits at −6°
// with a white die-cut edge and an ink tick; a due day is an empty dashed slot.

internal const val STICKER_TILT = -6f
internal const val SMALL_TILT = -4f

/** A dashed rounded outline: the empty slot a sticker will go in. */
fun Modifier.dashedOutline(color: Color, cornerRadius: Dp, width: Dp = 1.5.dp, dash: Dp = 4.dp): Modifier =
    drawBehind {
        val stroke = width.toPx()
        val inset = stroke / 2
        drawRoundRect(
            color = color,
            topLeft = Offset(inset, inset),
            size = Size(size.width - stroke, size.height - stroke),
            cornerRadius = CornerRadius(cornerRadius.toPx()),
            style = Stroke(
                width = stroke,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash.toPx(), dash.toPx() * 0.75f)),
            ),
        )
    }

/**
 * The habit stamp at the right of a habit card: tap to check in today, tap a done stamp to undo it
 * (A07, A08). A partial stamp shows [count], e.g. "5/8", and each tap adds one (A16).
 * [label] is the spoken description, e.g. "Read 20 pages, not done today".
 */
@Composable
fun HabitStamp(
    state: StampState,
    color: Color,
    label: String,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    count: String? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val focused by interaction.collectIsFocusedAsState()
    val done = state == StampState.Done
    val enabled = state == StampState.Due || state == StampState.Partial || done

    val landing = stickerLanding(done)
    val tilt by animateFloatAsState(if (done) STICKER_TILT else 0f, tween(Motion.STAMP), label = "tilt")
    val pressScale by animateFloatAsState(if (pressed) 0.95f else 1f, tween(Motion.QUICK), label = "press")
    val shape = TodoTheme.shapes.sticker
    val focusColor = MaterialTheme.colorScheme.primary

    Box(
        modifier = modifier
            .size(Spacing.minTouchTarget)
            .toggleable(
                value = done,
                enabled = enabled,
                role = Role.Checkbox,
                interactionSource = interaction,
                indication = null,
                onValueChange = { onToggle() },
            )
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        val body = Modifier
            .size(size)
            .scale(pressScale * landing)
            .rotate(tilt)
            .clearAndSetSemantics {}
            .then(if (focused) Modifier.border(2.dp, focusColor, shape) else Modifier)
        when (state) {
            StampState.Done -> Box(
                body
                    .shadow(6.dp, shape, ambientColor = TodoTheme.colors.stickerShadow, spotColor = TodoTheme.colors.stickerShadow)
                    .background(TodoTheme.colors.stickerEdge, shape)
                    .padding(3.dp)
                    .clip(shape)
                    .background(color),
                contentAlignment = Alignment.Center,
            ) { Tick(TodoTheme.colors.stickerOn, size * 0.5f) }

            StampState.Due -> Box(
                body.dashedOutline(TodoTheme.colors.stickerSlot, 16.dp),
                contentAlignment = Alignment.Center,
            ) { Tick(TodoTheme.colors.stickerSlot, size * 0.42f) }

            // Schedule Blue outline and count, like the partial tile on Today (DESIGN.md).
            StampState.Partial -> Box(
                body.clip(shape)
                    .background(TodoTheme.colors.scheduleContainer)
                    .border(2.dp, TodoTheme.colors.scheduleFg, shape),
                contentAlignment = Alignment.Center,
            ) {
                Text(count.orEmpty(), style = TodoTheme.type.labelDefault, color = TodoTheme.colors.scheduleFg, maxLines = 1)
            }

            StampState.Skipped -> Box(
                body.clip(shape).background(TodoTheme.colors.sunken),
                contentAlignment = Alignment.Center,
            ) { Tick(MaterialTheme.colorScheme.onSurfaceVariant, size * 0.42f, R.drawable.ic_x) }

            StampState.NotToday -> Box(
                body.clip(shape).background(TodoTheme.colors.sunken),
                contentAlignment = Alignment.Center,
            ) {
                Text("–", style = TodoTheme.type.headingSection, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/**
 * The signature moment (DESIGN.md): a sticker that becomes [done] drops in from a little larger.
 * Returns the scale to apply. Only on a change, not on first show; "remove animations" makes it instant.
 */
@Composable
fun stickerLanding(done: Boolean): Float {
    val landing = remember { Animatable(1f) }
    var seen by remember { mutableStateOf(false) }
    LaunchedEffect(done) {
        if (seen && done) {
            landing.snapTo(1.18f)
            landing.animateTo(1f, tween(Motion.STAMP))
        }
        seen = true
    }
    return landing.value
}

@Composable
internal fun Tick(tint: Color, size: Dp, icon: Int = R.drawable.ic_check) {
    Icon(painterResource(icon), contentDescription = null, tint = tint, modifier = Modifier.size(size))
}

/**
 * One day of the week row on a habit card. Done days are small tilted stickers in the habit colour;
 * today's empty slot is outlined in the schedule blue; days off are a dash. Skipped is grey, never red.
 */
@Composable
fun WeekMark(state: WeekMarkState, color: Color, modifier: Modifier = Modifier) {
    val shape = TodoTheme.shapes.cell
    val box = modifier.size(28.dp)
    when (state) {
        WeekMarkState.Done -> Box(
            box.rotate(SMALL_TILT)
                .shadow(2.dp, shape, ambientColor = TodoTheme.colors.stickerShadow, spotColor = TodoTheme.colors.stickerShadow)
                .background(TodoTheme.colors.stickerEdge, shape)
                .padding(2.dp)
                .clip(shape)
                .background(color),
            contentAlignment = Alignment.Center,
        ) { Tick(TodoTheme.colors.stickerOn, 14.dp) }

        WeekMarkState.Skipped -> Box(
            box.border(1.5.dp, MaterialTheme.colorScheme.outline, shape),
            contentAlignment = Alignment.Center,
        ) { Tick(MaterialTheme.colorScheme.onSurfaceVariant, 14.dp, R.drawable.ic_x) }

        WeekMarkState.Today -> Box(box.dashedOutline(TodoTheme.colors.scheduleFg, 7.dp, dash = 3.dp))

        // A missed day is an empty slot that stays empty: grey dashes, like a later day, never red.
        WeekMarkState.Missed, WeekMarkState.Scheduled ->
            Box(box.dashedOutline(TodoTheme.colors.stickerSlot, 7.dp, width = 1.dp, dash = 3.dp))

        WeekMarkState.Off -> Box(box, contentAlignment = Alignment.Center) {
            Text("–", style = TodoTheme.type.bodySmall, color = TodoTheme.colors.textDisabled)
        }
    }
}

/**
 * One day of the month grid on the habit detail (Figma "Day cell"). Done days are stickers in the
 * habit colour with a tick; skipped is sunken with a skip icon; missed is white with a grey ×; today
 * is dashed blue; later habit days are dashed grey; days off are the bare number.
 * [label] is what TalkBack says, e.g. "16 December 2026, done".
 */
@Composable
fun DayCell(day: Int, state: WeekMarkState, color: Color, label: String, modifier: Modifier = Modifier) {
    val shape = TodoTheme.shapes.dayCell
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val box = modifier.height(44.dp.withFontScale()).clearAndSetSemantics { contentDescription = label }
    val (styled, numeral, mark) = when (state) {
        WeekMarkState.Done -> Triple(
            box.shadow(2.dp, shape, ambientColor = TodoTheme.colors.stickerShadow, spotColor = TodoTheme.colors.stickerShadow)
                .background(TodoTheme.colors.stickerEdge, shape)
                .padding(2.dp)
                .clip(shape)
                .background(color),
            TodoTheme.colors.stickerOn,
            R.drawable.ic_check,
        )
        WeekMarkState.Skipped -> Triple(box.clip(shape).background(TodoTheme.colors.sunken), muted, R.drawable.ic_skip_forward)
        WeekMarkState.Missed -> Triple(
            box.clip(shape).background(MaterialTheme.colorScheme.surface).border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape),
            muted,
            R.drawable.ic_x,
        )
        WeekMarkState.Today -> Triple(box.dashedOutline(TodoTheme.colors.scheduleFg, 10.dp), TodoTheme.colors.scheduleFg, null)
        WeekMarkState.Scheduled -> Triple(box.dashedOutline(TodoTheme.colors.stickerSlot, 10.dp, width = 1.dp), muted, null)
        WeekMarkState.Off -> Triple(box, TodoTheme.colors.textDisabled, null)
    }
    Column(styled, verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(day.toString(), style = TodoTheme.type.labelDefault, color = numeral, softWrap = false)
        if (mark != null) Tick(numeral, 14.dp, mark)
    }
}
