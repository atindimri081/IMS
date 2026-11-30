package com.ims.mobile.presentation.inventory

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.ims.mobile.data.local.db.entity.StockMovementEntity
import com.ims.mobile.data.local.db.model.ItemWithCategory
import com.ims.mobile.data.local.db.model.StockReconciliationResult
import com.ims.mobile.presentation.theme.ReceivableDebitGreen
import com.ims.mobile.util.CurrencyUtils
import com.ims.mobile.util.QuantityUtils
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ProductDetailsScreen(
    item: ItemWithCategory?,
    movements: List<StockMovementEntity>,
    reconciliation: StockReconciliationResult? = null,
    isSubmittingMovement: Boolean = false,
    onBackClick: () -> Unit,
    onEditClick: (itemId: Long) -> Unit,
    onToggleActive: (itemId: Long) -> Unit,
    onAddStock: (quantityMilli: Long, notes: String?) -> Unit,
    onRemoveStock: (quantityMilli: Long, reason: String) -> Unit,
    onAdjustStock: (targetStockMilli: Long, reason: String?) -> Unit,
    onReconcileClick: () -> Unit = {},
    errorMessage: String? = null,
    successMessage: String? = null,
    onClearMessage: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    if (item == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            Text("Product not found.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    var showAddStockDialog by remember { mutableStateOf(false) }
    var showRemoveStockDialog by remember { mutableStateOf(false) }
    var showAdjustStockDialog by remember { mutableStateOf(false) }

    val isLowStock = item.currentStockQty != null && item.currentStockQty > 0L && item.currentStockQty <= item.minStockAlert
    val costPaise = item.costPricePaise
    val sellingPaise = item.sellingPricePaise
    val profitPerUnitPaise = if (sellingPaise != null) sellingPaise - costPaise else null
    val marginPercent = if (sellingPaise != null) CurrencyUtils.calculateMarginPercent(costPaise, sellingPaise) else null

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
            // Header Bar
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                    val hierarchyText = if (!item.parentCategoryName.isNullOrBlank()) {
                        "${item.parentCategoryName} • ${item.categoryName}"
                    } else {
                        item.categoryName
                    }
                    Text(
                        text = hierarchyText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                IconButton(
                    onClick = { onEditClick(item.id) },
                    modifier = Modifier
                        .size(44.dp)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Edit Product",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Notification Banners
            if (errorMessage != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.error.copy(alpha = 0.12f))
                        .border(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                        .padding(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onClearMessage, modifier = Modifier.size(24.dp)) {
                            Text("✕", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            if (successMessage != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(ReceivableDebitGreen.copy(alpha = 0.12f))
                        .border(1.dp, ReceivableDebitGreen.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                        .padding(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = successMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = ReceivableDebitGreen,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onClearMessage, modifier = Modifier.size(24.dp)) {
                            Text("✕", color = ReceivableDebitGreen)
                        }
                    }
                }
            }

            // Review Required Banner if applicable
            if (item.isReviewRequired) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(com.ims.mobile.presentation.theme.AppColors.current.warningContainer)
                        .border(1.dp, com.ims.mobile.presentation.theme.AppColors.current.warning.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .padding(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("⚠️", style = MaterialTheme.typography.titleMedium)
                        Column {
                            Text(
                                text = "Verification / Review Required",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = com.ims.mobile.presentation.theme.AppColors.current.warning
                            )
                            Text(
                                text = "This variant was marked 'check' or has unconfirmed figures in the catalogue.",
                                style = MaterialTheme.typography.bodySmall,
                                color = com.ims.mobile.presentation.theme.AppColors.current.secondaryText
                            )
                            if (!item.sourceRawQuantity.isNullOrBlank()) {
                                Text(
                                    text = "Original Raw Notation: ${item.sourceRawQuantity}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = com.ims.mobile.presentation.theme.AppColors.current.warning
                                )
                            }
                            if (!item.sourceNotes.isNullOrBlank()) {
                                Text(
                                    text = "Notes: ${item.sourceNotes}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = com.ims.mobile.presentation.theme.AppColors.current.secondaryText
                                )
                            }
                        }
                    }
                }
            }

            // Low Stock Warning Banner if applicable
            if (isLowStock) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.error.copy(alpha = 0.12f))
                        .border(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                        .padding(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(24.dp)
                        )
                        Column {
                            Text(
                                text = "Low Stock Alert",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = "Stock level (${QuantityUtils.formatQuantity(item.currentStockQty, item.unit)}) is at or below threshold (${QuantityUtils.formatQuantity(item.minStockAlert, item.unit)}).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            // Current Stock & Action Buttons Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp)),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    val isUnknownStock = item.currentStockQty == null || !item.sourceRawQuantity.isNullOrBlank()
                    val isOutOfStock = !isUnknownStock && (item.currentStockQty ?: 0L) <= 0L
                    val isLowStock = !isUnknownStock && !isOutOfStock && ((item.currentStockQty ?: 0L) <= item.minStockAlert)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Stock Balance",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val (statusText, statusBg, statusColor) = when {
                            isUnknownStock -> Triple(
                                "NEEDS COUNT",
                                com.ims.mobile.presentation.theme.AppColors.current.warningContainer,
                                com.ims.mobile.presentation.theme.AppColors.current.warning
                            )
                            isOutOfStock -> Triple(
                                "OUT OF STOCK",
                                com.ims.mobile.presentation.theme.AppColors.current.errorContainer,
                                com.ims.mobile.presentation.theme.AppColors.current.error
                            )
                            isLowStock -> Triple(
                                "LOW STOCK",
                                com.ims.mobile.presentation.theme.AppColors.current.errorContainer,
                                com.ims.mobile.presentation.theme.AppColors.current.error
                            )
                            else -> Triple(
                                "IN STOCK",
                                com.ims.mobile.presentation.theme.AppColors.current.successContainer,
                                com.ims.mobile.presentation.theme.AppColors.current.success
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(statusBg)
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = statusColor
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    val stockMainDisplay = when {
                        item.currentStockQty == null -> "Unknown / Pending Count"
                        isOutOfStock -> "0 ${item.unit}"
                        else -> QuantityUtils.formatQuantity(item.currentStockQty ?: 0L, item.unit)
                    }

                    Text(
                        text = stockMainDisplay,
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            isUnknownStock -> com.ims.mobile.presentation.theme.AppColors.current.warning
                            isLowStock || isOutOfStock -> com.ims.mobile.presentation.theme.AppColors.current.error
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = if (isUnknownStock) "Raw Catalogue Notation: ${item.sourceRawQuantity}"
                        else "Alert Threshold: ${QuantityUtils.formatQuantity(item.minStockAlert, item.unit)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    // Stock Actions Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { showAddStockDialog = true },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add")
                        }

                        Button(
                            onClick = { showRemoveStockDialog = true },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            ),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.Remove, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Remove")
                        }

                        OutlinedButton(
                            onClick = { showAdjustStockDialog = true },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.onSurface
                            )
                        ) {
                            Icon(Icons.Default.Sync, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Adjust")
                        }
                    }
                }
            }

            // Stock Reconciliation Status Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp)),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val isReconciled = reconciliation?.isReconciled ?: true
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (isReconciled) Icons.Default.CheckCircle else Icons.Default.Warning,
                            contentDescription = null,
                            tint = if (isReconciled) ReceivableDebitGreen else MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = if (isReconciled) "Stock Ledger Reconciled" else "Ledger Discrepancy Detected",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isReconciled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = if (isReconciled) {
                                    val formattedBalance = if (item.currentStockQty != null) QuantityUtils.formatQuantity(item.currentStockQty, item.unit) else "Unknown"
                                    "Cached balance matches sum of all movements ($formattedBalance)"
                                } else {
                                    val cachedStr = if (reconciliation?.cachedStock != null) QuantityUtils.formatQuantity(reconciliation.cachedStock, item.unit) else "Unknown"
                                    "Cached: $cachedStr | Movements sum: ${QuantityUtils.formatQuantity(reconciliation?.calculatedStock ?: 0L, item.unit)}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Pricing & Margins Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp)),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "Pricing & Margins",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Selling Price",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (sellingPaise != null) CurrencyUtils.formatPaise(sellingPaise) else "Price not set",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (sellingPaise != null) MaterialTheme.colorScheme.primary else com.ims.mobile.presentation.theme.AppColors.current.warning
                            )
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "Cost Price",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = CurrencyUtils.formatPaise(costPaise),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(MaterialTheme.colorScheme.outline)
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Estimated Profit / Margin",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (profitPerUnitPaise != null && marginPercent != null) {
                                "${CurrencyUtils.formatPaise(profitPerUnitPaise)} ($marginPercent%)"
                            } else {
                                "N/A (Price unset)"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (profitPerUnitPaise != null && profitPerUnitPaise >= 0L) ReceivableDebitGreen else if (profitPerUnitPaise != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Product Details Specification Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp)),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Item Details",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    DetailRow(label = "Category", value = item.categoryName)
                    DetailRow(label = "SKU / Code", value = item.sku ?: "—")
                    DetailRow(label = "Base Unit", value = item.unit)
                    DetailRow(label = "HSN / SAC Code", value = item.hsnCode ?: "Not Configured")
                    DetailRow(
                        label = "GST Rate",
                        value = item.gstRatePercent?.let { "$it%" } ?: "Unconfigured (Required for Invoicing)"
                    )

                    if (!item.description.isNullOrBlank()) {
                        DetailRow(label = "Description", value = item.description)
                    }

                    // Active Switch Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Active Status",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (item.isActive) "Active" else "Inactive",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (item.isActive) ReceivableDebitGreen else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Switch(
                                checked = item.isActive,
                                onCheckedChange = { onToggleActive(item.id) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                    checkedTrackColor = MaterialTheme.colorScheme.primary
                                )
                            )
                        }
                    }
                }
            }

            // Movement History Section
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Stock Movement History",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = "${movements.size} ${if (movements.size == 1) "entry" else "entries"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (movements.isEmpty()) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp)),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No stock movements recorded yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    movements.forEach { movement ->
                        StockMovementCard(
                            movement = movement,
                            unit = item.unit
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(60.dp))
        }
    }

    // ==========================================
    // Add Stock Dialog
    // ==========================================
    if (showAddStockDialog) {
        var addQtyStr by remember { mutableStateOf("") }
        var addNotes by remember { mutableStateOf("") }
        var error by remember { mutableStateOf<String?>(null) }

        val addQtyMilli = QuantityUtils.parseToMilliUnits(addQtyStr)
        val currentStock = item.currentStockQty ?: 0L
        val previewResult = if (addQtyMilli != null) currentStock + addQtyMilli else null

        AlertDialog(
            onDismissRequest = { showAddStockDialog = false },
            title = { Text("Add Stock", color = MaterialTheme.colorScheme.onSurface) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Current Stock: ${if (item.currentStockQty != null) QuantityUtils.formatQuantity(item.currentStockQty, item.unit) else "Unknown"}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = addQtyStr,
                        onValueChange = {
                            addQtyStr = it
                            error = null
                        },
                        label = { Text("Quantity to Add (${item.unit}) *") },
                        isError = error != null,
                        supportingText = error?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            focusedLabelColor = MaterialTheme.colorScheme.primary,
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                        )
                    )

                    if (previewResult != null) {
                        Text(
                            text = "New Balance: ${QuantityUtils.formatQuantity(previewResult, item.unit)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = ReceivableDebitGreen
                        )
                    }

                    OutlinedTextField(
                        value = addNotes,
                        onValueChange = { addNotes = it },
                        label = { Text("Notes / Source (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            focusedLabelColor = MaterialTheme.colorScheme.primary,
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                        )
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val qty = QuantityUtils.parseToMilliUnits(addQtyStr)
                        if (qty == null || qty <= 0L) {
                            error = "Enter a valid positive quantity"
                        } else {
                            showAddStockDialog = false
                            onAddStock(qty, addNotes.trim().ifBlank { null })
                        }
                    },
                    enabled = !isSubmittingMovement,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text("Add Stock")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddStockDialog = false }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurface)
                }
            },
            containerColor = MaterialTheme.colorScheme.surface
        )
    }

    // ==========================================
    // Remove Stock Dialog
    // ==========================================
    if (showRemoveStockDialog) {
        var removeQtyStr by remember { mutableStateOf("") }
        var selectedReason by remember { mutableStateOf("Damage / Breakage") }
        var customReason by remember { mutableStateOf("") }
        var error by remember { mutableStateOf<String?>(null) }
        var reasonMenuExpanded by remember { mutableStateOf(false) }

        val commonReasons = listOf(
            "Damage / Breakage",
            "Expired Goods",
            "Internal Store Use",
            "Spillage / Leakage",
            "Customer Return Loss",
            "Other"
        )

        val removeQtyMilli = QuantityUtils.parseToMilliUnits(removeQtyStr)
        val currentStock = item.currentStockQty ?: 0L
        val previewResult = if (removeQtyMilli != null) currentStock - removeQtyMilli else null

        AlertDialog(
            onDismissRequest = { showRemoveStockDialog = false },
            title = { Text("Remove Stock", color = MaterialTheme.colorScheme.onSurface) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Available Stock: ${if (item.currentStockQty != null) QuantityUtils.formatQuantity(item.currentStockQty, item.unit) else "Unknown"}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = removeQtyStr,
                        onValueChange = {
                            removeQtyStr = it
                            error = null
                        },
                        label = { Text("Quantity to Remove (${item.unit}) *") },
                        isError = error != null,
                        supportingText = error?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.error,
                            focusedLabelColor = MaterialTheme.colorScheme.error,
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                        )
                    )

                    if (previewResult != null) {
                        Text(
                            text = if (previewResult < 0L) {
                                "Cannot remove more than available stock!"
                            } else {
                                "New Balance: ${QuantityUtils.formatQuantity(previewResult, item.unit)}"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (previewResult < 0L) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                        )
                    }

                    // Reason selection
                    Column {
                        Text(
                            text = "Reason for Removal *",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                                .clickable { reasonMenuExpanded = true }
                                .padding(horizontal = 14.dp, vertical = 14.dp)
                        ) {
                            Text(selectedReason, color = MaterialTheme.colorScheme.onSurface)
                            DropdownMenu(
                                expanded = reasonMenuExpanded,
                                onDismissRequest = { reasonMenuExpanded = false }
                            ) {
                                commonReasons.forEach { r ->
                                    DropdownMenuItem(
                                        text = { Text(r, color = MaterialTheme.colorScheme.onSurface) },
                                        onClick = {
                                            selectedReason = r
                                            reasonMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    if (selectedReason == "Other") {
                        OutlinedTextField(
                            value = customReason,
                            onValueChange = { customReason = it },
                            label = { Text("Specify Reason") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                            )
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val qty = QuantityUtils.parseToMilliUnits(removeQtyStr)
                        if (qty == null || qty <= 0L) {
                            error = "Enter a valid positive quantity"
                        } else if (item.currentStockQty == null) {
                            error = "Cannot remove stock when stock is unknown. Perform a stock count first."
                        } else if (qty > item.currentStockQty) {
                            error = "Cannot remove more than current stock (${QuantityUtils.formatQuantity(item.currentStockQty, item.unit)})"
                        } else {
                            val finalReason = if (selectedReason == "Other") {
                                customReason.trim().ifBlank { "Other" }
                            } else {
                                selectedReason
                            }
                            showRemoveStockDialog = false
                            onRemoveStock(qty, finalReason)
                        }
                    },
                    enabled = !isSubmittingMovement,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Remove Stock")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRemoveStockDialog = false }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurface)
                }
            },
            containerColor = MaterialTheme.colorScheme.surface
        )
    }

    // ==========================================
    // Adjust Stock Dialog
    // ==========================================
    if (showAdjustStockDialog) {
        var targetStockStr by remember {
            mutableStateOf(if (item.currentStockQty != null) QuantityUtils.formatQuantity(item.currentStockQty) else "")
        }
        var adjustReason by remember { mutableStateOf("") }
        var error by remember { mutableStateOf<String?>(null) }

        val targetMilli = QuantityUtils.parseToMilliUnits(targetStockStr)
        val delta = if (targetMilli != null && item.currentStockQty != null) targetMilli - item.currentStockQty else null

        AlertDialog(
            onDismissRequest = { showAdjustStockDialog = false },
            title = { Text("Adjust Stock Count", color = MaterialTheme.colorScheme.onSurface) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Current Cached Stock: ${if (item.currentStockQty != null) QuantityUtils.formatQuantity(item.currentStockQty, item.unit) else "Unknown"}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = targetStockStr,
                        onValueChange = {
                            targetStockStr = it
                            error = null
                        },
                        label = { Text("Actual Physical Count (${item.unit}) *") },
                        isError = error != null,
                        supportingText = error?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            focusedLabelColor = MaterialTheme.colorScheme.primary,
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                        )
                    )

                    if (delta != null) {
                        val deltaText = if (delta > 0L) {
                            "+${QuantityUtils.formatQuantity(delta, item.unit)} (Increase)"
                        } else if (delta < 0L) {
                            "${QuantityUtils.formatQuantity(delta, item.unit)} (Decrease)"
                        } else {
                            "No change"
                        }
                        Text(
                            text = "Adjustment: $deltaText",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (delta >= 0L) ReceivableDebitGreen else MaterialTheme.colorScheme.error
                        )
                    } else if (targetMilli != null && item.currentStockQty == null) {
                        Text(
                            text = "Setting initial count to ${QuantityUtils.formatQuantity(targetMilli, item.unit)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = ReceivableDebitGreen
                        )
                    }

                    OutlinedTextField(
                        value = adjustReason,
                        onValueChange = { adjustReason = it },
                        label = { Text("Reason for Adjustment (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            focusedLabelColor = MaterialTheme.colorScheme.primary,
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                        )
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val target = QuantityUtils.parseToMilliUnits(targetStockStr)
                        if (target == null || target < 0L) {
                            error = "Enter a valid physical stock count"
                        } else if (item.currentStockQty != null && target == item.currentStockQty) {
                            error = "Physical count matches current stock count"
                        } else {
                            showAdjustStockDialog = false
                            onAdjustStock(target, adjustReason.trim().ifBlank { null })
                        }
                    },
                    enabled = !isSubmittingMovement,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text("Apply Adjustment")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAdjustStockDialog = false }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurface)
                }
            },
            containerColor = MaterialTheme.colorScheme.surface
        )
    }
}

@Composable
private fun StockMovementCard(
    movement: StockMovementEntity,
    unit: String,
    modifier: Modifier = Modifier
) {
    val isPositive = movement.quantityDelta > 0L
    val badgeLabel = when (movement.movementType) {
        "OPENING_STOCK" -> "Opening Stock"
        "STOCK_IN" -> "+ Stock In"
        "STOCK_OUT" -> "- Stock Out"
        "ADJUSTMENT_ADD" -> "+ Adjustment"
        "ADJUSTMENT_SUB" -> "- Adjustment"
        else -> movement.movementType
    }

    val badgeColor = when (movement.movementType) {
        "OPENING_STOCK" -> Color(0xFF0277BD)
        "STOCK_IN", "ADJUSTMENT_ADD" -> ReceivableDebitGreen
        "STOCK_OUT", "ADJUSTMENT_SUB" -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val badgeBg = when (movement.movementType) {
        "OPENING_STOCK" -> Color(0xFF0277BD).copy(alpha = 0.12f)
        "STOCK_IN", "ADJUSTMENT_ADD" -> ReceivableDebitGreen.copy(alpha = 0.12f)
        "STOCK_OUT", "ADJUSTMENT_SUB" -> MaterialTheme.colorScheme.error.copy(alpha = 0.12f)
        else -> MaterialTheme.colorScheme.surfaceVariant
    }

    val dateStr = remember(movement.createdAt) {
        val sdf = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
        sdf.format(Date(movement.createdAt))
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(badgeBg)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = badgeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = badgeColor
                    )
                }

                Text(
                    text = dateStr,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Balance: ${QuantityUtils.formatQuantity(movement.previousStock, unit)} → ${QuantityUtils.formatQuantity(movement.resultingStock, unit)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Text(
                    text = if (isPositive) "+${QuantityUtils.formatQuantity(movement.quantityDelta, unit)}"
                    else QuantityUtils.formatQuantity(movement.quantityDelta, unit),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = badgeColor
                )
            }

            if (!movement.notes.isNullOrBlank()) {
                Text(
                    text = "Note: ${movement.notes}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun DetailRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
