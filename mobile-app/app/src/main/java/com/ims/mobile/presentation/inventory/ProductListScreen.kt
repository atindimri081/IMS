package com.ims.mobile.presentation.inventory

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ims.mobile.data.local.db.entity.ParentCategoryEntity
import com.ims.mobile.data.local.db.model.CategoryWithCount
import com.ims.mobile.data.local.db.model.ItemWithCategory
import com.ims.mobile.presentation.components.EmptyStateView
import com.ims.mobile.presentation.theme.AppColors
import com.ims.mobile.util.CurrencyUtils
import com.ims.mobile.util.QuantityUtils

@Composable
fun ProductListScreen(
    items: List<ItemWithCategory>,
    allItems: List<ItemWithCategory> = items,
    parentCategories: List<ParentCategoryEntity>,
    selectedParentCategoryId: Long?,
    allCategories: List<CategoryWithCount>,
    selectedSubcategoryId: Long?,
    searchQuery: String,
    sortOrder: ProductSortOrder,
    statusFilter: ProductStatusFilter,
    showLowStockOnly: Boolean,
    showReviewRequiredOnly: Boolean,
    reviewRequiredCount: Int,
    onSearchChange: (String) -> Unit,
    onParentCategorySelect: (Long?) -> Unit,
    onSubcategorySelect: (Long?) -> Unit,
    onSortChange: (ProductSortOrder) -> Unit,
    onStatusFilterChange: (ProductStatusFilter) -> Unit,
    onToggleLowStock: () -> Unit,
    onToggleReviewRequired: () -> Unit,
    onProductClick: (itemId: Long) -> Unit,
    onAddProductClick: () -> Unit,
    onManageCategoriesClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var sortMenuExpanded by remember { mutableStateOf(false) }

    val lowStockCount = allItems.count { it.currentStockQty != null && it.currentStockQty > 0L && it.currentStockQty <= it.minStockAlert }
    val selectedParent = parentCategories.firstOrNull { it.id == selectedParentCategoryId }

    // Subcategories for selected parent folder, naturally sorted (e.g. 1 mm, 1.5 mm, 1.8 mm, 2 mm ... 20 mm, 25 mm)
    val subcategoriesForSelectedParent = remember(selectedParentCategoryId, allCategories, allItems) {
        if (selectedParentCategoryId == null) {
            emptyList()
        } else {
            allCategories.filter { cat ->
                allItems.any { it.categoryId == cat.id && it.parentCategoryId == selectedParentCategoryId } ||
                        cat.name.contains(selectedParent?.name ?: "", ignoreCase = true)
            }.sortedWith(compareBy<CategoryWithCount> { cat ->
                val clean = cat.name.replace("(?i)mm".toRegex(), "").trim()
                clean.toDoubleOrNull() ?: Double.MAX_VALUE
            }.thenBy { it.name })
        }
    }

    val selectedSubcategory = subcategoriesForSelectedParent.firstOrNull { it.id == selectedSubcategoryId }
    val isSearching = searchQuery.isNotBlank()
    val isAlertMode = showLowStockOnly || showReviewRequiredOnly

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (selectedParent != null && !isSearching && !isAlertMode) selectedParent.name else "Inventory Folders",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (selectedParent != null && !isSearching && !isAlertMode) {
                            val count = items.size
                            "${subcategoriesForSelectedParent.size} types / sizes • $count products"
                        } else {
                            "${parentCategories.size} folders • ${allItems.size} total variants"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Category management button
                OutlinedButton(
                    onClick = onManageCategoriesClick,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Category,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Categories",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Search Bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = {
                    Text(
                        if (selectedParent != null) "Search in ${selectedParent.name}..." else "Search catalogue products...",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Clear",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                )
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Quick Alert Filters (Low stock / Review)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Review Required Filter Chip
                if (reviewRequiredCount > 0) {
                    val reviewBg = AppColors.current.warningContainer
                    val reviewBorder = AppColors.current.warning.copy(alpha = 0.5f)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (showReviewRequiredOnly) reviewBg else MaterialTheme.colorScheme.surface)
                            .border(
                                1.dp,
                                if (showReviewRequiredOnly) reviewBorder else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                                RoundedCornerShape(8.dp)
                            )
                            .clickable { onToggleReviewRequired() }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = if (showReviewRequiredOnly) AppColors.current.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Review (${reviewRequiredCount})",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (showReviewRequiredOnly) FontWeight.Bold else FontWeight.Normal,
                                color = if (showReviewRequiredOnly) AppColors.current.warning else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // Low Stock Filter Toggle Chip
                if (lowStockCount > 0) {
                    val alertBg = MaterialTheme.colorScheme.error.copy(alpha = 0.12f)
                    val alertBorder = MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (showLowStockOnly) alertBg else MaterialTheme.colorScheme.surface)
                            .border(
                                1.dp,
                                if (showLowStockOnly) alertBorder else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                                RoundedCornerShape(8.dp)
                            )
                            .clickable { onToggleLowStock() }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Low Stock (${lowStockCount})",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (showLowStockOnly) FontWeight.Bold else FontWeight.Normal,
                                color = if (showLowStockOnly) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // Sort Dropdown Button
                Box {
                    OutlinedButton(
                        onClick = { sortMenuExpanded = true },
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.FilterList,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = sortOrder.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    DropdownMenu(
                        expanded = sortMenuExpanded,
                        onDismissRequest = { sortMenuExpanded = false }
                    ) {
                        ProductSortOrder.entries.forEach { sort ->
                            DropdownMenuItem(
                                text = { Text(sort.label, style = MaterialTheme.typography.bodyMedium) },
                                onClick = {
                                    onSortChange(sort)
                                    sortMenuExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // =========================================================================
            // NAVIGATION STATE 1: INSIDE A FOLDER (Category Selected)
            // Displays Folder Title with Back button, Dropdown Slicer, and Respected Products
            // =========================================================================
            if (selectedParent != null && !isSearching && !isAlertMode) {
                // Folder Navigation Bar & Breadcrumb
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        .clickable { onParentCategorySelect(null) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to All Folders",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "All Folders",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = " / ${selectedParent.name}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // TYPE SLICER DROPDOWN (Replaces messy horizontal small tabs)
                if (subcategoriesForSelectedParent.isNotEmpty()) {
                    TypeSlicerDropdown(
                        parentCategoryName = selectedParent.name,
                        subcategories = subcategoriesForSelectedParent,
                        selectedSubcategoryId = selectedSubcategoryId,
                        totalItemsInParent = allItems.count { it.parentCategoryId == selectedParent.id },
                        onSubcategorySelect = onSubcategorySelect
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }

                // Respected Products List for this folder
                if (items.isEmpty()) {
                    EmptyStateView(
                        icon = Icons.Outlined.Inventory2,
                        title = "No Products in this Type",
                        description = if (selectedSubcategory != null) {
                            "No product variants found for type ${selectedSubcategory.name}."
                        } else {
                            "No product variants in this folder yet."
                        },
                        actionLabel = if (selectedSubcategory != null) "Show All Types" else "Add Product",
                        onActionClick = {
                            if (selectedSubcategory != null) {
                                onSubcategorySelect(null)
                            } else {
                                onAddProductClick()
                            }
                        }
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(items, key = { it.id }) { item ->
                            ProductCard(
                                item = item,
                                onClick = { onProductClick(item.id) }
                            )
                        }
                        item {
                            Spacer(modifier = Modifier.height(72.dp))
                        }
                    }
                }
            }
            // =========================================================================
            // NAVIGATION STATE 2: SEARCH OR ALERT MODE ACTIVE
            // Displays matching items across the catalogue with their parent folder badge
            // =========================================================================
            else if (isSearching || isAlertMode) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isSearching) "Search Results (${items.size})" else "Filtered Items (${items.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    TextButton(onClick = {
                        onSearchChange("")
                        if (showLowStockOnly) onToggleLowStock()
                        if (showReviewRequiredOnly) onToggleReviewRequired()
                    }) {
                        Text("Reset to Folders", style = MaterialTheme.typography.labelSmall)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (items.isEmpty()) {
                    EmptyStateView(
                        icon = Icons.Outlined.Inventory2,
                        title = "No Matching Products",
                        description = if (isSearching) "No products match \"$searchQuery\"." else "No products found for the selected filter.",
                        actionLabel = "Clear Search",
                        onActionClick = {
                            onSearchChange("")
                            if (showLowStockOnly) onToggleLowStock()
                            if (showReviewRequiredOnly) onToggleReviewRequired()
                        }
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(items, key = { it.id }) { item ->
                            ProductCard(
                                item = item,
                                onClick = { onProductClick(item.id) }
                            )
                        }
                        item {
                            Spacer(modifier = Modifier.height(72.dp))
                        }
                    }
                }
            }
            // =========================================================================
            // NAVIGATION STATE 3: ROOT FOLDER VIEW (Default Browsing)
            // Displays ONLY the Nested Folder Cards. Zero loose products scrolling below!
            // =========================================================================
            else {
                Text(
                    text = "Select a Product Folder",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(8.dp))

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(parentCategories, key = { it.id }) { parent ->
                        val subCount = allCategories.count { cat ->
                            allItems.any { it.categoryId == cat.id && it.parentCategoryId == parent.id } ||
                                    cat.name.contains(parent.name, ignoreCase = true)
                        }
                        val variantCount = allItems.count { it.parentCategoryId == parent.id }

                        ParentCategoryFolderCard(
                            parent = parent,
                            subcategoriesCount = subCount,
                            variantsCount = variantCount,
                            onClick = { onParentCategorySelect(parent.id) }
                        )
                    }

                    item {
                        Spacer(modifier = Modifier.height(72.dp))
                    }
                }
            }
        }

        // Floating Action Button to Add Product
        FloatingActionButton(
            onClick = onAddProductClick,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shape = CircleShape
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = "Add Product Variant"
            )
        }
    }
}

/**
 * Clean Dropdown Slicer for filtering product types/sizes within a folder.
 * Replaces messy small horizontal scrolling tabs with a compact, structured dropdown.
 */
@Composable
fun TypeSlicerDropdown(
    parentCategoryName: String,
    subcategories: List<CategoryWithCount>,
    selectedSubcategoryId: Long?,
    totalItemsInParent: Int,
    onSubcategorySelect: (Long?) -> Unit,
    modifier: Modifier = Modifier
) {
    var dropdownExpanded by remember { mutableStateOf(false) }
    val selectedSubcategory = subcategories.firstOrNull { it.id == selectedSubcategoryId }

    val displayText = if (selectedSubcategory != null) {
        "Type: ${selectedSubcategory.name} (${selectedSubcategory.itemCount} items)"
    } else {
        "All Types / Sizes ($totalItemsInParent items)"
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = if (selectedSubcategory != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                    shape = RoundedCornerShape(10.dp)
                )
                .clickable { dropdownExpanded = true },
            shape = RoundedCornerShape(10.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (selectedSubcategory != null) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                } else {
                    MaterialTheme.colorScheme.surface
                }
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.FilterList,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "Filter Type / Size (Slicer)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = displayText,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (selectedSubcategory != null) {
                        IconButton(
                            onClick = { onSubcategorySelect(null) },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Clear Slicer Filter",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = "Expand Slicer",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            DropdownMenu(
                expanded = dropdownExpanded,
                onDismissRequest = { dropdownExpanded = false },
                modifier = Modifier
                    .fillMaxWidth(0.9f)
                    .background(MaterialTheme.colorScheme.surface)
            ) {
                // "All Types / Sizes" item
                DropdownMenuItem(
                    text = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "All Types / Sizes ($totalItemsInParent items)",
                                fontWeight = if (selectedSubcategoryId == null) FontWeight.Bold else FontWeight.Normal,
                                color = if (selectedSubcategoryId == null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                            if (selectedSubcategoryId == null) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    },
                    onClick = {
                        onSubcategorySelect(null)
                        dropdownExpanded = false
                    }
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                // List of all subcategories/diameters
                subcategories.forEach { cat ->
                    val isSelected = selectedSubcategoryId == cat.id
                    DropdownMenuItem(
                        text = {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${cat.name} (${cat.itemCount} items)",
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        },
                        onClick = {
                            onSubcategorySelect(cat.id)
                            dropdownExpanded = false
                        }
                    )
                }
            }
        }
    }
}

/**
 * Authentic Nested Folder Card for the Root Inventory View.
 * Displays each category as a clean, tactile folder.
 */
@Composable
fun ParentCategoryFolderCard(
    parent: ParentCategoryEntity,
    subcategoriesCount: Int,
    variantsCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Folder Icon Box
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Folder,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp)
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = parent.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!parent.description.isNullOrBlank()) {
                    Text(
                        text = parent.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "$subcategoriesCount Types / Sizes • $variantsCount Products",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
                contentDescription = "Open Folder",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
fun ProductCard(
    item: ItemWithCategory,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isUnknownStock = item.currentStockQty == null || !item.sourceRawQuantity.isNullOrBlank()
    val isOutOfStock = !isUnknownStock && (item.currentStockQty ?: 0L) <= 0L
    val isLowStock = !isUnknownStock && !isOutOfStock && ((item.currentStockQty ?: 0L) <= item.minStockAlert)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Icon
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        when {
                            item.isReviewRequired || isUnknownStock -> AppColors.current.warningContainer
                            isOutOfStock -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            isLowStock -> MaterialTheme.colorScheme.error.copy(alpha = 0.12f)
                            else -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Inventory2,
                    contentDescription = null,
                    tint = when {
                        item.isReviewRequired || isUnknownStock -> AppColors.current.warning
                        isOutOfStock -> MaterialTheme.colorScheme.onSurfaceVariant
                        isLowStock -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.primary
                    },
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Details
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )

                    // Review Required Badge
                    if (item.isReviewRequired) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(AppColors.current.warningContainer)
                                .border(1.dp, AppColors.current.warning.copy(alpha = 0.35f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "Review",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = AppColors.current.warning
                            )
                        }
                    }

                    if (!item.isActive) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "Inactive",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                // Hierarchy display: Type / Subcategory tag
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = item.categoryName,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    if (!item.sku.isNullOrBlank()) {
                        Text(
                            text = "SKU: ${item.sku}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            // Pricing & Stock
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = when {
                        item.sellingPricePaise != null -> CurrencyUtils.formatPaise(item.sellingPricePaise)
                        else -> "Price unset"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (item.sellingPricePaise != null) MaterialTheme.colorScheme.primary else AppColors.current.warning
                )

                Spacer(modifier = Modifier.height(3.dp))

                // Stock Badge: Distinguish Unknown / Out of Stock / Low Stock / In Stock
                val (stockText, stockBg, stockColor) = when {
                    isUnknownStock -> Triple(
                        if (!item.sourceRawQuantity.isNullOrBlank()) item.sourceRawQuantity else "Unknown",
                        AppColors.current.warningContainer,
                        AppColors.current.warning
                    )
                    isOutOfStock -> Triple(
                        "0 pcs",
                        MaterialTheme.colorScheme.surfaceVariant,
                        MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    isLowStock -> Triple(
                        "${QuantityUtils.formatQuantity(item.currentStockQty ?: 0L, item.unit)} (Low)",
                        MaterialTheme.colorScheme.error.copy(alpha = 0.15f),
                        MaterialTheme.colorScheme.error
                    )
                    else -> Triple(
                        QuantityUtils.formatQuantity(item.currentStockQty ?: 0L, item.unit),
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        MaterialTheme.colorScheme.onSurface
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(stockBg)
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = stockText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = stockColor
                    )
                }
            }
        }
    }
}
