package com.ims.mobile.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.ims.mobile.data.local.db.entity.InvoiceSequenceEntity

@Dao
interface InvoiceSequenceDao {
    @Query("SELECT * FROM invoice_sequences WHERE prefix = :prefix")
    suspend fun getByPrefix(prefix: String): InvoiceSequenceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(sequence: InvoiceSequenceEntity)

    @Query("DELETE FROM invoice_sequences WHERE prefix = :prefix")
    suspend fun deleteByPrefix(prefix: String)
}
