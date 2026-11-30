package com.ims.mobile.data.local.db.model

/**
 * Result of comparing cached stock vs sum of movements for an item.
 */
data class StockReconciliationResult(
    val itemId: Long,
    val itemName: String,
    val unit: String,
    val cachedStock: Long?,
    val calculatedStock: Long,
    val isReconciled: Boolean,
    val discrepancy: Long
)
