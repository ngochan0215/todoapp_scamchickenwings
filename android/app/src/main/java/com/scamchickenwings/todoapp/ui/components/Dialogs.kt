package com.scamchickenwings.todoapp.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.ui.theme.Spacing
import com.scamchickenwings.todoapp.ui.theme.TodoTheme

/** Dialogs are only for what can't be undone: dropping what was typed on a form is one of those. */
@Composable
fun DiscardDialog(onDiscard: () -> Unit, onKeep: () -> Unit) {
    AlertDialog(
        onDismissRequest = onKeep,
        title = { Text(stringResource(R.string.discard_title)) },
        text = { Text(stringResource(R.string.discard_body)) },
        confirmButton = {
            TextButton(onClick = onDiscard) {
                Text(stringResource(R.string.discard_confirm), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onKeep) { Text(stringResource(R.string.discard_keep)) } },
    )
}

/**
 * Dialog "Info" (P02, P03, P09): says why something is needed before Android asks for it, or what a
 * step will do. [confirm] goes on.
 */
@Composable
fun InfoDialog(
    title: String,
    body: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    dismiss: String = stringResource(R.string.dialog_not_now),
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = TodoTheme.type.headingSection) },
        text = { Text(body, style = TodoTheme.type.bodyDefault) },
        confirmButton = {
            Button(onClick = onConfirm, shape = TodoTheme.shapes.control) {
                Text(confirm, style = TodoTheme.type.labelLarge)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(dismiss, style = TodoTheme.type.labelLarge)
            }
        },
    )
}

/**
 * Dialog "Danger" (P01): for what can't be undone. [body] names the item and what goes with it;
 * [confirm] is the red button, e.g. "Delete habit". [extra] goes under the body, e.g. a [CheckRow].
 */
@Composable
fun DangerDialog(
    title: String,
    body: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    extra: (@Composable () -> Unit)? = null,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = TodoTheme.type.headingSection) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.x8)) {
                Text(body, style = TodoTheme.type.bodyDefault)
                extra?.invoke()
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                shape = TodoTheme.shapes.control,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
            ) { Text(confirm, style = TodoTheme.type.labelLarge) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel), style = TodoTheme.type.labelLarge)
            }
        },
    )
}
