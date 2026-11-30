package com.ims.mobile.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.ims.mobile.data.local.db.entity.AIImportJobEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AIImportJobDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(job: AIImportJobEntity): Long

    @Update
    suspend fun update(job: AIImportJobEntity)

    @Query("SELECT * FROM ai_import_jobs WHERE id = :id")
    suspend fun getById(id: Long): AIImportJobEntity?

    @Query("SELECT * FROM ai_import_jobs WHERE file_sha256 = :sha256 LIMIT 1")
    suspend fun getBySha256(sha256: String): AIImportJobEntity?

    @Query("SELECT * FROM ai_import_jobs ORDER BY created_at DESC")
    fun getAllJobs(): Flow<List<AIImportJobEntity>>

    @Query("UPDATE ai_import_jobs SET status = :status, error_message = :errorMessage, updated_at = :updatedAt WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String, errorMessage: String? = null, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE ai_import_jobs SET total_records_extracted = :totalCount, confirmed_records_count = :confirmedCount, updated_at = :updatedAt WHERE id = :id")
    suspend fun updateCounts(id: Long, totalCount: Int, confirmedCount: Int, updatedAt: Long = System.currentTimeMillis())

    @Query("SELECT COUNT(*) FROM ai_import_jobs")
    suspend fun count(): Long
}
