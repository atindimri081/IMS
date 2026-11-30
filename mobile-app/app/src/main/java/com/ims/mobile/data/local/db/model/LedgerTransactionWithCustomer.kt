package com.ims.mobile.data.local.db.model

data class LedgerTransactionWithCustomer(
    val id: Long,
    val customerId: Long,
    val customerName: String,
    val customerPhone: String?,
    val transactionDate: Long,
    val transactionType: String,
    val debitAmountPaise: Long,
    val creditAmountPaise: Long,
    val runningBalancePaise: Long,
    val referenceType: String?,
    val referenceId: Long?,
    val description: String,
    val isVoided: Boolean,
    val createdAt: Long,
    val updatedAt: Long
)
