package com.ims.mobile.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.ims.mobile.data.local.db.entity.AIStagedTransactionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AIStagedTransactionDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(transaction: AIStagedTransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(transactions: List<AIStagedTransactionEntity>)

    @Update
    suspend fun update(transaction: AIStagedTransactionEntity)

    @Query("SELECT * FROM ai_staged_transactions WHERE job_id = :jobId ORDER BY parsed_date ASC, id ASC")
    fun getByJobId(jobId: Long): Flow<List<AIStagedTransactionEntity>>

    @Query("SELECT * FROM ai_staged_transactions WHERE job_id = :jobId ORDER BY parsed_date ASC, id ASC")
    suspend fun getListByJobId(jobId: Long): List<AIStagedTransactionEntity>

    @Query("SELECT * FROM ai_staged_transactions WHERE id = :id")
    suspend fun getById(id: Long): AIStagedTransactionEntity?

    @Query("UPDATE ai_staged_transactions SET review_status = :status, committed_transaction_id = :committedId WHERE id = :id")
    suspend fun updateReviewStatus(id: Long, status: String, committedId: Long? = null)

    @Query("DELETE FROM ai_staged_transactions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT COUNT(*) FROM ai_staged_transactions")
    suspend fun count(): Long
}
