package com.ims.mobile.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.ims.mobile.data.local.db.entity.CustomerPaymentEntity
import com.ims.mobile.data.local.db.model.CustomerPaymentWithDetails
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomerPaymentDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(payment: CustomerPaymentEntity): Long

    @Query("SELECT * FROM customer_payments WHERE id = :id")
    suspend fun getById(id: Long): CustomerPaymentEntity?

    @Query("""
        SELECT 
            cp.id,
            cp.customer_id AS customerId,
            c.name AS customerName,
            c.phone AS customerPhone,
            cp.bill_id AS billId,
            b.invoice_number AS invoiceNumber,
            cp.ledger_transaction_id AS ledgerTransactionId,
            cp.amount_paise AS amountPaise,
            cp.payment_date AS paymentDate,
            cp.payment_mode AS paymentMode,
            cp.reference_number AS referenceNumber,
            cp.notes,
            cp.created_at AS createdAt
        FROM customer_payments cp
        INNER JOIN customers c ON cp.customer_id = c.id
        LEFT JOIN bills b ON cp.bill_id = b.id
        ORDER BY cp.payment_date DESC, cp.id DESC
    """)
    fun getAllWithDetails(): Flow<List<CustomerPaymentWithDetails>>

    @Query("""
        SELECT 
            cp.id,
            cp.customer_id AS customerId,
            c.name AS customerName,
            c.phone AS customerPhone,
            cp.bill_id AS billId,
            b.invoice_number AS invoiceNumber,
            cp.ledger_transaction_id AS ledgerTransactionId,
            cp.amount_paise AS amountPaise,
            cp.payment_date AS paymentDate,
            cp.payment_mode AS paymentMode,
            cp.reference_number AS referenceNumber,
            cp.notes,
            cp.created_at AS createdAt
        FROM customer_payments cp
        INNER JOIN customers c ON cp.customer_id = c.id
        LEFT JOIN bills b ON cp.bill_id = b.id
        WHERE cp.customer_id = :customerId
        ORDER BY cp.payment_date DESC, cp.id DESC
    """)
    fun getByCustomerIdWithDetails(customerId: Long): Flow<List<CustomerPaymentWithDetails>>

    @Query("SELECT * FROM customer_payments WHERE bill_id = :billId ORDER BY payment_date DESC")
    fun getByBillId(billId: Long): Flow<List<CustomerPaymentEntity>>

    @Query("SELECT COALESCE(SUM(amount_paise), 0) FROM customer_payments WHERE bill_id = :billId")
    suspend fun sumPaidAmountByBillId(billId: Long): Long

    @Query("SELECT COUNT(*) FROM customer_payments")
    suspend fun count(): Long

    @Query("SELECT COUNT(*) FROM customer_payments WHERE customer_id = :customerId")
    suspend fun countByCustomerId(customerId: Long): Long
}
