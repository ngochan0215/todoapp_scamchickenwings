package com.scamchickenwings.todoapp.ui.report

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.ui.components.RootTopBar
import com.scamchickenwings.todoapp.ui.components.SettingsRow
import com.scamchickenwings.todoapp.ui.components.detailCard
import com.scamchickenwings.todoapp.ui.theme.Spacing
import com.scamchickenwings.todoapp.ui.theme.TodoTheme

/** S05. Only the way into the sticker page (S12) so far; the weekly report itself is E01 to E07 in docs/PLAN.md. */
@Composable
fun ReportScreen(onOpenStickers: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.screenMargin)
            .padding(bottom = Spacing.x24),
    ) {
        RootTopBar(stringResource(R.string.nav_report))
        Column(Modifier.padding(top = Spacing.x8).detailCard().clip(TodoTheme.shapes.page)) {
            SettingsRow(
                label = stringResource(R.string.stickers_title),
                support = stringResource(R.string.stickers_support),
                icon = R.drawable.ic_calendar,
                onClick = onOpenStickers,
            )
        }
    }
}
