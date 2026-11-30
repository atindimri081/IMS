package com.ims.mobile.presentation.screens

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import com.ims.mobile.presentation.inventory.CategoryManagementScreen
import com.ims.mobile.presentation.inventory.InventorySubScreen
import com.ims.mobile.presentation.inventory.InventoryViewModel
import com.ims.mobile.presentation.inventory.ProductDetailsScreen
import com.ims.mobile.presentation.inventory.ProductFormScreen
import com.ims.mobile.presentation.inventory.ProductListScreen

@Composable
fun InventoryScreen(
    categoriesCount: Long = 0L,
    itemsCount: Long = 0L,
    viewModel: InventoryViewModel = hiltViewModel(),
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()

    // Handle system back navigation when inside sub-screens or drilled down
    BackHandler(
        enabled = uiState.currentSubScreen !is InventorySubScreen.ProductList ||
                uiState.selectedSubcategoryId != null ||
                uiState.selectedParentCategoryId != null
    ) {
        viewModel.navigateBack()
    }

    when (val subScreen = uiState.currentSubScreen) {
        is InventorySubScreen.ProductList -> {
            ProductListScreen(
                items = uiState.filteredItems,
                allItems = uiState.items,
                parentCategories = uiState.parentCategories,
                selectedParentCategoryId = uiState.selectedParentCategoryId,
                allCategories = uiState.categories,
                selectedSubcategoryId = uiState.selectedSubcategoryId,
                searchQuery = uiState.searchQuery,
                sortOrder = uiState.sortOrder,
                statusFilter = uiState.statusFilter,
                showLowStockOnly = uiState.showLowStockOnly,
                showReviewRequiredOnly = uiState.showReviewRequiredOnly,
                reviewRequiredCount = uiState.reviewRequiredCount,
                onSearchChange = viewModel::setSearchQuery,
                onParentCategorySelect = viewModel::selectParentCategory,
                onSubcategorySelect = viewModel::selectSubcategory,
                onSortChange = viewModel::setSortOrder,
                onStatusFilterChange = viewModel::setStatusFilter,
                onToggleLowStock = viewModel::toggleLowStockFilter,
                onToggleReviewRequired = viewModel::toggleReviewRequiredFilter,
                onProductClick = { itemId ->
                    viewModel.navigateTo(InventorySubScreen.ProductDetails(itemId))
                },
                onAddProductClick = {
                    viewModel.navigateTo(InventorySubScreen.ProductForm(null))
                },
                onManageCategoriesClick = {
                    viewModel.navigateTo(InventorySubScreen.CategoryManagement)
                },
                modifier = modifier
            )
        }

        is InventorySubScreen.ProductDetails -> {
            ProductDetailsScreen(
                item = uiState.selectedItem,
                movements = uiState.productMovements,
                reconciliation = uiState.stockReconciliationResult,
                isSubmittingMovement = uiState.isSubmittingMovement,
                onBackClick = viewModel::navigateBack,
                onEditClick = { itemId ->
                    viewModel.navigateTo(InventorySubScreen.ProductForm(itemId))
                },
                onToggleActive = viewModel::toggleProductActive,
                onAddStock = { qty, notes ->
                    uiState.selectedItem?.let { viewModel.addStock(it.id, qty, notes) }
                },
                onRemoveStock = { qty, reason ->
                    uiState.selectedItem?.let { viewModel.removeStock(it.id, qty, reason) }
                },
                onAdjustStock = { target, reason ->
                    uiState.selectedItem?.let { viewModel.adjustStock(it.id, target, reason) }
                },
                onReconcileClick = viewModel::reconcileCurrentProduct,
                errorMessage = uiState.errorMessage,
                successMessage = uiState.successMessage,
                onClearMessage = viewModel::clearMessages,
                modifier = modifier
            )
        }

        is InventorySubScreen.ProductForm -> {
            ProductFormScreen(
                itemId = subScreen.itemId,
                existingItem = uiState.selectedItem,
                parentCategories = uiState.parentCategories,
                categories = uiState.activeCategories,
                onBackClick = viewModel::navigateBack,
                onSaveProduct = { id, catId, parentCatId, name, sku, desc, unit, costP, sellP, initialStock, minAlert, isActive, isReviewRequired, rawQty, notes, hsn, gstRate ->
                    viewModel.saveProduct(
                        id = id,
                        categoryId = catId,
                        parentCategoryId = parentCatId,
                        name = name,
                        sku = sku,
                        description = desc,
                        unit = unit,
                        costPricePaise = costP,
                        sellingPricePaise = sellP,
                        initialStockQty = initialStock,
                        minStockAlert = minAlert,
                        isActive = isActive,
                        isReviewRequired = isReviewRequired,
                        sourceRawQuantity = rawQty,
                        sourceNotes = notes,
                        hsnCode = hsn,
                        gstRatePercent = gstRate,
                        onSuccess = {
                            viewModel.navigateBack()
                        }
                    )
                },
                errorMessage = uiState.errorMessage,
                modifier = modifier
            )
        }

        is InventorySubScreen.CategoryManagement -> {
            CategoryManagementScreen(
                categories = uiState.categories,
                onBackClick = viewModel::navigateBack,
                onSaveCategory = { id, name, desc ->
                    viewModel.saveCategory(id = id, name = name, description = desc)
                },
                onDeleteCategory = viewModel::deleteCategory,
                errorMessage = uiState.errorMessage,
                successMessage = uiState.successMessage,
                onClearMessage = viewModel::clearMessages,
                modifier = modifier
            )
        }
    }
}
