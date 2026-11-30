package com.ims.mobile.data.local.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "ai_import_jobs",
    indices = [
        Index(value = ["file_sha256"]),
        Index(value = ["status"])
    ]
)
data class AIImportJobEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "original_filename") val originalFilename: String,
    @ColumnInfo(name = "stored_file_path") val storedFilePath: String,
    @ColumnInfo(name = "file_sha256") val fileSha256: String,
    @ColumnInfo(name = "extraction_mode") val extractionMode: String,
    @ColumnInfo(name = "status") val status: String = "PENDING",
    @ColumnInfo(name = "statement_opening_balance_paise") val statementOpeningBalancePaise: Long? = null,
    @ColumnInfo(name = "statement_closing_balance_paise") val statementClosingBalancePaise: Long? = null,
    @ColumnInfo(name = "calculated_closing_balance_paise") val calculatedClosingBalancePaise: Long? = null,
    @ColumnInfo(name = "balance_reconciled") val balanceReconciled: Boolean = false,
    @ColumnInfo(name = "raw_extracted_text") val rawExtractedText: String? = null,
    @ColumnInfo(name = "total_records_extracted") val totalRecordsExtracted: Int = 0,
    @ColumnInfo(name = "confirmed_records_count") val confirmedRecordsCount: Int = 0,
    @ColumnInfo(name = "error_message") val errorMessage: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis()
)
