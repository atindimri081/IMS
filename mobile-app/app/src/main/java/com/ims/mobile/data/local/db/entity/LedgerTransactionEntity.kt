package com.ims.mobile.data.local.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "ledger_transactions",
    foreignKeys = [
        ForeignKey(
            entity = CustomerEntity::class,
            parentColumns = ["id"],
            childColumns = ["customer_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["customer_id", "transaction_date"]),
        Index(value = ["reference_type", "reference_id"]),
        Index(value = ["is_voided"])
    ]
)
data class LedgerTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "customer_id") val customerId: Long,
    @ColumnInfo(name = "transaction_date") val transactionDate: Long,
    @ColumnInfo(name = "transaction_type") val transactionType: String,
    @ColumnInfo(name = "debit_amount_paise") val debitAmountPaise: Long = 0L,
    @ColumnInfo(name = "credit_amount_paise") val creditAmountPaise: Long = 0L,
    @ColumnInfo(name = "running_balance_paise") val runningBalancePaise: Long,
    @ColumnInfo(name = "reference_type") val referenceType: String? = null,
    @ColumnInfo(name = "reference_id") val referenceId: Long? = null,
    @ColumnInfo(name = "description") val description: String,
    @ColumnInfo(name = "is_voided") val isVoided: Boolean = false,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis()
)
