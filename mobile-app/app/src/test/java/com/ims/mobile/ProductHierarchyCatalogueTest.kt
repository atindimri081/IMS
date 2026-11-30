package com.ims.mobile

import com.ims.mobile.data.local.db.entity.CategoryEntity
import com.ims.mobile.data.local.db.entity.ItemEntity
import com.ims.mobile.data.local.db.entity.ParentCategoryEntity
import com.ims.mobile.data.repository.CatalogueImportSummary
import com.ims.mobile.data.repository.EjectorPinCatalogueData
import com.ims.mobile.data.repository.InventoryRepository
import com.ims.mobile.data.repository.ProductCatalogueImporter
import com.ims.mobile.util.CurrencyUtils
import com.ims.mobile.util.QuantityUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProductHierarchyCatalogueTest {

    @Test
    fun `four mandatory parent categories defined with correct descriptions`() {
        val parents = InventoryRepository.MANDATORY_PARENT_CATEGORIES
        assertEquals(4, parents.size)
        val names = parents.map { it.first }
        assertTrue(names.contains("Sprew Bush"))
        assertTrue(names.contains("Ejector Pin"))
        assertTrue(names.contains("Spring"))
        assertTrue(names.contains("Parting Lock"))
    }

    @Test
    fun `spring subcategories include yellow and vl green`() {
        val springSubs = InventoryRepository.SPRING_SUBCATEGORIES.map { it.first }
        assertEquals(5, springSubs.size)
        assertEquals(listOf("Green", "Blue", "Red", "Yellow", "VL Green"), springSubs)
    }

    @Test
    fun `parting lock subcategories include all five required sizes`() {
        val partingSubs = InventoryRepository.PARTING_LOCK_SUBCATEGORIES.map { it.first }
        assertEquals(5, partingSubs.size)
        assertEquals(listOf("12mm", "16mm", "20mm", "25mm M10", "25mm M12"), partingSubs)
    }

    @Test
    fun `catalogue importer extracts selling price in parentheses as paise`() {
        // Numbers inside parentheses represent selling price in INR
        val entry = ProductCatalogueImporter.parseEntry(
            parentCategory = "Sprew Bush",
            subcategory = "12mm",
            rawNameOrLine = "12x40 (150)",
            rawQtyInput = "25",
            rawPriceInput = null
        )

        assertEquals("12x40", entry.productName)
        assertEquals(15000L, entry.parsedPricePaise) // ₹150.00 = 15000 paise
        assertEquals(25000L, entry.parsedQuantityMilli) // 25 pcs = 25000 milli-units
        assertFalse(entry.isReviewRequired)
    }

    @Test
    fun `catalogue importer preserves combined quantity notation 12+17 without arithmetic`() {
        val entry = ProductCatalogueImporter.parseEntry(
            parentCategory = "Ejector Pin",
            subcategory = "1mm",
            rawNameOrLine = "1x100",
            rawQtyInput = "12+17",
            rawPriceInput = "85"
        )

        assertEquals("1x100", entry.productName)
        assertEquals("12+17", entry.rawQuantity)
        // Must NOT silently calculate math (like 29)
        assertEquals(0L, entry.parsedQuantityMilli)
        assertTrue(entry.isReviewRequired) // Unresolved notation must be flagged for review
        assertTrue(entry.notes?.contains("12+17") == true)
    }

    @Test
    fun `catalogue importer flags entries marked check with review required`() {
        val entry = ProductCatalogueImporter.parseEntry(
            parentCategory = "Spring",
            subcategory = "VL Green",
            rawNameOrLine = "VL Green 10x25 check (45)",
            rawQtyInput = "10 check",
            rawPriceInput = null
        )

        assertEquals("VL Green 10x25", entry.productName)
        assertEquals(4500L, entry.parsedPricePaise)
        assertEquals(10000L, entry.parsedQuantityMilli)
        assertTrue(entry.isReviewRequired)
        assertTrue(entry.notes?.contains("check") == true)
    }

    @Test
    fun `missing prices and quantities are preserved without guessing`() {
        val entry = ProductCatalogueImporter.parseEntry(
            parentCategory = "Parting Lock",
            subcategory = "25mm M10",
            rawNameOrLine = "25mm M10 Lock Set",
            rawQtyInput = null,
            rawPriceInput = null
        )

        assertNull(entry.parsedPricePaise)
        assertNull(entry.parsedQuantityMilli)
        assertFalse(entry.isReviewRequired)
    }

    @Test
    fun `parent and subcategory entity models support 3-tier hierarchy`() {
        val parent = ParentCategoryEntity(
            id = 1L,
            name = "Sprew Bush",
            description = "Sprue bushings"
        )
        val subcategory = CategoryEntity(
            id = 10L,
            parentCategoryId = parent.id,
            name = "12mm",
            description = "12mm diameter sprue bushings"
        )
        val variant = ItemEntity(
            id = 100L,
            parentCategoryId = parent.id,
            categoryId = subcategory.id,
            name = "12x40",
            sellingPricePaise = 15000L,
            currentStockQty = 25000L,
            isReviewRequired = false
        )

        assertEquals(1L, parent.id)
        assertEquals(1L, subcategory.parentCategoryId)
        assertEquals(10L, variant.categoryId)
        assertEquals(1L, variant.parentCategoryId)
        assertEquals(15000L, variant.sellingPricePaise)
        assertEquals(25000L, variant.currentStockQty)
    }

    @Test
    fun `ejector pin catalogue contains exactly 30 diameter subcategories`() {
        val subs = InventoryRepository.EJECTOR_PIN_SUBCATEGORIES
        assertEquals(30, subs.size)
        val names = subs.map { it.first }
        val expectedSubs = listOf(
            "1 mm", "1.5 mm", "1.8 mm", "2 mm", "2.5 mm", "3 mm", "3.2 mm", "3.5 mm",
            "4 mm", "4.5 mm", "5 mm", "5.5 mm", "6 mm", "6.5 mm", "7 mm", "8 mm",
            "8.5 mm", "9 mm", "9.5 mm", "10 mm", "10.5 mm", "11 mm", "12 mm",
            "12.5 mm", "14 mm", "16 mm", "17 mm", "18 mm", "20 mm", "25 mm"
        )
        assertEquals(expectedSubs, names)
    }

    @Test
    fun `ejector pin catalogue items list contains exactly 149 variants`() {
        val items = EjectorPinCatalogueData.ALL_ENTRIES
        assertEquals(149, items.size)

        // Verify all 30 subcategories are represented
        val subcategoriesInItems = items.map { it.subcategoryName }.distinct()
        assertEquals(30, subcategoriesInItems.size)

        // Verify product dimensions remain in the product name
        items.forEach { item ->
            assertTrue(item.productName.contains("x"))
        }
    }

    @Test
    fun `ejector pin catalogue has exactly 12 confirmed zero stock items`() {
        val zeroStockItems = EjectorPinCatalogueData.ALL_ENTRIES.filter { it.parsedQuantityMilli == 0L }
        assertEquals(12, zeroStockItems.size)
        val expectedZeroStockNames = setOf(
            "1x200", "4x400", "4x450", "5x600", "6x400", "6x600",
            "7x400", "8x600", "10x450", "10x750", "18x125", "20x450"
        )
        assertEquals(expectedZeroStockNames, zeroStockItems.map { it.productName }.toSet())
    }

    @Test
    fun `ejector pin catalogue has exactly 5 unknown stock items`() {
        val unknownStockItems = EjectorPinCatalogueData.ALL_ENTRIES.filter { it.parsedQuantityMilli == null }
        assertEquals(5, unknownStockItems.size)
        val expectedUnknownStockNames = setOf("10x600", "14x250", "16x600", "18x300", "25x600")
        assertEquals(expectedUnknownStockNames, unknownStockItems.map { it.productName }.toSet())
        unknownStockItems.forEach {
            assertTrue("Item ${it.productName} must require review", it.isReviewRequired)
            assertEquals("UNKNOWN", it.rawQuantity)
        }
    }

    @Test
    fun `ejector pin catalogue has exactly 2 unknown price items`() {
        val unknownPriceItems = EjectorPinCatalogueData.ALL_ENTRIES.filter { it.parsedPricePaise == null }
        assertEquals(2, unknownPriceItems.size)
        val expectedUnknownPriceNames = setOf("3.2x100", "17x200")
        assertEquals(expectedUnknownPriceNames, unknownPriceItems.map { it.productName }.toSet())
        unknownPriceItems.forEach {
            assertTrue("Item ${it.productName} must require review", it.isReviewRequired)
        }
    }

    @Test
    fun `ejector pin catalogue has exactly 5 explicit check review items`() {
        val checkItems = EjectorPinCatalogueData.ALL_ENTRIES.filter {
            it.notes?.contains("CHECK", ignoreCase = true) == true
        }
        assertEquals(5, checkItems.size)
        val expectedCheckNames = setOf("3x125", "5x100", "6x100", "9x200", "12x125")
        assertEquals(expectedCheckNames, checkItems.map { it.productName }.toSet())
        checkItems.forEach {
            assertTrue("Item ${it.productName} must require review", it.isReviewRequired)
        }
    }

    @Test
    fun `total items requiring review in ejector pin catalogue is exactly 12`() {
        val reviewItems = EjectorPinCatalogueData.ALL_ENTRIES.filter { it.isReviewRequired }
        // 5 check + 5 unknown stock + 2 unknown price = 12 total distinct items
        assertEquals(12, reviewItems.size)
    }

    @Test
    fun `item entity allows null price and null stock`() {
        val item = ItemEntity(
            parentCategoryId = 2L,
            categoryId = 10L,
            name = "10x600",
            sellingPricePaise = 32000L,
            currentStockQty = null,
            sourceRawQuantity = "UNKNOWN",
            isReviewRequired = true
        )
        assertNull(item.currentStockQty)
        assertEquals("UNKNOWN", item.sourceRawQuantity)
        assertTrue(item.isReviewRequired)

        val unpricedItem = ItemEntity(
            parentCategoryId = 2L,
            categoryId = 7L,
            name = "3.2x100",
            sellingPricePaise = null,
            currentStockQty = 3000L,
            isReviewRequired = true
        )
        assertNull(unpricedItem.sellingPricePaise)
        assertEquals(3000L, unpricedItem.currentStockQty)
        assertTrue(unpricedItem.isReviewRequired)
    }
}
