package com.scamchickenwings.todoapp.ui.category

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scamchickenwings.todoapp.data.repository.CategoryRepository
import com.scamchickenwings.todoapp.domain.model.Category
import com.scamchickenwings.todoapp.ui.DataLoader
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

sealed interface CategoryListState {
    data object Loading : CategoryListState
    data object Failed : CategoryListState
    data class Loaded(val categories: List<Category>) : CategoryListState
}

/** S15 (B14): every category with its progress. */
@HiltViewModel
class CategoryListViewModel @Inject constructor(repository: CategoryRepository) : ViewModel() {
    private val loader = DataLoader()

    val state: StateFlow<CategoryListState> =
        loader.load<CategoryListState>(CategoryListState.Loading, CategoryListState.Failed) {
            repository.observeCategories().map { CategoryListState.Loaded(it) }
        }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CategoryListState.Loading)

    fun retry() = loader.retry()
}
