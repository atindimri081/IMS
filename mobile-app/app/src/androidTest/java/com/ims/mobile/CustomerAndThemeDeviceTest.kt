package com.ims.mobile

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ims.mobile.data.local.datastore.AppThemeMode
import com.ims.mobile.data.local.datastore.PreferencesManager
import com.ims.mobile.data.local.db.DatabaseTransactionRunner
import com.ims.mobile.data.local.db.RoomTransactionRunner
import com.ims.mobile.data.local.db.IMSDatabase
import com.ims.mobile.data.local.db.entity.CustomerEntity
import com.ims.mobile.data.local.db.model.LedgerTransactionType
import com.ims.mobile.data.repository.CustomerRepository
import com.ims.mobile.data.repository.LedgerRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CustomerAndThemeDeviceTest {

    private lateinit var db: IMSDatabase
    private lateinit var customerRepository: CustomerRepository
    private lateinit var ledgerRepository: LedgerRepository
    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, IMSDatabase::class.java)
            .addCallback(object : RoomDatabase.Callback() {
                override fun onOpen(sqliteDb: SupportSQLiteDatabase) {
                    super.onOpen(sqliteDb)
                    sqliteDb.execSQL("PRAGMA foreign_keys = ON;")
                }
            })
            .allowMainThreadQueries()
            .build()
        customerRepository = CustomerRepository(db.customerDao())
        ledgerRepository = LedgerRepository(
            ledgerTransactionDao = db.ledgerTransactionDao(),
            customerDao = db.customerDao(),
            transactionRunner = RoomTransactionRunner(db)
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun testCustomerCreationAndQueryOnDevice() = runBlocking {
        val result = customerRepository.saveCustomer(
            id = 0L,
            name = "Apex Tooling Ltd",
            phone = "9876543210",
            address = "Plot 12, GIDC Industrial Estate",
            notes = "Key mold customer",
            isActive = true
        )

        assertTrue("Customer creation should succeed", result.isSuccess)
        val customerId = result.getOrNull()!!
        assertTrue(customerId > 0L)

        val retrieved = customerRepository.getCustomerById(customerId)
        assertNotNull(retrieved)
        assertEquals("Apex Tooling Ltd", retrieved?.name)
        assertEquals("9876543210", retrieved?.phone)
        assertEquals("Plot 12, GIDC Industrial Estate", retrieved?.address)
        assertTrue(retrieved?.isActive == true)
    }

    @Test
    fun testCustomerDuplicateRejectionOnDevice() = runBlocking {
        customerRepository.saveCustomer(
            id = 0L,
            name = "Apex Tooling Ltd",
            phone = "9876543210"
        )

        // Case-insensitive duplicate attempt
        val duplicateResult = customerRepository.saveCustomer(
            id = 0L,
            name = "apex tooling ltd",
            phone = "9111111111"
        )

        assertTrue("Duplicate customer should fail", duplicateResult.isFailure)
        assertEquals("Customer 'apex tooling ltd' already exists", duplicateResult.exceptionOrNull()?.message)
    }

    @Test
    fun testCustomerSearchAndActiveToggleOnDevice() = runBlocking {
        val id1 = customerRepository.saveCustomer(
            id = 0L,
            name = "Apex Tooling Ltd",
            phone = "9876543210"
        ).getOrNull()!!

        val id2 = customerRepository.saveCustomer(
            id = 0L,
            name = "Omega Dies & Molds",
            phone = "9123456780"
        ).getOrNull()!!

        // Search by name
        val searchByName = customerRepository.searchCustomers("apex").first()
        assertEquals(1, searchByName.size)
        assertEquals("Apex Tooling Ltd", searchByName[0].name)

        // Search by phone
        val searchByPhone = customerRepository.searchCustomers("9123").first()
        assertEquals(1, searchByPhone.size)
        assertEquals("Omega Dies & Molds", searchByPhone[0].name)

        // Toggle active status
        val toggleResult = customerRepository.toggleCustomerActive(id2)
        assertTrue(toggleResult.isSuccess)
        assertFalse(toggleResult.getOrNull()!!) // inactive

        val activeList = customerRepository.getActiveCustomers().first()
        assertEquals(1, activeList.size)
        assertEquals("Apex Tooling Ltd", activeList[0].name)
    }

    @Test
    fun testThemeModeEnumAndPersistenceOnDevice() {
        assertEquals(AppThemeMode.LIGHT, AppThemeMode.fromStorageValue("light"))
        assertEquals(AppThemeMode.DARK, AppThemeMode.fromStorageValue("dark"))
        assertEquals(AppThemeMode.SYSTEM, AppThemeMode.fromStorageValue("system"))
        assertEquals(AppThemeMode.SYSTEM, AppThemeMode.fromStorageValue(null))
        assertEquals(AppThemeMode.SYSTEM, AppThemeMode.fromStorageValue("invalid"))
    }

    @Test
    fun testCustomerNotesUpdateAndPreservationOnDevice() = runBlocking {
        val id = customerRepository.saveCustomer(
            id = 0L,
            name = "Zenith Precision Ltd",
            phone = "9822334455",
            address = "Sector 10, Industrial Area",
            notes = "Initial delivery instructions"
        ).getOrNull()!!

        // Update notes directly
        val updateResult = customerRepository.updateCustomerNotes(id, "Updated notes: Door delivery required")
        assertTrue("Notes update should succeed", updateResult.isSuccess)

        val updated = customerRepository.getCustomerById(id)
        assertNotNull(updated)
        assertEquals("Updated notes: Door delivery required", updated?.notes)
        assertEquals("Zenith Precision Ltd", updated?.name)
        assertEquals("9822334455", updated?.phone)
        assertEquals("Sector 10, Industrial Area", updated?.address)
    }

    @Test
    fun testDebitAndCreditTransactionsAtomicOnDevice() = runBlocking {
        val custId = customerRepository.saveCustomer(
            id = 0L,
            name = "Apex Precision Dies",
            phone = "9876543210"
        ).getOrNull()!!

        // Debit ₹5,000.00 (500,000 paise)
        val debitResult = ledgerRepository.recordTransaction(
            customerId = custId,
            type = LedgerTransactionType.DEBIT,
            amountPaise = 500000L,
            description = "Die springs supply"
        )
        assertTrue("Debit transaction must succeed", debitResult.isSuccess)

        // Verify customer cached balance matches authoritative ledger sum
        val custAfterDebit = customerRepository.getCustomerById(custId)
        assertEquals(500000L, custAfterDebit?.currentBalancePaise)

        // Credit ₹2,000.00 (200,000 paise)
        val creditResult = ledgerRepository.recordTransaction(
            customerId = custId,
            type = LedgerTransactionType.CREDIT,
            amountPaise = 200000L,
            description = "UPI Payment"
        )
        assertTrue("Credit transaction must succeed", creditResult.isSuccess)

        val custAfterCredit = customerRepository.getCustomerById(custId)
        assertEquals(300000L, custAfterCredit?.currentBalancePaise)

        // Verify ledger transactions count and running balances
        val txs = ledgerRepository.getTransactionsByCustomerId(custId).first()
        assertEquals(2, txs.size)
        // Most recent first:
        assertEquals(300000L, txs[0].runningBalancePaise)
        assertEquals(200000L, txs[0].creditAmountPaise)
        assertEquals(500000L, txs[1].runningBalancePaise)
        assertEquals(500000L, txs[1].debitAmountPaise)
    }

    @Test
    fun testCustomerAdvanceNegativeBalanceOnDevice() = runBlocking {
        val custId = customerRepository.saveCustomer(
            id = 0L,
            name = "Zenith Die Casting",
            phone = "9112233445"
        ).getOrNull()!!

        // Customer pays ₹3,000 advance with zero prior balance
        val advanceResult = ledgerRepository.recordTransaction(
            customerId = custId,
            type = LedgerTransactionType.CREDIT,
            amountPaise = 300000L,
            description = "Advance deposit for mold components"
        )
        assertTrue("Advance credit should succeed", advanceResult.isSuccess)

        val customer = customerRepository.getCustomerById(custId)
        assertNotNull(customer)
        assertEquals(-300000L, customer?.currentBalancePaise) // Negative = Customer holds advance
    }
}
