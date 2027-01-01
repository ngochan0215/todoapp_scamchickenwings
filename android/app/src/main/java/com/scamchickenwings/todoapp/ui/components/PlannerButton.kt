package com.scamchickenwings.todoapp.ui.components

import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.scamchickenwings.todoapp.R

/** H01: opens the AI planner, from the top bar of Todos and of Habits, because a plan can hold both. */
@Composable
fun PlannerButton(onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(
            painterResource(R.drawable.ic_sparkles),
            contentDescription = stringResource(R.string.plan_title),
            tint = MaterialTheme.colorScheme.onBackground,
        )
    }
}
