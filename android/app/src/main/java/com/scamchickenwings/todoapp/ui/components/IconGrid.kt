package com.scamchickenwings.todoapp.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.scamchickenwings.todoapp.ui.theme.Spacing
import com.scamchickenwings.todoapp.ui.theme.TodoTheme

private const val ICONS_PER_ROW = 5

/**
 * The twelve icons to choose from (P05 for habits, categories too). [selectedFill] is the habit's
 * sticker colour; without one the chosen tile stays plain, because sticker colours are for habits only.
 */
@Composable
fun IconGrid(
    selected: HabitIcon,
    onSelect: (HabitIcon) -> Unit,
    modifier: Modifier = Modifier,
    selectedFill: Color? = null,
) {
    // Five columns spread over the width, so the last row lines up with the ones above.
    Column(modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(Spacing.x12)) {
        HabitIcon.entries.chunked(ICONS_PER_ROW).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                repeat(ICONS_PER_ROW) { i ->
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        row.getOrNull(i)?.let { option ->
                            IconTileChoice(option, selectedFill, selected = option == selected, onClick = { onSelect(option) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IconTileChoice(option: HabitIcon, selectedFill: Color?, selected: Boolean, onClick: () -> Unit) {
    val name = stringResource(option.label)
    val shape = TodoTheme.shapes.control
    val fill = selectedFill.takeIf { selected }
    Box(
        Modifier
            .size(56.dp)
            .clip(shape)
            .background(fill ?: TodoTheme.colors.sunken)
            .then(if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape) else Modifier)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .clearAndSetSemantics { contentDescription = name },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(option.drawable),
            contentDescription = null,
            // Ink on a sticker colour in both modes; the page text colour on the sunken tile.
            tint = if (fill != null) TodoTheme.colors.stickerOn else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(24.dp),
        )
    }
}
