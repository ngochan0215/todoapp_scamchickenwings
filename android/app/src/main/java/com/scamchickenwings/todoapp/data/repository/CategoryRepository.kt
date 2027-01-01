package com.scamchickenwings.todoapp.data.repository

import androidx.room.withTransaction
import com.scamchickenwings.todoapp.data.local.AppDatabase
import com.scamchickenwings.todoapp.data.local.entity.CategoryEntity
import com.scamchickenwings.todoapp.data.local.entity.CategoryWithCounts
import com.scamchickenwings.todoapp.domain.model.Category
import com.scamchickenwings.todoapp.domain.model.CategoryError
import com.scamchickenwings.todoapp.domain.model.CategoryRuleException
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** The only writer of categories (B14). Which category a todo is in belongs to [TodoRepository]. */
@Singleton
class CategoryRepository @Inject constructor(private val db: AppDatabase, private val clock: Clock) {
    private val dao = db.categoryDao()

    /** In the order they were made, each with its progress (B15). */
    fun observeCategories(): Flow<List<Category>> =
        dao.observeWithCounts().map { list -> list.map { it.toModel() } }

    /** Null once it is deleted. */
    fun observeCategory(id: Long): Flow<Category?> =
        observeCategories().map { list -> list.firstOrNull { it.id == id } }

    /** The category with this name, whatever its case, or null. */
    suspend fun findByName(name: String): Long? =
        dao.getAll().firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }?.id

    suspend fun create(name: String, icon: String): Long = db.withTransaction {
        val valid = requireValidName(name, id = null)
        val now = clock.millis()
        dao.insert(
            CategoryEntity(name = valid, icon = icon, sortOrder = dao.nextSortOrder(), createdAt = now, updatedAt = now),
        )
    }

    suspend fun update(id: Long, name: String, icon: String) = db.withTransaction {
        val category = dao.getById(id) ?: throw CategoryRuleException(CategoryError.NOT_FOUND)
        dao.update(category.copy(name = requireValidName(name, id), icon = icon, updatedAt = clock.millis()))
    }

    /** Its todos stay, without a category. */
    suspend fun delete(id: Long) = dao.deleteById(id)

    /** Two categories with the same name could not be told apart, so a name is used once, whatever its case. */
    private suspend fun requireValidName(name: String, id: Long?): String {
        val trimmed = name.trim()
        val error = when {
            trimmed.isEmpty() -> CategoryError.NAME_EMPTY
            trimmed.length > Category.MAX_NAME_LENGTH -> CategoryError.NAME_TOO_LONG
            dao.getAll().any { it.id != id && it.name.equals(trimmed, ignoreCase = true) } -> CategoryError.NAME_TAKEN
            else -> return trimmed
        }
        throw CategoryRuleException(error)
    }
}

private fun CategoryWithCounts.toModel() =
    Category(id = category.id, name = category.name, icon = category.icon, done = done, total = total)
