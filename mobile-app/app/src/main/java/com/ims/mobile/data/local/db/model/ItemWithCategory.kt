package com.ims.mobile.data.local.db.model

data class ItemWithCategory(
    val id: Long,
    val categoryId: Long,
    val categoryName: String,
    val parentCategoryId: Long? = null,
    val parentCategoryName: String? = null,
    val sku: String?,
    val name: String,
    val description: String?,
    val unit: String,
    val costPricePaise: Long = 0L,
    val sellingPricePaise: Long? = null,
    val currentStockQty: Long? = null,
    val minStockAlert: Long = 5000L,
    val isActive: Boolean,
    val isReviewRequired: Boolean = false,
    val sourceRawQuantity: String? = null,
    val sourceNotes: String? = null,
    val hsnCode: String? = null,
    val gstRatePercent: Double? = null,
    val createdAt: Long,
    val updatedAt: Long
)
