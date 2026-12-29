package com.scamchickenwings.todoapp.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.scamchickenwings.todoapp.R

/** F12: a screen whose data could not be read, with a way to try again. */
@Composable
fun LoadFailedBanner(onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Banner(
        text = stringResource(R.string.load_failed),
        tone = BannerTone.Warning,
        action = stringResource(R.string.action_try_again),
        onAction = onRetry,
        modifier = modifier,
    )
}
