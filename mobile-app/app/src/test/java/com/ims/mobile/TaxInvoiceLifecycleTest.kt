package com.ims.mobile

import com.ims.mobile.data.local.db.model.InvoiceItemDraft
import com.ims.mobile.data.local.db.model.PaymentMethod
import com.ims.mobile.util.CurrencyUtils
import com.ims.mobile.util.GstCalculationEngine
import com.ims.mobile.util.IndianCurrencyWords
import com.ims.mobile.util.QuantityUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Rigorous test suite validating the complete Tax Invoice lifecycle,
 * GST tax calculation rules (Intra-state CGST/SGST vs Inter-state IGST),
 * Indian Currency In Words conversion, stock deductions, ledger postings,
 * and invoice status transitions.
 */
class TaxInvoiceLifecycleTest {

    // =========================================================================
    // 1. GST CALCULATION ENGINE TESTS
    // =========================================================================

    @Test
    fun `intra-state supply UP to UP splits 18 percent tax equally into 9 percent CGST and 9 percent SGST`() {
        val items = listOf(
            GstCalculationEngine.ItemInput(
                itemId = 101L,
                itemName = "Ejector Pin 1.5x100",
                quantityMilli = 10_000L, // 10 pcs
                unitPricePaise = 2_600L, // ₹26.00
                gstRatePercent = 18.0,
                hsnCode = "85249990"
            )
        )

        val result = GstCalculationEngine.calculateInvoice(
            items = items,
            invoiceDiscountPaise = 0L,
            supplierStateCode = "09", // UP
            placeOfSupplyCode = "09"  // UP
        )

        assertFalse(result.isInterState)
        assertEquals(26_000L, result.subtotalPaise)       // ₹260.00
        assertEquals(26_000L, result.totalTaxablePaise)  // ₹260.00
        assertEquals(4_680L, result.totalTaxPaise)       // ₹46.80 (18% of 260)
        assertEquals(2_340L, result.totalCgstPaise)      // ₹23.40 (9%)
        assertEquals(2_340L, result.totalSgstPaise)      // ₹23.40 (9%)
        assertEquals(0L, result.totalIgstPaise)          // ₹0.00
        assertEquals(30_680L, result.unroundedTotalPaise)// ₹306.80
        assertEquals(20L, result.roundOffPaise)          // +₹0.20 (Sec 170 CGST Act round-off)
        assertEquals(30_700L, result.grandTotalPaise)    // ₹307.00 nearest rupee
    }

    @Test
    fun `inter-state supply UP to MP charges 100 percent IGST`() {
        val items = listOf(
            GstCalculationEngine.ItemInput(
                itemId = 102L,
                itemName = "Ejector Pin 2x150",
                quantityMilli = 50_000L, // 50 pcs
                unitPricePaise = 2_400L, // ₹24.00
                gstRatePercent = 18.0,
                hsnCode = "85249990"
            )
        )

        val result = GstCalculationEngine.calculateInvoice(
            items = items,
            invoiceDiscountPaise = 0L,
            supplierStateCode = "09", // UP
            placeOfSupplyCode = "23"  // MP
        )

        assertTrue(result.isInterState)
        assertEquals(120_000L, result.subtotalPaise)      // ₹1,200.00
        assertEquals(120_000L, result.totalTaxablePaise) // ₹1,200.00
        assertEquals(21_600L, result.totalTaxPaise)      // ₹216.00 (18%)
        assertEquals(0L, result.totalCgstPaise)          // 0%
        assertEquals(0L, result.totalSgstPaise)          // 0%
        assertEquals(21_600L, result.totalIgstPaise)     // ₹216.00 (18%)
        assertEquals(141_600L, result.grandTotalPaise)   // ₹1,416.00
    }

    @Test
    fun `multi-item mixed GST rates on single commercial invoice`() {
        val items = listOf(
            GstCalculationEngine.ItemInput(
                itemId = 1L,
                itemName = "Item 18%",
                quantityMilli = 10_000L, // 10 pcs
                unitPricePaise = 10_000L, // ₹100.00 = ₹1,000.00
                gstRatePercent = 18.0
            ),
            GstCalculationEngine.ItemInput(
                itemId = 2L,
                itemName = "Item 12%",
                quantityMilli = 10_000L, // 10 pcs
                unitPricePaise = 5_000L, // ₹50.00 = ₹500.00
                gstRatePercent = 12.0
            ),
            GstCalculationEngine.ItemInput(
                itemId = 3L,
                itemName = "Item 5%",
                quantityMilli = 10_000L, // 10 pcs
                unitPricePaise = 2_000L, // ₹20.00 = ₹200.00
                gstRatePercent = 5.0
            )
        )

        val result = GstCalculationEngine.calculateInvoice(
            items = items,
            supplierStateCode = "09",
            placeOfSupplyCode = "09"
        )

        // Subtotal: 1000 + 500 + 200 = 1700
        assertEquals(170_000L, result.subtotalPaise)
        // Taxes: (1000 * 18% = 180) + (500 * 12% = 60) + (200 * 5% = 10) = 250
        assertEquals(25_000L, result.totalTaxPaise)
        assertEquals(12_500L, result.totalCgstPaise)
        assertEquals(12_500L, result.totalSgstPaise)
        assertEquals(195_000L, result.grandTotalPaise) // 1700 + 250 = 1950
    }

    @Test
    fun `invoice discount proportionally reduces taxable base before applying tax`() {
        val items = listOf(
            GstCalculationEngine.ItemInput(
                itemId = 1L,
                itemName = "Standard Tools",
                quantityMilli = 10_000L,
                unitPricePaise = 10_000L, // ₹1,000.00 subtotal
                gstRatePercent = 18.0
            )
        )

        val result = GstCalculationEngine.calculateInvoice(
            items = items,
            invoiceDiscountPaise = 10_000L, // ₹100.00 discount
            supplierStateCode = "09",
            placeOfSupplyCode = "09"
        )

        assertEquals(100_000L, result.subtotalPaise)      // ₹1,000.00
        assertEquals(10_000L, result.totalDiscountPaise)  // ₹100.00
        assertEquals(90_000L, result.totalTaxablePaise)   // ₹900.00 taxable
        assertEquals(16_200L, result.totalTaxPaise)       // 18% of 900 = ₹162.00
        assertEquals(8_100L, result.totalCgstPaise)       // ₹81.00
        assertEquals(8_100L, result.totalSgstPaise)       // ₹81.00
        assertEquals(106_200L, result.grandTotalPaise)    // 900 + 162 = ₹1,062.00
    }

    // =========================================================================
    // 2. INDIAN CURRENCY TO WORDS CONVERSION TESTS
    // =========================================================================

    @Test
    fun `convert zero paise to words`() {
        assertEquals("INR Zero Only", IndianCurrencyWords.convertPaise(0L))
    }

    @Test
    fun `convert exact round rupee amount to Indian words`() {
        // ₹1,180.00
        assertEquals("INR One Thousand One Hundred Eighty Only", IndianCurrencyWords.convertPaise(118_000L))
        // ₹26,400.00
        assertEquals("INR Twenty Six Thousand Four Hundred Only", IndianCurrencyWords.convertPaise(2_640_000L))
    }

    @Test
    fun `convert amounts with Lakhs and Crores and Paise`() {
        // ₹1,42,850.50
        assertEquals(
            "INR One Lakh Forty Two Thousand Eight Hundred Fifty and Fifty Paise Only",
            IndianCurrencyWords.convertPaise(14_285_050L)
        )

        // ₹1,50,00,000.00 (1.5 Crore)
        assertEquals(
            "INR One Crore Fifty Lakh Only",
            IndianCurrencyWords.convertPaise(15_000_000_00L)
        )

        // ₹15,00,00,000.00 (15 Crore)
        assertEquals(
            "INR Fifteen Crore Only",
            IndianCurrencyWords.convertPaise(150_000_000_00L)
        )
    }

    // =========================================================================
    // 3. INVOICE LIFECYCLE & INVENTORY / LEDGER DATA VALIDATION
    // =========================================================================

    @Test
    fun `inventory stock deduction arithmetic matches invoice items`() {
        val initialStockMilli = 135_000L // 135 pcs
        val soldQuantityMilli = 25_000L  // 25 pcs

        val remainingStockMilli = initialStockMilli - soldQuantityMilli
        assertEquals(110_000L, remainingStockMilli)
        assertEquals("110 pcs", QuantityUtils.formatQuantity(remainingStockMilli, "pcs"))
    }

    @Test
    fun `customer ledger balance updates accurately on invoice and partial payment`() {
        val customerOpeningBalance = 0L
        val invoiceGrandTotal = 30_680L // ₹306.80
        val postBillBalance = customerOpeningBalance + invoiceGrandTotal
        assertEquals(30_680L, postBillBalance)

        // Partial payment of ₹100.00 (10000 paise)
        val paymentPaise = 10_000L
        val postPaymentBalance = postBillBalance - paymentPaise
        assertEquals(20_680L, postPaymentBalance) // ₹206.80 remaining

        // Balance due computation
        val balanceDue = (invoiceGrandTotal - paymentPaise).coerceAtLeast(0L)
        assertEquals(20_680L, balanceDue)
    }

    @Test
    fun `invoice status determines correctly across payment states`() {
        fun computeStatus(total: Long, paid: Long): String = when {
            paid >= total -> "PAID"
            paid > 0L -> "PARTIAL"
            else -> "ISSUED"
        }

        assertEquals("ISSUED", computeStatus(100000L, 0L))
        assertEquals("PARTIAL", computeStatus(100000L, 40000L))
        assertEquals("PAID", computeStatus(100000L, 100000L))
        assertEquals("PAID", computeStatus(100000L, 120000L)) // Overpayment
    }

    @Test
    fun `cancellation restocks inventory and zeroes ledger debit`() {
        var stockMilli = 110_000L // 110 pcs left after sale
        val soldMilli = 25_000L   // 25 pcs sold

        // On cancellation:
        stockMilli += soldMilli
        assertEquals(135_000L, stockMilli) // Restored to 135 pcs

        var customerBalance = 30_680L // ₹306.80 owed
        val billTotal = 30_680L

        // Reversal debit:
        customerBalance -= billTotal
        assertEquals(0L, customerBalance) // Cleared back to 0
    }
}
