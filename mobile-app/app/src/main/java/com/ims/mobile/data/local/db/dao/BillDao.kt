package com.ims.mobile.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.ims.mobile.data.local.db.entity.BillEntity
import com.ims.mobile.data.local.db.model.BillWithCustomer
import kotlinx.coroutines.flow.Flow

@Dao
interface BillDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(bill: BillEntity): Long

    @Update
    suspend fun update(bill: BillEntity)

    @Query("SELECT * FROM bills WHERE id = :id")
    suspend fun getById(id: Long): BillEntity?

    @Query("SELECT * FROM bills WHERE UPPER(TRIM(invoice_number)) = UPPER(TRIM(:invoiceNumber)) LIMIT 1")
    suspend fun getByInvoiceNumber(invoiceNumber: String): BillEntity?

    @Query("SELECT * FROM bills ORDER BY invoice_date DESC, id DESC")
    fun getAllBills(): Flow<List<BillEntity>>

    @Query("""
        SELECT 
            b.id,
            b.invoice_number AS invoiceNumber,
            b.customer_id AS customerId,
            c.name AS customerName,
            c.phone AS customerPhone,
            b.invoice_date AS invoiceDate,
            b.due_date AS dueDate,
            b.status,
            b.subtotal_paise AS subtotalPaise,
            b.discount_paise AS discountPaise,
            b.tax_paise AS taxPaise,
            b.taxable_amount_paise AS taxableAmountPaise,
            b.cgst_paise AS cgstPaise,
            b.sgst_paise AS sgstPaise,
            b.igst_paise AS igstPaise,
            b.round_off_paise AS roundOffPaise,
            b.total_amount_paise AS totalAmountPaise,
            b.paid_amount_paise AS paidAmountPaise,
            b.place_of_supply_state AS placeOfSupplyState,
            b.place_of_supply_code AS placeOfSupplyCode,
            b.is_inter_state AS isInterState,
            c.gstin AS customerGstin,
            b.notes,
            b.pdf_file_path AS pdfFilePath,
            b.created_at AS createdAt,
            b.updated_at AS updatedAt
        FROM bills b
        INNER JOIN customers c ON b.customer_id = c.id
        ORDER BY b.invoice_date DESC, b.id DESC
    """)
    fun getAllWithCustomer(): Flow<List<BillWithCustomer>>

    @Query("""
        SELECT 
            b.id,
            b.invoice_number AS invoiceNumber,
            b.customer_id AS customerId,
            c.name AS customerName,
            c.phone AS customerPhone,
            b.invoice_date AS invoiceDate,
            b.due_date AS dueDate,
            b.status,
            b.subtotal_paise AS subtotalPaise,
            b.discount_paise AS discountPaise,
            b.tax_paise AS taxPaise,
            b.taxable_amount_paise AS taxableAmountPaise,
            b.cgst_paise AS cgstPaise,
            b.sgst_paise AS sgstPaise,
            b.igst_paise AS igstPaise,
            b.round_off_paise AS roundOffPaise,
            b.total_amount_paise AS totalAmountPaise,
            b.paid_amount_paise AS paidAmountPaise,
            b.place_of_supply_state AS placeOfSupplyState,
            b.place_of_supply_code AS placeOfSupplyCode,
            b.is_inter_state AS isInterState,
            c.gstin AS customerGstin,
            b.notes,
            b.pdf_file_path AS pdfFilePath,
            b.created_at AS createdAt,
            b.updated_at AS updatedAt
        FROM bills b
        INNER JOIN customers c ON b.customer_id = c.id
        WHERE b.customer_id = :customerId
        ORDER BY b.invoice_date DESC, b.id DESC
    """)
    fun getByCustomerIdWithCustomer(customerId: Long): Flow<List<BillWithCustomer>>

    @Query("""
        SELECT 
            b.id,
            b.invoice_number AS invoiceNumber,
            b.customer_id AS customerId,
            c.name AS customerName,
            c.phone AS customerPhone,
            b.invoice_date AS invoiceDate,
            b.due_date AS dueDate,
            b.status,
            b.subtotal_paise AS subtotalPaise,
            b.discount_paise AS discountPaise,
            b.tax_paise AS taxPaise,
            b.taxable_amount_paise AS taxableAmountPaise,
            b.cgst_paise AS cgstPaise,
            b.sgst_paise AS sgstPaise,
            b.igst_paise AS igstPaise,
            b.round_off_paise AS roundOffPaise,
            b.total_amount_paise AS totalAmountPaise,
            b.paid_amount_paise AS paidAmountPaise,
            b.place_of_supply_state AS placeOfSupplyState,
            b.place_of_supply_code AS placeOfSupplyCode,
            b.is_inter_state AS isInterState,
            c.gstin AS customerGstin,
            b.notes,
            b.pdf_file_path AS pdfFilePath,
            b.created_at AS createdAt,
            b.updated_at AS updatedAt
        FROM bills b
        INNER JOIN customers c ON b.customer_id = c.id
        WHERE b.id = :id
    """)
    suspend fun getWithCustomerById(id: Long): BillWithCustomer?

    @Query("UPDATE bills SET status = :status, updated_at = :updatedAt WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE bills SET paid_amount_paise = :paidAmountPaise, status = :status, updated_at = :updatedAt WHERE id = :id")
    suspend fun updatePayment(id: Long, paidAmountPaise: Long, status: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE bills SET pdf_file_path = :pdfFilePath, updated_at = :updatedAt WHERE id = :id")
    suspend fun updatePdfPath(id: Long, pdfFilePath: String, updatedAt: Long = System.currentTimeMillis())

    @Query("SELECT COUNT(*) FROM bills WHERE invoice_number LIKE :prefix || '%'")
    suspend fun countWithPrefix(prefix: String): Int

    @Query("SELECT COUNT(*) FROM bills")
    suspend fun count(): Long
}
