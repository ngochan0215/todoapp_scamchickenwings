package com.scamchickenwings.todoapp.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.ui.theme.TodoTheme

/** G04: opens the focus timer from a detail screen (S07, S10). Not drawn in Figma; a settings row in the detail card. */
@Composable
fun FocusRow(onClick: () -> Unit) {
    Column(Modifier.detailCard().clip(TodoTheme.shapes.page)) {
        SettingsRow(
            label = stringResource(R.string.focus_title),
            support = stringResource(R.string.focus_row_support),
            icon = R.drawable.ic_timer,
            onClick = onClick,
        )
    }
}
