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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.ims.mobile.data.local.db.entity.CategoryEntity
import com.ims.mobile.data.local.db.entity.ParentCategoryEntity
import com.ims.mobile.data.local.db.model.ItemWithCategory
import com.ims.mobile.util.CurrencyUtils
import com.ims.mobile.util.QuantityUtils

@Composable
fun ProductFormScreen(
    itemId: Long?,
    existingItem: ItemWithCategory?,
    parentCategories: List<ParentCategoryEntity>,
    categories: List<CategoryEntity>,
    onBackClick: () -> Unit,
    onSaveProduct: (
        id: Long,
        categoryId: Long,
        parentCategoryId: Long?,
        name: String,
        sku: String?,
        description: String?,
        unit: String,
        costPricePaise: Long,
        sellingPricePaise: Long?,
        initialStockQty: Long?,
        minStockAlert: Long,
        isActive: Boolean,
        isReviewRequired: Boolean,
        sourceRawQuantity: String?,
        sourceNotes: String?,
        hsnCode: String?,
        gstRatePercent: Double?
    ) -> Unit,
    onQuickAddCategory: (() -> Unit)? = null,
    errorMessage: String? = null,
    modifier: Modifier = Modifier
) {
    val isEditMode = itemId != null && itemId > 0L

    var name by remember { mutableStateOf(existingItem?.name ?: "") }
    var selectedParentCategoryId by remember {
        mutableStateOf<Long?>(existingItem?.parentCategoryId ?: parentCategories.firstOrNull()?.id)
    }
    var selectedCategoryId by remember {
        mutableLongStateOf(existingItem?.categoryId ?: (categories.firstOrNull { it.parentCategoryId == selectedParentCategoryId }?.id ?: categories.firstOrNull()?.id ?: 0L))
    }
    var sku by remember { mutableStateOf(existingItem?.sku ?: "") }
    var description by remember { mutableStateOf(existingItem?.description ?: "") }
    var unit by remember { mutableStateOf(existingItem?.unit ?: "pcs") }
    var costPriceStr by remember {
        mutableStateOf(existingItem?.costPricePaise?.let { CurrencyUtils.formatForInput(it) } ?: "")
    }
    var sellingPriceStr by remember {
        mutableStateOf(existingItem?.sellingPricePaise?.let { CurrencyUtils.formatForInput(it) } ?: "")
    }
    var initialStockStr by remember {
        mutableStateOf(
            if (existingItem != null) {
                existingItem.currentStockQty?.let { QuantityUtils.formatQuantity(it) } ?: ""
            } else {
                "0"
            }
        )
    }
    var minStockAlertStr by remember {
        mutableStateOf(existingItem?.minStockAlert?.let { QuantityUtils.formatQuantity(it) } ?: "5")
    }
    var isActive by remember { mutableStateOf(existingItem?.isActive ?: true) }
    var isReviewRequired by remember { mutableStateOf(existingItem?.isReviewRequired ?: false) }
    var sourceRawQuantity by remember { mutableStateOf(existingItem?.sourceRawQuantity ?: "") }
    var sourceNotes by remember { mutableStateOf(existingItem?.sourceNotes ?: "") }
    var hsnCode by remember { mutableStateOf(existingItem?.hsnCode ?: "7318") }
    var selectedGstRate by remember { mutableStateOf<Double?>(existingItem?.gstRatePercent ?: 18.0) }
    var customGstRateText by remember { mutableStateOf("") }

    // Dropdown states
    var parentCategoryDropdownExpanded by remember { mutableStateOf(false) }
    var categoryDropdownExpanded by remember { mutableStateOf(false) }
    var unitDropdownExpanded by remember { mutableStateOf(false) }

    // Validation errors
    var nameError by remember { mutableStateOf<String?>(null) }
    var parentCategoryError by remember { mutableStateOf<String?>(null) }
    var categoryError by remember { mutableStateOf<String?>(null) }
    var costPriceError by remember { mutableStateOf<String?>(null) }
    var sellingPriceError by remember { mutableStateOf<String?>(null) }
    var initialStockError by remember { mutableStateOf<String?>(null) }
    var minStockError by remember { mutableStateOf<String?>(null) }

    val commonUnits = listOf("pcs", "set", "box", "pkt", "m", "kg", "g", "l")

    // Filter subcategories based on selected parent
    val filteredSubcategories = remember(selectedParentCategoryId, categories) {
        if (selectedParentCategoryId == null) {
            categories
        } else {
            categories.filter { it.parentCategoryId == selectedParentCategoryId }
        }
    }

    // If existingItem loads asynchronously
    LaunchedEffect(existingItem) {
        if (existingItem != null) {
            name = existingItem.name
            selectedParentCategoryId = existingItem.parentCategoryId
            selectedCategoryId = existingItem.categoryId
            sku = existingItem.sku ?: ""
            description = existingItem.description ?: ""
            unit = existingItem.unit
            costPriceStr = CurrencyUtils.formatForInput(existingItem.costPricePaise)
            sellingPriceStr = existingItem.sellingPricePaise?.let { CurrencyUtils.formatForInput(it) } ?: ""
            initialStockStr = existingItem.currentStockQty?.let { QuantityUtils.formatQuantity(it) } ?: ""
            minStockAlertStr = QuantityUtils.formatQuantity(existingItem.minStockAlert)
            isActive = existingItem.isActive
            isReviewRequired = existingItem.isReviewRequired
            sourceRawQuantity = existingItem.sourceRawQuantity ?: ""
            sourceNotes = existingItem.sourceNotes ?: ""
            hsnCode = existingItem.hsnCode ?: "7318"
            selectedGstRate = existingItem.gstRatePercent ?: 18.0
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBackClick, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = if (isEditMode) "Edit Product Variant" else "New Product Variant",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (isEditMode) "Update hierarchy, pricing and stock" else "Add a variant to parent category & subcategory",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Error banner
            if (errorMessage != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.error.copy(alpha = 0.12f))
                        .border(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                        .padding(12.dp)
                ) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            // Catalogue Hierarchy Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp)),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "Catalogue Hierarchy",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    // 1. Parent Category Selector
                    val selectedParentName = parentCategories.find { it.id == selectedParentCategoryId }?.name
                        ?: if (parentCategories.isNotEmpty()) "Select Parent Category" else "No Parent Categories"

                    Column {
                        Text(
                            text = "Parent Category *",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    1.dp,
                                    if (parentCategoryError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline,
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable { parentCategoryDropdownExpanded = true }
                                .padding(horizontal = 14.dp, vertical = 14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = selectedParentName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            DropdownMenu(
                                expanded = parentCategoryDropdownExpanded,
                                onDismissRequest = { parentCategoryDropdownExpanded = false }
                            ) {
                                parentCategories.forEach { parent ->
                                    DropdownMenuItem(
                                        text = { Text(parent.name, color = MaterialTheme.colorScheme.onSurface) },
                                        onClick = {
                                            selectedParentCategoryId = parent.id
                                            parentCategoryError = null
                                            parentCategoryDropdownExpanded = false

                                            // Automatically update/reset subcategory to match this parent
                                            val validSubs = categories.filter { it.parentCategoryId == parent.id }
                                            if (validSubs.none { it.id == selectedCategoryId }) {
                                                selectedCategoryId = validSubs.firstOrNull()?.id ?: 0L
                                            }
                                        }
                                    )
                                }
                            }
                        }
                        if (parentCategoryError != null) {
                            Text(
                                text = parentCategoryError!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(start = 4.dp, top = 2.dp)
                            )
                        }
                    }

                    // 2. Subcategory Selector (Filtered by Parent Category)
                    val selectedCategoryName = categories.find { it.id == selectedCategoryId }?.name
                        ?: if (filteredSubcategories.isNotEmpty()) "Select Subcategory" else "No Subcategories for this Parent"

                    Column {
                        Text(
                            text = "Subcategory * (Filtered by Parent Category)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    1.dp,
                                    if (categoryError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline,
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable { categoryDropdownExpanded = true }
                                .padding(horizontal = 14.dp, vertical = 14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = selectedCategoryName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            DropdownMenu(
                                expanded = categoryDropdownExpanded,
                                onDismissRequest = { categoryDropdownExpanded = false }
                            ) {
                                filteredSubcategories.forEach { cat ->
                                    DropdownMenuItem(
                                        text = { Text(cat.name, color = MaterialTheme.colorScheme.onSurface) },
                                        onClick = {
                                            selectedCategoryId = cat.id
                                            categoryError = null
                                            categoryDropdownExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                        if (categoryError != null) {
                            Text(
                                text = categoryError!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(start = 4.dp, top = 2.dp)
                            )
                        }
                    }

                    // 3. Product Variant / Name
                    OutlinedTextField(
                        value = name,
                        onValueChange = {
                            name = it
                            if (it.isNotBlank()) nameError = null
                        },
                        label = { Text("Product Variant / Size / Name * (e.g. 12x40, 1x100)") },
                        isError = nameError != null,
                        supportingText = nameError?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            focusedLabelColor = MaterialTheme.colorScheme.primary,
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                        )
                    )

                    // SKU / Code
                    OutlinedTextField(
                        value = sku,
                        onValueChange = { sku = it },
                        label = { Text("SKU / Item Code (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            focusedLabelColor = MaterialTheme.colorScheme.primary,
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                        )
                    )

                    // Description
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Description / Notes (Optional)") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            focusedLabelColor = MaterialTheme.colorScheme.primary,
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                        )
                    )
                }
            }

            // Pricing & Stock Unit Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp)),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "Pricing & Stock Unit",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    // Unit of measurement
                    Column {
                        Text(
                            text = "Stock Unit *",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                                .clickable { unitDropdownExpanded = true }
                                .padding(horizontal = 14.dp, vertical = 14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = unit,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            DropdownMenu(
                                expanded = unitDropdownExpanded,
                                onDismissRequest = { unitDropdownExpanded = false }
                            ) {
                                commonUnits.forEach { u ->
                                    DropdownMenuItem(
                                        text = { Text(u, color = MaterialTheme.colorScheme.onSurface) },
                                        onClick = {
                                            unit = u
                                            unitDropdownExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Cost Price & Selling Price Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = sellingPriceStr,
                            onValueChange = {
                                sellingPriceStr = it
                                sellingPriceError = null
                            },
                            label = { Text("Selling Price (₹) *") },
                            isError = sellingPriceError != null,
                            supportingText = sellingPriceError?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                focusedLabelColor = MaterialTheme.colorScheme.primary,
                                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                            )
                        )

                        OutlinedTextField(
                            value = costPriceStr,
                            onValueChange = {
                                costPriceStr = it
                                costPriceError = null
                            },
                            label = { Text("Cost Price (₹)") },
                            isError = costPriceError != null,
                            supportingText = costPriceError?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                focusedLabelColor = MaterialTheme.colorScheme.primary,
                                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                            )
                        )
                    }

                    // Profit Margin Preview
                    val costP = CurrencyUtils.parseRupeesToPaise(costPriceStr) ?: 0L
                    val sellP = CurrencyUtils.parseRupeesToPaise(sellingPriceStr) ?: 0L
                    val margin = CurrencyUtils.calculateMarginPercent(costP, sellP)
                    if (margin != null) {
                        Text(
                            text = "Estimated Margin: $margin%",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // GST & Taxation Configuration Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp)),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "GST & Taxation Details",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    // HSN Code
                    OutlinedTextField(
                        value = hsnCode,
                        onValueChange = { hsnCode = it },
                        label = { Text("HSN / SAC Code") },
                        placeholder = { Text("e.g. 7318 or 8480") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            focusedLabelColor = MaterialTheme.colorScheme.primary,
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                        )
                    )

                    // GST Rate Selection
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "GST Rate (Standard Mould Parts: 18%)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        val standardRates = listOf(
                            null to "Unset",
                            0.0 to "0% (Exempt)",
                            5.0 to "5%",
                            12.0 to "12%",
                            18.0 to "18%",
                            28.0 to "28%"
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            standardRates.forEach { (rateVal, label) ->
                                val isSelected = selectedGstRate == rateVal
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            if (isSelected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                        )
                                        .clickable { selectedGstRate = rateVal }
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                        else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    // Price with GST Preview
                    val currentSellingPaise = CurrencyUtils.parseRupeesToPaise(sellingPriceStr)
                    if (currentSellingPaise != null && currentSellingPaise > 0L) {
                        val gstPercent = selectedGstRate
                        val gstPaise = if (gstPercent != null) {
                            Math.round(currentSellingPaise * gstPercent / 100.0)
                        } else null
                        val inclusivePaise = if (gstPaise != null) currentSellingPaise + gstPaise else null

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                                .padding(12.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Price Calculation (GST-Exclusive Basis):",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Base Rate: ${CurrencyUtils.formatPaise(currentSellingPaise)} (excl. GST)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (gstPercent != null && gstPaise != null && inclusivePaise != null) {
                                    Text(
                                        text = "GST ($gstPercent%): + ${CurrencyUtils.formatPaise(gstPaise)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "Total Selling Price: ${CurrencyUtils.formatPaise(inclusivePaise)} (incl. GST)",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                } else {
                                    Text(
                                        text = "⚠️ GST rate is unconfigured. Invoices will require GST configuration before billing.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Stock Tracking & Review Flag Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp)),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "Stock Tracking & Quality Review",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Initial Stock (Only editable in creation mode)
                        OutlinedTextField(
                            value = initialStockStr,
                            onValueChange = {
                                if (!isEditMode) {
                                    initialStockStr = it
                                    initialStockError = null
                                }
                            },
                            enabled = !isEditMode,
                            label = { Text(if (isEditMode) "Current Stock ($unit)" else "Initial Stock ($unit)") },
                            isError = initialStockError != null,
                            supportingText = {
                                if (initialStockError != null) {
                                    Text(initialStockError!!, color = MaterialTheme.colorScheme.error)
                                } else if (isEditMode) {
                                    Text("Adjust via Stock Movements", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                focusedLabelColor = MaterialTheme.colorScheme.primary,
                                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                            )
                        )

                        // Low Stock Threshold
                        OutlinedTextField(
                            value = minStockAlertStr,
                            onValueChange = {
                                minStockAlertStr = it
                                minStockError = null
                            },
                            label = { Text("Low Stock Alert ($unit)") },
                            isError = minStockError != null,
                            supportingText = minStockError?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                focusedLabelColor = MaterialTheme.colorScheme.primary,
                                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                            )
                        )
                    }

                    // Review Required Switch (Entries marked "check")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Verification / Review Required",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Flag variant if marked 'check' or requires price/quantity audit",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = isReviewRequired,
                            onCheckedChange = { isReviewRequired = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color(0xFFE65100),
                                checkedTrackColor = Color(0xFFE65100).copy(alpha = 0.5f)
                            )
                        )
                    }

                    // Source Raw Quantity notation (e.g. 12+17) if applicable
                    if (isReviewRequired || sourceRawQuantity.isNotBlank()) {
                        OutlinedTextField(
                            value = sourceRawQuantity,
                            onValueChange = { sourceRawQuantity = it },
                            label = { Text("Source Raw Notation (e.g. 12+17)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color(0xFFE65100),
                                focusedLabelColor = Color(0xFFE65100)
                            )
                        )
                    }

                    // Active Switch
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Active Variant",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Inactive variants are hidden from quick sales and billing",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = isActive,
                            onCheckedChange = { isActive = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MaterialTheme.colorScheme.primary,
                                checkedTrackColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        )
                    }
                }
            }

            // Save & Cancel Buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onBackClick,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Cancel")
                }

                Button(
                    onClick = {
                        var isValid = true

                        if (name.trim().isBlank()) {
                            nameError = "Product variant name is required."
                            isValid = false
                        }

                        if (selectedParentCategoryId == null || selectedParentCategoryId == 0L) {
                            parentCategoryError = "Please select a parent category."
                            isValid = false
                        }

                        if (selectedCategoryId <= 0L) {
                            categoryError = "Please select a valid subcategory."
                            isValid = false
                        } else {
                            val selectedCat = categories.find { it.id == selectedCategoryId }
                            if (selectedCat != null && selectedCat.parentCategoryId != null && selectedCat.parentCategoryId != selectedParentCategoryId) {
                                categoryError = "Selected subcategory does not belong to the selected parent category."
                                isValid = false
                            }
                        }

                        val costPPaise = if (costPriceStr.isNotBlank()) {
                            val parsed = CurrencyUtils.parseRupeesToPaise(costPriceStr)
                            if (parsed == null || parsed < 0L) {
                                costPriceError = "Enter a valid positive cost price."
                                isValid = false
                                0L
                            } else parsed
                        } else 0L

                        val sellPPaise: Long? = if (sellingPriceStr.isNotBlank()) {
                            val parsed = CurrencyUtils.parseRupeesToPaise(sellingPriceStr)
                            if (parsed == null || parsed < 0L) {
                                sellingPriceError = "Enter a valid positive selling price."
                                isValid = false
                                null
                            } else parsed
                        } else null

                        val initialStockMilli: Long? = if (initialStockStr.isNotBlank()) {
                            val parsed = QuantityUtils.parseToMilliUnits(initialStockStr)
                            if (parsed == null || parsed < 0L) {
                                initialStockError = "Enter a valid non-negative initial stock."
                                isValid = false
                                null
                            } else parsed
                        } else null

                        val minAlertMilli: Long = if (minStockAlertStr.isNotBlank()) {
                            val parsed = QuantityUtils.parseToMilliUnits(minStockAlertStr)
                            if (parsed == null || parsed < 0L) {
                                minStockError = "Enter a valid non-negative threshold."
                                isValid = false
                                5000L
                            } else parsed
                        } else 5000L

                        if (isValid) {
                            onSaveProduct(
                                itemId ?: 0L,
                                selectedCategoryId,
                                selectedParentCategoryId,
                                name.trim(),
                                sku.trim().ifBlank { null },
                                description.trim().ifBlank { null },
                                unit.trim().ifBlank { "pcs" },
                                costPPaise,
                                sellPPaise,
                                initialStockMilli,
                                minAlertMilli,
                                isActive,
                                isReviewRequired,
                                sourceRawQuantity.trim().ifBlank { null },
                                sourceNotes.trim().ifBlank { null },
                                hsnCode.trim().ifBlank { null },
                                selectedGstRate
                            )
                        }
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text(if (isEditMode) "Save Changes" else "Create Variant")
                }
            }
        }
    }
}
