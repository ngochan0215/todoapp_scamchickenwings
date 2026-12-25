package com.scamchickenwings.todoapp.ui.components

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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.ui.dashboard.TileState
import com.scamchickenwings.todoapp.ui.theme.Motion
import com.scamchickenwings.todoapp.ui.theme.Spacing
import com.scamchickenwings.todoapp.ui.theme.StickerColor
import com.scamchickenwings.todoapp.ui.theme.TodoTheme

private val TileWidth = 116.dp
private val TileHeight = 114.dp

/**
 * One habit in Today's sideways row (Figma "Habit sticker tile"). Due is a dashed slot that says
 * "Tap to stick"; done is a die-cut sticker in the habit colour, tilted by [tilt]; skipped is grey
 * with a skip icon. Tapping a due tile checks in, tapping a done one takes it back.
 * [detail] is the second line ("Done 07:40"); [label] is what TalkBack says.
 */
@Composable
fun HabitStickerTile(
    name: String,
    icon: HabitIcon,
    color: StickerColor,
    state: TileState,
    detail: String,
    label: String,
    tilt: Float,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val focused by interaction.collectIsFocusedAsState()
    val done = state == TileState.Done
    val landing = stickerLanding(done)
    val angle by animateFloatAsState(if (done) tilt else 0f, tween(Motion.STAMP), label = "tilt")
    val pressScale by animateFloatAsState(if (pressed) 0.95f else 1f, tween(Motion.QUICK), label = "press")
    val shape = TodoTheme.shapes.page

    val body = when (state) {
        TileState.Done -> Modifier
            .shadow(6.dp, shape, ambientColor = TodoTheme.colors.stickerShadow, spotColor = TodoTheme.colors.stickerShadow)
            .background(TodoTheme.colors.stickerEdge, shape)
            .padding(3.dp)
            .clip(shape)
            .background(color.color)
        TileState.Due -> Modifier
            .background(MaterialTheme.colorScheme.surface, shape)
            .dashedOutline(TodoTheme.colors.stickerSlot, 20.dp, width = 2.dp)
        TileState.Skipped -> Modifier.background(TodoTheme.colors.sunken, shape)
    }
    val ink = if (done) TodoTheme.colors.stickerOn else MaterialTheme.colorScheme.onSurface
    val muted = if (done) TodoTheme.colors.stickerOn else MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier
            .size(TileWidth, TileHeight)
            .toggleable(
                value = done,
                enabled = state != TileState.Skipped,
                role = Role.Checkbox,
                interactionSource = interaction,
                indication = null,
                onValueChange = { onToggle() },
            )
            .clearAndSetSemantics { contentDescription = label }
            .scale(pressScale * landing)
            .rotate(angle)
            .then(if (focused) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape) else Modifier)
            .then(body)
            .padding(horizontal = Spacing.x12, vertical = 9.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Box(
            Modifier
                .size(24.dp)
                .clip(TodoTheme.shapes.tileIcon)
                .background(if (done) TodoTheme.colors.stickerIconWash else color.color),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(icon.drawable), null, tint = TodoTheme.colors.stickerOn, modifier = Modifier.size(18.dp))
        }
        Text(name, style = TodoTheme.type.tileTitle, color = ink, maxLines = 3, overflow = TextOverflow.Ellipsis)
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (state == TileState.Skipped) {
                Icon(painterResource(R.drawable.ic_skip_forward), null, tint = muted, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(Spacing.x4))
            }
            Text(detail, style = TodoTheme.type.tileDetail, color = muted, maxLines = 1)
        }
    }
}

/** A tile-shaped placeholder while Today loads (Figma "Habit sticker tile", Loading). */
@Composable
fun HabitStickerTilePlaceholder(modifier: Modifier = Modifier) {
    Box(modifier.size(TileWidth, TileHeight).background(TodoTheme.colors.sunken, TodoTheme.shapes.page))
}

/** Names a group and says how much is left (Figma "Section header"). */
@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, trailing: String? = null) {
    Row(
        modifier.fillMaxWidth().heightIn(min = Spacing.x48).padding(horizontal = Spacing.x16),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.x8),
    ) {
        Text(
            title,
            modifier = Modifier.weight(1f).semantics { heading() },
            style = TodoTheme.type.headingSection,
            color = MaterialTheme.colorScheme.onBackground,
        )
        if (trailing != null) {
            Text(trailing, style = TodoTheme.type.labelDefault, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
