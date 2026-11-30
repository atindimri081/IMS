package com.ims.mobile.data.repository

import androidx.room.withTransaction
import com.ims.mobile.data.local.db.IMSDatabase
import com.ims.mobile.data.local.db.dao.CategoryDao
import com.ims.mobile.data.local.db.dao.ItemDao
import com.ims.mobile.data.local.db.dao.ParentCategoryDao
import com.ims.mobile.data.local.db.dao.StockMovementDao
import com.ims.mobile.data.local.db.entity.CategoryEntity
import com.ims.mobile.data.local.db.entity.ItemEntity
import com.ims.mobile.data.local.db.entity.ParentCategoryEntity
import com.ims.mobile.data.local.db.entity.StockMovementEntity
import com.ims.mobile.util.CurrencyUtils
import com.ims.mobile.util.QuantityUtils
import java.util.Locale
import java.util.regex.Pattern
import javax.inject.Inject
import javax.inject.Singleton

data class CatalogueImportSummary(
    val totalProcessed: Int = 0,
    val totalImported: Int = 0,
    val totalSkippedDuplicates: Int = 0,
    val totalReviewRequired: Int = 0,
    val totalMissingPrices: Int = 0,
    val totalMissingQuantities: Int = 0,
    val details: List<String> = emptyList()
)

data class ParsedCatalogueEntry(
    val parentCategoryName: String,
    val subcategoryName: String,
    val productName: String,
    val rawQuantity: String?,
    val parsedQuantityMilli: Long?,
    val rawPrice: String?,
    val parsedPricePaise: Long?,
    val isReviewRequired: Boolean,
    val notes: String?
)

@Singleton
class ProductCatalogueImporter @Inject constructor(
    private val database: IMSDatabase,
    private val parentCategoryDao: ParentCategoryDao,
    private val categoryDao: CategoryDao,
    private val itemDao: ItemDao,
    private val stockMovementDao: StockMovementDao
) {

    companion object {
        private val PRICE_IN_PARENS_REGEX = Pattern.compile("\\(([0-9]+(?:\\.[0-9]+)?)\\)")
        private val COMBINED_QTY_REGEX = Pattern.compile("^[0-9]+(?:\\+[0-9]+)+$")

        /**
         * Parses a single textual line or representation of a catalogue entry.
         */
        fun parseEntry(
            parentCategory: String,
            subcategory: String,
            rawNameOrLine: String,
            rawQtyInput: String? = null,
            rawPriceInput: String? = null
        ): ParsedCatalogueEntry {
            val hasCheck = rawNameOrLine.contains("check", ignoreCase = true) ||
                    (rawQtyInput?.contains("check", ignoreCase = true) == true) ||
                    (rawPriceInput?.contains("check", ignoreCase = true) == true)

            var cleanName = rawNameOrLine
                .replace("(?i)\\bcheck\\b".toRegex(), "")
                .trim()

            var extractedPricePaise: Long? = null
            var rawPriceFound: String? = rawPriceInput

            // Extract price from parentheses if present, e.g. "12x40 (150)"
            val matcher = PRICE_IN_PARENS_REGEX.matcher(cleanName)
            if (matcher.find()) {
                val numStr = matcher.group(1)
                rawPriceFound = numStr
                extractedPricePaise = parsePriceToPaise(numStr)
                val matchedGroup = matcher.group(0)
                if (matchedGroup != null) {
                    cleanName = cleanName.replace(matchedGroup, "").trim()
                }
            } else if (!rawPriceInput.isNullOrBlank()) {
                extractedPricePaise = parsePriceToPaise(rawPriceInput)
            }

            // Clean extra spaces or trailing hyphens
            cleanName = cleanName.replace("\\s+".toRegex(), " ").trim(' ', '-', ',', ':')

            // Process quantity
            val rawQty = rawQtyInput?.trim()
            var parsedQtyMilli: Long? = null
            var isCombinedQty = false

            if (!rawQty.isNullOrBlank()) {
                val cleanQty = rawQty.replace("(?i)\\bcheck\\b".toRegex(), "").trim()
                if (COMBINED_QTY_REGEX.matcher(cleanQty).matches()) {
                    isCombinedQty = true
                    // Preserved as unresolved raw quantity without guessing math
                    parsedQtyMilli = 0L
                } else {
                    parsedQtyMilli = QuantityUtils.parseToMilliUnits(cleanQty)
                }
            }

            val reviewRequired = hasCheck || isCombinedQty || cleanName.isBlank()

            val notesList = mutableListOf<String>()
            if (hasCheck) notesList.add("Marked for check/verification")
            if (isCombinedQty) notesList.add("Combined quantity notation preserved: $rawQty")

            return ParsedCatalogueEntry(
                parentCategoryName = parentCategory.trim(),
                subcategoryName = subcategory.trim(),
                productName = cleanName,
                rawQuantity = rawQty,
                parsedQuantityMilli = parsedQtyMilli,
                rawPrice = rawPriceFound,
                parsedPricePaise = extractedPricePaise,
                isReviewRequired = reviewRequired,
                notes = if (notesList.isNotEmpty()) notesList.joinToString("; ") else null
            )
        }

        private fun parsePriceToPaise(raw: String?): Long? {
            if (raw.isNullOrBlank()) return null
            val clean = raw.replace("[^0-9.]".toRegex(), "").trim()
            if (clean.isBlank()) return null
            return CurrencyUtils.parseRupeesToPaise(clean)
        }
    }

    /**
     * Delegates to companion object parseEntry.
     */
    fun parseEntry(
        parentCategory: String,
        subcategory: String,
        rawNameOrLine: String,
        rawQtyInput: String? = null,
        rawPriceInput: String? = null
    ): ParsedCatalogueEntry = Companion.parseEntry(
        parentCategory,
        subcategory,
        rawNameOrLine,
        rawQtyInput,
        rawPriceInput
    )

    /**
     * Atomically imports parsed catalogue entries with duplicate protection and data integrity.
     */
    suspend fun importEntries(entries: List<ParsedCatalogueEntry>): CatalogueImportSummary {
        var importedCount = 0
        var skippedDuplicates = 0
        var reviewCount = 0
        var missingPrices = 0
        var missingQuantities = 0
        val logs = mutableListOf<String>()

        database.withTransaction {
            // Cache parent categories
            val parentMap = parentCategoryDao.getAllList().associateBy { it.name.lowercase(Locale.ROOT) }.toMutableMap()

            for (entry in entries) {
                if (entry.productName.isBlank()) continue

                // 1. Ensure parent category exists
                val pKey = entry.parentCategoryName.lowercase(Locale.ROOT)
                val parentCat = parentMap.getOrPut(pKey) {
                    val existing = parentCategoryDao.getByName(entry.parentCategoryName)
                    if (existing != null) {
                        existing
                    } else {
                        val newId = parentCategoryDao.insert(
                            ParentCategoryEntity(
                                name = entry.parentCategoryName,
                                displayOrder = parentMap.size + 1,
                                isActive = true
                            )
                        )
                        ParentCategoryEntity(
                            id = newId,
                            name = entry.parentCategoryName,
                            displayOrder = parentMap.size + 1,
                            isActive = true
                        )
                    }
                }

                // 2. Ensure subcategory exists under parent
                var subCat = categoryDao.getByParentIdAndName(parentCat.id, entry.subcategoryName)
                if (subCat == null) {
                    val existingByName = categoryDao.getByName(entry.subcategoryName)
                    if (existingByName != null && existingByName.parentCategoryId == null) {
                        // Link existing category to this parent
                        subCat = existingByName.copy(
                            parentCategoryId = parentCat.id,
                            updatedAt = System.currentTimeMillis()
                        )
                        categoryDao.update(subCat)
                    } else {
                        // Insert new subcategory
                        val newSubId = categoryDao.insert(
                            CategoryEntity(
                                parentCategoryId = parentCat.id,
                                name = entry.subcategoryName,
                                displayOrder = 0,
                                isActive = true
                            )
                        )
                        subCat = categoryDao.getById(newSubId)
                    }
                }

                val subCategoryId = subCat?.id ?: continue

                // 3. Duplicate check by name and subcategory
                val existingItem = itemDao.getByNameAndCategoryId(entry.productName, subCategoryId)
                if (existingItem != null) {
                    skippedDuplicates++
                    logs.add("Skipped duplicate: ${entry.productName} in ${entry.subcategoryName}")
                    continue
                }

                if (entry.isReviewRequired) {
                    reviewCount++
                }
                if (entry.parsedPricePaise == null) {
                    missingPrices++
                }
                if (entry.parsedQuantityMilli == null) {
                    missingQuantities++
                }

                val initialStock = entry.parsedQuantityMilli
                val sellingPrice = entry.parsedPricePaise

                val newItem = ItemEntity(
                    categoryId = subCategoryId,
                    parentCategoryId = parentCat.id,
                    name = entry.productName,
                    unit = "pcs",
                    sellingPricePaise = sellingPrice,
                    currentStockQty = initialStock,
                    isReviewRequired = entry.isReviewRequired,
                    sourceRawQuantity = entry.rawQuantity,
                    sourceNotes = entry.notes,
                    isActive = true
                )

                val newItemId = itemDao.insert(newItem)
                importedCount++

                // Insert opening stock movement ONLY if confirmed positive stock > 0
                // Unknown quantities (null) and confirmed zero (0L) NEVER create opening stock movements
                if (initialStock != null && initialStock > 0L) {
                    stockMovementDao.insert(
                        StockMovementEntity(
                            itemId = newItemId,
                            movementType = "OPENING_STOCK",
                            quantityDelta = initialStock,
                            resultingStock = initialStock,
                            unitCostPaise = 0L,
                            referenceType = "OPENING_STOCK",
                            referenceId = null,
                            notes = "Initial catalogue stock"
                        )
                    )
                }
            }
        }

        return CatalogueImportSummary(
            totalProcessed = entries.size,
            totalImported = importedCount,
            totalSkippedDuplicates = skippedDuplicates,
            totalReviewRequired = reviewCount,
            totalMissingPrices = missingPrices,
            totalMissingQuantities = missingQuantities,
            details = logs
        )
    }

    /**
     * Imports the complete, authoritative Ejector Pin catalogue (149 variants).
     */
    suspend fun importEjectorPinCatalogue(): CatalogueImportSummary {
        return importEntries(EjectorPinCatalogueData.ALL_ENTRIES)
    }
}
