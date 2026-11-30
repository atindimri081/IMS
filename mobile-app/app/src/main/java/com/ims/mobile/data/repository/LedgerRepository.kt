package com.ims.mobile.data.repository

import com.ims.mobile.data.local.db.DatabaseTransactionRunner
import com.ims.mobile.data.local.db.dao.AuditLogDao
import com.ims.mobile.data.local.db.dao.BillDao
import com.ims.mobile.data.local.db.dao.BillPaymentDao
import com.ims.mobile.data.local.db.dao.CustomerDao
import com.ims.mobile.data.local.db.dao.CustomerPaymentDao
import com.ims.mobile.data.local.db.dao.LedgerTransactionDao
import com.ims.mobile.data.local.db.entity.AuditLogEntity
import com.ims.mobile.data.local.db.entity.BillPaymentEntity
import com.ims.mobile.data.local.db.entity.CustomerPaymentEntity
import com.ims.mobile.data.local.db.entity.LedgerTransactionEntity
import com.ims.mobile.data.local.db.model.BalanceAuditResult
import com.ims.mobile.data.local.db.model.CustomerPaymentWithDetails
import com.ims.mobile.data.local.db.model.CustomerStatement
import com.ims.mobile.data.local.db.model.LedgerSummary
import com.ims.mobile.data.local.db.model.LedgerTransactionType
import com.ims.mobile.data.local.db.model.LedgerTransactionWithCustomer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LedgerRepository @Inject constructor(
    private val ledgerTransactionDao: LedgerTransactionDao,
    private val customerDao: CustomerDao,
    private val customerPaymentDao: CustomerPaymentDao,
    private val billPaymentDao: BillPaymentDao,
    private val billDao: BillDao,
    private val auditLogDao: AuditLogDao,
    private val transactionRunner: DatabaseTransactionRunner
) {
    private val submitMutex = Mutex()
    private var lastSubmitTime = 0L
    private var lastSubmittedSignature = ""

    fun getAllTransactions(): Flow<List<LedgerTransactionWithCustomer>> =
        ledgerTransactionDao.getAllWithCustomer()

    fun getTransactionsByCustomerId(customerId: Long): Flow<List<LedgerTransactionWithCustomer>> =
        ledgerTransactionDao.getByCustomerIdWithCustomer(customerId)

    fun getAllPayments(): Flow<List<CustomerPaymentWithDetails>> =
        customerPaymentDao.getAllWithDetails()

    fun getPaymentsByCustomerId(customerId: Long): Flow<List<CustomerPaymentWithDetails>> =
        customerPaymentDao.getByCustomerIdWithDetails(customerId)

    fun getLedgerSummary(): Flow<LedgerSummary> {
        return ledgerTransactionDao.getAllWithCustomer().map { transactions ->
            val unvoided = transactions.filter { !it.isVoided }
            val totalDebit = unvoided.sumOf { it.debitAmountPaise }
            val totalCredit = unvoided.sumOf { it.creditAmountPaise }
            LedgerSummary(
                totalDebitPaise = totalDebit,
                totalCreditPaise = totalCredit,
                netReceivablePaise = totalDebit - totalCredit,
                totalTransactionsCount = unvoided.size.toLong()
            )
        }
    }

    suspend fun recordTransaction(
        customerId: Long,
        type: LedgerTransactionType,
        amountPaise: Long,
        transactionDate: Long = System.currentTimeMillis(),
        description: String,
        referenceType: String? = null,
        referenceId: Long? = null
    ): Result<Long> = withContext(Dispatchers.IO) {
        submitMutex.withLock {
            val cleanDescription = description.trim()
            if (cleanDescription.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Transaction description is required"))
            }

            if (amountPaise <= 0L) {
                return@withContext Result.failure(IllegalArgumentException("Transaction amount must be strictly greater than zero"))
            }

            // Duplicate submission protection (prevent double-clicks within 1200ms)
            val signature = "$customerId:${type.code}:$amountPaise:$cleanDescription"
            val now = System.currentTimeMillis()
            if (now - lastSubmitTime < 1200L && signature == lastSubmittedSignature) {
                return@withContext Result.failure(IllegalStateException("Duplicate transaction submission detected. Please wait."))
            }

            // Customer verification
            val customer = customerDao.getById(customerId)
                ?: return@withContext Result.failure(IllegalArgumentException("Customer #$customerId does not exist"))

            // Commit transaction atomically in Room
            try {
                val insertedId = transactionRunner.runInTransaction {
                    val currentLedgerNet = ledgerTransactionDao.calculateCustomerBalance(customerId)
                    val currentAuthoritativeBalance = customer.openingBalancePaise + currentLedgerNet

                    val debitPaise = if (type == LedgerTransactionType.DEBIT) amountPaise else 0L
                    val creditPaise = if (type == LedgerTransactionType.CREDIT) amountPaise else 0L

                    // Debit increases customer receivable (+); Credit decreases customer receivable (-)
                    val newRunningBalance = if (type == LedgerTransactionType.DEBIT) {
                        currentAuthoritativeBalance + amountPaise
                    } else {
                        currentAuthoritativeBalance - amountPaise
                    }

                    val entity = LedgerTransactionEntity(
                        id = 0L,
                        customerId = customerId,
                        transactionDate = transactionDate,
                        transactionType = type.code,
                        debitAmountPaise = debitPaise,
                        creditAmountPaise = creditPaise,
                        runningBalancePaise = newRunningBalance,
                        referenceType = referenceType,
                        referenceId = referenceId,
                        description = cleanDescription,
                        isVoided = false,
                        createdAt = now,
                        updatedAt = now
                    )

                    val txId = ledgerTransactionDao.insert(entity)

                    // Update cached balance on customer row
                    customerDao.updateBalance(customerId, newRunningBalance, now)

                    txId
                }

                lastSubmitTime = now
                lastSubmittedSignature = signature
                Result.success(insertedId)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    suspend fun recordCustomerPayment(
        customerId: Long,
        amountPaise: Long,
        paymentDate: Long = System.currentTimeMillis(),
        paymentMode: String,
        referenceNumber: String? = null,
        notes: String? = null,
        billId: Long? = null
    ): Result<Long> = withContext(Dispatchers.IO) {
        submitMutex.withLock {
            if (amountPaise <= 0L) {
                return@withContext Result.failure(IllegalArgumentException("Payment amount must be strictly greater than zero"))
            }

            val cleanMode = paymentMode.trim().uppercase()
            val cleanRef = referenceNumber?.trim()?.ifBlank { null }
            val cleanNotes = notes?.trim()?.ifBlank { null }

            val signature = "PAY:$customerId:$amountPaise:$cleanMode:$cleanRef:$billId"
            val now = System.currentTimeMillis()
            if (now - lastSubmitTime < 1200L && signature == lastSubmittedSignature) {
                return@withContext Result.failure(IllegalStateException("Duplicate payment submission detected. Please wait."))
            }

            val customer = customerDao.getById(customerId)
                ?: return@withContext Result.failure(IllegalArgumentException("Customer #$customerId does not exist"))

            try {
                val paymentId = transactionRunner.runInTransaction {
                    val currentLedgerNet = ledgerTransactionDao.calculateCustomerBalance(customerId)
                    val currentAuthoritativeBalance = customer.openingBalancePaise + currentLedgerNet

                    // Payment always credits (decreases receivable)
                    val newRunningBalance = currentAuthoritativeBalance - amountPaise

                    val desc = buildString {
                        append("Payment received (")
                        append(cleanMode)
                        append(")")
                        if (cleanRef != null) {
                            append(" - Ref: ")
                            append(cleanRef)
                        }
                        if (cleanNotes != null) {
                            append(" [")
                            append(cleanNotes)
                            append("]")
                        }
                    }

                    val ledgerEntity = LedgerTransactionEntity(
                        id = 0L,
                        customerId = customerId,
                        transactionDate = paymentDate,
                        transactionType = "PAYMENT_CREDIT",
                        debitAmountPaise = 0L,
                        creditAmountPaise = amountPaise,
                        runningBalancePaise = newRunningBalance,
                        referenceType = if (billId != null) "BILL_PAYMENT" else "PAYMENT",
                        referenceId = billId,
                        description = desc,
                        isVoided = false,
                        createdAt = now,
                        updatedAt = now
                    )
                    val txId = ledgerTransactionDao.insert(ledgerEntity)

                    val paymentEntity = CustomerPaymentEntity(
                        id = 0L,
                        customerId = customerId,
                        billId = billId,
                        ledgerTransactionId = txId,
                        amountPaise = amountPaise,
                        paymentDate = paymentDate,
                        paymentMode = cleanMode,
                        referenceNumber = cleanRef,
                        notes = cleanNotes,
                        createdAt = now
                    )
                    val insertedPaymentId = customerPaymentDao.insert(paymentEntity)

                    // If linked to bill, also record bill payment and update bill paid balance
                    if (billId != null) {
                        val billPaymentEntity = BillPaymentEntity(
                            id = 0L,
                            billId = billId,
                            ledgerTransactionId = txId,
                            amountPaise = amountPaise,
                            paymentDate = paymentDate,
                            paymentMode = cleanMode,
                            referenceNote = cleanNotes ?: cleanRef,
                            createdAt = now
                        )
                        billPaymentDao.insert(billPaymentEntity)

                        val currentPaidSum = billPaymentDao.getPaidSumByBillId(billId)
                        val bill = billDao.getById(billId)
                        if (bill != null) {
                            val newStatus = if (currentPaidSum >= bill.totalAmountPaise) "PAID" else "PARTIAL"
                            billDao.updatePayment(billId, currentPaidSum, newStatus, now)
                        }
                    }

                    // Update cached customer balance
                    customerDao.updateBalance(customerId, newRunningBalance, now)

                    // Record Audit Log
                    auditLogDao.insert(
                        AuditLogEntity(
                            entityName = "customer_payments",
                            entityId = insertedPaymentId,
                            action = "PAYMENT_RECORDED",
                            detailsJson = "{\"customerId\":$customerId,\"amountPaise\":$amountPaise,\"paymentMode\":\"$cleanMode\",\"ledgerTxId\":$txId}",
                            createdAt = now
                        )
                    )

                    insertedPaymentId
                }

                lastSubmitTime = now
                lastSubmittedSignature = signature
                Result.success(paymentId)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    suspend fun reverseTransaction(
        originalTransactionId: Long,
        reason: String
    ): Result<Long> = withContext(Dispatchers.IO) {
        submitMutex.withLock {
            val cleanReason = reason.trim()
            if (cleanReason.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Reversal reason is required"))
            }

            val originalTx = ledgerTransactionDao.getById(originalTransactionId)
                ?: return@withContext Result.failure(IllegalArgumentException("Transaction #$originalTransactionId not found"))

            if (originalTx.isVoided) {
                return@withContext Result.failure(IllegalStateException("Transaction #$originalTransactionId is already voided"))
            }

            if (originalTx.referenceType == "REVERSAL") {
                return@withContext Result.failure(IllegalStateException("Cannot reverse a reversal transaction"))
            }

            if (ledgerTransactionDao.isTransactionAlreadyReversed(originalTransactionId)) {
                return@withContext Result.failure(IllegalStateException("Transaction #$originalTransactionId has already been reversed"))
            }

            val customer = customerDao.getById(originalTx.customerId)
                ?: return@withContext Result.failure(IllegalArgumentException("Customer #${originalTx.customerId} not found"))

            val now = System.currentTimeMillis()

            try {
                val reversalTxId = transactionRunner.runInTransaction {
                    val currentLedgerNet = ledgerTransactionDao.calculateCustomerBalance(customer.id)
                    val currentAuthoritativeBalance = customer.openingBalancePaise + currentLedgerNet

                    // Compensating transaction
                    val compDebit: Long
                    val compCredit: Long
                    val compType: String

                    if (originalTx.debitAmountPaise > 0L) {
                        // Original was a Debit (+ receivable); Compensating is Credit (- receivable)
                        compDebit = 0L
                        compCredit = originalTx.debitAmountPaise
                        compType = "REVERSAL_CREDIT"
                    } else {
                        // Original was a Credit (- receivable); Compensating is Debit (+ receivable)
                        compDebit = originalTx.creditAmountPaise
                        compCredit = 0L
                        compType = "REVERSAL_DEBIT"
                    }

                    val newRunningBalance = currentAuthoritativeBalance + (compDebit - compCredit)

                    val reversalEntity = LedgerTransactionEntity(
                        id = 0L,
                        customerId = customer.id,
                        transactionDate = now,
                        transactionType = compType,
                        debitAmountPaise = compDebit,
                        creditAmountPaise = compCredit,
                        runningBalancePaise = newRunningBalance,
                        referenceType = "REVERSAL",
                        referenceId = originalTx.id,
                        description = "Reversal of Tx #${originalTx.id}: $cleanReason",
                        isVoided = false,
                        createdAt = now,
                        updatedAt = now
                    )

                    val revTxId = ledgerTransactionDao.insert(reversalEntity)

                    // Update customer cached balance
                    customerDao.updateBalance(customer.id, newRunningBalance, now)

                    // Audit Log
                    auditLogDao.insert(
                        AuditLogEntity(
                            entityName = "ledger_transactions",
                            entityId = originalTx.id,
                            action = "TRANSACTION_REVERSED",
                            detailsJson = "{\"originalTxId\":${originalTx.id},\"reversalTxId\":$revTxId,\"reason\":\"$cleanReason\"}",
                            createdAt = now
                        )
                    )

                    revTxId
                }

                Result.success(reversalTxId)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    suspend fun auditCustomerBalance(customerId: Long): Result<BalanceAuditResult> = withContext(Dispatchers.IO) {
        val customer = customerDao.getById(customerId)
            ?: return@withContext Result.failure(IllegalArgumentException("Customer #$customerId not found"))

        val currentLedgerNet = ledgerTransactionDao.calculateCustomerBalance(customerId)
        val authoritativeBalance = customer.openingBalancePaise + currentLedgerNet
        val cachedBalance = customer.currentBalancePaise

        Result.success(
            BalanceAuditResult(
                customerId = customerId,
                customerName = customer.name,
                openingBalancePaise = customer.openingBalancePaise,
                cachedBalancePaise = cachedBalance,
                authoritativeBalancePaise = authoritativeBalance,
                isConsistent = (authoritativeBalance == cachedBalance)
            )
        )
    }

    suspend fun auditAllCustomerBalances(): List<BalanceAuditResult> = withContext(Dispatchers.IO) {
        val customers = customerDao.getAll().first()
        customers.map { customer ->
            val currentLedgerNet = ledgerTransactionDao.calculateCustomerBalance(customer.id)
            val authoritativeBalance = customer.openingBalancePaise + currentLedgerNet
            val cachedBalance = customer.currentBalancePaise
            BalanceAuditResult(
                customerId = customer.id,
                customerName = customer.name,
                openingBalancePaise = customer.openingBalancePaise,
                cachedBalancePaise = cachedBalance,
                authoritativeBalancePaise = authoritativeBalance,
                isConsistent = (authoritativeBalance == cachedBalance)
            )
        }
    }

    suspend fun reconcileCustomerBalance(customerId: Long): Result<Long> = withContext(Dispatchers.IO) {
        val customer = customerDao.getById(customerId)
            ?: return@withContext Result.failure(IllegalArgumentException("Customer #$customerId not found"))

        val currentLedgerNet = ledgerTransactionDao.calculateCustomerBalance(customerId)
        val authoritativeBalance = customer.openingBalancePaise + currentLedgerNet
        val oldCachedBalance = customer.currentBalancePaise

        if (authoritativeBalance != oldCachedBalance) {
            val now = System.currentTimeMillis()
            customerDao.updateBalance(customerId, authoritativeBalance, now)
            auditLogDao.insert(
                AuditLogEntity(
                    entityName = "customers",
                    entityId = customerId,
                    action = "BALANCE_RECONCILED",
                    detailsJson = "{\"oldCached\":$oldCachedBalance,\"newAuthoritative\":$authoritativeBalance}",
                    createdAt = now
                )
            )
        }
        Result.success(authoritativeBalance)
    }

    suspend fun reconcileAllCustomers(): Result<Int> = withContext(Dispatchers.IO) {
        val auditResults = auditAllCustomerBalances()
        val discrepancies = auditResults.filter { !it.isConsistent }
        var repairedCount = 0
        val now = System.currentTimeMillis()

        for (item in discrepancies) {
            customerDao.updateBalance(item.customerId, item.authoritativeBalancePaise, now)
            auditLogDao.insert(
                AuditLogEntity(
                    entityName = "customers",
                    entityId = item.customerId,
                    action = "BALANCE_RECONCILED",
                    detailsJson = "{\"oldCached\":${item.cachedBalancePaise},\"newAuthoritative\":${item.authoritativeBalancePaise}}",
                    createdAt = now
                )
            )
            repairedCount++
        }

        Result.success(repairedCount)
    }

    suspend fun getCustomerStatement(
        customerId: Long,
        startDate: Long? = null,
        endDate: Long? = null
    ): Result<CustomerStatement> = withContext(Dispatchers.IO) {
        val customer = customerDao.getById(customerId)
            ?: return@withContext Result.failure(IllegalArgumentException("Customer #$customerId not found"))

        val openingBalance = if (startDate != null) {
            val netBefore = ledgerTransactionDao.calculateBalanceBeforeDate(customerId, startDate)
            customer.openingBalancePaise + netBefore
        } else {
            customer.openingBalancePaise
        }

        val sDate = startDate ?: 0L
        val eDate = endDate ?: Long.MAX_VALUE

        val transactions = ledgerTransactionDao.getTransactionsBetweenDates(customerId, sDate, eDate)
        val unvoided = transactions.filter { !it.isVoided }
        val totalDebit = unvoided.sumOf { it.debitAmountPaise }
        val totalCredit = unvoided.sumOf { it.creditAmountPaise }
        val closingBalance = openingBalance + totalDebit - totalCredit

        Result.success(
            CustomerStatement(
                customer = customer,
                startDate = startDate,
                endDate = endDate,
                openingBalancePaise = openingBalance,
                transactions = transactions,
                totalDebitPaise = totalDebit,
                totalCreditPaise = totalCredit,
                closingBalancePaise = closingBalance
            )
        )
    }

    suspend fun getTransactionCount(): Long = withContext(Dispatchers.IO) {
        ledgerTransactionDao.count()
    }
}
