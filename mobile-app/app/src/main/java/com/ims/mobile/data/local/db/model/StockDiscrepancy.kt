package com.ims.mobile.data.local.db.model

/**
 * Model representing any detected discrepancy between cached current stock
 * and the authoritative sum of historical stock movements.
 */
data class StockDiscrepancy(
    val itemId: Long,
    val itemName: String,
    val unit: String,
    val cachedStock: Long,
    val calculatedStock: Long
)
