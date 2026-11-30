package com.ims.mobile

import com.ims.mobile.data.local.db.DatabaseTransactionRunner
import com.ims.mobile.data.local.db.dao.CustomerDao
import com.ims.mobile.data.local.db.dao.LedgerTransactionDao
import com.ims.mobile.data.local.db.entity.CustomerEntity
import com.ims.mobile.data.local.db.entity.LedgerTransactionEntity
import com.ims.mobile.data.local.db.model.LedgerTransactionType
import com.ims.mobile.data.local.db.model.LedgerTransactionWithCustomer
import com.ims.mobile.data.repository.LedgerRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class FakeLedgerTransactionDao(
    private val fakeCustomerDao: FakeCustomerDao
) : LedgerTransactionDao {
    val transactions = mutableListOf<LedgerTransactionEntity>()
    private var nextId = 1L

    override suspend fun insert(transaction: LedgerTransactionEntity): Long {
        val id = if (transaction.id == 0L) nextId++ else transaction.id
        val entity = transaction.copy(id = id)
        transactions.add(entity)
        return id
    }

    override fun getAllWithCustomer(): Flow<List<LedgerTransactionWithCustomer>> {
        val mapped = transactions.mapNotNull { tx ->
            val customer = fakeCustomerDao.customers.firstOrNull { it.id == tx.customerId }
            if (customer != null) {
                LedgerTransactionWithCustomer(
                    id = tx.id,
                    customerId = tx.customerId,
                    customerName = customer.name,
                    customerPhone = customer.phone,
                    transactionDate = tx.transactionDate,
                    transactionType = tx.transactionType,
                    debitAmountPaise = tx.debitAmountPaise,
                    creditAmountPaise = tx.creditAmountPaise,
                    runningBalancePaise = tx.runningBalancePaise,
                    referenceType = tx.referenceType,
                    referenceId = tx.referenceId,
                    description = tx.description,
                    isVoided = tx.isVoided,
                    createdAt = tx.createdAt,
                    updatedAt = tx.updatedAt
                )
            } else null
        }.sortedWith(compareByDescending<LedgerTransactionWithCustomer> { it.transactionDate }.thenByDescending { it.id })
        return flowOf(mapped)
    }

    override fun getByCustomerIdWithCustomer(customerId: Long): Flow<List<LedgerTransactionWithCustomer>> {
        val customer = fakeCustomerDao.customers.firstOrNull { it.id == customerId }
        val mapped = if (customer == null) emptyList() else {
            transactions.filter { it.customerId == customerId }.map { tx ->
                LedgerTransactionWithCustomer(
                    id = tx.id,
                    customerId = tx.customerId,
                    customerName = customer.name,
                    customerPhone = customer.phone,
                    transactionDate = tx.transactionDate,
                    transactionType = tx.transactionType,
                    debitAmountPaise = tx.debitAmountPaise,
                    creditAmountPaise = tx.creditAmountPaise,
                    runningBalancePaise = tx.runningBalancePaise,
                    referenceType = tx.referenceType,
                    referenceId = tx.referenceId,
                    description = tx.description,
                    isVoided = tx.isVoided,
                    createdAt = tx.createdAt,
                    updatedAt = tx.updatedAt
                )
            }.sortedWith(compareByDescending<LedgerTransactionWithCustomer> { it.transactionDate }.thenByDescending { it.id })
        }
        return flowOf(mapped)
    }

    override fun getByCustomerId(customerId: Long): Flow<List<LedgerTransactionEntity>> =
        flowOf(transactions.filter { it.customerId == customerId }.sortedByDescending { it.id })

    override fun getRecent(limit: Int): Flow<List<LedgerTransactionEntity>> =
        flowOf(transactions.sortedByDescending { it.id }.take(limit))

    override suspend fun calculateCustomerBalance(customerId: Long): Long {
        return transactions.filter { it.customerId == customerId && !it.isVoided }
            .sumOf { it.debitAmountPaise - it.creditAmountPaise }
    }

    override suspend fun calculateTotalReceivable(): Long {
        return transactions.filter { !it.isVoided }
            .sumOf { it.debitAmountPaise - it.creditAmountPaise }
    }

    override suspend fun count(): Long = transactions.size.toLong()

    override suspend fun countByCustomerId(customerId: Long): Long =
        transactions.count { it.customerId == customerId }.toLong()

    override suspend fun getById(id: Long): LedgerTransactionEntity? =
        transactions.find { it.id == id }

    override suspend fun isTransactionAlreadyReversed(originalId: Long): Boolean =
        transactions.any { it.referenceType == "REVERSAL" && it.referenceId == originalId && !it.isVoided }

    override suspend fun getReversalsForTransaction(originalId: Long): List<LedgerTransactionEntity> =
        transactions.filter { it.referenceType == "REVERSAL" && it.referenceId == originalId }

    override suspend fun getTransactionsBetweenDates(
        customerId: Long,
        startDate: Long,
        endDate: Long
    ): List<LedgerTransactionEntity> =
        transactions.filter { it.customerId == customerId && it.transactionDate in startDate..endDate }
            .sortedWith(compareBy({ it.transactionDate }, { it.id }))

    override suspend fun calculateBalanceBeforeDate(customerId: Long, beforeDate: Long): Long =
        transactions.filter { it.customerId == customerId && it.transactionDate < beforeDate && !it.isVoided }
            .sumOf { it.debitAmountPaise - it.creditAmountPaise }
}

class FakeCustomerPaymentDao : com.ims.mobile.data.local.db.dao.CustomerPaymentDao {
    val payments = mutableListOf<com.ims.mobile.data.local.db.entity.CustomerPaymentEntity>()
    private var nextId = 1L

    override suspend fun insert(payment: com.ims.mobile.data.local.db.entity.CustomerPaymentEntity): Long {
        val id = nextId++
        payments.add(payment.copy(id = id))
        return id
    }

    override suspend fun getById(id: Long) = payments.find { it.id == id }
    override fun getAllWithDetails() = flowOf(emptyList<com.ims.mobile.data.local.db.model.CustomerPaymentWithDetails>())
    override fun getByCustomerIdWithDetails(customerId: Long) = flowOf(emptyList<com.ims.mobile.data.local.db.model.CustomerPaymentWithDetails>())
    override fun getByBillId(billId: Long) = flowOf(payments.filter { it.billId == billId })
    override suspend fun sumPaidAmountByBillId(billId: Long) = payments.filter { it.billId == billId }.sumOf { it.amountPaise }
    override suspend fun count() = payments.size.toLong()
    override suspend fun countByCustomerId(customerId: Long) = payments.count { it.customerId == customerId }.toLong()
}

class FakeBillPaymentDao : com.ims.mobile.data.local.db.dao.BillPaymentDao {
    val payments = mutableListOf<com.ims.mobile.data.local.db.entity.BillPaymentEntity>()
    private var nextId = 1L

    override suspend fun insert(payment: com.ims.mobile.data.local.db.entity.BillPaymentEntity): Long {
        val id = nextId++
        payments.add(payment.copy(id = id))
        return id
    }

    override fun getByBillId(billId: Long) = flowOf(payments.filter { it.billId == billId })
    override suspend fun getListByBillId(billId: Long) = payments.filter { it.billId == billId }
    override suspend fun getPaidSumByBillId(billId: Long) = payments.filter { it.billId == billId }.sumOf { it.amountPaise }
    override suspend fun count() = payments.size.toLong()
}

class FakeBillDao : com.ims.mobile.data.local.db.dao.BillDao {
    val bills = mutableListOf<com.ims.mobile.data.local.db.entity.BillEntity>()
    private var nextId = 1L

    override suspend fun insert(bill: com.ims.mobile.data.local.db.entity.BillEntity): Long {
        val id = nextId++
        bills.add(bill.copy(id = id))
        return id
    }

    override suspend fun update(bill: com.ims.mobile.data.local.db.entity.BillEntity) {
        val idx = bills.indexOfFirst { it.id == bill.id }
        if (idx >= 0) bills[idx] = bill
    }

    override suspend fun getById(id: Long) = bills.find { it.id == id }
    override suspend fun getByInvoiceNumber(invoiceNumber: String) = bills.find { it.invoiceNumber.equals(invoiceNumber, ignoreCase = true) }
    override fun getAllBills() = flowOf(bills)
    override fun getAllWithCustomer() = flowOf(emptyList<com.ims.mobile.data.local.db.model.BillWithCustomer>())
    override fun getByCustomerIdWithCustomer(customerId: Long) = flowOf(emptyList<com.ims.mobile.data.local.db.model.BillWithCustomer>())
    override suspend fun getWithCustomerById(id: Long): com.ims.mobile.data.local.db.model.BillWithCustomer? = null
    override suspend fun updateStatus(id: Long, status: String, updatedAt: Long) {
        val bill = bills.find { it.id == id }
        if (bill != null) update(bill.copy(status = status, updatedAt = updatedAt))
    }
    override suspend fun updatePayment(id: Long, paidAmountPaise: Long, status: String, updatedAt: Long) {
        val bill = bills.find { it.id == id }
        if (bill != null) update(bill.copy(paidAmountPaise = paidAmountPaise, status = status, updatedAt = updatedAt))
    }
    override suspend fun updatePdfPath(id: Long, pdfFilePath: String, updatedAt: Long) {
        val bill = bills.find { it.id == id }
        if (bill != null) update(bill.copy(pdfFilePath = pdfFilePath, updatedAt = updatedAt))
    }
    override suspend fun countWithPrefix(prefix: String) = bills.count { it.invoiceNumber.startsWith(prefix) }
    override suspend fun count() = bills.size.toLong()
}

class FakeAuditLogDao : com.ims.mobile.data.local.db.dao.AuditLogDao {
    val logs = mutableListOf<com.ims.mobile.data.local.db.entity.AuditLogEntity>()
    private var nextId = 1L

    override suspend fun insert(log: com.ims.mobile.data.local.db.entity.AuditLogEntity): Long {
        val id = nextId++
        logs.add(log.copy(id = id))
        return id
    }

    override fun getRecent(limit: Int) = flowOf(logs.take(limit))
    override suspend fun count() = logs.size.toLong()
}

class FakeTransactionRunner : DatabaseTransactionRunner {
    override suspend fun <R> runInTransaction(block: suspend () -> R): R = block()
}

class CustomerLedgerTest {

    private lateinit var fakeCustomerDao: FakeCustomerDao
    private lateinit var fakeLedgerDao: FakeLedgerTransactionDao
    private lateinit var fakePaymentDao: FakeCustomerPaymentDao
    private lateinit var fakeBillPaymentDao: FakeBillPaymentDao
    private lateinit var fakeBillDao: FakeBillDao
    private lateinit var fakeAuditLogDao: FakeAuditLogDao
    private lateinit var ledgerRepository: LedgerRepository

    @Before
    fun setup() {
        fakeCustomerDao = FakeCustomerDao()
        fakeLedgerDao = FakeLedgerTransactionDao(fakeCustomerDao)
        fakePaymentDao = FakeCustomerPaymentDao()
        fakeBillPaymentDao = FakeBillPaymentDao()
        fakeBillDao = FakeBillDao()
        fakeAuditLogDao = FakeAuditLogDao()
        val fakeRunner = FakeTransactionRunner()
        ledgerRepository = LedgerRepository(
            ledgerTransactionDao = fakeLedgerDao,
            customerDao = fakeCustomerDao,
            customerPaymentDao = fakePaymentDao,
            billPaymentDao = fakeBillPaymentDao,
            billDao = fakeBillDao,
            auditLogDao = fakeAuditLogDao,
            transactionRunner = fakeRunner
        )
    }

    @Test
    fun `recordTransaction DEBIT increases customer receivable balance`() = runBlocking {
        val custId = fakeCustomerDao.insert(
            CustomerEntity(name = "Apex Mold Works", openingBalancePaise = 0L, currentBalancePaise = 0L)
        )

        val result = ledgerRepository.recordTransaction(
            customerId = custId,
            type = LedgerTransactionType.DEBIT,
            amountPaise = 500000L, // ₹5,000.00
            description = "Ejector pin supply - Order #101"
        )

        assertTrue(result.isSuccess)
        val txId = result.getOrNull()!!
        assertTrue(txId > 0L)

        // Check transaction details
        val tx = fakeLedgerDao.transactions.first { it.id == txId }
        assertEquals(500000L, tx.debitAmountPaise)
        assertEquals(0L, tx.creditAmountPaise)
        assertEquals(500000L, tx.runningBalancePaise)

        // Check cached customer balance in customer table
        val updatedCustomer = fakeCustomerDao.getById(custId)
        assertNotNull(updatedCustomer)
        assertEquals(500000L, updatedCustomer?.currentBalancePaise)
    }

    @Test
    fun `recordTransaction CREDIT decreases customer receivable balance`() = runBlocking {
        val custId = fakeCustomerDao.insert(
            CustomerEntity(name = "Apex Mold Works", openingBalancePaise = 0L, currentBalancePaise = 500000L)
        )
        // Insert existing debit
        fakeLedgerDao.insert(
            LedgerTransactionEntity(
                customerId = custId,
                transactionDate = System.currentTimeMillis() - 10000L,
                transactionType = "DEBIT",
                debitAmountPaise = 500000L,
                creditAmountPaise = 0L,
                runningBalancePaise = 500000L,
                description = "Initial sale"
            )
        )

        // Payment of ₹2,000.00
        val result = ledgerRepository.recordTransaction(
            customerId = custId,
            type = LedgerTransactionType.CREDIT,
            amountPaise = 200000L,
            description = "UPI Payment from merchant"
        )

        assertTrue(result.isSuccess)
        val txId = result.getOrNull()!!
        val tx = fakeLedgerDao.transactions.first { it.id == txId }
        assertEquals(0L, tx.debitAmountPaise)
        assertEquals(200000L, tx.creditAmountPaise)
        assertEquals(300000L, tx.runningBalancePaise) // ₹3,000.00 Due remaining

        val updatedCustomer = fakeCustomerDao.getById(custId)
        assertEquals(300000L, updatedCustomer?.currentBalancePaise)
    }

    @Test
    fun `recordTransaction allows customer advance yielding negative balance`() = runBlocking {
        // Customer has zero debt
        val custId = fakeCustomerDao.insert(
            CustomerEntity(name = "Omega Tooling", openingBalancePaise = 0L, currentBalancePaise = 0L)
        )

        // Customer pays ₹1,500 advance
        val result = ledgerRepository.recordTransaction(
            customerId = custId,
            type = LedgerTransactionType.CREDIT,
            amountPaise = 150000L,
            description = "Advance payment for upcoming die springs"
        )

        assertTrue(result.isSuccess)
        val tx = fakeLedgerDao.transactions.first()
        assertEquals(0L, tx.debitAmountPaise)
        assertEquals(150000L, tx.creditAmountPaise)
        assertEquals(-150000L, tx.runningBalancePaise) // Negative = Customer holds advance

        val updatedCustomer = fakeCustomerDao.getById(custId)
        assertEquals(-150000L, updatedCustomer?.currentBalancePaise)
    }

    @Test
    fun `recordTransaction settles balance to zero when exact amount paid`() = runBlocking {
        val custId = fakeCustomerDao.insert(
            CustomerEntity(name = "Precision Dies", openingBalancePaise = 0L, currentBalancePaise = 0L)
        )

        // Debit ₹4,000
        ledgerRepository.recordTransaction(
            customerId = custId,
            type = LedgerTransactionType.DEBIT,
            amountPaise = 400000L,
            description = "D2 punches order"
        )

        // Wait to avoid debounce
        Thread.sleep(10)

        // Credit ₹4,000 exact
        val creditResult = ledgerRepository.recordTransaction(
            customerId = custId,
            type = LedgerTransactionType.CREDIT,
            amountPaise = 400000L,
            description = "Full account settlement"
        )

        assertTrue(creditResult.isSuccess)
        val customer = fakeCustomerDao.getById(custId)
        assertEquals(0L, customer?.currentBalancePaise) // Zero = settled
    }

    @Test
    fun `recordTransaction rejects zero and negative amounts`() = runBlocking {
        val custId = fakeCustomerDao.insert(CustomerEntity(name = "Zenith Dies"))

        val zeroResult = ledgerRepository.recordTransaction(
            customerId = custId,
            type = LedgerTransactionType.DEBIT,
            amountPaise = 0L,
            description = "Zero test"
        )
        assertTrue(zeroResult.isFailure)
        assertEquals("Transaction amount must be strictly greater than zero", zeroResult.exceptionOrNull()?.message)

        val negativeResult = ledgerRepository.recordTransaction(
            customerId = custId,
            type = LedgerTransactionType.CREDIT,
            amountPaise = -5000L,
            description = "Negative test"
        )
        assertTrue(negativeResult.isFailure)
        assertEquals("Transaction amount must be strictly greater than zero", negativeResult.exceptionOrNull()?.message)
    }

    @Test
    fun `recordTransaction rejects blank description`() = runBlocking {
        val custId = fakeCustomerDao.insert(CustomerEntity(name = "Zenith Dies"))

        val result = ledgerRepository.recordTransaction(
            customerId = custId,
            type = LedgerTransactionType.DEBIT,
            amountPaise = 100000L,
            description = "   "
        )
        assertTrue(result.isFailure)
        assertEquals("Transaction description is required", result.exceptionOrNull()?.message)
    }

    @Test
    fun `recordTransaction rejects nonexistent customer`() = runBlocking {
        val result = ledgerRepository.recordTransaction(
            customerId = 9999L,
            type = LedgerTransactionType.DEBIT,
            amountPaise = 100000L,
            description = "Valid description"
        )
        assertTrue(result.isFailure)
        assertEquals("Customer #9999 does not exist", result.exceptionOrNull()?.message)
    }

    @Test
    fun `auditCustomerBalance verifies consistency between ledger and cached customer balance`() = runBlocking {
        val custId = fakeCustomerDao.insert(
            CustomerEntity(name = "Apex Mold Works", openingBalancePaise = 0L, currentBalancePaise = 0L)
        )

        ledgerRepository.recordTransaction(
            customerId = custId,
            type = LedgerTransactionType.DEBIT,
            amountPaise = 100000L,
            description = "Parting lock supply"
        )

        val audit = ledgerRepository.auditCustomerBalance(custId)
        assertTrue(audit.isSuccess)
        val auditResult = audit.getOrNull()!!
        assertTrue(auditResult.isConsistent)
        assertEquals(100000L, auditResult.cachedBalancePaise)
        assertEquals(100000L, auditResult.authoritativeBalancePaise)

        // Intentionally simulate a desynchronized cached balance
        fakeCustomerDao.updateBalance(custId, 99999L)
        val desyncAudit = ledgerRepository.auditCustomerBalance(custId).getOrNull()!!
        assertFalse(desyncAudit.isConsistent)
        assertEquals(99999L, desyncAudit.cachedBalancePaise)
        assertEquals(100000L, desyncAudit.authoritativeBalancePaise)

        // Reconcile fixes the cached balance
        val reconcileResult = ledgerRepository.reconcileCustomerBalance(custId)
        assertTrue(reconcileResult.isSuccess)
        assertEquals(100000L, reconcileResult.getOrNull()!!)
        assertEquals(100000L, fakeCustomerDao.getById(custId)?.currentBalancePaise)
    }

    @Test
    fun `multiple customers maintain completely independent balances and history`() = runBlocking {
        val cust1 = fakeCustomerDao.insert(CustomerEntity(name = "Customer One"))
        val cust2 = fakeCustomerDao.insert(CustomerEntity(name = "Customer Two"))

        ledgerRepository.recordTransaction(
            customerId = cust1,
            type = LedgerTransactionType.DEBIT,
            amountPaise = 300000L,
            description = "Order for Cust 1"
        )

        ledgerRepository.recordTransaction(
            customerId = cust2,
            type = LedgerTransactionType.DEBIT,
            amountPaise = 700000L,
            description = "Order for Cust 2"
        )

        assertEquals(300000L, fakeCustomerDao.getById(cust1)?.currentBalancePaise)
        assertEquals(700000L, fakeCustomerDao.getById(cust2)?.currentBalancePaise)

        val cust1Txs = ledgerRepository.getTransactionsByCustomerId(cust1).first()
        val cust2Txs = ledgerRepository.getTransactionsByCustomerId(cust2).first()

        assertEquals(1, cust1Txs.size)
        assertEquals("Customer One", cust1Txs[0].customerName)
        assertEquals(1, cust2Txs.size)
        assertEquals("Customer Two", cust2Txs[0].customerName)
    }

    @Test
    fun `getLedgerSummary computes total debit, total credit and net receivable`() = runBlocking {
        val cust1 = fakeCustomerDao.insert(CustomerEntity(name = "Customer A"))
        val cust2 = fakeCustomerDao.insert(CustomerEntity(name = "Customer B"))

        // Cust 1: Debit 10,000
        ledgerRepository.recordTransaction(
            customerId = cust1,
            type = LedgerTransactionType.DEBIT,
            amountPaise = 1000000L,
            description = "Debit 1"
        )

        // Cust 2: Debit 5,000
        ledgerRepository.recordTransaction(
            customerId = cust2,
            type = LedgerTransactionType.DEBIT,
            amountPaise = 500000L,
            description = "Debit 2"
        )

        // Cust 1: Credit 4,000
        ledgerRepository.recordTransaction(
            customerId = cust1,
            type = LedgerTransactionType.CREDIT,
            amountPaise = 400000L,
            description = "Credit 1"
        )

        val summary = ledgerRepository.getLedgerSummary().first()
        assertEquals(1500000L, summary.totalDebitPaise) // ₹15,000.00 Total goods sold
        assertEquals(400000L, summary.totalCreditPaise)  // ₹4,000.00 Total collected
        assertEquals(1100000L, summary.netReceivablePaise) // ₹11,000.00 Net due
        assertEquals(3L, summary.totalTransactionsCount)
    }
}
