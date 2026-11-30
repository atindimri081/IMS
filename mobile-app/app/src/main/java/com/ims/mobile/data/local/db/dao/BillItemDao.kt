package com.ims.mobile.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.ims.mobile.data.local.db.entity.BillItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BillItemDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(item: BillItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(items: List<BillItemEntity>)

    @Query("SELECT * FROM bill_items WHERE bill_id = :billId ORDER BY id ASC")
    fun getByBillId(billId: Long): Flow<List<BillItemEntity>>

    @Query("SELECT * FROM bill_items WHERE bill_id = :billId ORDER BY id ASC")
    suspend fun getListByBillId(billId: Long): List<BillItemEntity>

    @Query("SELECT COUNT(*) FROM bill_items")
    suspend fun count(): Long
}
