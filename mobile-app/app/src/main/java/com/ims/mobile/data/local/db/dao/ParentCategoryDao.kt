package com.ims.mobile.data.local.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.ims.mobile.data.local.db.entity.ParentCategoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ParentCategoryDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(parentCategory: ParentCategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(parentCategories: List<ParentCategoryEntity>): List<Long>

    @Update
    suspend fun update(parentCategory: ParentCategoryEntity)

    @Delete
    suspend fun delete(parentCategory: ParentCategoryEntity)

    @Query("SELECT * FROM parent_categories WHERE id = :id")
    suspend fun getById(id: Long): ParentCategoryEntity?

    @Query("SELECT * FROM parent_categories WHERE LOWER(TRIM(name)) = LOWER(TRIM(:name)) LIMIT 1")
    suspend fun getByName(name: String): ParentCategoryEntity?

    @Query("SELECT * FROM parent_categories WHERE is_active = 1 ORDER BY display_order ASC, name ASC")
    fun getAllActive(): Flow<List<ParentCategoryEntity>>

    @Query("SELECT * FROM parent_categories ORDER BY display_order ASC, name ASC")
    fun getAll(): Flow<List<ParentCategoryEntity>>

    @Query("SELECT * FROM parent_categories ORDER BY display_order ASC, name ASC")
    suspend fun getAllList(): List<ParentCategoryEntity>

    @Query("SELECT COUNT(*) FROM parent_categories WHERE is_active = 1")
    suspend fun count(): Long
}
