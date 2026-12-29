package com.scamchickenwings.todoapp.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.core.util.DaysMask
import com.scamchickenwings.todoapp.ui.habit.weekdaysFrom
import com.scamchickenwings.todoapp.ui.theme.Motion
import com.scamchickenwings.todoapp.ui.theme.Spacing
import com.scamchickenwings.todoapp.ui.theme.TodoTheme
import java.time.DayOfWeek

/**
 * Text field (Figma "Text field"): the label always shows above the box. Under it, the error in red
 * with an icon when there is one, otherwise the character counter. A null [maxLength] means no limit
 * and no counter.
 */
@Composable
fun TodoTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    maxLength: Int?,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    error: String? = null,
    singleLine: Boolean = true,
) {
    Column(modifier.fillMaxWidth()) {
        Text(label, style = TodoTheme.type.labelDefault, color = MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.height(Spacing.x8))
        OutlinedTextField(
            value = value,
            // Stops at the limit: the counter shows why nothing more goes in.
            onValueChange = { onValueChange(if (maxLength == null) it else it.takeWhole(maxLength)) },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .semantics {
                    contentDescription = label
                    if (error != null) error(error)
                },
            textStyle = TodoTheme.type.bodyDefault,
            placeholder = placeholder?.let { { Text(it, style = TodoTheme.type.bodyDefault) } },
            isError = error != null,
            singleLine = singleLine,
            maxLines = if (singleLine) 1 else 4,
            shape = TodoTheme.shapes.control,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                errorContainerColor = MaterialTheme.colorScheme.surface,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
                focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
        )
        if (error != null) {
            Spacer(Modifier.height(Spacing.x4))
            FieldError(error)
        } else if (maxLength != null) {
            Spacer(Modifier.height(Spacing.x4))
            Text(
                stringResource(R.string.counter, value.length, maxLength),
                style = TodoTheme.type.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The first [length] chars, or one fewer when that would cut an emoji in half. */
internal fun String.takeWhole(length: Int): String =
    if (this.length > length && this[length - 1].isHighSurrogate()) take(length - 1) else take(length)

/** An error under a field: red, with an icon, in plain words. Read out when it appears. */
@Composable
fun FieldError(message: String, modifier: Modifier = Modifier) {
    Row(
        modifier.semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(R.drawable.ic_circle_alert),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(Spacing.x4))
        Text(message, style = TodoTheme.type.labelSmall, color = MaterialTheme.colorScheme.error)
    }
}

/**
 * Picker field (Figma "Picker field"): a row that opens a sheet or the system date picker. The value
 * is in the schedule blue, then a chevron. A divider closes the row. Disabled, it is greyed out and
 * does nothing, e.g. Time while there is no date.
 */
@Composable
fun PickerField(
    @DrawableRes icon: Int,
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    error: String? = null,
    enabled: Boolean = true,
) {
    val disabled = TodoTheme.colors.textDisabled
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clip(TodoTheme.shapes.control)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .clearAndSetSemantics {
                    contentDescription = "$label, $value" + (error?.let { ", $it" } ?: "")
                    if (!enabled) disabled()
                }
                .padding(horizontal = Spacing.x4),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leading != null) {
                leading()
            } else {
                Icon(
                    painterResource(icon),
                    contentDescription = null,
                    tint = if (enabled) TodoTheme.colors.scheduleFg else disabled,
                    modifier = Modifier.size(24.dp),
                )
            }
            Spacer(Modifier.width(Spacing.x12))
            Text(
                label,
                modifier = Modifier.weight(1f),
                style = TodoTheme.type.bodyLarge,
                color = if (enabled) MaterialTheme.colorScheme.onBackground else disabled,
            )
            Text(
                value,
                // Half the row, so a long category name or a large font leaves room for the label.
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.End,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = TodoTheme.type.labelDefault,
                color = when {
                    !enabled -> disabled
                    error != null -> MaterialTheme.colorScheme.error
                    else -> TodoTheme.colors.scheduleFg
                },
            )
            Spacer(Modifier.width(Spacing.x8))
            Icon(
                painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = if (enabled) MaterialTheme.colorScheme.onSurfaceVariant else disabled,
                modifier = Modifier.size(20.dp),
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        if (error != null) {
            Spacer(Modifier.height(Spacing.x4))
            FieldError(error)
        }
    }
}

/** Two or three choices in a sunken track (Figma "Segment"). The selected one is ink with a tick. */
@Composable
fun SegmentedChoice(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(TodoTheme.shapes.control)
            .background(TodoTheme.colors.sunken)
            .padding(Spacing.x4)
            .selectableGroup(),
    ) {
        options.forEachIndexed { index, option ->
            val selected = index == selectedIndex
            val fill by animateColorAsState(
                if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                tween(Motion.QUICK),
                label = "segment",
            )
            val content = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
            // With large text the tick goes above the word, instead of breaking it.
            FlowRow(
                Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .clip(TodoTheme.shapes.control)
                    .background(fill)
                    .selectable(selected = selected, role = Role.RadioButton, onClick = { onSelect(index) }),
                horizontalArrangement = Arrangement.spacedBy(Spacing.x4, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.Center,
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                if (selected) {
                    Icon(
                        painterResource(R.drawable.ic_check),
                        contentDescription = null,
                        tint = content,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Text(
                    option,
                    style = TodoTheme.type.labelDefault,
                    color = content,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/**
 * One weekday of "Repeat on" (Figma "Weekday toggle"): ink when on, outlined when off. Seven fit in a
 * row on a 360 dp screen. [letter] shows; [name] is spoken.
 */
@Composable
fun WeekdayToggle(
    letter: String,
    name: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
) {
    val shape = TodoTheme.shapes.control
    val fill by animateColorAsState(
        if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        tween(Motion.QUICK),
        label = "weekday",
    )
    val edge = when {
        checked -> MaterialTheme.colorScheme.primary
        isError -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.outline
    }
    Box(
        modifier
            .size(width = 44.dp, height = 48.dp)
            .clip(shape)
            .background(fill)
            .border(1.dp, edge, shape)
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onCheckedChange)
            .clearAndSetSemantics { contentDescription = name },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            letter,
            style = TodoTheme.type.labelDefault,
            color = if (checked) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
    }
}

/** "Repeat on" (S08, S11): seven [WeekdayToggle]s from [weekStart] on, then the [error] or a [hint]. */
@Composable
fun RepeatOnField(
    mask: Int,
    weekStart: DayOfWeek,
    onToggle: (DayOfWeek) -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
    hint: String? = null,
) {
    val letters = stringArrayResource(R.array.weekday_letters)
    val names = stringArrayResource(R.array.weekday_names)
    Column(modifier) {
        Text(
            stringResource(R.string.habit_repeat_on),
            style = TodoTheme.type.labelDefault,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(Spacing.x8))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            weekdaysFrom(weekStart).forEach { day ->
                WeekdayToggle(
                    letter = letters[day.value - 1],
                    name = names[day.value - 1],
                    checked = DaysMask.contains(mask, day),
                    onCheckedChange = { onToggle(day) },
                    isError = error != null,
                )
            }
        }
        if (error != null) {
            Spacer(Modifier.height(Spacing.x8))
            FieldError(error)
        } else if (hint != null) {
            Spacer(Modifier.height(Spacing.x8))
            Text(hint, style = TodoTheme.type.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * A whole number with − and + (Figma S08 "Times a day"): [label] and [hint] on the left, the value
 * between the buttons. The buttons stop at [range].
 */
@Composable
fun CountStepper(
    label: String,
    hint: String,
    value: Int,
    onValueChange: (Int) -> Unit,
    range: IntRange,
    modifier: Modifier = Modifier,
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, style = TodoTheme.type.labelDefault, color = MaterialTheme.colorScheme.onBackground)
            Text(hint, style = TodoTheme.type.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(Spacing.x8))
        StepButton(R.drawable.ic_minus, stringResource(R.string.stepper_less, label), value > range.first) {
            onValueChange(value - 1)
        }
        Text(
            value.toString(),
            modifier = Modifier
                .width(Spacing.x48)
                .semantics { liveRegion = LiveRegionMode.Polite },
            style = TodoTheme.type.headingSection,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        StepButton(R.drawable.ic_plus, stringResource(R.string.stepper_more, label), value < range.last) {
            onValueChange(value + 1)
        }
    }
}

@Composable
private fun StepButton(@DrawableRes icon: Int, description: String, enabled: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled) {
        Icon(
            painterResource(icon),
            contentDescription = description,
            tint = if (enabled) MaterialTheme.colorScheme.onBackground else TodoTheme.colors.textDisabled,
        )
    }
}

/** Banner (Figma "Banner"): says what happened and, with [action], gives one way forward. */
enum class BannerTone { Overdue, Warning, Info }

@Composable
fun Banner(
    text: String,
    tone: BannerTone,
    modifier: Modifier = Modifier,
    action: String? = null,
    onAction: () -> Unit = {},
) {
    val (container, content) = when (tone) {
        BannerTone.Overdue -> TodoTheme.colors.overdueContainer to TodoTheme.colors.overdueFg
        BannerTone.Warning -> TodoTheme.colors.attentionContainer to TodoTheme.colors.attentionFg
        BannerTone.Info -> TodoTheme.colors.scheduleContainer to TodoTheme.colors.scheduleFg
    }
    val icon = when (tone) {
        BannerTone.Overdue -> R.drawable.ic_circle_alert
        BannerTone.Warning -> R.drawable.ic_triangle_alert
        BannerTone.Info -> R.drawable.ic_info
    }
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(TodoTheme.shapes.control)
            .background(container)
            .padding(start = Spacing.x16, end = if (action == null) Spacing.x16 else Spacing.x4)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = content, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(Spacing.x12))
        Text(
            text,
            modifier = Modifier.weight(1f).padding(vertical = Spacing.x12),
            style = TodoTheme.type.labelDefault,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (action != null) {
            Box(
                Modifier
                    .heightIn(min = Spacing.minTouchTarget)
                    .clip(TodoTheme.shapes.control)
                    .clickable(role = Role.Button, onClick = onAction)
                    .padding(horizontal = Spacing.x12),
                contentAlignment = Alignment.Center,
            ) {
                Text(action, style = TodoTheme.type.labelDefault, color = content)
            }
        }
    }
}
