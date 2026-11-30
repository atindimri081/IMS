package com.ims.mobile.data.local.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "bill_items",
    foreignKeys = [
        ForeignKey(
            entity = BillEntity::class,
            parentColumns = ["id"],
            childColumns = ["bill_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = ItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["item_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["bill_id"]),
        Index(value = ["item_id"])
    ]
)
data class BillItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "bill_id") val billId: Long,
    @ColumnInfo(name = "item_id") val itemId: Long,
    @ColumnInfo(name = "item_name_snapshot") val itemNameSnapshot: String,
    @ColumnInfo(name = "unit_snapshot") val unitSnapshot: String,
    @ColumnInfo(name = "quantity") val quantity: Long,
    @ColumnInfo(name = "unit_price_paise") val unitPricePaise: Long,
    @ColumnInfo(name = "discount_paise") val discountPaise: Long = 0L,
    @ColumnInfo(name = "taxable_amount_paise") val taxableAmountPaise: Long = 0L,
    @ColumnInfo(name = "hsn_snapshot") val hsnSnapshot: String? = null,
    @ColumnInfo(name = "gst_rate_percent") val gstRatePercent: Double? = null,
    @ColumnInfo(name = "cgst_paise") val cgstPaise: Long = 0L,
    @ColumnInfo(name = "sgst_paise") val sgstPaise: Long = 0L,
    @ColumnInfo(name = "igst_paise") val igstPaise: Long = 0L,
    @ColumnInfo(name = "line_total_paise") val lineTotalPaise: Long
)
