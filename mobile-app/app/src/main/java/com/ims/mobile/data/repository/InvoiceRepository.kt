package com.ims.mobile.data.repository

import com.ims.mobile.data.local.db.DatabaseTransactionRunner
import com.ims.mobile.data.local.db.dao.AuditLogDao
import com.ims.mobile.data.local.db.dao.BillDao
import com.ims.mobile.data.local.db.dao.BillItemDao
import com.ims.mobile.data.local.db.dao.BillPaymentDao
import com.ims.mobile.data.local.db.dao.CustomerDao
import com.ims.mobile.data.local.db.dao.CustomerPaymentDao
import com.ims.mobile.data.local.db.dao.ItemDao
import com.ims.mobile.data.local.db.dao.LedgerTransactionDao
import com.ims.mobile.data.local.db.dao.StockMovementDao
import com.ims.mobile.data.local.db.entity.AuditLogEntity
import com.ims.mobile.data.local.db.entity.BillEntity
import com.ims.mobile.data.local.db.entity.BillItemEntity
import com.ims.mobile.data.local.db.entity.BillPaymentEntity
import com.ims.mobile.data.local.db.entity.CustomerPaymentEntity
import com.ims.mobile.data.local.db.entity.LedgerTransactionEntity
import com.ims.mobile.data.local.db.entity.StockMovementEntity
import com.ims.mobile.data.local.db.model.BillWithCustomer
import com.ims.mobile.data.local.db.model.InvoiceDetails
import com.ims.mobile.data.local.db.model.InvoiceDraft
import com.ims.mobile.util.GstCalculationEngine
import com.ims.mobile.util.QuantityUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class InvoiceRepository @Inject constructor(
    private val billDao: BillDao,
    private val billItemDao: BillItemDao,
    private val billPaymentDao: BillPaymentDao,
    private val customerPaymentDao: CustomerPaymentDao,
    private val itemDao: ItemDao,
    private val stockMovementDao: StockMovementDao,
    private val customerDao: CustomerDao,
    private val ledgerTransactionDao: LedgerTransactionDao,
    private val auditLogDao: AuditLogDao,
    private val businessProfileRepository: BusinessProfileRepository,
    private val transactionRunner: DatabaseTransactionRunner
) {
    private val submitMutex = Mutex()
    private var lastSubmitTime = 0L
    private var lastSubmittedNumber = ""

    fun getAllInvoices(): Flow<List<BillWithCustomer>> = billDao.getAllWithCustomer()

    fun getInvoicesByCustomerId(customerId: Long): Flow<List<BillWithCustomer>> =
        billDao.getByCustomerIdWithCustomer(customerId)

    suspend fun getInvoiceDetails(billId: Long): InvoiceDetails? = withContext(Dispatchers.IO) {
        val bill = billDao.getById(billId) ?: return@withContext null
        val customer = customerDao.getById(bill.customerId) ?: return@withContext null
        val items = billItemDao.getListByBillId(billId)
        val payments = billPaymentDao.getListByBillId(billId)
        InvoiceDetails(bill, customer, items, payments)
    }

    suspend fun generateNextInvoiceNumber(): String = withContext(Dispatchers.IO) {
        businessProfileRepository.peekNextInvoiceNumber()
    }

    suspend fun finalizeInvoice(draft: InvoiceDraft): Result<Long> = withContext(Dispatchers.IO) {
        submitMutex.withLock {
            val customer = customerDao.getById(draft.customerId)
                ?: return@withContext Result.failure(IllegalArgumentException("Customer #${draft.customerId} not found"))

            if (draft.items.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Invoice must have at least one line item"))
            }

            val now = System.currentTimeMillis()
            if (now - lastSubmitTime < 1500L && draft.invoiceNumber.isNotBlank() && draft.invoiceNumber == lastSubmittedNumber) {
                return@withContext Result.failure(IllegalStateException("Duplicate invoice finalization detected. Please wait."))
            }

            // Pre-flight Inventory Validation: ensure no negative stock or unknown stock/prices/GST
            for (line in draft.items) {
                val itemEntity = itemDao.getById(line.itemId)
                    ?: return@withContext Result.failure(IllegalArgumentException("Product #${line.itemId} not found"))

                if (line.quantityMilli <= 0L) {
                    return@withContext Result.failure(IllegalArgumentException("Invalid quantity for '${line.itemName}'"))
                }
                // Requirement: Never permit an invoice to consume stock from a product whose stock is unknown
                if (itemEntity.currentStockQty == null) {
                    return@withContext Result.failure(
                        IllegalStateException(
                            "Cannot finalize invoice: Product '${itemEntity.name}' has unknown stock quantity. Please count and set stock first."
                        )
                    )
                }
                // Requirement: Do not permit invoice finalisation using a product with an unknown selling price
                if (itemEntity.sellingPricePaise == null) {
                    return@withContext Result.failure(
                        IllegalStateException(
                            "Cannot finalize invoice: Product '${itemEntity.name}' has an unset/unknown selling price. Please set the selling price first."
                        )
                    )
                }
                // Requirement: An invoice draft must never be finalised if any included product lacks an authoritative GST rate
                if (itemEntity.gstRatePercent == null) {
                    return@withContext Result.failure(
                        IllegalStateException(
                            "Cannot finalize invoice: Product '${itemEntity.name}' has no GST rate configured. Please configure GST rate in Inventory before invoicing."
                        )
                    )
                }
                if (itemEntity.currentStockQty < line.quantityMilli) {
                    return@withContext Result.failure(
                        IllegalStateException(
                            "Insufficient stock for '${itemEntity.name}'. Available: ${QuantityUtils.formatQuantity(itemEntity.currentStockQty)} ${itemEntity.unit}, Requested: ${QuantityUtils.formatQuantity(line.quantityMilli)} ${itemEntity.unit}"
                        )
                    )
                }
            }

            val businessProfile = businessProfileRepository.getBusinessProfile()
            val supplierStateCode = businessProfile.stateCode.ifBlank { "09" }
            val posCode = draft.placeOfSupplyCode.ifBlank { customer.stateCode?.ifBlank { "09" } ?: "09" }
            val posState = draft.placeOfSupplyState.ifBlank { customer.state?.ifBlank { "Uttar Pradesh" } ?: "Uttar Pradesh" }

            val gstLines = draft.items.map { line ->
                val entity = itemDao.getById(line.itemId)!!
                GstCalculationEngine.ItemInput(
                    itemId = line.itemId,
                    itemName = line.itemName,
                    quantityMilli = line.quantityMilli,
                    unitPricePaise = line.unitPricePaise,
                    itemDiscountPaise = line.discountPaise,
                    gstRatePercent = entity.gstRatePercent,
                    hsnCode = entity.hsnCode
                )
            }

            val gstCalc = GstCalculationEngine.calculateInvoice(
                items = gstLines,
                invoiceDiscountPaise = draft.discountPaise,
                supplierStateCode = supplierStateCode,
                placeOfSupplyCode = posCode
            )

            // Atomic Finalization
            try {
                val billId = transactionRunner.runInTransaction {
                    // Safe in-transaction sequence reservation
                    val invoiceNum = if (draft.invoiceNumber.isNotBlank() && !draft.invoiceNumber.startsWith("PREVIEW")) {
                        val existing = billDao.getByInvoiceNumber(draft.invoiceNumber.trim())
                        if (existing != null) {
                            throw IllegalStateException("Invoice number '${draft.invoiceNumber}' is already in use")
                        }
                        draft.invoiceNumber.trim()
                    } else {
                        businessProfileRepository.reserveNextInvoiceNumberInTransaction(now)
                    }

                    val status = when {
                        draft.immediatePaymentPaise >= gstCalc.grandTotalPaise -> "PAID"
                        draft.immediatePaymentPaise > 0L -> "PARTIAL"
                        else -> "ISSUED"
                    }

                    // 1. Insert Bill with all GST breakdowns & snapshots
                    val billEntity = BillEntity(
                        id = 0L,
                        invoiceNumber = invoiceNum,
                        customerId = draft.customerId,
                        invoiceDate = draft.invoiceDate,
                        dueDate = draft.dueDate,
                        status = status,
                        subtotalPaise = gstCalc.subtotalPaise,
                        discountPaise = gstCalc.totalDiscountPaise,
                        taxableAmountPaise = gstCalc.totalTaxablePaise,
                        cgstPaise = gstCalc.totalCgstPaise,
                        sgstPaise = gstCalc.totalSgstPaise,
                        igstPaise = gstCalc.totalIgstPaise,
                        roundOffPaise = gstCalc.roundOffPaise,
                        taxPaise = gstCalc.totalTaxPaise,
                        totalAmountPaise = gstCalc.grandTotalPaise,
                        paidAmountPaise = draft.immediatePaymentPaise,
                        placeOfSupplyState = posState,
                        placeOfSupplyCode = posCode,
                        isInterState = gstCalc.isInterState,
                        paymentTerms = draft.paymentTerms,
                        deliveryTerms = draft.deliveryTerms,
                        supplierGstinSnapshot = businessProfile.gstin,
                        customerGstinSnapshot = customer.gstin,
                        customerNameSnapshot = customer.name,
                        customerAddressSnapshot = listOfNotNull(customer.address, customer.state).joinToString(", ").ifBlank { null },
                        notes = draft.notes?.trim()?.ifBlank { null },
                        createdAt = now,
                        updatedAt = now
                    )
                    val insertedBillId = billDao.insert(billEntity)

                    // 2. Line Items with HSN & GST snapshots & Stock-Out Movements
                    for (line in draft.items) {
                        val itemEntity = itemDao.getById(line.itemId)!!
                        val lineCalc = gstCalc.lines.first { it.itemId == line.itemId }
                        val billItem = BillItemEntity(
                            id = 0L,
                            billId = insertedBillId,
                            itemId = line.itemId,
                            itemNameSnapshot = line.itemName,
                            unitSnapshot = line.unit,
                            hsnSnapshot = itemEntity.hsnCode,
                            gstRatePercent = lineCalc.gstRatePercent,
                            quantity = line.quantityMilli,
                            unitPricePaise = line.unitPricePaise,
                            discountPaise = lineCalc.totalDiscountPaise,
                            taxableAmountPaise = lineCalc.taxableAmountPaise,
                            cgstPaise = lineCalc.cgstPaise,
                            sgstPaise = lineCalc.sgstPaise,
                            igstPaise = lineCalc.igstPaise,
                            lineTotalPaise = lineCalc.lineTotalPaise
                        )
                        billItemDao.insert(billItem)

                        // Deduct stock
                        val currentStock = itemEntity.currentStockQty ?: 0L
                        val newStock = currentStock - line.quantityMilli
                        itemDao.updateStockQty(line.itemId, newStock, now)

                        // Record immutable stock movement
                        val movement = StockMovementEntity(
                            id = 0L,
                            itemId = line.itemId,
                            movementType = "STOCK_OUT",
                            quantityDelta = -line.quantityMilli,
                            resultingStock = newStock,
                            referenceType = "BILL",
                            referenceId = insertedBillId,
                            notes = "Invoice #$invoiceNum",
                            createdAt = now
                        )
                        stockMovementDao.insert(movement)
                    }

                    // 3. Post DEBIT in Customer Ledger for the calculated grand total
                    val currentLedgerNet = ledgerTransactionDao.calculateCustomerBalance(customer.id)
                    val currentAuthoritativeBalance = customer.openingBalancePaise + currentLedgerNet
                    val postBillBalance = currentAuthoritativeBalance + gstCalc.grandTotalPaise

                    val debitTx = LedgerTransactionEntity(
                        id = 0L,
                        customerId = customer.id,
                        transactionDate = draft.invoiceDate,
                        transactionType = "DEBIT",
                        debitAmountPaise = gstCalc.grandTotalPaise,
                        creditAmountPaise = 0L,
                        runningBalancePaise = postBillBalance,
                        referenceType = "BILL",
                        referenceId = insertedBillId,
                        description = "Invoice #$invoiceNum",
                        isVoided = false,
                        createdAt = now,
                        updatedAt = now
                    )
                    val debitTxId = ledgerTransactionDao.insert(debitTx)
                    customerDao.updateBalance(customer.id, postBillBalance, now)

                    // 4. Immediate Payment (if applicable)
                    if (draft.immediatePaymentPaise > 0L) {
                        val postPayBalance = postBillBalance - draft.immediatePaymentPaise

                        val creditTx = LedgerTransactionEntity(
                            id = 0L,
                            customerId = customer.id,
                            transactionDate = draft.invoiceDate,
                            transactionType = "PAYMENT_CREDIT",
                            debitAmountPaise = 0L,
                            creditAmountPaise = draft.immediatePaymentPaise,
                            runningBalancePaise = postPayBalance,
                            referenceType = "BILL_PAYMENT",
                            referenceId = insertedBillId,
                            description = "Payment for Invoice #$invoiceNum (${draft.paymentMode})",
                            isVoided = false,
                            createdAt = now,
                            updatedAt = now
                        )
                        val creditTxId = ledgerTransactionDao.insert(creditTx)

                        billPaymentDao.insert(
                            BillPaymentEntity(
                                id = 0L,
                                billId = insertedBillId,
                                ledgerTransactionId = creditTxId,
                                amountPaise = draft.immediatePaymentPaise,
                                paymentDate = draft.invoiceDate,
                                paymentMode = draft.paymentMode,
                                referenceNote = "Immediate payment on invoice finalization",
                                createdAt = now
                            )
                        )

                        customerPaymentDao.insert(
                            CustomerPaymentEntity(
                                id = 0L,
                                customerId = customer.id,
                                billId = insertedBillId,
                                ledgerTransactionId = creditTxId,
                                amountPaise = draft.immediatePaymentPaise,
                                paymentDate = draft.invoiceDate,
                                paymentMode = draft.paymentMode,
                                referenceNumber = null,
                                notes = "Immediate settlement for Invoice #$invoiceNum",
                                createdAt = now
                            )
                        )

                        customerDao.updateBalance(customer.id, postPayBalance, now)
                    }

                    // 5. Audit Log
                    auditLogDao.insert(
                        AuditLogEntity(
                            entityName = "bills",
                            entityId = insertedBillId,
                            action = "INVOICE_FINALIZED",
                            detailsJson = "{\"invoiceNumber\":\"$invoiceNum\",\"grandTotalPaise\":${gstCalc.grandTotalPaise},\"paidPaise\":${draft.immediatePaymentPaise}}",
                            createdAt = now
                        )
                    )

                    insertedBillId
                }

                lastSubmitTime = now
                lastSubmittedNumber = draft.invoiceNumber
                Result.success(billId)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    suspend fun recordInvoicePayment(
        billId: Long,
        amountPaise: Long,
        paymentMode: String,
        referenceNumber: String?,
        notes: String?
    ): Result<Long> = withContext(Dispatchers.IO) {
        submitMutex.withLock {
            if (amountPaise <= 0L) {
                return@withContext Result.failure(IllegalArgumentException("Payment amount must be greater than zero"))
            }

            val bill = billDao.getById(billId)
                ?: return@withContext Result.failure(IllegalArgumentException("Invoice #$billId not found"))

            if (bill.status == "CANCELLED") {
                return@withContext Result.failure(IllegalStateException("Cannot record payment against a cancelled invoice"))
            }
            if (bill.status == "PAID") {
                return@withContext Result.failure(IllegalStateException("Invoice #${bill.invoiceNumber} is already fully paid"))
            }

            val customer = customerDao.getById(bill.customerId)
                ?: return@withContext Result.failure(IllegalArgumentException("Customer #${bill.customerId} not found"))

            val now = System.currentTimeMillis()

            try {
                val paymentId = transactionRunner.runInTransaction {
                    val currentLedgerNet = ledgerTransactionDao.calculateCustomerBalance(customer.id)
                    val currentAuthoritativeBalance = customer.openingBalancePaise + currentLedgerNet
                    val newRunningBalance = currentAuthoritativeBalance - amountPaise

                    val desc = buildString {
                        append("Payment for Invoice #${bill.invoiceNumber} (${paymentMode})")
                        if (!referenceNumber.isNullOrBlank()) append(" - Ref: $referenceNumber")
                        if (!notes.isNullOrBlank()) append(" [$notes]")
                    }

                    // 1. Post Credit to Ledger
                    val creditTx = LedgerTransactionEntity(
                        id = 0L,
                        customerId = customer.id,
                        transactionDate = now,
                        transactionType = "PAYMENT_CREDIT",
                        debitAmountPaise = 0L,
                        creditAmountPaise = amountPaise,
                        runningBalancePaise = newRunningBalance,
                        referenceType = "BILL_PAYMENT",
                        referenceId = billId,
                        description = desc,
                        isVoided = false,
                        createdAt = now,
                        updatedAt = now
                    )
                    val creditTxId = ledgerTransactionDao.insert(creditTx)

                    // 2. Insert Bill Payment
                    val bp = BillPaymentEntity(
                        id = 0L,
                        billId = billId,
                        ledgerTransactionId = creditTxId,
                        amountPaise = amountPaise,
                        paymentDate = now,
                        paymentMode = paymentMode,
                        referenceNote = notes ?: referenceNumber,
                        createdAt = now
                    )
                    val insertedBpId = billPaymentDao.insert(bp)

                    // 3. Insert Customer Payment
                    customerPaymentDao.insert(
                        CustomerPaymentEntity(
                            id = 0L,
                            customerId = customer.id,
                            billId = billId,
                            ledgerTransactionId = creditTxId,
                            amountPaise = amountPaise,
                            paymentDate = now,
                            paymentMode = paymentMode,
                            referenceNumber = referenceNumber,
                            notes = notes,
                            createdAt = now
                        )
                    )

                    // 4. Update Bill paid amount and status
                    val totalPaid = billPaymentDao.getPaidSumByBillId(billId)
                    val newStatus = if (totalPaid >= bill.totalAmountPaise) "PAID" else "PARTIAL"
                    billDao.updatePayment(billId, totalPaid, newStatus, now)

                    // 5. Update cached customer balance
                    customerDao.updateBalance(customer.id, newRunningBalance, now)

                    // 6. Audit Log
                    auditLogDao.insert(
                        AuditLogEntity(
                            entityName = "bill_payments",
                            entityId = insertedBpId,
                            action = "INVOICE_PAYMENT_RECORDED",
                            detailsJson = "{\"billId\":$billId,\"amountPaise\":$amountPaise,\"totalPaid\":$totalPaid,\"status\":\"$newStatus\"}",
                            createdAt = now
                        )
                    )

                    insertedBpId
                }

                Result.success(paymentId)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    suspend fun cancelInvoice(billId: Long, reason: String, refundCustomer: Boolean = false): Result<Unit> = withContext(Dispatchers.IO) {
        submitMutex.withLock {
            val cleanReason = reason.trim()
            if (cleanReason.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Cancellation reason is required"))
            }

            val bill = billDao.getById(billId)
                ?: return@withContext Result.failure(IllegalArgumentException("Invoice #$billId not found"))

            if (bill.status == "CANCELLED") {
                return@withContext Result.failure(IllegalStateException("Invoice #${bill.invoiceNumber} is already cancelled"))
            }

            val customer = customerDao.getById(bill.customerId)
                ?: return@withContext Result.failure(IllegalArgumentException("Customer #${bill.customerId} not found"))

            val now = System.currentTimeMillis()

            try {
                transactionRunner.runInTransaction {
                    // 1. Restock line items with compensating stock-in movements
                    val items = billItemDao.getListByBillId(billId)
                    for (line in items) {
                        val item = itemDao.getById(line.itemId)
                        if (item != null) {
                            val currentStock = item.currentStockQty ?: 0L
                            val restoredStock = currentStock + line.quantity
                            itemDao.updateStockQty(line.itemId, restoredStock, now)

                            stockMovementDao.insert(
                                StockMovementEntity(
                                    id = 0L,
                                    itemId = line.itemId,
                                    movementType = "STOCK_IN",
                                    quantityDelta = line.quantity,
                                    resultingStock = restoredStock,
                                    referenceType = "BILL_CANCEL",
                                    referenceId = billId,
                                    notes = "Restocked from cancelled Invoice #${bill.invoiceNumber}: $cleanReason",
                                    createdAt = now
                                )
                            )
                        }
                    }

                    // 2. Compensating Credit Reversal in Customer Ledger for the invoice total
                    val currentLedgerNet = ledgerTransactionDao.calculateCustomerBalance(customer.id)
                    val currentAuthoritativeBalance = customer.openingBalancePaise + currentLedgerNet
                    var runningBalance = currentAuthoritativeBalance - bill.totalAmountPaise

                    val reversalCreditTx = LedgerTransactionEntity(
                        id = 0L,
                        customerId = customer.id,
                        transactionDate = now,
                        transactionType = "REVERSAL_CREDIT",
                        debitAmountPaise = 0L,
                        creditAmountPaise = bill.totalAmountPaise,
                        runningBalancePaise = runningBalance,
                        referenceType = "REVERSAL",
                        referenceId = billId,
                        description = "Cancellation of Invoice #${bill.invoiceNumber}: $cleanReason",
                        isVoided = false,
                        createdAt = now,
                        updatedAt = now
                    )
                    ledgerTransactionDao.insert(reversalCreditTx)

                    // If refundCustomer is true and customer had made payments against this bill,
                    // record a REFUND_DEBIT transaction so the payment is refunded in cash
                    // rather than remaining as an advance credit.
                    if (refundCustomer && bill.paidAmountPaise > 0L) {
                        runningBalance += bill.paidAmountPaise
                        val refundTx = LedgerTransactionEntity(
                            id = 0L,
                            customerId = customer.id,
                            transactionDate = now,
                            transactionType = "REFUND_DEBIT",
                            debitAmountPaise = bill.paidAmountPaise,
                            creditAmountPaise = 0L,
                            runningBalancePaise = runningBalance,
                            referenceType = "REFUND",
                            referenceId = billId,
                            description = "Payment refund on cancelled Invoice #${bill.invoiceNumber}",
                            isVoided = false,
                            createdAt = now,
                            updatedAt = now
                        )
                        ledgerTransactionDao.insert(refundTx)
                    }

                    customerDao.updateBalance(customer.id, runningBalance, now)

                    // 3. Mark Bill Status as CANCELLED
                    billDao.updateStatus(billId, "CANCELLED", now)

                    // 4. Audit Log
                    auditLogDao.insert(
                        AuditLogEntity(
                            entityName = "bills",
                            entityId = billId,
                            action = "INVOICE_CANCELLED",
                            detailsJson = "{\"invoiceNumber\":\"${bill.invoiceNumber}\",\"reason\":\"$cleanReason\",\"refundCustomer\":$refundCustomer,\"paidAmountPaise\":${bill.paidAmountPaise}}",
                            createdAt = now
                        )
                    )
                }

                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }
}
