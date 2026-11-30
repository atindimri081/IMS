package com.ims.mobile.data.local.db.model

data class CustomerPaymentWithDetails(
    val id: Long,
    val customerId: Long,
    val customerName: String,
    val customerPhone: String?,
    val billId: Long?,
    val invoiceNumber: String?,
    val ledgerTransactionId: Long,
    val amountPaise: Long,
    val paymentDate: Long,
    val paymentMode: String,
    val referenceNumber: String?,
    val notes: String?,
    val createdAt: Long
)
