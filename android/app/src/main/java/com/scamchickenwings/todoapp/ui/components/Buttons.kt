package com.scamchickenwings.todoapp.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.ui.theme.Spacing
import com.scamchickenwings.todoapp.ui.theme.TodoTheme

/**
 * The one Add button of a screen (Figma "Add button"): a highlighter block, bottom right, ink with
 * lime text. [label] is the short visible word ("Habit"); [description] is what TalkBack says.
 */
@Composable
fun AddButton(label: String, description: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    ExtendedFloatingActionButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 56.dp).semantics { contentDescription = description },
        shape = TodoTheme.shapes.control,
        containerColor = TodoTheme.colors.fabFill,
        contentColor = TodoTheme.colors.fabOn,
        elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 2.dp, pressedElevation = 0.dp),
    ) {
        Icon(painterResource(R.drawable.ic_plus), contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(Spacing.x8))
        Text(label, style = TodoTheme.type.labelLarge)
    }
}

/** Primary button: ink fill, full width in an action bar. One per screen. */
@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().heightIn(min = Spacing.minTouchTarget),
        shape = TodoTheme.shapes.control,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
        ),
    ) {
        Text(text, style = TodoTheme.type.labelLarge, textAlign = TextAlign.Center)
    }
}

/** Secondary button: outlined, full width. For the quieter action, e.g. "Undo today's check-in". */
@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().heightIn(min = Spacing.minTouchTarget),
        shape = TodoTheme.shapes.control,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
    ) {
        Text(text, style = TodoTheme.type.labelLarge, textAlign = TextAlign.Center)
    }
}

/** Text button (Figma "Button", Style Text): a quiet action in a list, e.g. "Show all 12 overdue". */
@Composable
fun TextActionButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    TextButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = Spacing.minTouchTarget),
        shape = TodoTheme.shapes.control,
        colors = ButtonDefaults.textButtonColors(contentColor = TodoTheme.colors.scheduleFg),
        contentPadding = PaddingValues(horizontal = 0.dp),
    ) {
        Text(text, style = TodoTheme.type.labelLarge, textAlign = TextAlign.Center)
    }
}

/** The bar pinned to the bottom of forms and detail screens, above the system navigation. */
@Composable
fun ActionBar(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier, color = MaterialTheme.colorScheme.surface) {
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(Modifier.padding(horizontal = Spacing.screenMargin, vertical = Spacing.x12), content = content)
        }
    }
}
