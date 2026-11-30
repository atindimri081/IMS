package com.ims.mobile.data.local.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.ims.mobile.data.local.db.entity.ItemEntity
import com.ims.mobile.data.local.db.model.ItemWithCategory
import kotlinx.coroutines.flow.Flow

@Dao
interface ItemDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(item: ItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(items: List<ItemEntity>): List<Long>

    @Update
    suspend fun update(item: ItemEntity)

    @Delete
    suspend fun delete(item: ItemEntity)

    @Query("SELECT * FROM items WHERE id = :id")
    suspend fun getById(id: Long): ItemEntity?

    @Query("SELECT * FROM items WHERE UPPER(TRIM(sku)) = UPPER(TRIM(:sku)) LIMIT 1")
    suspend fun getBySku(sku: String): ItemEntity?

    @Query("SELECT * FROM items WHERE UPPER(TRIM(sku)) = UPPER(TRIM(:sku)) AND id != :excludeId LIMIT 1")
    suspend fun getBySkuExcludingId(sku: String, excludeId: Long): ItemEntity?

    @Query("SELECT * FROM items WHERE LOWER(TRIM(name)) = LOWER(TRIM(:name)) AND category_id = :categoryId LIMIT 1")
    suspend fun getByNameAndCategoryId(name: String, categoryId: Long): ItemEntity?

    @Query("SELECT * FROM items WHERE is_active = 1 ORDER BY name ASC")
    fun getAllActive(): Flow<List<ItemEntity>>

    @Query("SELECT * FROM items ORDER BY name ASC")
    fun getAll(): Flow<List<ItemEntity>>

    @Query("""
        SELECT i.id, i.category_id AS categoryId, c.name AS categoryName,
               i.parent_category_id AS parentCategoryId, p.name AS parentCategoryName,
               i.sku, i.name, i.description, i.unit,
               i.cost_price_paise AS costPricePaise,
               i.selling_price_paise AS sellingPricePaise,
               i.current_stock_qty AS currentStockQty,
               i.min_stock_alert AS minStockAlert,
               i.is_active AS isActive,
               i.is_review_required AS isReviewRequired,
               i.source_raw_quantity AS sourceRawQuantity,
               i.source_notes AS sourceNotes,
               i.hsn_code AS hsnCode,
               i.gst_rate_percent AS gstRatePercent,
               i.created_at AS createdAt,
               i.updated_at AS updatedAt
        FROM items i
        JOIN categories c ON i.category_id = c.id
        LEFT JOIN parent_categories p ON i.parent_category_id = p.id
        ORDER BY i.name ASC
    """)
    fun getAllWithCategory(): Flow<List<ItemWithCategory>>

    @Query("""
        SELECT i.id, i.category_id AS categoryId, c.name AS categoryName,
               i.parent_category_id AS parentCategoryId, p.name AS parentCategoryName,
               i.sku, i.name, i.description, i.unit,
               i.cost_price_paise AS costPricePaise,
               i.selling_price_paise AS sellingPricePaise,
               i.current_stock_qty AS currentStockQty,
               i.min_stock_alert AS minStockAlert,
               i.is_active AS isActive,
               i.is_review_required AS isReviewRequired,
               i.source_raw_quantity AS sourceRawQuantity,
               i.source_notes AS sourceNotes,
               i.hsn_code AS hsnCode,
               i.gst_rate_percent AS gstRatePercent,
               i.created_at AS createdAt,
               i.updated_at AS updatedAt
        FROM items i
        JOIN categories c ON i.category_id = c.id
        LEFT JOIN parent_categories p ON i.parent_category_id = p.id
        WHERE i.id = :id
    """)
    suspend fun getWithCategoryById(id: Long): ItemWithCategory?

    @Query("""
        SELECT i.id, i.category_id AS categoryId, c.name AS categoryName,
               i.parent_category_id AS parentCategoryId, p.name AS parentCategoryName,
               i.sku, i.name, i.description, i.unit,
               i.cost_price_paise AS costPricePaise,
               i.selling_price_paise AS sellingPricePaise,
               i.current_stock_qty AS currentStockQty,
               i.min_stock_alert AS minStockAlert,
               i.is_active AS isActive,
               i.is_review_required AS isReviewRequired,
               i.source_raw_quantity AS sourceRawQuantity,
               i.source_notes AS sourceNotes,
               i.hsn_code AS hsnCode,
               i.gst_rate_percent AS gstRatePercent,
               i.created_at AS createdAt,
               i.updated_at AS updatedAt
        FROM items i
        JOIN categories c ON i.category_id = c.id
        LEFT JOIN parent_categories p ON i.parent_category_id = p.id
        WHERE i.parent_category_id = :parentId
        ORDER BY i.name ASC
    """)
    fun getAllWithCategoryByParentId(parentId: Long): Flow<List<ItemWithCategory>>

    @Query("""
        SELECT i.id, i.category_id AS categoryId, c.name AS categoryName,
               i.parent_category_id AS parentCategoryId, p.name AS parentCategoryName,
               i.sku, i.name, i.description, i.unit,
               i.cost_price_paise AS costPricePaise,
               i.selling_price_paise AS sellingPricePaise,
               i.current_stock_qty AS currentStockQty,
               i.min_stock_alert AS minStockAlert,
               i.is_active AS isActive,
               i.is_review_required AS isReviewRequired,
               i.source_raw_quantity AS sourceRawQuantity,
               i.source_notes AS sourceNotes,
               i.hsn_code AS hsnCode,
               i.gst_rate_percent AS gstRatePercent,
               i.created_at AS createdAt,
               i.updated_at AS updatedAt
        FROM items i
        JOIN categories c ON i.category_id = c.id
        LEFT JOIN parent_categories p ON i.parent_category_id = p.id
        WHERE i.category_id = :categoryId
        ORDER BY i.name ASC
    """)
    fun getAllWithCategoryByCategoryId(categoryId: Long): Flow<List<ItemWithCategory>>

    @Query("SELECT COUNT(*) FROM items WHERE category_id = :categoryId")
    suspend fun countByCategoryId(categoryId: Long): Int

    @Query("SELECT COUNT(*) FROM items WHERE parent_category_id = :parentId")
    suspend fun countByParentCategoryId(parentId: Long): Int

    @Query("SELECT COUNT(*) FROM items WHERE is_review_required = 1")
    suspend fun countReviewRequired(): Int

    @Query("UPDATE items SET current_stock_qty = :newStock, updated_at = :updatedAt WHERE id = :itemId")
    suspend fun updateStockQty(itemId: Long, newStock: Long?, updatedAt: Long = System.currentTimeMillis())

    @Query("SELECT COUNT(*) FROM items")
    suspend fun count(): Long
}
