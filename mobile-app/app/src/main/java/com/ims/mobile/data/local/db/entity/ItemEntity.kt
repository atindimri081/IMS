package com.ims.mobile.data.local.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "items",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["category_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = ParentCategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["parent_category_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["category_id"]),
        Index(value = ["parent_category_id"]),
        Index(value = ["sku"], unique = true),
        Index(value = ["name"]),
        Index(value = ["is_active"]),
        Index(value = ["is_review_required"]),
        Index(value = ["current_stock_qty", "min_stock_alert"])
    ]
)
data class ItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "category_id") val categoryId: Long,
    @ColumnInfo(name = "parent_category_id") val parentCategoryId: Long? = null,
    @ColumnInfo(name = "sku") val sku: String? = null,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "description") val description: String? = null,
    @ColumnInfo(name = "unit") val unit: String = "pcs",
    @ColumnInfo(name = "cost_price_paise") val costPricePaise: Long = 0L,
    @ColumnInfo(name = "selling_price_paise") val sellingPricePaise: Long? = null,
    @ColumnInfo(name = "current_stock_qty") val currentStockQty: Long? = null,
    @ColumnInfo(name = "min_stock_alert") val minStockAlert: Long = 5000L,
    @ColumnInfo(name = "is_active") val isActive: Boolean = true,
    @ColumnInfo(name = "is_review_required") val isReviewRequired: Boolean = false,
    @ColumnInfo(name = "source_raw_quantity") val sourceRawQuantity: String? = null,
    @ColumnInfo(name = "source_notes") val sourceNotes: String? = null,
    @ColumnInfo(name = "hsn_code") val hsnCode: String? = null,
    @ColumnInfo(name = "gst_rate_percent") val gstRatePercent: Double? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis()
)
