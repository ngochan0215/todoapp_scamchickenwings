package com.scamchickenwings.todoapp.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.ui.theme.Spacing
import com.scamchickenwings.todoapp.ui.theme.TodoTheme

/**
 * Figma "Settings row", Trailing Switch: an icon, a label with an optional support line, and a
 * switch, with a rule under it. The whole row toggles, and TalkBack reads it as one switch.
 */
@Composable
fun SwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    support: String? = null,
    /** On a form: lined up with, and coloured like, the [PickerField]s around it. */
    onForm: Boolean = false,
) {
    Column(modifier) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 72.dp)
                .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
                .padding(horizontal = if (onForm) Spacing.x4 else Spacing.x16, vertical = Spacing.x12),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (onForm) Spacing.x12 else Spacing.x16),
        ) {
            if (icon != null) {
                Icon(
                    painterResource(icon),
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    tint = if (onForm) TodoTheme.colors.scheduleFg else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(Modifier.weight(1f)) {
                Text(label, style = TodoTheme.type.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                if (support != null) {
                    Text(support, style = TodoTheme.type.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            TodoSwitch(checked)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/**
 * Figma "Switch": green track with a tick when on, so the state does not rest on colour alone;
 * a sunken track with an outlined thumb when off. The row handles the tap, so it has no listener.
 */
@Composable
private fun TodoSwitch(checked: Boolean) {
    Switch(
        checked = checked,
        onCheckedChange = null,
        // A thumb content keeps the thumb at 24 dp in both states, as in the design.
        thumbContent = {
            if (checked) Icon(painterResource(R.drawable.ic_check), contentDescription = null, modifier = Modifier.size(16.dp))
        },
        colors = SwitchDefaults.colors(
            checkedTrackColor = TodoTheme.colors.doneFg,
            checkedThumbColor = MaterialTheme.colorScheme.surface,
            checkedIconColor = TodoTheme.colors.doneFg,
            checkedBorderColor = TodoTheme.colors.doneFg,
            uncheckedTrackColor = TodoTheme.colors.sunken,
            uncheckedThumbColor = MaterialTheme.colorScheme.outline,
            uncheckedBorderColor = MaterialTheme.colorScheme.outline,
        ),
    )
}
