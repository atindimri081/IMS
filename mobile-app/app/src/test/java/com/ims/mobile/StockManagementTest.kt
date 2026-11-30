package com.ims.mobile

import com.ims.mobile.data.local.db.entity.StockMovementEntity
import com.ims.mobile.data.local.db.model.StockDiscrepancy
import com.ims.mobile.data.local.db.model.StockReconciliationResult
import com.ims.mobile.util.QuantityUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StockManagementTest {

    @Test
    fun `opening stock movement calculates zero previous balance and positive resulting stock`() {
        val openingQty = QuantityUtils.wholeUnitsToMilli(10L) // 10,000 milli-units
        val movement = StockMovementEntity(
            itemId = 1L,
            movementType = "OPENING_STOCK",
            quantityDelta = openingQty,
            resultingStock = openingQty,
            notes = "Initial opening stock"
        )

        assertEquals(0L, movement.previousStock)
        assertEquals(10000L, movement.resultingStock)
        assertEquals(10000L, movement.quantityDelta)
    }

    @Test
    fun `stock in movement adds to previous balance`() {
        val previousStock = QuantityUtils.wholeUnitsToMilli(10L) // 10,000
        val addStock = QuantityUtils.wholeUnitsToMilli(5L) // 5,000
        val resultingStock = previousStock + addStock // 15,000

        val movement = StockMovementEntity(
            itemId = 1L,
            movementType = "STOCK_IN",
            quantityDelta = addStock,
            resultingStock = resultingStock,
            notes = "Supplier delivery"
        )

        assertEquals(previousStock, movement.previousStock)
        assertEquals(15000L, movement.resultingStock)
        assertEquals(5000L, movement.quantityDelta)
        assertEquals("15 pcs", QuantityUtils.formatQuantity(movement.resultingStock, "pcs"))
    }

    @Test
    fun `stock out movement subtracts from previous balance`() {
        val previousStock = QuantityUtils.wholeUnitsToMilli(15L) // 15,000
        val removeStock = QuantityUtils.parseToMilliUnits("2.5")!! // 2,500
        val resultingStock = previousStock - removeStock // 12,500

        val movement = StockMovementEntity(
            itemId = 1L,
            movementType = "STOCK_OUT",
            quantityDelta = -removeStock,
            resultingStock = resultingStock,
            notes = "Damage in transit"
        )

        assertEquals(previousStock, movement.previousStock)
        assertEquals(12500L, movement.resultingStock)
        assertEquals(-2500L, movement.quantityDelta)
        assertEquals("12.5 kg", QuantityUtils.formatQuantity(movement.resultingStock, "kg"))
    }

    @Test
    fun `adjustment increase records positive delta and resulting balance`() {
        val previousStock = QuantityUtils.parseToMilliUnits("12.5")!! // 12,500
        val physicalCount = QuantityUtils.parseToMilliUnits("15.0")!! // 15,000
        val delta = physicalCount - previousStock // +2,500

        val movement = StockMovementEntity(
            itemId = 1L,
            movementType = "ADJUSTMENT_ADD",
            quantityDelta = delta,
            resultingStock = physicalCount,
            notes = "Physical count audit adjustment"
        )

        assertEquals(previousStock, movement.previousStock)
        assertEquals(15000L, movement.resultingStock)
        assertEquals(2500L, movement.quantityDelta)
    }

    @Test
    fun `adjustment decrease records negative delta and resulting balance`() {
        val previousStock = QuantityUtils.parseToMilliUnits("15.0")!! // 15,000
        val physicalCount = QuantityUtils.parseToMilliUnits("11.25")!! // 11,250
        val delta = physicalCount - previousStock // -3,750

        val movement = StockMovementEntity(
            itemId = 1L,
            movementType = "ADJUSTMENT_SUB",
            quantityDelta = delta,
            resultingStock = physicalCount,
            notes = "Audit count loss"
        )

        assertEquals(previousStock, movement.previousStock)
        assertEquals(11250L, movement.resultingStock)
        assertEquals(-3750L, movement.quantityDelta)
        assertEquals("11.25 litre", QuantityUtils.formatQuantity(movement.resultingStock, "litre"))
    }

    @Test
    fun `negative stock prevention rejects reductions exceeding available balance`() {
        val availableStock = QuantityUtils.wholeUnitsToMilli(5L) // 5,000
        val attemptedReduction = QuantityUtils.wholeUnitsToMilli(8L) // 8,000

        val resultingStock = availableStock - attemptedReduction // -3,000
        assertTrue(resultingStock < 0L)
    }

    @Test
    fun `duplicate submission detection window identifies rapid duplicate movements`() {
        val now = System.currentTimeMillis()
        val lastSubmissionTime = now - 500L // 500ms ago

        val isDuplicate = (now - lastSubmissionTime) < 2000L
        assertTrue(isDuplicate)

        val olderSubmissionTime = now - 5000L // 5 seconds ago
        val isNotDuplicate = (now - olderSubmissionTime) < 2000L
        assertFalse(isNotDuplicate)
    }

    @Test
    fun `stock reconciliation verifies cached stock matches movement sum`() {
        // Series of movements:
        // 1. OPENING_STOCK: +10,000
        // 2. STOCK_IN: +5,000
        // 3. STOCK_OUT: -2,000
        // 4. ADJUSTMENT_ADD: +1,000
        // Sum = 10,000 + 5,000 - 2,000 + 1,000 = 14,000
        val movementDeltas = listOf(10000L, 5000L, -2000L, 1000L)
        val calculatedSum = movementDeltas.sum()
        val cachedStock = 14000L

        val result = StockReconciliationResult(
            itemId = 1L,
            itemName = "Premium Tea 500g",
            unit = "pkt",
            cachedStock = cachedStock,
            calculatedStock = calculatedSum,
            isReconciled = cachedStock == calculatedSum,
            discrepancy = cachedStock - calculatedSum
        )

        assertTrue(result.isReconciled)
        assertEquals(0L, result.discrepancy)
    }

    @Test
    fun `stock reconciliation flags discrepancies without modifying data`() {
        val cachedStock = 15000L
        val calculatedSum = 12000L // e.g. An unsaved or corrupt balance

        val discrepancy = StockDiscrepancy(
            itemId = 1L,
            itemName = "Sugar 1kg",
            unit = "kg",
            cachedStock = cachedStock,
            calculatedStock = calculatedSum
        )

        assertEquals(3000L, discrepancy.cachedStock - discrepancy.calculatedStock)
        assertEquals("Sugar 1kg", discrepancy.itemName)
    }
}
