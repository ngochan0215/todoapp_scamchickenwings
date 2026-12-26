package com.scamchickenwings.todoapp.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.scamchickenwings.todoapp.ui.theme.Motion
import com.scamchickenwings.todoapp.ui.theme.Spacing
import com.scamchickenwings.todoapp.ui.theme.TodoTheme

/**
 * A milestone sticker (G10): the number of days in a row. Earned is a die-cut sticker in the habit's
 * [color]; until then it is the same empty dashed slot as a habit that is still due.
 */
@Composable
fun MilestoneSticker(days: Int, earned: Boolean, color: Color, modifier: Modifier = Modifier) {
    val shape = TodoTheme.shapes.sticker
    val shadow = TodoTheme.colors.stickerShadow
    val landing = stickerLanding(earned)
    val tilt by animateFloatAsState(if (earned) STICKER_TILT else 0f, tween(Motion.STAMP), label = "tilt")
    val body = if (earned) {
        Modifier
            .shadow(6.dp, shape, ambientColor = shadow, spotColor = shadow)
            .background(TodoTheme.colors.stickerEdge, shape)
            .padding(3.dp)
            .clip(shape)
            .background(color)
    } else {
        // The same space as the die-cut edge above, so a row of both lines up.
        Modifier.padding(3.dp).dashedOutline(TodoTheme.colors.stickerSlot, 16.dp)
    }
    Box(
        modifier.scale(landing).rotate(tilt).then(body).widthIn(min = 64.dp).heightIn(min = 56.dp).padding(horizontal = Spacing.x8),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            days.toString(),
            style = TodoTheme.type.headingScreen,
            color = if (earned) TodoTheme.colors.stickerOn else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
