package com.ims.mobile.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.ims.mobile.data.local.db.entity.BillPaymentEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BillPaymentDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(payment: BillPaymentEntity): Long

    @Query("SELECT * FROM bill_payments WHERE bill_id = :billId ORDER BY payment_date DESC")
    fun getByBillId(billId: Long): Flow<List<BillPaymentEntity>>

    @Query("SELECT * FROM bill_payments WHERE bill_id = :billId ORDER BY payment_date DESC")
    suspend fun getListByBillId(billId: Long): List<BillPaymentEntity>

    @Query("SELECT COALESCE(SUM(amount_paise), 0) FROM bill_payments WHERE bill_id = :billId")
    suspend fun getPaidSumByBillId(billId: Long): Long

    @Query("SELECT COUNT(*) FROM bill_payments")
    suspend fun count(): Long
}
