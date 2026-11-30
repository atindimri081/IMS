package com.ims.mobile.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.ims.mobile.data.local.db.entity.LedgerTransactionEntity
import com.ims.mobile.data.local.db.model.LedgerTransactionWithCustomer
import kotlinx.coroutines.flow.Flow

@Dao
interface LedgerTransactionDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(transaction: LedgerTransactionEntity): Long

    @Query("""
        SELECT 
            lt.id,
            lt.customer_id AS customerId,
            c.name AS customerName,
            c.phone AS customerPhone,
            lt.transaction_date AS transactionDate,
            lt.transaction_type AS transactionType,
            lt.debit_amount_paise AS debitAmountPaise,
            lt.credit_amount_paise AS creditAmountPaise,
            lt.running_balance_paise AS runningBalancePaise,
            lt.reference_type AS referenceType,
            lt.reference_id AS referenceId,
            lt.description AS description,
            lt.is_voided AS isVoided,
            lt.created_at AS createdAt,
            lt.updated_at AS updatedAt
        FROM ledger_transactions lt
        INNER JOIN customers c ON lt.customer_id = c.id
        ORDER BY lt.transaction_date DESC, lt.id DESC
    """)
    fun getAllWithCustomer(): Flow<List<LedgerTransactionWithCustomer>>

    @Query("""
        SELECT 
            lt.id,
            lt.customer_id AS customerId,
            c.name AS customerName,
            c.phone AS customerPhone,
            lt.transaction_date AS transactionDate,
            lt.transaction_type AS transactionType,
            lt.debit_amount_paise AS debitAmountPaise,
            lt.credit_amount_paise AS creditAmountPaise,
            lt.running_balance_paise AS runningBalancePaise,
            lt.reference_type AS referenceType,
            lt.reference_id AS referenceId,
            lt.description AS description,
            lt.is_voided AS isVoided,
            lt.created_at AS createdAt,
            lt.updated_at AS updatedAt
        FROM ledger_transactions lt
        INNER JOIN customers c ON lt.customer_id = c.id
        WHERE lt.customer_id = :customerId
        ORDER BY lt.transaction_date DESC, lt.id DESC
    """)
    fun getByCustomerIdWithCustomer(customerId: Long): Flow<List<LedgerTransactionWithCustomer>>

    @Query("SELECT * FROM ledger_transactions WHERE customer_id = :customerId ORDER BY transaction_date DESC, id DESC")
    fun getByCustomerId(customerId: Long): Flow<List<LedgerTransactionEntity>>

    @Query("SELECT * FROM ledger_transactions ORDER BY transaction_date DESC, id DESC LIMIT :limit")
    fun getRecent(limit: Int = 50): Flow<List<LedgerTransactionEntity>>

    @Query("""
        SELECT COALESCE(SUM(debit_amount_paise) - SUM(credit_amount_paise), 0)
        FROM ledger_transactions
        WHERE customer_id = :customerId AND is_voided = 0
    """)
    suspend fun calculateCustomerBalance(customerId: Long): Long

    @Query("""
        SELECT COALESCE(SUM(debit_amount_paise) - SUM(credit_amount_paise), 0)
        FROM ledger_transactions
        WHERE is_voided = 0
    """)
    suspend fun calculateTotalReceivable(): Long

    @Query("SELECT COUNT(*) FROM ledger_transactions")
    suspend fun count(): Long

    @Query("SELECT COUNT(*) FROM ledger_transactions WHERE customer_id = :customerId")
    suspend fun countByCustomerId(customerId: Long): Long

    @Query("SELECT * FROM ledger_transactions WHERE id = :id")
    suspend fun getById(id: Long): LedgerTransactionEntity?

    @Query("SELECT COUNT(*) > 0 FROM ledger_transactions WHERE reference_type = 'REVERSAL' AND reference_id = :originalId AND is_voided = 0")
    suspend fun isTransactionAlreadyReversed(originalId: Long): Boolean

    @Query("SELECT * FROM ledger_transactions WHERE reference_type = 'REVERSAL' AND reference_id = :originalId")
    suspend fun getReversalsForTransaction(originalId: Long): List<LedgerTransactionEntity>

    @Query("""
        SELECT * FROM ledger_transactions 
        WHERE customer_id = :customerId 
          AND transaction_date >= :startDate 
          AND transaction_date <= :endDate
        ORDER BY transaction_date ASC, id ASC
    """)
    suspend fun getTransactionsBetweenDates(customerId: Long, startDate: Long, endDate: Long): List<LedgerTransactionEntity>

    @Query("""
        SELECT COALESCE(SUM(debit_amount_paise) - SUM(credit_amount_paise), 0)
        FROM ledger_transactions
        WHERE customer_id = :customerId 
          AND transaction_date < :beforeDate 
          AND is_voided = 0
    """)
    suspend fun calculateBalanceBeforeDate(customerId: Long, beforeDate: Long): Long
}
