package com.scamchickenwings.todoapp.ui.category

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.domain.model.Category
import com.scamchickenwings.todoapp.domain.model.CategoryError
import com.scamchickenwings.todoapp.ui.components.ChoiceRow
import com.scamchickenwings.todoapp.ui.components.HabitIcon
import com.scamchickenwings.todoapp.ui.components.IconGrid
import com.scamchickenwings.todoapp.ui.components.OptionSheet
import com.scamchickenwings.todoapp.ui.components.PrimaryButton
import com.scamchickenwings.todoapp.ui.components.TextActionButton
import com.scamchickenwings.todoapp.ui.components.TodoTextField
import com.scamchickenwings.todoapp.ui.theme.Spacing
import com.scamchickenwings.todoapp.ui.theme.TodoTheme

/** B14: name and icon of a new category, or of [category]. [onSaved] gets its id. */
@Composable
fun CategoryEditSheet(
    category: Category?,
    onSaved: (Long) -> Unit,
    onDismiss: () -> Unit,
    viewModel: CategoryEditViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state) {
        (state as? CategoryEditState.Saved)?.let {
            viewModel.reset()
            onSaved(it.id)
        }
    }
    CategoryEditSheet(
        category = category,
        state = state,
        onChange = viewModel::reset,
        onSave = { name, icon -> viewModel.save(category?.id, name, icon) },
        onDismiss = {
            viewModel.reset()
            onDismiss()
        },
    )
}

@Composable
fun CategoryEditSheet(
    category: Category?,
    state: CategoryEditState,
    onChange: () -> Unit,
    onSave: (String, HabitIcon) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable(category?.id) { mutableStateOf(category?.name.orEmpty()) }
    var icon by rememberSaveable(category?.id) { mutableStateOf(category?.let { HabitIcon.fromKey(it.icon) } ?: HabitIcon.Default) }
    OptionSheet(
        title = stringResource(if (category == null) R.string.category_new else R.string.category_edit),
        onDismiss = onDismiss,
    ) {
        TodoTextField(
            value = name,
            onValueChange = { name = it; onChange() },
            label = stringResource(R.string.category_name),
            maxLength = Category.MAX_NAME_LENGTH,
            placeholder = stringResource(R.string.category_name_hint),
            error = when (state) {
                is CategoryEditState.Rejected -> stringResource(state.error.message)
                CategoryEditState.Failed -> stringResource(R.string.error_generic)
                else -> null
            },
        )
        Spacer(Modifier.height(Spacing.x16))
        Text(
            stringResource(R.string.icon),
            style = TodoTheme.type.labelDefault,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(Spacing.x12))
        IconGrid(selected = icon, onSelect = { icon = it })
        Spacer(Modifier.height(Spacing.x24))
        PrimaryButton(
            text = stringResource(R.string.category_save),
            onClick = { onSave(name, icon) },
            enabled = state != CategoryEditState.Saving,
        )
    }
}

private val CategoryError.message: Int
    get() = when (this) {
        CategoryError.NAME_EMPTY -> R.string.category_error_name_empty
        CategoryError.NAME_TOO_LONG -> R.string.category_error_name_too_long
        CategoryError.NAME_TAKEN -> R.string.category_error_name_taken
        CategoryError.NOT_FOUND -> R.string.category_error_gone
    }

/** P14 (B15): the category of a todo, on S11. A tap applies it and closes the sheet. */
@Composable
fun CategoryPickerSheet(
    categories: List<Category>,
    selected: Long?,
    onPick: (Long?) -> Unit,
    onNew: () -> Unit,
    onDismiss: () -> Unit,
) {
    OptionSheet(title = stringResource(R.string.category), onDismiss = onDismiss) {
        Column(Modifier.selectableGroup()) {
            ChoiceRow(
                label = stringResource(R.string.category_none),
                selected = categories.none { it.id == selected },
                onClick = { onPick(null) },
            )
            categories.forEach { category ->
                ChoiceRow(
                    label = category.name,
                    selected = category.id == selected,
                    onClick = { onPick(category.id) },
                    icon = HabitIcon.fromKey(category.icon).drawable,
                )
            }
        }
        TextActionButton(stringResource(R.string.category_new), onClick = onNew)
    }
}
