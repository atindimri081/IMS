package com.ims.mobile.data.local.db.model

import com.ims.mobile.data.local.db.entity.BillEntity
import com.ims.mobile.data.local.db.entity.BillItemEntity
import com.ims.mobile.data.local.db.entity.BillPaymentEntity
import com.ims.mobile.data.local.db.entity.CustomerEntity

data class InvoiceItemDraft(
    val itemId: Long,
    val itemName: String,
    val unit: String,
    val availableStockMilli: Long? = null,
    val quantityMilli: Long,
    val unitPricePaise: Long,
    val discountPaise: Long = 0L,
    val hsnCode: String? = null,
    val gstRatePercent: Double? = null,
    val lineTotalPaise: Long
)

data class InvoiceDraft(
    val customerId: Long,
    val invoiceNumber: String = "",
    val invoiceDate: Long = System.currentTimeMillis(),
    val dueDate: Long? = null,
    val placeOfSupplyState: String = "Uttar Pradesh",
    val placeOfSupplyCode: String = "09",
    val paymentTerms: String? = null,
    val deliveryTerms: String? = null,
    val items: List<InvoiceItemDraft>,
    val subtotalPaise: Long,
    val discountPaise: Long = 0L,
    val taxPaise: Long = 0L,
    val roundOffPaise: Long = 0L,
    val totalAmountPaise: Long,
    val immediatePaymentPaise: Long = 0L,
    val paymentMode: String = "CASH",
    val notes: String? = null
)

data class InvoiceDetails(
    val bill: BillEntity,
    val customer: CustomerEntity,
    val items: List<BillItemEntity>,
    val payments: List<BillPaymentEntity>
)
