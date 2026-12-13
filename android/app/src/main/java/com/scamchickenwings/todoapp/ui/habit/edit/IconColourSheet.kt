package com.scamchickenwings.todoapp.ui.habit.edit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.ui.components.HabitIcon
import com.scamchickenwings.todoapp.ui.components.PrimaryButton
import com.scamchickenwings.todoapp.ui.components.label
import com.scamchickenwings.todoapp.ui.theme.Spacing
import com.scamchickenwings.todoapp.ui.theme.StickerColor
import com.scamchickenwings.todoapp.ui.theme.TodoTheme
import kotlinx.coroutines.launch

/** P05: pick the habit's colour and icon. Choices apply at once; Done closes the sheet. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IconColourSheet(
    icon: HabitIcon,
    color: StickerColor,
    onIcon: (HabitIcon) -> Unit,
    onColor: (StickerColor) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = TodoTheme.shapes.sheet.copy(bottomStart = ZeroCorner, bottomEnd = ZeroCorner),
        // The M3 default (surfaceContainerLow) is the sunken tone here: sheets sit above the page.
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(Modifier.padding(horizontal = Spacing.screenMargin).padding(bottom = Spacing.x16)) {
            Text(
                stringResource(R.string.habit_icon_colour),
                modifier = Modifier.semantics { heading() },
                style = TodoTheme.type.headingSection,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(Spacing.x16))
            SectionLabel(stringResource(R.string.colour))
            Row(
                Modifier.fillMaxWidth().selectableGroup(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                StickerColor.entries.forEach { option ->
                    ColourDot(option, selected = option == color, onClick = { onColor(option) })
                }
            }
            Spacer(Modifier.height(Spacing.x16))
            SectionLabel(stringResource(R.string.icon))
            // Five columns spread over the width, so the last row lines up with the ones above.
            Column(
                Modifier.fillMaxWidth().selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(Spacing.x12),
            ) {
                HabitIcon.entries.chunked(ICONS_PER_ROW).forEach { row ->
                    Row(Modifier.fillMaxWidth()) {
                        repeat(ICONS_PER_ROW) { i ->
                            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                row.getOrNull(i)?.let { option ->
                                    IconTileChoice(option, color, selected = option == icon, onClick = { onIcon(option) })
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(Spacing.x16))
            PrimaryButton(
                text = stringResource(R.string.action_done),
                onClick = { scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() } },
            )
        }
    }
}

private val ZeroCorner = CornerSize(0.dp)
private const val ICONS_PER_ROW = 5

@Composable
private fun SectionLabel(text: String) {
    Text(text, style = TodoTheme.type.labelDefault, color = MaterialTheme.colorScheme.onSurface)
    Spacer(Modifier.height(Spacing.x12))
}

@Composable
private fun ColourDot(option: StickerColor, selected: Boolean, onClick: () -> Unit) {
    val name = stringResource(option.label)
    Box(
        Modifier
            .size(44.dp)
            .clip(CircleShape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .clearAndSetSemantics { contentDescription = name }
            .then(if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape) else Modifier)
            .padding(4.dp)
            .clip(CircleShape)
            .background(option.color),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Icon(
                painterResource(R.drawable.ic_check),
                contentDescription = null,
                tint = TodoTheme.colors.stickerOn,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun IconTileChoice(option: HabitIcon, color: StickerColor, selected: Boolean, onClick: () -> Unit) {
    val name = stringResource(option.label)
    val shape = TodoTheme.shapes.control
    Box(
        Modifier
            .size(56.dp)
            .clip(shape)
            .background(if (selected) color.color else TodoTheme.colors.sunken)
            .then(if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape) else Modifier)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .clearAndSetSemantics { contentDescription = name },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(option.drawable),
            contentDescription = null,
            // Ink on a sticker colour in both modes; the page text colour on the sunken tile.
            tint = if (selected) TodoTheme.colors.stickerOn else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(24.dp),
        )
    }
}
