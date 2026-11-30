package com.ims.mobile

import com.ims.mobile.data.local.db.entity.CategoryEntity
import com.ims.mobile.data.local.db.entity.CustomerEntity
import com.ims.mobile.data.local.db.entity.ItemEntity
import com.ims.mobile.data.local.db.entity.LedgerTransactionEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DatabaseEntityModelTest {

    @Test
    fun `category entity has sensible defaults`() {
        val category = CategoryEntity(name = "General")
        assertEquals("General", category.name)
        assertTrue(category.isActive)
        assertEquals(0, category.displayOrder)
    }

    @Test
    fun `customer entity balances default to zero paise`() {
        val customer = CustomerEntity(name = "Test Customer")
        assertEquals(0L, customer.openingBalancePaise)
        assertEquals(0L, customer.currentBalancePaise)
        assertEquals(0L, customer.creditLimitPaise)
        assertTrue(customer.isActive)
    }

    @Test
    fun `item entity stores monetary values strictly as paise`() {
        val item = ItemEntity(
            categoryId = 1L,
            name = "Test Item",
            description = "High quality wheat flour",
            costPricePaise = 15000L, // ₹150.00
            sellingPricePaise = 20000L // ₹200.00
        )
        assertEquals(15000L, item.costPricePaise)
        assertEquals(20000L, item.sellingPricePaise)
        assertEquals("High quality wheat flour", item.description)
        assertEquals("pcs", item.unit)
    }

    @Test
    fun `ledger transaction distinguishes debit and credit in paise`() {
        val debitTx = LedgerTransactionEntity(
            customerId = 1L,
            transactionDate = System.currentTimeMillis(),
            transactionType = "INVOICE_DEBIT",
            debitAmountPaise = 25000L, // ₹250.00
            creditAmountPaise = 0L,
            runningBalancePaise = 25000L,
            description = "Test Invoice"
        )
        assertEquals(25000L, debitTx.debitAmountPaise)
        assertEquals(0L, debitTx.creditAmountPaise)
        assertEquals(25000L, debitTx.runningBalancePaise)
    }
}
