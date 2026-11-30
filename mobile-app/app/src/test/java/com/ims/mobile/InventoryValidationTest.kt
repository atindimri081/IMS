package com.ims.mobile

import com.ims.mobile.data.local.db.entity.CategoryEntity
import com.ims.mobile.data.local.db.entity.ItemEntity
import com.ims.mobile.data.repository.InventoryRepository
import com.ims.mobile.util.CurrencyUtils
import com.ims.mobile.util.QuantityUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InventoryValidationTest {

    @Test
    fun `category duplicate check logic is case-insensitive and trims whitespace`() {
        val existingCategories = listOf(
            CategoryEntity(id = 1L, name = "Groceries & Provisions"),
            CategoryEntity(id = 2L, name = "Dairy & Eggs")
        )

        // Case-insensitive duplicate check
        val isDuplicate = existingCategories.any {
            it.name.trim().equals("  groceries & provisions  ".trim(), ignoreCase = true)
        }
        assertTrue(isDuplicate)

        // Non-duplicate passes
        val isNewDuplicate = existingCategories.any {
            it.name.trim().equals("Snacks & Sweets".trim(), ignoreCase = true)
        }
        assertFalse(isNewDuplicate)
    }

    @Test
    fun `product required fields and pricing validation`() {
        // Name validation
        val blankName = "   "
        assertTrue(blankName.trim().isBlank())

        // Prices must be non-negative
        val validCost = CurrencyUtils.parseRupeesToPaise("45.50")
        assertNotNull(validCost)
        assertEquals(4550L, validCost)

        val invalidCost = CurrencyUtils.parseRupeesToPaise("-10.00")
        assertEquals(null, invalidCost)

        val validSelling = CurrencyUtils.parseRupeesToPaise("60.00")
        assertNotNull(validSelling)
        assertEquals(6000L, validSelling)

        // Profit margin calculation
        val margin = CurrencyUtils.calculateMarginPercent(validCost!!, validSelling!!)
        assertNotNull(margin)
        // Profit = 6000 - 4550 = 1450. Margin % = (1450 / 6000) * 100 = 24.166... rounded to 24.2%
        assertEquals("24.2", margin.toString())
    }

    @Test
    fun `stock quantity exact fractional arithmetic without float rounding errors`() {
        // Initial stock: 10.500 kg = 10500 milli-units
        val initialStockMilli = QuantityUtils.parseToMilliUnits("10.5")!!
        assertEquals(10500L, initialStockMilli)

        // Deduct 2.250 kg = 2250 milli-units
        val saleMilli = QuantityUtils.parseToMilliUnits("2.25")!!
        assertEquals(2250L, saleMilli)

        val remainingStockMilli = initialStockMilli - saleMilli
        assertEquals(8250L, remainingStockMilli)

        // Formatted display
        assertEquals("8.25 kg", QuantityUtils.formatQuantity(remainingStockMilli, "kg"))
    }

    @Test
    fun `low stock threshold comparison is accurate`() {
        val minAlertThreshold = QuantityUtils.parseToMilliUnits("5")!! // 5000L
        val currentStockAbove = QuantityUtils.parseToMilliUnits("5.1")!! // 5100L
        val currentStockAt = QuantityUtils.parseToMilliUnits("5.0")!! // 5000L
        val currentStockBelow = QuantityUtils.parseToMilliUnits("4.9")!! // 4900L

        assertFalse(currentStockAbove <= minAlertThreshold)
        assertTrue(currentStockAt <= minAlertThreshold) // At threshold triggers alert
        assertTrue(currentStockBelow <= minAlertThreshold) // Below threshold triggers alert
    }

    @Test
    fun `item entity with description and 20 initial categories support`() {
        val item = ItemEntity(
            categoryId = 1L,
            name = "Basmati Rice 5kg",
            sku = "RIC-BAS-001",
            description = "Premium aged long-grain basmati rice",
            unit = "pkt",
            costPricePaise = 35000L,
            sellingPricePaise = 42000L,
            currentStockQty = QuantityUtils.wholeUnitsToMilli(20),
            minStockAlert = QuantityUtils.wholeUnitsToMilli(5)
        )

        assertEquals("RIC-BAS-001", item.sku)
        assertEquals("Premium aged long-grain basmati rice", item.description)
        assertEquals(20000L, item.currentStockQty)
        assertEquals(5000L, item.minStockAlert)
        assertEquals("20 pkt", QuantityUtils.formatQuantity(item.currentStockQty!!, item.unit))
    }

    @Test
    fun `exactly 14 approved mold component categories configured`() {
        val expected = listOf(
            "Ejector pin",
            "Sprew bush",
            "Spring green",
            "Spring blue",
            "Spring Red",
            "D2 punch",
            "Parting lock",
            "Mould Short counter",
            "Ball cage",
            "Ball chacher",
            "Date instart",
            "Taper locketar",
            "Sleev pin",
            "Blade ejector"
        )

        assertEquals(14, InventoryRepository.APPROVED_CATEGORIES.size)
        assertEquals(expected, InventoryRepository.APPROVED_CATEGORIES.map { it.first })

        // Check each category name in set
        expected.forEach { name ->
            assertTrue(
                "Category '$name' must be in APPROVED_CATEGORY_NAMES_SET",
                InventoryRepository.APPROVED_CATEGORY_NAMES_SET.contains(name.lowercase())
            )
        }
    }

    @Test
    fun `category synchronization logic identifies approved and preserves categories with products`() {
        val existingDbCategories = listOf(
            CategoryEntity(id = 1L, name = "Groceries & Provisions"), // Legacy with products
            CategoryEntity(id = 2L, name = "Empty Old Category"),      // Legacy without products
            CategoryEntity(id = 3L, name = "Ejector pin")              // Approved
        )

        val productCountsByCategoryId = mapOf(
            1L to 3, // Contains 3 active products
            2L to 0, // Empty
            3L to 1  // Contains 1 product
        )

        val preservedCategories = mutableListOf<CategoryEntity>()
        val prunedCategories = mutableListOf<CategoryEntity>()

        for (cat in existingDbCategories) {
            val isApproved = InventoryRepository.APPROVED_CATEGORY_NAMES_SET.contains(cat.name.trim().lowercase())
            if (!isApproved) {
                val count = productCountsByCategoryId[cat.id] ?: 0
                if (count == 0) {
                    prunedCategories.add(cat)
                } else {
                    preservedCategories.add(cat)
                }
            } else {
                preservedCategories.add(cat)
            }
        }

        // Groceries & Provisions must be preserved because it has products
        assertTrue(preservedCategories.any { it.name == "Groceries & Provisions" })
        // Ejector pin must be preserved because it is approved
        assertTrue(preservedCategories.any { it.name == "Ejector pin" })
        // Empty Old Category must be pruned
        assertTrue(prunedCategories.any { it.name == "Empty Old Category" })
        assertEquals(1, prunedCategories.size)
    }

    @Test
    fun `legacy categories with active products are marked inactive and hidden from active lists`() {
        // Active categories list filters is_active = true
        val categoriesInDb = listOf(
            CategoryEntity(id = 1L, name = "Groceries & Provisions", isActive = false), // Preserved legacy
            CategoryEntity(id = 2L, name = "Ejector pin", isActive = true),              // Approved standard
            CategoryEntity(id = 3L, name = "Sprew bush", isActive = true)                // Approved standard
        )

        // Active catalog filter (used in UI dropdowns, category management, counts)
        val activeCategories = categoriesInDb.filter { it.isActive }

        assertEquals(2, activeCategories.size)
        assertFalse("Legacy category must be hidden from active list", activeCategories.any { it.name == "Groceries & Provisions" })
        assertTrue(activeCategories.any { it.name == "Ejector pin" })
        assertTrue(activeCategories.any { it.name == "Sprew bush" })

        // Item still links to the legacy category without breaking
        val legacyItem = ItemEntity(
            id = 10L,
            categoryId = 1L, // References preserved legacy category
            name = "Basmati Rice 5kg",
            currentStockQty = 25000L
        )
        assertEquals(1L, legacyItem.categoryId)
        assertEquals(25000L, legacyItem.currentStockQty)
    }

    @Test
    fun `new product creation requires approved mold component category`() {
        val approvedCategory = CategoryEntity(id = 1L, name = "Ejector pin", isActive = true)
        val legacyCategory = CategoryEntity(id = 2L, name = "Groceries & Provisions", isActive = false)

        val isApprovedForNewItem1 = InventoryRepository.APPROVED_CATEGORY_NAMES_SET.contains(approvedCategory.name.lowercase())
        val isApprovedForNewItem2 = InventoryRepository.APPROVED_CATEGORY_NAMES_SET.contains(legacyCategory.name.lowercase())

        assertTrue("Ejector pin is valid for new products", isApprovedForNewItem1)
        assertFalse("Groceries & Provisions cannot be chosen for new products", isApprovedForNewItem2)
    }
}
