package com.scamchickenwings.todoapp.ui.category

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.domain.model.Category
import com.scamchickenwings.todoapp.ui.components.AddButton
import com.scamchickenwings.todoapp.ui.components.BackTopBar
import com.scamchickenwings.todoapp.ui.components.EmptyState
import com.scamchickenwings.todoapp.ui.components.HabitIcon
import com.scamchickenwings.todoapp.ui.components.LoadFailedBanner
import com.scamchickenwings.todoapp.ui.components.detailCard
import com.scamchickenwings.todoapp.ui.theme.Spacing
import com.scamchickenwings.todoapp.ui.theme.TodoTheme

/** Room for the add button over the last card (design-system.md §8). */
private val ListEndPadding = 88.dp

@Composable
fun CategoryListRoute(
    onBack: () -> Unit,
    onOpenCategory: (Long) -> Unit,
    viewModel: CategoryListViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var adding by rememberSaveable { mutableStateOf(false) }
    CategoryListScreen(
        state = state,
        onBack = onBack,
        onAdd = { adding = true },
        onOpen = onOpenCategory,
        onRetry = viewModel::retry,
    )
    if (adding) CategoryEditSheet(category = null, onSaved = { adding = false }, onDismiss = { adding = false })
}

/**
 * S15 Categories. Not in Figma yet: built from S09's top bar and S10's card. Icons sit on a plain tile,
 * because sticker colours are for habits only.
 */
@Composable
fun CategoryListScreen(
    state: CategoryListState,
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onOpen: (Long) -> Unit,
    onRetry: () -> Unit,
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        topBar = { BackTopBar(onBack = onBack, title = stringResource(R.string.categories)) },
        floatingActionButton = {
            AddButton(
                label = stringResource(R.string.category),
                description = stringResource(R.string.category_add_description),
                onClick = onAdd,
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = Spacing.screenMargin, end = Spacing.screenMargin, bottom = ListEndPadding),
            verticalArrangement = Arrangement.spacedBy(Spacing.betweenCards),
        ) {
            when (state) {
                CategoryListState.Loading -> Unit
                CategoryListState.Failed -> item(key = "failed") { LoadFailedBanner(onRetry) }
                is CategoryListState.Loaded -> if (state.categories.isEmpty()) {
                    item(key = "empty") {
                        EmptyState(
                            title = stringResource(R.string.categories_empty_title),
                            body = stringResource(R.string.categories_empty_body),
                        )
                    }
                } else {
                    items(state.categories, key = { it.id }) { category ->
                        CategoryRow(category, onOpen = { onOpen(category.id) }, modifier = Modifier.animateItem())
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryRow(category: Category, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .detailCard()
            .clip(TodoTheme.shapes.page)
            .clickable(role = Role.Button, onClick = onOpen)
            .heightIn(min = 72.dp)
            .padding(horizontal = Spacing.x16, vertical = Spacing.x12),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.x12),
    ) {
        CategoryTile(category.icon)
        Column(Modifier.weight(1f)) {
            Text(
                category.name,
                style = TodoTheme.type.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                categoryProgress(category),
                style = TodoTheme.type.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(
            painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** A category's icon on a plain tile. */
@Composable
fun CategoryTile(icon: String, modifier: Modifier = Modifier) {
    Box(
        modifier.size(40.dp).clip(TodoTheme.shapes.dayCell).background(TodoTheme.colors.sunken),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(HabitIcon.fromKey(icon).drawable),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(24.dp),
        )
    }
}

/** B15: "3 of 8 done". */
@Composable
fun categoryProgress(category: Category): String = when (category.total) {
    0 -> stringResource(R.string.category_no_todos)
    category.done -> stringResource(R.string.category_all_done, category.total)
    else -> stringResource(R.string.category_progress, category.done, category.total)
}
