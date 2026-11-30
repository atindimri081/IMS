package com.ims.mobile.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.ims.mobile.data.local.db.entity.StockMovementEntity
import com.ims.mobile.data.local.db.model.StockDiscrepancy
import kotlinx.coroutines.flow.Flow

@Dao
interface StockMovementDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(movement: StockMovementEntity): Long

    @Query("SELECT * FROM stock_movements WHERE item_id = :itemId ORDER BY created_at DESC, id DESC")
    fun getByItemId(itemId: Long): Flow<List<StockMovementEntity>>

    @Query("SELECT * FROM stock_movements WHERE item_id = :itemId ORDER BY created_at DESC, id DESC")
    suspend fun getListByItemId(itemId: Long): List<StockMovementEntity>

    @Query("SELECT COALESCE(SUM(quantity_delta), 0) FROM stock_movements WHERE item_id = :itemId")
    suspend fun getSumQuantityDeltaByItemId(itemId: Long): Long

    @Query("""
        SELECT * FROM stock_movements 
        WHERE item_id = :itemId 
          AND movement_type = :movementType 
          AND quantity_delta = :quantityDelta 
          AND created_at >= :sinceTimestamp 
        LIMIT 1
    """)
    suspend fun getRecentSimilar(
        itemId: Long,
        movementType: String,
        quantityDelta: Long,
        sinceTimestamp: Long
    ): StockMovementEntity?

    @Query("""
        SELECT i.id AS itemId, i.name AS itemName, i.unit, 
               i.current_stock_qty AS cachedStock, 
               COALESCE(SUM(sm.quantity_delta), 0) AS calculatedStock
        FROM items i
        LEFT JOIN stock_movements sm ON i.id = sm.item_id
        GROUP BY i.id
        HAVING cachedStock != calculatedStock
    """)
    suspend fun getStockDiscrepancies(): List<StockDiscrepancy>

    @Query("SELECT COUNT(*) FROM stock_movements")
    suspend fun count(): Long
}
