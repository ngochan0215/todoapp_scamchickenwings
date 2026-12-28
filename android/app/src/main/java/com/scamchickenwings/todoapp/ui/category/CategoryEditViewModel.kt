package com.scamchickenwings.todoapp.ui.category

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scamchickenwings.todoapp.data.repository.CategoryRepository
import com.scamchickenwings.todoapp.domain.model.CategoryError
import com.scamchickenwings.todoapp.domain.model.CategoryRuleException
import com.scamchickenwings.todoapp.ui.components.HabitIcon
import com.scamchickenwings.todoapp.ui.dataWrite
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface CategoryEditState {
    data object Editing : CategoryEditState
    data object Saving : CategoryEditState
    data class Rejected(val error: CategoryError) : CategoryEditState
    /** The database did not take it (F12). */
    data object Failed : CategoryEditState
    data class Saved(val id: Long) : CategoryEditState
}

/** B14: saves the "New category" and "Edit category" sheet, wherever it is opened. */
@HiltViewModel
class CategoryEditViewModel @Inject constructor(private val repository: CategoryRepository) : ViewModel() {
    private val _state = MutableStateFlow<CategoryEditState>(CategoryEditState.Editing)
    val state: StateFlow<CategoryEditState> = _state.asStateFlow()

    /** The sheet opened, closed, or its text changed: forget the last answer. */
    fun reset() {
        if (_state.value != CategoryEditState.Saving) _state.value = CategoryEditState.Editing
    }

    /** [id] is null for a new category. */
    fun save(id: Long?, name: String, icon: HabitIcon) {
        if (_state.value == CategoryEditState.Saving) return
        _state.value = CategoryEditState.Saving
        viewModelScope.launch {
            _state.value = try {
                dataWrite<CategoryEditState>(failed = CategoryEditState.Failed) {
                    if (id == null) {
                        CategoryEditState.Saved(repository.create(name, icon.key))
                    } else {
                        repository.update(id, name, icon.key)
                        CategoryEditState.Saved(id)
                    }
                }
            } catch (e: CategoryRuleException) {
                CategoryEditState.Rejected(e.error)
            }
        }
    }
}
