package com.scamchickenwings.todoapp.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.scamchickenwings.todoapp.data.local.entity.CategoryEntity
import com.scamchickenwings.todoapp.data.local.entity.CategoryWithCounts
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {
    @Insert
    suspend fun insert(category: CategoryEntity): Long

    @Update
    suspend fun update(category: CategoryEntity)

    /** Its todos stay: todos.category_id is set to null (ON DELETE SET NULL). */
    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM categories WHERE id = :id")
    suspend fun getById(id: Long): CategoryEntity?

    @Query("SELECT * FROM categories ORDER BY sort_order, id")
    suspend fun getAll(): List<CategoryEntity>

    @Query(
        """
        SELECT c.*, COALESCE(SUM(t.is_done), 0) AS done, COUNT(t.id) AS total
        FROM categories c LEFT JOIN todos t ON t.category_id = c.id
        GROUP BY c.id ORDER BY c.sort_order, c.id
        """,
    )
    fun observeWithCounts(): Flow<List<CategoryWithCounts>>

    @Query("SELECT COALESCE(MAX(sort_order), -1) + 1 FROM categories")
    suspend fun nextSortOrder(): Int
}
