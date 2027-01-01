package com.scamchickenwings.todoapp.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.scamchickenwings.todoapp.ui.theme.Spacing
import com.scamchickenwings.todoapp.ui.theme.TodoTheme

/**
 * Shared empty state (F05, P13): a blank planner page, what the screen is for, and nothing else. The
 * one action stays where it always is (the screen's add button), so it is not repeated here.
 */
@Composable
fun EmptyState(title: String, body: String, modifier: Modifier = Modifier, art: @Composable () -> Unit = { BlankPage() }) {
    val shape = TodoTheme.shapes.page
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(horizontal = Spacing.x24, vertical = Spacing.x32),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        art()
        Spacer(Modifier.height(Spacing.x20))
        Text(
            title,
            modifier = Modifier.semantics { heading() },
            style = TodoTheme.type.headingSection,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(Spacing.x12))
        Text(
            body,
            style = TodoTheme.type.bodyDefault,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/** The planner page drawing: decorative, so TalkBack skips it. */
@Composable
private fun BlankPage() {
    val edge = MaterialTheme.colorScheme.outline
    val rule = MaterialTheme.colorScheme.outlineVariant
    val highlight = TodoTheme.colors.highlightFill
    Canvas(Modifier.size(width = 104.dp, height = 124.dp)) {
        val stroke = 2.dp.toPx()
        drawRoundRect(
            color = edge,
            topLeft = Offset(stroke / 2, stroke / 2),
            size = Size(size.width - stroke, size.height - stroke),
            cornerRadius = CornerRadius(12.dp.toPx()),
            style = Stroke(stroke),
        )
        val left = 16.dp.toPx()
        drawRoundRect(
            color = highlight,
            topLeft = Offset(left, 18.dp.toPx()),
            size = Size(56.dp.toPx(), 12.dp.toPx()),
            cornerRadius = CornerRadius(6.dp.toPx()),
        )
        repeat(3) { i ->
            val y = (50 + i * 25).dp.toPx()
            drawCircle(edge, radius = 4.dp.toPx(), center = Offset(left + 4.dp.toPx(), y), style = Stroke(1.5.dp.toPx()))
            drawLine(
                rule,
                start = Offset(left + 16.dp.toPx(), y),
                end = Offset(size.width - left, y),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
    }
}
