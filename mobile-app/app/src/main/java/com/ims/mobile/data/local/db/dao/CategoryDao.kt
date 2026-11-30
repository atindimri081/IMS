package com.ims.mobile.data.local.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.ims.mobile.data.local.db.entity.CategoryEntity
import com.ims.mobile.data.local.db.model.CategoryWithCount
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(category: CategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(categories: List<CategoryEntity>): List<Long>

    @Update
    suspend fun update(category: CategoryEntity)

    @Delete
    suspend fun delete(category: CategoryEntity)

    @Query("SELECT * FROM categories WHERE id = :id")
    suspend fun getById(id: Long): CategoryEntity?

    @Query("SELECT * FROM categories WHERE LOWER(TRIM(name)) = LOWER(TRIM(:name)) LIMIT 1")
    suspend fun getByName(name: String): CategoryEntity?

    @Query("SELECT * FROM categories WHERE LOWER(TRIM(name)) = LOWER(TRIM(:name)) AND id != :excludeId LIMIT 1")
    suspend fun getByNameExcludingId(name: String, excludeId: Long): CategoryEntity?

    @Query("SELECT * FROM categories WHERE is_active = 1 ORDER BY display_order ASC, name ASC")
    fun getAllActive(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY display_order ASC, name ASC")
    fun getAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY display_order ASC, name ASC")
    suspend fun getAllCategories(): List<CategoryEntity>

    @Query("""
        SELECT c.id, c.name, c.description, c.display_order AS displayOrder, 
               c.is_active AS isActive, c.created_at AS createdAt, c.updated_at AS updatedAt,
               COUNT(i.id) AS itemCount
        FROM categories c
        LEFT JOIN items i ON c.id = i.category_id AND i.is_active = 1
        WHERE c.is_active = 1
        GROUP BY c.id
        ORDER BY c.display_order ASC, c.name ASC
    """)
    fun getAllWithItemCounts(): Flow<List<CategoryWithCount>>

    @Query("SELECT COUNT(*) FROM categories WHERE is_active = 1")
    suspend fun count(): Long

    @Query("SELECT * FROM categories WHERE parent_category_id = :parentId AND is_active = 1 ORDER BY display_order ASC, name ASC")
    fun getActiveByParentId(parentId: Long): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE parent_category_id = :parentId AND is_active = 1 ORDER BY display_order ASC, name ASC")
    suspend fun getActiveListByParentId(parentId: Long): List<CategoryEntity>

    @Query("SELECT * FROM categories WHERE parent_category_id = :parentId AND LOWER(TRIM(name)) = LOWER(TRIM(:name)) LIMIT 1")
    suspend fun getByParentIdAndName(parentId: Long, name: String): CategoryEntity?

    @Query("""
        SELECT c.id, c.name, c.description, c.display_order AS displayOrder, 
               c.is_active AS isActive, c.created_at AS createdAt, c.updated_at AS updatedAt,
               COUNT(i.id) AS itemCount
        FROM categories c
        LEFT JOIN items i ON c.id = i.category_id AND i.is_active = 1
        WHERE c.parent_category_id = :parentId AND c.is_active = 1
        GROUP BY c.id
        ORDER BY c.display_order ASC, c.name ASC
    """)
    fun getActiveWithCountsByParentId(parentId: Long): Flow<List<CategoryWithCount>>
}
