package com.scamchickenwings.todoapp.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.ui.theme.TodoTheme

/** The ⋮ menu of a detail screen's top bar (S07, S10): Edit, Archive when given (S07), then Delete in red. */
@Composable
fun MoreMenu(onEdit: () -> Unit, onDelete: () -> Unit, onArchive: (() -> Unit)? = null) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(
                painterResource(R.drawable.ic_ellipsis_vertical),
                contentDescription = stringResource(R.string.action_more),
                tint = MaterialTheme.colorScheme.onBackground,
            )
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            shape = TodoTheme.shapes.page,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            MenuItem(R.drawable.ic_pencil, stringResource(R.string.action_edit), MaterialTheme.colorScheme.onSurface) {
                open = false
                onEdit()
            }
            if (onArchive != null) {
                MenuItem(R.drawable.ic_archive, stringResource(R.string.action_archive), MaterialTheme.colorScheme.onSurface) {
                    open = false
                    onArchive()
                }
            }
            MenuItem(R.drawable.ic_trash_2, stringResource(R.string.action_delete), MaterialTheme.colorScheme.error) {
                open = false
                onDelete()
            }
        }
    }
}

@Composable
private fun MenuItem(icon: Int, text: String, color: Color, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(text, style = TodoTheme.type.bodyLarge, color = color) },
        leadingIcon = { Icon(painterResource(icon), contentDescription = null, tint = color) },
        onClick = onClick,
        modifier = Modifier.width(220.dp),
    )
}

/** The white, outlined card of a detail screen (S07 stats and calendar, S10 details). */
@Composable
fun Modifier.detailCard(): Modifier {
    val shape = TodoTheme.shapes.page
    return fillMaxWidth()
        .background(MaterialTheme.colorScheme.surface, shape)
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
}
