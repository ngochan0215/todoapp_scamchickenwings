package com.scamchickenwings.todoapp.ui.plan

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.scamchickenwings.todoapp.ui.theme.Motion
import com.scamchickenwings.todoapp.ui.theme.Spacing
import com.scamchickenwings.todoapp.ui.theme.TodoTheme
import kotlinx.coroutines.delay

/**
 * S16 while the AI works: blank slots that become cards of the draft one by one. It shows that something
 * is going on, not how far it is, which nobody knows. The pauses grow, so a wait of a minute never stands
 * still for long and never gets busy. Nothing moves the layout, and TalkBack gets only the text above it.
 */
@Composable
fun DraftingCards(modifier: Modifier = Modifier) {
    var written by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        // "Remove animations" makes each card's own change instant; the pauses have to go as well.
        if (coroutineContext[MotionDurationScale]?.scaleFactor == 0f) written = PAUSES_MS.size
        while (written < PAUSES_MS.size) {
            delay(PAUSES_MS[written])
            written++
        }
    }
    Column(modifier.clearAndSetSemantics {}, verticalArrangement = Arrangement.spacedBy(Spacing.betweenCards)) {
        repeat(PAUSES_MS.size) { DraftingCard(written = it < written, lines = LINES[it % LINES.size]) }
    }
}

/** The shape of a card in the review: a box, a title, a description and a tag. */
@Composable
private fun DraftingCard(written: Boolean, lines: List<Float>) {
    val fill by animateColorAsState(
        if (written) MaterialTheme.colorScheme.surface else TodoTheme.colors.sunken,
        tween(Motion.MOVE),
        label = "card",
    )
    // Each line takes one "move", after the one above it.
    val progress by animateFloatAsState(
        if (written) lines.size.toFloat() else 0f,
        tween(Motion.MOVE * lines.size, easing = LinearEasing),
        label = "lines",
    )
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = CARD_HEIGHT)
            .background(fill, TodoTheme.shapes.page)
            .padding(start = Spacing.x4, end = Spacing.x12),
        horizontalArrangement = Arrangement.spacedBy(Spacing.x12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(Spacing.minTouchTarget), contentAlignment = Alignment.Center) {
            if (written) Checkbox(checked = progress >= lines.size, onCheckedChange = null)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.x8)) {
            lines.forEachIndexed { index, width ->
                Line(width, if (index == 0) Spacing.x12 else Spacing.x8) { (progress - index).coerceIn(0f, 1f) }
            }
        }
    }
}

/** [drawn] is read while drawing, so a growing line does not lay the screen out again. */
@Composable
private fun Line(width: Float, height: Dp, drawn: () -> Float) {
    val color = TodoTheme.colors.sunken
    Box(
        Modifier.fillMaxWidth(width).height(height).drawBehind {
            drawRoundRect(color, size = Size(size.width * drawn(), size.height), cornerRadius = CornerRadius(size.height / 2))
        },
    )
}

/** Before each card, in ms: most drafts take seconds, and the last card comes after about 40. */
private val PAUSES_MS = listOf(300L, 1_200L, 2_000L, 4_000L, 10_000L, 20_000L)

/** How wide the lines are, so that the cards do not look copied. */
private val LINES = listOf(listOf(0.7f, 0.9f, 0.3f), listOf(0.55f, 0.75f, 0.4f), listOf(0.8f, 0.6f, 0.3f))

private val CARD_HEIGHT = 84.dp
