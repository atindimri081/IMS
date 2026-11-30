package com.ims.mobile.presentation.inventory

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ims.mobile.data.local.db.entity.CategoryEntity
import com.ims.mobile.data.local.db.entity.ParentCategoryEntity
import com.ims.mobile.data.local.db.entity.StockMovementEntity
import com.ims.mobile.data.local.db.model.CategoryWithCount
import com.ims.mobile.data.local.db.model.ItemWithCategory
import com.ims.mobile.data.local.db.model.StockDiscrepancy
import com.ims.mobile.data.local.db.model.StockReconciliationResult
import com.ims.mobile.data.repository.InventoryRepository
import com.ims.mobile.data.repository.ProductCatalogueImporter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface InventorySubScreen {
    data object ProductList : InventorySubScreen
    data class ProductForm(val itemId: Long? = null) : InventorySubScreen
    data class ProductDetails(val itemId: Long) : InventorySubScreen
    data object CategoryManagement : InventorySubScreen
}

enum class ProductSortOrder(val label: String) {
    NAME_ASC("Name (A to Z)"),
    NAME_DESC("Name (Z to A)"),
    STOCK_ASC("Stock (Low to High)"),
    STOCK_DESC("Stock (High to Low)"),
    PRICE_ASC("Price (Low to High)"),
    PRICE_DESC("Price (High to Low)"),
    RECENTLY_ADDED("Recently Added")
}

enum class ProductStatusFilter(val label: String) {
    ACTIVE_ONLY("Active Only"),
    ALL("All Products"),
    INACTIVE_ONLY("Inactive Only")
}

data class InventoryUiState(
    val currentSubScreen: InventorySubScreen = InventorySubScreen.ProductList,
    val items: List<ItemWithCategory> = emptyList(),
    val filteredItems: List<ItemWithCategory> = emptyList(),
    val parentCategories: List<ParentCategoryEntity> = emptyList(),
    val selectedParentCategoryId: Long? = null,
    val categories: List<CategoryWithCount> = emptyList(),
    val activeCategories: List<CategoryEntity> = emptyList(),
    val selectedSubcategoryId: Long? = null,
    val searchQuery: String = "",
    val sortOrder: ProductSortOrder = ProductSortOrder.NAME_ASC,
    val statusFilter: ProductStatusFilter = ProductStatusFilter.ACTIVE_ONLY,
    val showLowStockOnly: Boolean = false,
    val showReviewRequiredOnly: Boolean = false,
    val reviewRequiredCount: Int = 0,
    val selectedItem: ItemWithCategory? = null,
    val productMovements: List<StockMovementEntity> = emptyList(),
    val stockReconciliationResult: StockReconciliationResult? = null,
    val isSubmittingMovement: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null
)

@HiltViewModel
class InventoryViewModel @Inject constructor(
    private val inventoryRepository: InventoryRepository,
    private val catalogueImporter: ProductCatalogueImporter
) : ViewModel() {

    private val _uiState = MutableStateFlow(InventoryUiState())
    val uiState: StateFlow<InventoryUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            // Synchronize and enforce the parent categories and subcategories
            inventoryRepository.syncApprovedCategories()
            // Idempotently import the Ejector Pin catalogue if not imported yet
            catalogueImporter.importEjectorPinCatalogue()
        }

        // Observe active parent categories
        viewModelScope.launch {
            inventoryRepository.getAllActiveParentCategories().collect { parents ->
                _uiState.update { it.copy(parentCategories = parents) }
            }
        }

        // Observe subcategories with product counts
        viewModelScope.launch {
            inventoryRepository.getAllCategoriesWithCounts().collect { categories ->
                _uiState.update { it.copy(categories = categories) }
            }
        }

        // Observe active subcategories for forms and dropdowns
        viewModelScope.launch {
            inventoryRepository.getAllActiveCategories().collect { activeCats ->
                _uiState.update { it.copy(activeCategories = activeCats) }
            }
        }

        // Observe items with categories and apply filters
        viewModelScope.launch {
            inventoryRepository.getAllItemsWithCategory().collect { items ->
                val reviewCount = items.count { it.isReviewRequired }
                _uiState.update { state ->
                    val filtered = applyFilterAndSort(
                        items = items,
                        query = state.searchQuery,
                        parentCategoryId = state.selectedParentCategoryId,
                        subcategoryId = state.selectedSubcategoryId,
                        sort = state.sortOrder,
                        statusFilter = state.statusFilter,
                        lowStockOnly = state.showLowStockOnly,
                        reviewRequiredOnly = state.showReviewRequiredOnly
                    )
                    state.copy(
                        items = items,
                        filteredItems = filtered,
                        reviewRequiredCount = reviewCount
                    )
                }
            }
        }
    }

    // ==========================================
    // Navigation
    // ==========================================

    fun navigateTo(subScreen: InventorySubScreen) {
        _uiState.update { it.copy(currentSubScreen = subScreen, errorMessage = null) }
        if (subScreen is InventorySubScreen.ProductDetails) {
            loadProductDetails(subScreen.itemId)
        }
    }

    fun navigateBack() {
        val current = _uiState.value.currentSubScreen
        when (current) {
            is InventorySubScreen.ProductForm -> {
                if (current.itemId != null) {
                    navigateTo(InventorySubScreen.ProductDetails(current.itemId))
                } else {
                    navigateTo(InventorySubScreen.ProductList)
                }
            }
            is InventorySubScreen.ProductDetails,
            InventorySubScreen.CategoryManagement -> {
                navigateTo(InventorySubScreen.ProductList)
            }
            InventorySubScreen.ProductList -> {
                // If in a subcategory or parent, back up a level
                val state = _uiState.value
                if (state.selectedSubcategoryId != null) {
                    selectSubcategory(null)
                } else if (state.selectedParentCategoryId != null) {
                    selectParentCategory(null)
                }
            }
        }
    }

    private var movementsJob: Job? = null

    private fun loadProductDetails(itemId: Long) {
        movementsJob?.cancel()
        viewModelScope.launch {
            val item = inventoryRepository.getItemWithCategoryById(itemId)
            val reconciliation = inventoryRepository.reconcileStockForItem(itemId).getOrNull()
            _uiState.update {
                it.copy(
                    selectedItem = item,
                    stockReconciliationResult = reconciliation
                )
            }
        }

        movementsJob = viewModelScope.launch {
            inventoryRepository.getStockMovementsForItem(itemId).collect { movements ->
                val currentItem = inventoryRepository.getItemWithCategoryById(itemId)
                val reconciliation = inventoryRepository.reconcileStockForItem(itemId).getOrNull()
                _uiState.update {
                    it.copy(
                        selectedItem = currentItem,
                        productMovements = movements,
                        stockReconciliationResult = reconciliation
                    )
                }
            }
        }
    }

    // ==========================================
    // Stock Movement Operations
    // ==========================================

    fun addStock(itemId: Long, quantityMilli: Long, notes: String?) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingMovement = true, errorMessage = null) }
            val result = inventoryRepository.addStock(itemId, quantityMilli, notes)
            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isSubmittingMovement = false,
                            successMessage = "Stock added successfully."
                        )
                    }
                    loadProductDetails(itemId)
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isSubmittingMovement = false,
                            errorMessage = error.message ?: "Failed to add stock."
                        )
                    }
                }
            )
        }
    }

    fun removeStock(itemId: Long, quantityMilli: Long, reason: String?) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingMovement = true, errorMessage = null) }
            val result = inventoryRepository.removeStock(itemId, quantityMilli, reason)
            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isSubmittingMovement = false,
                            successMessage = "Stock removed successfully."
                        )
                    }
                    loadProductDetails(itemId)
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isSubmittingMovement = false,
                            errorMessage = error.message ?: "Failed to remove stock."
                        )
                    }
                }
            )
        }
    }

    fun adjustStock(itemId: Long, targetStockMilli: Long, reason: String?) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingMovement = true, errorMessage = null) }
            val result = inventoryRepository.adjustStockToTarget(itemId, targetStockMilli, reason)
            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isSubmittingMovement = false,
                            successMessage = "Stock adjusted successfully."
                        )
                    }
                    loadProductDetails(itemId)
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isSubmittingMovement = false,
                            errorMessage = error.message ?: "Failed to adjust stock."
                        )
                    }
                }
            )
        }
    }

    fun reconcileCurrentProduct() {
        val currentItemId = _uiState.value.selectedItem?.id ?: return
        viewModelScope.launch {
            val result = inventoryRepository.reconcileStockForItem(currentItemId).getOrNull()
            _uiState.update { it.copy(stockReconciliationResult = result) }
        }
    }

    // ==========================================
    // Hierarchy & Filter Operations
    // ==========================================

    fun selectParentCategory(parentCategoryId: Long?) {
        _uiState.update { state ->
            val filtered = applyFilterAndSort(
                items = state.items,
                query = state.searchQuery,
                parentCategoryId = parentCategoryId,
                subcategoryId = null, // Reset subcategory when parent changes
                sort = state.sortOrder,
                statusFilter = state.statusFilter,
                lowStockOnly = state.showLowStockOnly,
                reviewRequiredOnly = state.showReviewRequiredOnly
            )
            state.copy(
                selectedParentCategoryId = parentCategoryId,
                selectedSubcategoryId = null,
                filteredItems = filtered
            )
        }
    }

    fun selectSubcategory(subcategoryId: Long?) {
        _uiState.update { state ->
            val filtered = applyFilterAndSort(
                items = state.items,
                query = state.searchQuery,
                parentCategoryId = state.selectedParentCategoryId,
                subcategoryId = subcategoryId,
                sort = state.sortOrder,
                statusFilter = state.statusFilter,
                lowStockOnly = state.showLowStockOnly,
                reviewRequiredOnly = state.showReviewRequiredOnly
            )
            state.copy(selectedSubcategoryId = subcategoryId, filteredItems = filtered)
        }
    }

    fun setSearchQuery(query: String) {
        _uiState.update { state ->
            val filtered = applyFilterAndSort(
                items = state.items,
                query = query,
                parentCategoryId = state.selectedParentCategoryId,
                subcategoryId = state.selectedSubcategoryId,
                sort = state.sortOrder,
                statusFilter = state.statusFilter,
                lowStockOnly = state.showLowStockOnly,
                reviewRequiredOnly = state.showReviewRequiredOnly
            )
            state.copy(searchQuery = query, filteredItems = filtered)
        }
    }

    fun setSortOrder(sortOrder: ProductSortOrder) {
        _uiState.update { state ->
            val filtered = applyFilterAndSort(
                items = state.items,
                query = state.searchQuery,
                parentCategoryId = state.selectedParentCategoryId,
                subcategoryId = state.selectedSubcategoryId,
                sort = sortOrder,
                statusFilter = state.statusFilter,
                lowStockOnly = state.showLowStockOnly,
                reviewRequiredOnly = state.showReviewRequiredOnly
            )
            state.copy(sortOrder = sortOrder, filteredItems = filtered)
        }
    }

    fun setStatusFilter(statusFilter: ProductStatusFilter) {
        _uiState.update { state ->
            val filtered = applyFilterAndSort(
                items = state.items,
                query = state.searchQuery,
                parentCategoryId = state.selectedParentCategoryId,
                subcategoryId = state.selectedSubcategoryId,
                sort = state.sortOrder,
                statusFilter = statusFilter,
                lowStockOnly = state.showLowStockOnly,
                reviewRequiredOnly = state.showReviewRequiredOnly
            )
            state.copy(statusFilter = statusFilter, filteredItems = filtered)
        }
    }

    fun toggleLowStockFilter() {
        _uiState.update { state ->
            val newLowStock = !state.showLowStockOnly
            val filtered = applyFilterAndSort(
                items = state.items,
                query = state.searchQuery,
                parentCategoryId = state.selectedParentCategoryId,
                subcategoryId = state.selectedSubcategoryId,
                sort = state.sortOrder,
                statusFilter = state.statusFilter,
                lowStockOnly = newLowStock,
                reviewRequiredOnly = state.showReviewRequiredOnly
            )
            state.copy(showLowStockOnly = newLowStock, filteredItems = filtered)
        }
    }

    fun toggleReviewRequiredFilter() {
        _uiState.update { state ->
            val newReview = !state.showReviewRequiredOnly
            val filtered = applyFilterAndSort(
                items = state.items,
                query = state.searchQuery,
                parentCategoryId = state.selectedParentCategoryId,
                subcategoryId = state.selectedSubcategoryId,
                sort = state.sortOrder,
                statusFilter = state.statusFilter,
                lowStockOnly = state.showLowStockOnly,
                reviewRequiredOnly = newReview
            )
            state.copy(showReviewRequiredOnly = newReview, filteredItems = filtered)
        }
    }

    private fun applyFilterAndSort(
        items: List<ItemWithCategory>,
        query: String,
        parentCategoryId: Long?,
        subcategoryId: Long?,
        sort: ProductSortOrder,
        statusFilter: ProductStatusFilter,
        lowStockOnly: Boolean,
        reviewRequiredOnly: Boolean
    ): List<ItemWithCategory> {
        return items
            .asSequence()
            .filter { item ->
                when (statusFilter) {
                    ProductStatusFilter.ACTIVE_ONLY -> item.isActive
                    ProductStatusFilter.INACTIVE_ONLY -> !item.isActive
                    ProductStatusFilter.ALL -> true
                }
            }
            .filter { item ->
                if (query.isNotBlank()) {
                    // Global search across all categories and subcategories if query is present
                    true
                } else if (subcategoryId != null) {
                    item.categoryId == subcategoryId
                } else if (parentCategoryId != null) {
                    item.parentCategoryId == parentCategoryId
                } else {
                    true
                }
            }
            .filter { item ->
                if (!lowStockOnly) true else (item.currentStockQty != null && item.currentStockQty <= item.minStockAlert)
            }
            .filter { item ->
                if (!reviewRequiredOnly) true else item.isReviewRequired
            }
            .filter { item ->
                if (query.isBlank()) true else {
                    val q = query.trim().lowercase()
                    item.name.lowercase().contains(q) ||
                            (item.sku?.lowercase()?.contains(q) == true) ||
                            item.categoryName.lowercase().contains(q) ||
                            (item.parentCategoryName?.lowercase()?.contains(q) == true) ||
                            (item.description?.lowercase()?.contains(q) == true)
                }
            }
            .sortedWith { a, b ->
                when (sort) {
                    ProductSortOrder.NAME_ASC -> a.name.compareTo(b.name, ignoreCase = true)
                    ProductSortOrder.NAME_DESC -> b.name.compareTo(a.name, ignoreCase = true)
                    ProductSortOrder.STOCK_ASC -> (a.currentStockQty ?: Long.MAX_VALUE).compareTo(b.currentStockQty ?: Long.MAX_VALUE)
                    ProductSortOrder.STOCK_DESC -> (b.currentStockQty ?: -1L).compareTo(a.currentStockQty ?: -1L)
                    ProductSortOrder.PRICE_ASC -> (a.sellingPricePaise ?: Long.MAX_VALUE).compareTo(b.sellingPricePaise ?: Long.MAX_VALUE)
                    ProductSortOrder.PRICE_DESC -> (b.sellingPricePaise ?: -1L).compareTo(a.sellingPricePaise ?: -1L)
                    ProductSortOrder.RECENTLY_ADDED -> b.createdAt.compareTo(a.createdAt)
                }
            }
            .toList()
    }

    // ==========================================
    // Product Operations
    // ==========================================

    fun saveProduct(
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
        gstRatePercent: Double? = null,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = inventoryRepository.saveItem(
                id = id,
                categoryId = categoryId,
                parentCategoryId = parentCategoryId,
                name = name,
                sku = sku,
                description = description,
                unit = unit,
                costPricePaise = costPricePaise,
                sellingPricePaise = sellingPricePaise,
                initialStockQty = initialStockQty,
                minStockAlert = minStockAlert,
                isActive = isActive,
                isReviewRequired = isReviewRequired,
                sourceRawQuantity = sourceRawQuantity,
                sourceNotes = sourceNotes,
                hsnCode = hsnCode,
                gstRatePercent = gstRatePercent
            )

            result.fold(
                onSuccess = { savedId ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            successMessage = if (id == 0L) "Product created successfully." else "Product updated successfully."
                        )
                    }
                    if (id != 0L) {
                        loadProductDetails(savedId)
                    }
                    onSuccess()
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = error.message ?: "Failed to save product."
                        )
                    }
                }
            )
        }
    }

    fun toggleProductActive(itemId: Long) {
        viewModelScope.launch {
            val result = inventoryRepository.toggleItemActiveStatus(itemId)
            result.fold(
                onSuccess = { newStatus ->
                    loadProductDetails(itemId)
                    _uiState.update {
                        it.copy(
                            successMessage = if (newStatus) "Product marked active." else "Product marked inactive."
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(errorMessage = error.message ?: "Failed to change product status.")
                    }
                }
            )
        }
    }

    // ==========================================
    // Category Operations
    // ==========================================

    fun saveCategory(
        id: Long = 0L,
        parentCategoryId: Long? = null,
        name: String,
        description: String? = null,
        displayOrder: Int = 0,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = inventoryRepository.saveCategory(
                id = id,
                parentCategoryId = parentCategoryId,
                name = name,
                description = description,
                displayOrder = displayOrder
            )

            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            successMessage = if (id == 0L) "Category added successfully." else "Category updated successfully."
                        )
                    }
                    onSuccess()
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = error.message ?: "Failed to save category."
                        )
                    }
                }
            )
        }
    }

    fun deleteCategory(id: Long) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = inventoryRepository.deleteCategory(id)
            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            successMessage = "Category deleted successfully."
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = error.message ?: "Failed to delete category."
                        )
                    }
                }
            )
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, successMessage = null) }
    }
}
