package com.ims.mobile.data.repository

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.ims.mobile.data.ai.GeminiStatementExtractor
import com.ims.mobile.data.ai.ParsedStatementResult
import com.ims.mobile.data.ai.PdfTextExtractor
import com.ims.mobile.data.local.db.IMSDatabase
import com.ims.mobile.data.local.db.dao.AIImportJobDao
import com.ims.mobile.data.local.db.dao.AIStagedTransactionDao
import com.ims.mobile.data.local.db.dao.AuditLogDao
import com.ims.mobile.data.local.db.dao.CustomerDao
import com.ims.mobile.data.local.db.dao.LedgerTransactionDao
import com.ims.mobile.data.local.db.entity.AIImportJobEntity
import com.ims.mobile.data.local.db.entity.AIStagedTransactionEntity
import com.ims.mobile.data.local.db.entity.AuditLogEntity
import com.ims.mobile.data.local.db.entity.CustomerEntity
import com.ims.mobile.data.local.db.entity.LedgerTransactionEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AIImportRepository @Inject constructor(
    private val database: IMSDatabase,
    private val aiImportJobDao: AIImportJobDao,
    private val aiStagedTransactionDao: AIStagedTransactionDao,
    private val customerDao: CustomerDao,
    private val ledgerTransactionDao: LedgerTransactionDao,
    private val auditLogDao: AuditLogDao,
    private val pdfTextExtractor: PdfTextExtractor,
    private val geminiStatementExtractor: GeminiStatementExtractor
) {
    fun getAllJobs(): Flow<List<AIImportJobEntity>> = aiImportJobDao.getAllJobs()

    suspend fun getJobById(jobId: Long): AIImportJobEntity? = aiImportJobDao.getById(jobId)

    fun getStagedTransactions(jobId: Long): Flow<List<AIStagedTransactionEntity>> =
        aiStagedTransactionDao.getByJobId(jobId)

    suspend fun getStagedTransactionsList(jobId: Long): List<AIStagedTransactionEntity> =
        aiStagedTransactionDao.getListByJobId(jobId)

    suspend fun processPdfStatement(
        context: Context,
        uri: Uri,
        apiKeyOverride: String? = null
    ): Result<Long> = withContext(Dispatchers.IO) {
        try {
            // Step 1: Text extraction (PDFBox digital + ML Kit OCR fallback)
            val extractionResult = pdfTextExtractor.extractTextFromUri(context, uri).getOrThrow()

            // Step 2: AI / Heuristic interpretation
            val parseResult: ParsedStatementResult = geminiStatementExtractor.interpretStatement(
                rawText = extractionResult.rawText,
                apiKeyOverride = apiKeyOverride
            ).getOrThrow()

            // Step 3: Match customer if possible
            val allCustomers = customerDao.getAll().first()
            val matchedCustomer = matchCustomer(parseResult.customerName, allCustomers)

            // Step 4: Calculate balances & check duplicates
            val totalDebits = parseResult.transactions.filter { it.type == "DEBIT" }.sumOf { it.amountPaise }
            val totalCredits = parseResult.transactions.filter { it.type == "CREDIT" }.sumOf { it.amountPaise }
            val openingPaise = parseResult.openingBalancePaise ?: 0L
            val calculatedClosing = openingPaise + totalDebits - totalCredits
            val statedClosing = parseResult.closingBalancePaise
            val isReconciled = statedClosing != null && calculatedClosing == statedClosing

            // Save Job and Staged Items in Room transaction
            val jobId = database.withTransaction {
                val job = AIImportJobEntity(
                    originalFilename = extractionResult.originalFilename,
                    storedFilePath = extractionResult.localFilePath,
                    fileSha256 = extractionResult.fileSha256,
                    extractionMode = extractionResult.extractionMode,
                    status = "STAGED",
                    statementOpeningBalancePaise = parseResult.openingBalancePaise,
                    statementClosingBalancePaise = parseResult.closingBalancePaise,
                    calculatedClosingBalancePaise = calculatedClosing,
                    balanceReconciled = isReconciled,
                    rawExtractedText = extractionResult.rawText,
                    totalRecordsExtracted = parseResult.transactions.size,
                    confirmedRecordsCount = 0,
                    errorMessage = null
                )
                val insertedJobId = aiImportJobDao.insert(job)

                val stagedEntities = parseResult.transactions.map { item ->
                    // Duplicate detection check
                    val isDuplicate = if (matchedCustomer != null && item.parsedDateEpochMs != null) {
                        checkIsDuplicate(matchedCustomer.id, item.amountPaise, item.type)
                    } else false

                    AIStagedTransactionEntity(
                        jobId = insertedJobId,
                        matchedCustomerId = matchedCustomer?.id,
                        suggestedCustomerName = parseResult.customerName,
                        customerMatchConfidence = if (matchedCustomer != null) 0.9f else 0.0f,
                        rawDateText = item.rawDate,
                        parsedDate = item.parsedDateEpochMs,
                        rawDescription = item.description,
                        transactionType = item.type,
                        rawAmountText = item.amountPaise.toString(),
                        parsedAmountPaise = item.amountPaise,
                        confidenceScore = item.confidence,
                        isDuplicateSuspect = isDuplicate,
                        duplicateMatchReason = if (isDuplicate) "Matching amount and type already exists in ledger" else null,
                        reviewStatus = "PENDING"
                    )
                }

                aiStagedTransactionDao.insertAll(stagedEntities)
                insertedJobId
            }

            Result.success(jobId)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun checkIsDuplicate(customerId: Long, amountPaise: Long, type: String): Boolean {
        val existing = ledgerTransactionDao.getByCustomerId(customerId).first()
        return existing.any { tx ->
            val matchAmount = if (type == "DEBIT") tx.debitAmountPaise == amountPaise else tx.creditAmountPaise == amountPaise
            matchAmount && tx.transactionType == type
        }
    }

    private fun matchCustomer(name: String?, customers: List<CustomerEntity>): CustomerEntity? {
        if (name.isNullOrBlank()) return null
        val cleanName = name.trim().lowercase()
        return customers.firstOrNull { customer ->
            val custClean = customer.name.trim().lowercase()
            custClean == cleanName || custClean.contains(cleanName) || cleanName.contains(custClean)
        }
    }

    suspend fun updateStagedTransaction(transaction: AIStagedTransactionEntity) = withContext(Dispatchers.IO) {
        aiStagedTransactionDao.update(transaction)
    }

    suspend fun deleteStagedTransaction(id: Long) = withContext(Dispatchers.IO) {
        aiStagedTransactionDao.deleteById(id)
    }

    suspend fun updateReviewStatus(id: Long, status: String) = withContext(Dispatchers.IO) {
        aiStagedTransactionDao.updateReviewStatus(id, status)
    }

    suspend fun commitApprovedTransactions(jobId: Long, customerId: Long): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val count = database.withTransaction {
                val customer = customerDao.getById(customerId)
                    ?: throw IllegalArgumentException("Target customer ID $customerId does not exist")

                val stagedItems = aiStagedTransactionDao.getListByJobId(jobId)
                    .filter { it.reviewStatus != "REJECTED" && it.reviewStatus != "COMMITTED" }

                if (stagedItems.isEmpty()) {
                    throw IllegalStateException("No verified transactions available to commit")
                }

                var committedCount = 0
                val now = System.currentTimeMillis()

                var currentRunning = ledgerTransactionDao.calculateCustomerBalance(customer.id)
                for (item in stagedItems) {
                    val isDebit = item.transactionType == "DEBIT"
                    val debit = if (isDebit) item.parsedAmountPaise else 0L
                    val credit = if (isDebit) 0L else item.parsedAmountPaise
                    currentRunning += (debit - credit)

                    val tx = LedgerTransactionEntity(
                        customerId = customer.id,
                        transactionDate = item.parsedDate ?: now,
                        transactionType = item.transactionType,
                        debitAmountPaise = debit,
                        creditAmountPaise = credit,
                        runningBalancePaise = currentRunning,
                        referenceType = "AI_IMPORT",
                        referenceId = item.id,
                        description = "Statement Import: ${item.rawDescription}",
                        isVoided = false,
                        createdAt = now
                    )
                    val insertedTxId = ledgerTransactionDao.insert(tx)

                    aiStagedTransactionDao.updateReviewStatus(
                        id = item.id,
                        status = "COMMITTED",
                        committedId = insertedTxId
                    )
                    committedCount++
                }

                // Update authoritative balance in customer entity
                val newAuthoritativeBalance = ledgerTransactionDao.calculateCustomerBalance(customer.id)
                customerDao.updateBalance(customer.id, newAuthoritativeBalance, now)

                // Update job status
                aiImportJobDao.updateCounts(jobId, stagedItems.size, committedCount, now)
                aiImportJobDao.updateStatus(jobId, "COMMITTED", null, now)

                // Audit log
                auditLogDao.insert(
                    AuditLogEntity(
                        entityName = "ai_import_jobs",
                        entityId = jobId,
                        action = "AI_IMPORT_COMMITTED",
                        detailsJson = "{\"committedCount\": $committedCount, \"customerId\": ${customer.id}}",
                        createdAt = now
                    )
                )

                committedCount
            }

            Result.success(count)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
