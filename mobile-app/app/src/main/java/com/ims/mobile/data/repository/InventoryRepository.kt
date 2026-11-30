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
import com.ims.mobile.data.local.db.model.CategoryWithCount
import com.ims.mobile.data.local.db.model.ItemWithCategory
import com.ims.mobile.data.local.db.model.StockDiscrepancy
import com.ims.mobile.data.local.db.model.StockReconciliationResult
import com.ims.mobile.util.QuantityUtils
import kotlinx.coroutines.flow.Flow
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class InventoryRepository @Inject constructor(
    private val database: IMSDatabase,
    private val parentCategoryDao: ParentCategoryDao,
    private val categoryDao: CategoryDao,
    private val itemDao: ItemDao,
    private val stockMovementDao: StockMovementDao
) {

    companion object {
        // Legacy flat categories kept for backwards compatibility in existing tests
        val APPROVED_CATEGORIES = listOf(
            "Ejector pin" to "Standard and custom mold core ejector pins",
            "Sprew bush" to "Sprue bushings for injection molding tools",
            "Spring green" to "Heavy load die springs (green)",
            "Spring blue" to "Medium load die springs (blue)",
            "Spring Red" to "Extra heavy load die springs (red)",
            "D2 punch" to "High carbon high chromium D2 steel punches",
            "Parting lock" to "Mold parting line locking sets",
            "Mould Short counter" to "Mechanical and digital mold shot counters",
            "Ball cage" to "Ball bearing guide cages for mold bases",
            "Ball chacher" to "Ball catcher retention units",
            "Date instart" to "Mold date indicator inserts",
            "Taper locketar" to "Tapered interlocks and locators",
            "Sleev pin" to "Ejector sleeves and sleeve pins",
            "Blade ejector" to "Flat and rectangular ejector blades"
        )
        val APPROVED_CATEGORY_NAMES_SET = APPROVED_CATEGORIES.map { it.first.lowercase() }.toSet()

        // The four parent categories required by Stage 2 Restructuring
        val MANDATORY_PARENT_CATEGORIES = listOf(
            "Sprew Bush" to "Sprue bushings for injection molding tools",
            "Ejector Pin" to "Standard and custom mold core ejector pins",
            "Spring" to "Industrial die springs",
            "Parting Lock" to "Mold parting line locking sets"
        )

        // Subcategories for Spring
        val SPRING_SUBCATEGORIES = listOf(
            "Green" to "Heavy load die springs (green)",
            "Blue" to "Medium load die springs (blue)",
            "Red" to "Extra heavy load die springs (red)",
            "Yellow" to "Light load die springs (yellow)",
            "VL Green" to "Very light load die springs (VL green)"
        )

        // Subcategories for Parting Lock
        val PARTING_LOCK_SUBCATEGORIES = listOf(
            "12mm" to "Parting lock set 12mm",
            "16mm" to "Parting lock set 16mm",
            "20mm" to "Parting lock set 20mm",
            "25mm M10" to "Parting lock set 25mm M10",
            "25mm M12" to "Parting lock set 25mm M12"
        )

        // Subcategories for Ejector Pin (30 diameter groupings)
        val EJECTOR_PIN_SUBCATEGORIES = listOf(
            "1 mm", "1.5 mm", "1.8 mm", "2 mm", "2.5 mm", "3 mm", "3.2 mm", "3.5 mm",
            "4 mm", "4.5 mm", "5 mm", "5.5 mm", "6 mm", "6.5 mm", "7 mm", "8 mm",
            "8.5 mm", "9 mm", "9.5 mm", "10 mm", "10.5 mm", "11 mm", "12 mm", "12.5 mm",
            "14 mm", "16 mm", "17 mm", "18 mm", "20 mm", "25 mm"
        ).map { "$it" to "Ejector pin $it diameter" }
    }

    // ==========================================
    // Parent Category Operations
    // ==========================================

    fun getAllActiveParentCategories(): Flow<List<ParentCategoryEntity>> {
        return parentCategoryDao.getAllActive()
    }

    fun getAllParentCategories(): Flow<List<ParentCategoryEntity>> {
        return parentCategoryDao.getAll()
    }

    suspend fun getParentCategoryById(id: Long): ParentCategoryEntity? {
        return parentCategoryDao.getById(id)
    }

    suspend fun saveParentCategory(
        id: Long = 0L,
        name: String,
        description: String? = null,
        displayOrder: Int = 0
    ): Result<Long> {
        val trimmed = name.trim()
        if (trimmed.isBlank()) {
            return Result.failure(IllegalArgumentException("Parent category name cannot be empty."))
        }
        val existing = parentCategoryDao.getByName(trimmed)
        if (existing != null && (id == 0L || existing.id != id)) {
            return Result.failure(IllegalArgumentException("A parent category named '$trimmed' already exists."))
        }
        return try {
            if (id == 0L) {
                val newId = parentCategoryDao.insert(
                    ParentCategoryEntity(
                        name = trimmed,
                        description = description?.trim()?.ifBlank { null },
                        displayOrder = displayOrder,
                        isActive = true
                    )
                )
                Result.success(newId)
            } else {
                val current = parentCategoryDao.getById(id)
                    ?: return Result.failure(IllegalArgumentException("Parent category not found."))
                parentCategoryDao.update(
                    current.copy(
                        name = trimmed,
                        description = description?.trim()?.ifBlank { null },
                        displayOrder = displayOrder,
                        updatedAt = System.currentTimeMillis()
                    )
                )
                Result.success(id)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ==========================================
    // Subcategory (Category) Operations
    // ==========================================

    fun getAllCategoriesWithCounts(): Flow<List<CategoryWithCount>> {
        return categoryDao.getAllWithItemCounts()
    }

    fun getAllActiveCategories(): Flow<List<CategoryEntity>> {
        return categoryDao.getAllActive()
    }

    fun getSubcategoriesByParentId(parentId: Long): Flow<List<CategoryEntity>> {
        return categoryDao.getActiveByParentId(parentId)
    }

    fun getActiveSubcategoriesWithCountsByParentId(parentId: Long): Flow<List<CategoryWithCount>> {
        return categoryDao.getActiveWithCountsByParentId(parentId)
    }

    suspend fun getCategoryById(id: Long): CategoryEntity? {
        return categoryDao.getById(id)
    }

    suspend fun saveCategory(
        id: Long = 0L,
        parentCategoryId: Long? = null,
        name: String,
        description: String? = null,
        displayOrder: Int = 0
    ): Result<Long> {
        val trimmedName = name.trim()
        if (trimmedName.isBlank()) {
            return Result.failure(IllegalArgumentException("Category name cannot be empty."))
        }

        // Duplicate check
        val existing = categoryDao.getByNameExcludingId(trimmedName, id)
        if (existing != null) {
            return Result.failure(IllegalArgumentException("A category named '$trimmedName' already exists."))
        }

        if (parentCategoryId != null && parentCategoryId > 0L) {
            val parent = parentCategoryDao.getById(parentCategoryId)
            if (parent == null) {
                return Result.failure(IllegalArgumentException("Parent category not found."))
            }
        }

        return try {
            if (id == 0L) {
                val newId = categoryDao.insert(
                    CategoryEntity(
                        parentCategoryId = parentCategoryId,
                        name = trimmedName,
                        description = description?.trim()?.ifBlank { null },
                        displayOrder = displayOrder,
                        isActive = true
                    )
                )
                Result.success(newId)
            } else {
                val current = categoryDao.getById(id)
                    ?: return Result.failure(IllegalArgumentException("Category not found."))
                categoryDao.update(
                    current.copy(
                        parentCategoryId = parentCategoryId ?: current.parentCategoryId,
                        name = trimmedName,
                        description = description?.trim()?.ifBlank { null },
                        displayOrder = displayOrder,
                        updatedAt = System.currentTimeMillis()
                    )
                )
                Result.success(id)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteCategory(id: Long): Result<Unit> {
        val category = categoryDao.getById(id)
            ?: return Result.failure(IllegalArgumentException("Category not found."))

        val count = itemDao.countByCategoryId(id)
        if (count > 0) {
            return Result.failure(
                IllegalStateException("Cannot delete category containing $count product(s). Reassign or delete products first.")
            )
        }

        return try {
            categoryDao.delete(category)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ==========================================
    // Product (Item) Operations
    // ==========================================

    fun getAllActiveItems(): Flow<List<ItemEntity>> {
        return itemDao.getAllActive()
    }

    fun getAllItemsWithCategory(): Flow<List<ItemWithCategory>> {
        return itemDao.getAllWithCategory()
    }

    fun getItemsByParentCategoryId(parentId: Long): Flow<List<ItemWithCategory>> {
        return itemDao.getAllWithCategoryByParentId(parentId)
    }

    fun getItemsBySubcategoryId(subcategoryId: Long): Flow<List<ItemWithCategory>> {
        return itemDao.getAllWithCategoryByCategoryId(subcategoryId)
    }

    suspend fun getItemWithCategoryById(id: Long): ItemWithCategory? {
        return itemDao.getWithCategoryById(id)
    }

    suspend fun getItemById(id: Long): ItemEntity? {
        return itemDao.getById(id)
    }

    suspend fun getReviewRequiredCount(): Int {
        return itemDao.countReviewRequired()
    }

    suspend fun saveItem(
        id: Long = 0L,
        categoryId: Long,
        parentCategoryId: Long? = null,
        name: String,
        sku: String? = null,
        description: String? = null,
        unit: String = "pcs",
        costPricePaise: Long = 0L,
        sellingPricePaise: Long? = null,
        initialStockQty: Long? = null,
        minStockAlert: Long = 5000L,
        isActive: Boolean = true,
        isReviewRequired: Boolean = false,
        sourceRawQuantity: String? = null,
        sourceNotes: String? = null,
        hsnCode: String? = null,
        gstRatePercent: Double? = null
    ): Result<Long> {
        val trimmedName = name.trim()
        if (trimmedName.isBlank()) {
            return Result.failure(IllegalArgumentException("Product name is required."))
        }

        val category = categoryDao.getById(categoryId)
        if (categoryId <= 0L || category == null) {
            return Result.failure(IllegalArgumentException("A valid subcategory must be selected."))
        }

        // Validate parent-subcategory consistency
        val resolvedParentId = if (parentCategoryId != null && parentCategoryId > 0L) {
            if (category.parentCategoryId != null && category.parentCategoryId != parentCategoryId) {
                return Result.failure(
                    IllegalArgumentException("Selected subcategory does not belong to the selected parent category.")
                )
            }
            parentCategoryId
        } else {
            category.parentCategoryId
        }

        if (costPricePaise < 0L) {
            return Result.failure(IllegalArgumentException("Cost price cannot be negative."))
        }

        if (sellingPricePaise != null && sellingPricePaise < 0L) {
            return Result.failure(IllegalArgumentException("Selling price cannot be negative."))
        }

        if (minStockAlert < 0L) {
            return Result.failure(IllegalArgumentException("Low stock alert threshold cannot be negative."))
        }

        val trimmedSku = sku?.trim()?.ifBlank { null }
        if (trimmedSku != null) {
            val duplicateSku = if (id == 0L) {
                itemDao.getBySku(trimmedSku)
            } else {
                itemDao.getBySkuExcludingId(trimmedSku, id)
            }
            if (duplicateSku != null) {
                return Result.failure(IllegalArgumentException("A product with SKU '$trimmedSku' already exists."))
            }
        }

        val cleanedUnit = unit.trim().ifBlank { "pcs" }

        return try {
            database.withTransaction {
                if (id == 0L) {
                    val initialStock = initialStockQty
                    val newItem = ItemEntity(
                        categoryId = categoryId,
                        parentCategoryId = resolvedParentId,
                        name = trimmedName,
                        sku = trimmedSku,
                        description = description?.trim()?.ifBlank { null },
                        unit = cleanedUnit,
                        costPricePaise = costPricePaise,
                        sellingPricePaise = sellingPricePaise,
                        currentStockQty = initialStock,
                        minStockAlert = minStockAlert,
                        isActive = isActive,
                        isReviewRequired = isReviewRequired,
                        sourceRawQuantity = sourceRawQuantity,
                        sourceNotes = sourceNotes,
                        hsnCode = hsnCode?.trim()?.ifBlank { null },
                        gstRatePercent = gstRatePercent
                    )
                    val newItemId = itemDao.insert(newItem)

                    // Atomically insert opening stock movement ONLY if confirmed initial stock > 0
                    // Unknown quantities (null) and confirmed zero (0L) NEVER create opening stock movements
                    if (initialStock != null && initialStock > 0L) {
                        stockMovementDao.insert(
                            StockMovementEntity(
                                itemId = newItemId,
                                movementType = "OPENING_STOCK",
                                quantityDelta = initialStock,
                                resultingStock = initialStock,
                                unitCostPaise = costPricePaise,
                                referenceType = "OPENING_STOCK",
                                referenceId = null,
                                notes = "Initial opening stock"
                            )
                        )
                    }
                    Result.success(newItemId)
                } else {
                    val current = itemDao.getById(id)
                        ?: return@withTransaction Result.failure(IllegalArgumentException("Product not found."))
                    val updated = current.copy(
                        categoryId = categoryId,
                        parentCategoryId = resolvedParentId,
                        name = trimmedName,
                        sku = trimmedSku,
                        description = description?.trim()?.ifBlank { null },
                        unit = cleanedUnit,
                        costPricePaise = costPricePaise,
                        sellingPricePaise = sellingPricePaise,
                        currentStockQty = if (initialStockQty != null) initialStockQty else current.currentStockQty,
                        minStockAlert = minStockAlert,
                        isActive = isActive,
                        isReviewRequired = isReviewRequired,
                        sourceRawQuantity = sourceRawQuantity ?: current.sourceRawQuantity,
                        sourceNotes = sourceNotes ?: current.sourceNotes,
                        hsnCode = hsnCode?.trim()?.ifBlank { null } ?: current.hsnCode,
                        gstRatePercent = gstRatePercent ?: current.gstRatePercent,
                        updatedAt = System.currentTimeMillis()
                    )
                    itemDao.update(updated)
                    Result.success(id)
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun toggleItemActiveStatus(id: Long): Result<Boolean> {
        val item = itemDao.getById(id)
            ?: return Result.failure(IllegalArgumentException("Product not found."))
        val updated = item.copy(
            isActive = !item.isActive,
            updatedAt = System.currentTimeMillis()
        )
        itemDao.update(updated)
        return Result.success(updated.isActive)
    }

    // ==========================================
    // Stock Movement Operations (Authoritative Ledger)
    // ==========================================

    fun getStockMovementsForItem(itemId: Long): Flow<List<StockMovementEntity>> {
        return stockMovementDao.getByItemId(itemId)
    }

    suspend fun recordStockMovement(
        itemId: Long,
        movementType: String,
        quantityDelta: Long,
        notes: String? = null,
        unitCostPaise: Long? = null
    ): Result<StockMovementEntity> {
        if (quantityDelta == 0L) {
            return Result.failure(IllegalArgumentException("Quantity change cannot be zero."))
        }

        return try {
            database.withTransaction {
                val item = itemDao.getById(itemId)
                    ?: return@withTransaction Result.failure(IllegalArgumentException("Product not found (ID: $itemId)."))

                // Duplicate submission protection (prevent identical submission in last 2 seconds)
                val recentSimilar = stockMovementDao.getRecentSimilar(
                    itemId = itemId,
                    movementType = movementType,
                    quantityDelta = quantityDelta,
                    sinceTimestamp = System.currentTimeMillis() - 2000L
                )
                if (recentSimilar != null) {
                    return@withTransaction Result.failure(
                        IllegalStateException("Duplicate movement detected. Please wait a moment before submitting again.")
                    )
                }

                if (item.currentStockQty == null && quantityDelta < 0L) {
                    return@withTransaction Result.failure(
                        IllegalStateException("Cannot consume stock from '${item.name}' because its current stock quantity is unknown. Please verify and set stock count first.")
                    )
                }

                val currentStock = item.currentStockQty ?: 0L
                val resultingStock = currentStock + quantityDelta
                if (resultingStock < 0L) {
                    return@withTransaction Result.failure(
                        IllegalArgumentException(
                            "Insufficient stock. Operation would result in negative stock balance (${QuantityUtils.formatQuantity(resultingStock, item.unit)}). " +
                                    "Current stock: ${QuantityUtils.formatQuantity(currentStock, item.unit)}."
                        )
                    )
                }

                val movement = StockMovementEntity(
                    itemId = itemId,
                    movementType = movementType,
                    quantityDelta = quantityDelta,
                    resultingStock = resultingStock,
                    unitCostPaise = unitCostPaise ?: item.costPricePaise,
                    referenceType = "MANUAL_ADJUSTMENT",
                    referenceId = null,
                    notes = notes?.trim()?.ifBlank { null }
                )
                val movementId = stockMovementDao.insert(movement)

                // Update cached balance atomically
                itemDao.updateStockQty(itemId, resultingStock)

                Result.success(movement.copy(id = movementId))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun addStock(
        itemId: Long,
        quantityMilli: Long,
        notes: String? = null,
        unitCostPaise: Long? = null
    ): Result<StockMovementEntity> {
        if (quantityMilli <= 0L) {
            return Result.failure(IllegalArgumentException("Stock to add must be greater than zero."))
        }
        return recordStockMovement(
            itemId = itemId,
            movementType = "STOCK_IN",
            quantityDelta = quantityMilli,
            notes = notes,
            unitCostPaise = unitCostPaise
        )
    }

    suspend fun removeStock(
        itemId: Long,
        quantityMilli: Long,
        reason: String? = null
    ): Result<StockMovementEntity> {
        if (quantityMilli <= 0L) {
            return Result.failure(IllegalArgumentException("Stock to remove must be greater than zero."))
        }
        return recordStockMovement(
            itemId = itemId,
            movementType = "STOCK_OUT",
            quantityDelta = -quantityMilli,
            notes = reason
        )
    }

    suspend fun adjustStockToTarget(
        itemId: Long,
        targetStockMilli: Long,
        reason: String? = null
    ): Result<StockMovementEntity> {
        if (targetStockMilli < 0L) {
            return Result.failure(IllegalArgumentException("Target stock quantity cannot be negative."))
        }
        val current = itemDao.getById(itemId)
            ?: return Result.failure(IllegalArgumentException("Product not found."))
        val currentStock = current.currentStockQty ?: 0L
        val delta = targetStockMilli - currentStock
        if (current.currentStockQty != null && delta == 0L) {
            return Result.failure(IllegalArgumentException("New stock count is identical to current stock balance."))
        }
        val movementType = if (delta > 0L) "ADJUSTMENT_ADD" else "ADJUSTMENT_SUB"
        return recordStockMovement(
            itemId = itemId,
            movementType = movementType,
            quantityDelta = delta,
            notes = reason
        )
    }

    // ==========================================
    // Stock Reconciliation
    // ==========================================

    suspend fun reconcileStockForItem(itemId: Long): Result<StockReconciliationResult> {
        val item = itemDao.getById(itemId)
            ?: return Result.failure(IllegalArgumentException("Product not found."))
        val calculated = stockMovementDao.getSumQuantityDeltaByItemId(itemId)
        val currentStock = item.currentStockQty ?: 0L
        val discrepancy = currentStock - calculated
        return Result.success(
            StockReconciliationResult(
                itemId = itemId,
                itemName = item.name,
                unit = item.unit,
                cachedStock = item.currentStockQty,
                calculatedStock = calculated,
                isReconciled = discrepancy == 0L,
                discrepancy = discrepancy
            )
        )
    }

    suspend fun checkAllStockReconciliation(): List<StockDiscrepancy> {
        return stockMovementDao.getStockDiscrepancies()
    }

    // ==========================================
    // Hierarchy Synchronization & Migration
    // ==========================================

    suspend fun syncApprovedCategories() {
        database.withTransaction {
            // 1. Seed or ensure the 4 Parent Categories exist
            val parentMap = mutableMapOf<String, Long>()
            MANDATORY_PARENT_CATEGORIES.forEachIndexed { index, (name, desc) ->
                val existing = parentCategoryDao.getByName(name)
                val id = if (existing == null) {
                    parentCategoryDao.insert(
                        ParentCategoryEntity(
                            name = name,
                            description = desc,
                            displayOrder = index + 1,
                            isActive = true
                        )
                    )
                } else {
                    if (!existing.isActive) {
                        parentCategoryDao.update(existing.copy(isActive = true))
                    }
                    existing.id
                }
                parentMap[name.lowercase(Locale.ROOT)] = id
            }

            val springParentId = parentMap["spring"]
            val partingLockParentId = parentMap["parting lock"]
            val sprewBushParentId = parentMap["sprew bush"]
            val ejectorPinParentId = parentMap["ejector pin"]

            // 2. Seed subcategories for Spring: Green, Blue, Red, Yellow, VL Green
            if (springParentId != null) {
                SPRING_SUBCATEGORIES.forEachIndexed { idx, (subName, subDesc) ->
                    var sub = categoryDao.getByParentIdAndName(springParentId, subName)
                    if (sub == null) {
                        // Check if an existing category like "Spring green" exists to link
                        val altName = "Spring ${subName.lowercase(Locale.ROOT)}"
                        val altExisting = categoryDao.getByName(altName)
                        if (altExisting != null) {
                            sub = altExisting.copy(
                                parentCategoryId = springParentId,
                                name = subName,
                                description = subDesc,
                                displayOrder = idx + 1,
                                isActive = true
                            )
                            categoryDao.update(sub)
                        } else {
                            val newId = categoryDao.insert(
                                CategoryEntity(
                                    parentCategoryId = springParentId,
                                    name = subName,
                                    description = subDesc,
                                    displayOrder = idx + 1,
                                    isActive = true
                                )
                            )
                            sub = categoryDao.getById(newId)
                        }
                    } else if (!sub.isActive) {
                        categoryDao.update(sub.copy(isActive = true))
                    }
                }
            }

            // 3. Seed subcategories for Parting Lock: 12mm, 16mm, 20mm, 25mm M10, 25mm M12
            if (partingLockParentId != null) {
                PARTING_LOCK_SUBCATEGORIES.forEachIndexed { idx, (subName, subDesc) ->
                    val existing = categoryDao.getByParentIdAndName(partingLockParentId, subName)
                    if (existing == null) {
                        categoryDao.insert(
                            CategoryEntity(
                                parentCategoryId = partingLockParentId,
                                name = subName,
                                description = subDesc,
                                displayOrder = idx + 1,
                                isActive = true
                            )
                        )
                    } else if (!existing.isActive) {
                        categoryDao.update(existing.copy(isActive = true))
                    }
                }
            }

            // 4. Seed subcategories for Ejector Pin: 30 diameter sizes
            if (ejectorPinParentId != null) {
                EJECTOR_PIN_SUBCATEGORIES.forEachIndexed { idx, (subName, subDesc) ->
                    val existing = categoryDao.getByParentIdAndName(ejectorPinParentId, subName)
                    if (existing == null) {
                        categoryDao.insert(
                            CategoryEntity(
                                parentCategoryId = ejectorPinParentId,
                                name = subName,
                                description = subDesc,
                                displayOrder = idx + 1,
                                isActive = true
                            )
                        )
                    } else if (!existing.isActive) {
                        categoryDao.update(existing.copy(isActive = true))
                    }
                }
            }

            // 4. Link existing Sprew bush and Ejector pin categories to their parent if not yet linked
            if (sprewBushParentId != null) {
                val existingSprew = categoryDao.getByName("Sprew bush")
                if (existingSprew != null && existingSprew.parentCategoryId == null) {
                    categoryDao.update(existingSprew.copy(parentCategoryId = sprewBushParentId))
                }
            }
            if (ejectorPinParentId != null) {
                val existingEjector = categoryDao.getByName("Ejector pin")
                if (existingEjector != null && existingEjector.parentCategoryId == null) {
                    categoryDao.update(existingEjector.copy(parentCategoryId = ejectorPinParentId))
                }
            }

            // 5. Update items parent_category_id based on their category's parent
            val allActiveCats = categoryDao.getAllCategories()
            for (cat in allActiveCats) {
                val pId = cat.parentCategoryId
                if (pId != null) {
                    database.openHelper.writableDatabase.execSQL(
                        "UPDATE items SET parent_category_id = ? WHERE category_id = ? AND (parent_category_id IS NULL OR parent_category_id != ?)",
                        arrayOf(pId, cat.id, pId)
                    )
                }
            }

            // 6. Preservation of unapproved legacy categories:
            // Categories not under any parent that have active products (like Groceries & Provisions with Basmati Rice)
            // are kept intact so that product and stock histories remain completely intact.
        }
    }

    suspend fun seedInitialCategoriesIfEmpty() {
        syncApprovedCategories()
    }
}
