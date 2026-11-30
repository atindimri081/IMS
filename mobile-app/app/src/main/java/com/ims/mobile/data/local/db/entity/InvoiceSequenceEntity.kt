package com.ims.mobile.data.local.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Safe, transaction-protected sequence generator table for sequential invoice numbering.
 * Allows sequence reservation within an atomic database transaction.
 */
@Entity(tableName = "invoice_sequences")
data class InvoiceSequenceEntity(
    @PrimaryKey
    @ColumnInfo(name = "prefix") val prefix: String,
    @ColumnInfo(name = "last_number") val lastNumber: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis()
)
