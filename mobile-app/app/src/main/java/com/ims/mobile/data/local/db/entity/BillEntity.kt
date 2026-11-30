package com.ims.mobile.data.local.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "bills",
    foreignKeys = [
        ForeignKey(
            entity = CustomerEntity::class,
            parentColumns = ["id"],
            childColumns = ["customer_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["invoice_number"], unique = true),
        Index(value = ["customer_id", "invoice_date"]),
        Index(value = ["status"])
    ]
)
data class BillEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "invoice_number") val invoiceNumber: String,
    @ColumnInfo(name = "customer_id") val customerId: Long,
    @ColumnInfo(name = "invoice_date") val invoiceDate: Long,
    @ColumnInfo(name = "due_date") val dueDate: Long? = null,
    @ColumnInfo(name = "status") val status: String = "DRAFT",
    @ColumnInfo(name = "subtotal_paise") val subtotalPaise: Long = 0L,
    @ColumnInfo(name = "discount_paise") val discountPaise: Long = 0L,
    @ColumnInfo(name = "tax_paise") val taxPaise: Long = 0L,
    @ColumnInfo(name = "taxable_amount_paise") val taxableAmountPaise: Long = 0L,
    @ColumnInfo(name = "cgst_paise") val cgstPaise: Long = 0L,
    @ColumnInfo(name = "sgst_paise") val sgstPaise: Long = 0L,
    @ColumnInfo(name = "igst_paise") val igstPaise: Long = 0L,
    @ColumnInfo(name = "round_off_paise") val roundOffPaise: Long = 0L,
    @ColumnInfo(name = "total_amount_paise") val totalAmountPaise: Long = 0L,
    @ColumnInfo(name = "paid_amount_paise") val paidAmountPaise: Long = 0L,
    @ColumnInfo(name = "place_of_supply_state") val placeOfSupplyState: String = "Uttar Pradesh",
    @ColumnInfo(name = "place_of_supply_code") val placeOfSupplyCode: String = "09",
    @ColumnInfo(name = "is_inter_state") val isInterState: Boolean = false,
    @ColumnInfo(name = "payment_terms") val paymentTerms: String? = null,
    @ColumnInfo(name = "delivery_terms") val deliveryTerms: String? = null,
    @ColumnInfo(name = "supplier_gstin_snapshot") val supplierGstinSnapshot: String? = null,
    @ColumnInfo(name = "customer_gstin_snapshot") val customerGstinSnapshot: String? = null,
    @ColumnInfo(name = "customer_name_snapshot") val customerNameSnapshot: String? = null,
    @ColumnInfo(name = "customer_address_snapshot") val customerAddressSnapshot: String? = null,
    @ColumnInfo(name = "notes") val notes: String? = null,
    @ColumnInfo(name = "pdf_file_path") val pdfFilePath: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis()
)
