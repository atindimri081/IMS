package com.ims.mobile.data.local.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "ai_staged_transactions",
    foreignKeys = [
        ForeignKey(
            entity = AIImportJobEntity::class,
            parentColumns = ["id"],
            childColumns = ["job_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = CustomerEntity::class,
            parentColumns = ["id"],
            childColumns = ["matched_customer_id"],
            onDelete = ForeignKey.SET_NULL
        ),
        ForeignKey(
            entity = LedgerTransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["committed_transaction_id"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["job_id", "review_status"]),
        Index(value = ["matched_customer_id"]),
        Index(value = ["committed_transaction_id"]),
        Index(value = ["is_duplicate_suspect"])
    ]
)
data class AIStagedTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "job_id") val jobId: Long,
    @ColumnInfo(name = "matched_customer_id") val matchedCustomerId: Long? = null,
    @ColumnInfo(name = "suggested_customer_name") val suggestedCustomerName: String? = null,
    @ColumnInfo(name = "customer_match_confidence") val customerMatchConfidence: Float = 0.0f,
    @ColumnInfo(name = "raw_date_text") val rawDateText: String? = null,
    @ColumnInfo(name = "parsed_date") val parsedDate: Long? = null,
    @ColumnInfo(name = "raw_description") val rawDescription: String,
    @ColumnInfo(name = "transaction_type") val transactionType: String,
    @ColumnInfo(name = "raw_amount_text") val rawAmountText: String? = null,
    @ColumnInfo(name = "parsed_amount_paise") val parsedAmountPaise: Long,
    @ColumnInfo(name = "confidence_score") val confidenceScore: Float = 1.0f,
    @ColumnInfo(name = "is_duplicate_suspect") val isDuplicateSuspect: Boolean = false,
    @ColumnInfo(name = "duplicate_match_reason") val duplicateMatchReason: String? = null,
    @ColumnInfo(name = "uncertain_fields_json") val uncertainFieldsJson: String? = null,
    @ColumnInfo(name = "review_status") val reviewStatus: String = "PENDING",
    @ColumnInfo(name = "committed_transaction_id") val committedTransactionId: Long? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis()
)
