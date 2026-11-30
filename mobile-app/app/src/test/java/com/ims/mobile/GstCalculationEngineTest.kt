package com.ims.mobile

import com.ims.mobile.util.GstCalculationEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GstCalculationEngineTest {

    @Test
    fun `intra-state supply UP to UP splits GST equally into CGST 50 percent and SGST 50 percent`() {
        // Supplier: 09 (UP), POS: 09 (UP)
        // 10 items @ ₹100.00 (10000 paise) = ₹1000.00 (100000 paise) @ 18% GST
        val items = listOf(
            GstCalculationEngine.ItemInput(
                itemId = 1L,
                itemName = "Ejector Pin 2x100",
                hsnCode = "8480",
                quantityMilli = 10_000L, // 10 units
                unitPricePaise = 10_000L, // ₹100.00
                gstRatePercent = 18.0
            )
        )

        val result = GstCalculationEngine.calculateInvoice(
            items = items,
            invoiceDiscountPaise = 0L,
            supplierStateCode = "09",
            placeOfSupplyCode = "09"
        )

        assertFalse(result.isInterState)
        assertEquals(100_000L, result.totalTaxablePaise) // ₹1000.00
        assertEquals(18_000L, result.totalTaxPaise)      // ₹180.00 (18%)
        assertEquals(9_000L, result.totalCgstPaise)      // ₹90.00 (9%)
        assertEquals(9_000L, result.totalSgstPaise)      // ₹90.00 (9%)
        assertEquals(0L, result.totalIgstPaise)          // ₹0.00
        assertEquals(118_000L, result.grandTotalPaise)   // ₹1180.00
        assertEquals(0L, result.roundOffPaise)
    }

    @Test
    fun `inter-state supply UP to Delhi charges 100 percent IGST`() {
        // Supplier: 09 (UP), POS: 07 (Delhi)
        val items = listOf(
            GstCalculationEngine.ItemInput(
                itemId = 1L,
                itemName = "Ejector Pin 2x100",
                hsnCode = "8480",
                quantityMilli = 5_000L, // 5 units
                unitPricePaise = 20_000L, // ₹200.00
                gstRatePercent = 18.0
            )
        )

        val result = GstCalculationEngine.calculateInvoice(
            items = items,
            invoiceDiscountPaise = 0L,
            supplierStateCode = "09",
            placeOfSupplyCode = "07"
        )

        assertTrue(result.isInterState)
        assertEquals(100_000L, result.totalTaxablePaise)
        assertEquals(18_000L, result.totalTaxPaise)
        assertEquals(0L, result.totalCgstPaise)
        assertEquals(0L, result.totalSgstPaise)
        assertEquals(18_000L, result.totalIgstPaise) // Full 18% to IGST
        assertEquals(118_000L, result.grandTotalPaise)
    }

    @Test
    fun `intra-state odd tax split does not lose any paise`() {
        // 1 item @ ₹3.33 (333 paise) with 5% GST -> Tax = round(333 * 0.05) = round(16.65) = 17 paise
        // 17 / 2 = 8. CGST = 8 paise, SGST = 9 paise. Sum = 17 paise.
        val items = listOf(
            GstCalculationEngine.ItemInput(
                itemId = 2L,
                itemName = "Small Pin",
                quantityMilli = 1_000L,
                unitPricePaise = 333L,
                gstRatePercent = 5.0
            )
        )

        val result = GstCalculationEngine.calculateInvoice(
            items = items,
            supplierStateCode = "09",
            placeOfSupplyCode = "09"
        )

        val line = result.lines.first()
        assertEquals(17L, line.totalTaxPaise)
        assertEquals(8L, line.cgstPaise)
        assertEquals(9L, line.sgstPaise)
        assertEquals(line.totalTaxPaise, line.cgstPaise + line.sgstPaise)
    }

    @Test
    fun `line discounts and invoice-level discounts are apportioned exactly to the paise without drift`() {
        // Line 1: 10 pcs @ ₹100 = ₹1000 gross. Item discount ₹100 -> direct taxable ₹900 (90000 paise).
        // Line 2: 10 pcs @ ₹100 = ₹1000 gross. Item discount ₹0 -> direct taxable ₹1000 (100000 paise).
        // Total direct taxable = ₹1900 (190000 paise).
        // Overall invoice discount = ₹190 (19000 paise) = exactly 10% of total direct taxable.
        val items = listOf(
            GstCalculationEngine.ItemInput(
                itemId = 10L,
                itemName = "Item A",
                quantityMilli = 10_000L,
                unitPricePaise = 10_000L,
                itemDiscountPaise = 10_000L,
                gstRatePercent = 18.0
            ),
            GstCalculationEngine.ItemInput(
                itemId = 20L,
                itemName = "Item B",
                quantityMilli = 10_000L,
                unitPricePaise = 10_000L,
                itemDiscountPaise = 0L,
                gstRatePercent = 18.0
            )
        )

        val result = GstCalculationEngine.calculateInvoice(
            items = items,
            invoiceDiscountPaise = 19_000L,
            supplierStateCode = "09",
            placeOfSupplyCode = "09"
        )

        val line1 = result.lines[0]
        val line2 = result.lines[1]

        // Apportioned invoice discount:
        // Line 1: (19000 * 90000) / 190000 = 9000 paise (₹90)
        // Line 2: 19000 - 9000 = 10000 paise (₹100)
        assertEquals(9_000L, line1.allocatedInvoiceDiscountPaise)
        assertEquals(10_000L, line2.allocatedInvoiceDiscountPaise)
        assertEquals(19_000L, line1.allocatedInvoiceDiscountPaise + line2.allocatedInvoiceDiscountPaise)

        // Line 1 taxable = 100000 - 10000 - 9000 = 81000 paise (₹810)
        assertEquals(81_000L, line1.taxableAmountPaise)
        // Line 2 taxable = 100000 - 0 - 10000 = 90000 paise (₹900)
        assertEquals(90_000L, line2.taxableAmountPaise)

        assertEquals(171_000L, result.totalTaxablePaise)
    }

    @Test
    fun `nearest-rupee rounding adjustment handles round up and round down accurately`() {
        // 1. Round down: Unrounded ₹100.40 -> -40 paise adjustment -> ₹100.00
        val itemsDown = listOf(
            GstCalculationEngine.ItemInput(
                itemId = 1L,
                itemName = "Item",
                quantityMilli = 1_000L,
                unitPricePaise = 10_040L, // Taxable 10040 paise
                gstRatePercent = 0.0 // 0% tax
            )
        )
        val resDown = GstCalculationEngine.calculateInvoice(itemsDown)
        assertEquals(10_040L, resDown.unroundedTotalPaise)
        assertEquals(-40L, resDown.roundOffPaise)
        assertEquals(10_000L, resDown.grandTotalPaise)

        // 2. Round up: Unrounded ₹100.60 -> +40 paise adjustment -> ₹101.00
        val itemsUp = listOf(
            GstCalculationEngine.ItemInput(
                itemId = 1L,
                itemName = "Item",
                quantityMilli = 1_000L,
                unitPricePaise = 10_060L,
                gstRatePercent = 0.0
            )
        )
        val resUp = GstCalculationEngine.calculateInvoice(itemsUp)
        assertEquals(10_060L, resUp.unroundedTotalPaise)
        assertEquals(40L, resUp.roundOffPaise)
        assertEquals(10_100L, resUp.grandTotalPaise)

        // 3. Exact 50 paise rounds up: Unrounded ₹100.50 -> +50 paise adjustment -> ₹101.00
        val itemsFifty = listOf(
            GstCalculationEngine.ItemInput(
                itemId = 1L,
                itemName = "Item",
                quantityMilli = 1_000L,
                unitPricePaise = 10_050L,
                gstRatePercent = 0.0
            )
        )
        val resFifty = GstCalculationEngine.calculateInvoice(itemsFifty)
        assertEquals(10_050L, resFifty.unroundedTotalPaise)
        assertEquals(50L, resFifty.roundOffPaise)
        assertEquals(10_100L, resFifty.grandTotalPaise)
    }

    @Test
    fun `HSN summary aggregates multiple lines sharing same HSN and tax rate`() {
        val items = listOf(
            GstCalculationEngine.ItemInput(
                itemId = 1L,
                itemName = "Pin 2x100",
                hsnCode = "8480",
                quantityMilli = 1_000L,
                unitPricePaise = 5_000L,
                gstRatePercent = 18.0
            ),
            GstCalculationEngine.ItemInput(
                itemId = 2L,
                itemName = "Pin 2x150",
                hsnCode = "8480",
                quantityMilli = 2_000L,
                unitPricePaise = 6_000L,
                gstRatePercent = 18.0
            ),
            GstCalculationEngine.ItemInput(
                itemId = 3L,
                itemName = "Spring 10mm",
                hsnCode = "7320",
                quantityMilli = 1_000L,
                unitPricePaise = 2_000L,
                gstRatePercent = 12.0
            )
        )

        val result = GstCalculationEngine.calculateInvoice(items)
        assertEquals(2, result.hsnSummaries.size)

        val hsn8480 = result.hsnSummaries.first { it.hsnCode == "8480" }
        assertEquals(18.0, hsn8480.gstRatePercent, 0.001)
        assertEquals(17_000L, hsn8480.taxableAmountPaise) // 5000 + 12000

        val hsn7320 = result.hsnSummaries.first { it.hsnCode == "7320" }
        assertEquals(12.0, hsn7320.gstRatePercent, 0.001)
        assertEquals(2_000L, hsn7320.taxableAmountPaise)
    }

    @Test
    fun `flags unconfigured GST when item has null tax rate`() {
        val items = listOf(
            GstCalculationEngine.ItemInput(
                itemId = 1L,
                itemName = "Unconfigured Pin",
                quantityMilli = 1_000L,
                unitPricePaise = 5_000L,
                gstRatePercent = null
            )
        )

        val result = GstCalculationEngine.calculateInvoice(items)
        assertTrue(result.hasUnconfiguredGst)
        assertTrue(result.unconfiguredItemNames.contains("Unconfigured Pin"))
    }
}
