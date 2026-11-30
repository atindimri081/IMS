package com.ims.mobile.presentation.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.ims.mobile.data.local.db.model.BalanceAuditResult
import com.ims.mobile.presentation.ledger.AddLedgerEntryDialog
import com.ims.mobile.presentation.ledger.CustomerPaymentCard
import com.ims.mobile.presentation.ledger.LedgerTab
import com.ims.mobile.presentation.ledger.LedgerTransactionCard
import com.ims.mobile.presentation.ledger.LedgerTypeFilter
import com.ims.mobile.presentation.ledger.LedgerViewModel
import com.ims.mobile.presentation.ledger.RecordPaymentDialog
import com.ims.mobile.presentation.ledger.ReverseTransactionDialog
import com.ims.mobile.presentation.ledger.formatBalanceWithStatus
import com.ims.mobile.presentation.ledger.getBalanceTextColor
import com.ims.mobile.presentation.theme.AdvanceCreditBlue
import com.ims.mobile.presentation.theme.AppColors
import com.ims.mobile.presentation.theme.ReceivableDebitGreen
import com.ims.mobile.util.CurrencyUtils

@Composable
fun LedgerScreen(
    ledgerTxCount: Long = 0L,
    viewModel: LedgerViewModel = hiltViewModel(),
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    var isCustomerDropdownOpen by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            // Screen Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Receivable Ledger",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Customer subledger entries & running balances",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Total entries badge
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "${uiState.summary.totalTransactionsCount} Entries",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 1. Executive Ledger Summary Card (Total Credits corrected label)
            LedgerSummaryCard(
                netReceivablePaise = uiState.summary.netReceivablePaise,
                totalDebitPaise = uiState.summary.totalDebitPaise,
                totalCreditPaise = uiState.summary.totalCreditPaise
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Tab Navigation: Transactions | Payments | Audit & Reconcile
            TabRow(
                selectedTabIndex = uiState.selectedTab.ordinal,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
            ) {
                LedgerTab.entries.forEach { tab ->
                    Tab(
                        selected = uiState.selectedTab == tab,
                        onClick = { viewModel.setSelectedTab(tab) },
                        text = {
                            Text(
                                text = tab.title,
                                fontWeight = if (uiState.selectedTab == tab) FontWeight.Bold else FontWeight.Normal,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 2. Search & Customer Selector Row (For Transactions & Payments tabs)
            if (uiState.selectedTab != LedgerTab.RECONCILIATION) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Search Bar
                    OutlinedTextField(
                        value = uiState.searchQuery,
                        onValueChange = viewModel::setSearchQuery,
                        placeholder = {
                            Text(
                                text = "Search customer or notes...",
                                style = MaterialTheme.typography.bodyMedium,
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
                            if (uiState.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                    Icon(
                                        imageVector = Icons.Default.Clear,
                                        contentDescription = "Clear",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )

                    // Customer Filter Dropdown Chip
                    Box {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (uiState.selectedCustomerId != null) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surface
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (uiState.selectedCustomerId != null) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outline,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { isCustomerDropdownOpen = true }
                                .padding(horizontal = 12.dp, vertical = 14.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = uiState.selectedCustomer?.name ?: "All Customers",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = if (uiState.selectedCustomerId != null) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 120.dp)
                                )
                                Icon(
                                    imageVector = Icons.Default.ArrowDropDown,
                                    contentDescription = null,
                                    tint = if (uiState.selectedCustomerId != null) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = isCustomerDropdownOpen,
                            onDismissRequest = { isCustomerDropdownOpen = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("All Customers") },
                                onClick = {
                                    viewModel.selectCustomerFilter(null)
                                    isCustomerDropdownOpen = false
                                }
                            )
                            uiState.customers.forEach { customer ->
                                DropdownMenuItem(
                                    text = { Text(customer.name) },
                                    onClick = {
                                        viewModel.selectCustomerFilter(customer.id)
                                        isCustomerDropdownOpen = false
                                    }
                                )
                            }
                        }
                    }
                }

                // Sub-filter chips for Transactions Tab
                if (uiState.selectedTab == LedgerTab.TRANSACTIONS) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LedgerTypeFilter.entries.forEach { filter ->
                            FilterChip(
                                selected = uiState.typeFilter == filter,
                                onClick = { viewModel.setTypeFilter(filter) },
                                label = { Text(filter.displayName) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                )
                            )
                        }
                    }
                }
            }

            // Notification banners
            if (uiState.errorMessage != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.errorContainer)
                        .border(1.dp, MaterialTheme.colorScheme.error, RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = uiState.errorMessage ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                        IconButton(
                            onClick = viewModel::clearMessages,
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Clear,
                                contentDescription = "Dismiss",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            if (uiState.successMessage != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(ReceivableDebitGreen.copy(alpha = 0.12f))
                        .border(1.dp, ReceivableDebitGreen.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = ReceivableDebitGreen,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = uiState.successMessage ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                color = ReceivableDebitGreen
                            )
                        }
                        IconButton(
                            onClick = viewModel::clearMessages,
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Clear,
                                contentDescription = "Dismiss",
                                tint = ReceivableDebitGreen,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Main Content Area based on Selected Tab
            when (uiState.selectedTab) {
                LedgerTab.TRANSACTIONS -> {
                    if (uiState.transactions.isEmpty()) {
                        EmptyLedgerState(onAddEntryClick = { viewModel.openAddEntry() })
                    } else if (uiState.filteredTransactions.isEmpty()) {
                        EmptyLedgerSearchState(
                            onResetClick = {
                                viewModel.setSearchQuery("")
                                viewModel.selectCustomerFilter(null)
                                viewModel.setTypeFilter(LedgerTypeFilter.ALL)
                            }
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 80.dp)
                        ) {
                            items(
                                items = uiState.filteredTransactions,
                                key = { it.id }
                            ) { transaction ->
                                LedgerTransactionCard(
                                    transaction = transaction,
                                    onReverseClick = { viewModel.openReverseDialog(it) }
                                )
                            }
                        }
                    }
                }

                LedgerTab.PAYMENTS -> {
                    if (uiState.payments.isEmpty()) {
                        EmptyPaymentsState(onRecordPaymentClick = { viewModel.openRecordPayment() })
                    } else if (uiState.filteredPayments.isEmpty()) {
                        EmptyLedgerSearchState(
                            onResetClick = {
                                viewModel.setSearchQuery("")
                                viewModel.selectCustomerFilter(null)
                            }
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 80.dp)
                        ) {
                            items(
                                items = uiState.filteredPayments,
                                key = { it.id }
                            ) { payment ->
                                CustomerPaymentCard(payment = payment)
                            }
                        }
                    }
                }

                LedgerTab.RECONCILIATION -> {
                    ReconciliationSection(
                        isAuditing = uiState.isAuditing,
                        isReconciling = uiState.isReconciling,
                        auditResults = uiState.auditResults,
                        onRunAudit = viewModel::runAudit,
                        onReconcileCustomer = viewModel::reconcileCustomer,
                        onReconcileAll = viewModel::reconcileAllDiscrepancies
                    )
                }
            }
        }

        // Contextual Primary Floating Action Button (1 clean button based on active tab)
        if (uiState.selectedTab != LedgerTab.RECONCILIATION) {
            ExtendedFloatingActionButton(
                onClick = {
                    if (uiState.selectedTab == LedgerTab.PAYMENTS) {
                        viewModel.openRecordPayment()
                    } else {
                        viewModel.openAddEntry()
                    }
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(20.dp)
            ) {
                Icon(
                    imageVector = if (uiState.selectedTab == LedgerTab.PAYMENTS) Icons.Default.Payments else Icons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (uiState.selectedTab == LedgerTab.PAYMENTS) "Record Payment" else "New Entry",
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }

    // Add Manual Entry Dialog
    if (uiState.isAddEntryOpen) {
        AddLedgerEntryDialog(
            preselectedCustomer = uiState.entryPreselectedCustomer,
            customers = uiState.customers,
            isSubmitting = uiState.isSubmitting,
            errorMessage = uiState.errorMessage,
            onDismiss = viewModel::closeAddEntry,
            onSave = { customerId, type, amountPaise, date, description ->
                viewModel.recordTransaction(
                    customerId = customerId,
                    type = type,
                    amountPaise = amountPaise,
                    transactionDate = date,
                    description = description
                )
            }
        )
    }

    // Record Payment Dialog
    if (uiState.isRecordPaymentOpen) {
        RecordPaymentDialog(
            preselectedCustomer = uiState.paymentPreselectedCustomer,
            customers = uiState.customers,
            isSubmitting = uiState.isSubmitting,
            errorMessage = uiState.errorMessage,
            onDismiss = viewModel::closeRecordPayment,
            onSave = { customerId, amountPaise, date, mode, ref, notes ->
                viewModel.recordPayment(
                    customerId = customerId,
                    amountPaise = amountPaise,
                    paymentDate = date,
                    paymentMode = mode,
                    referenceNumber = ref,
                    notes = notes
                )
            }
        )
    }

    // Reverse Transaction Dialog
    if (uiState.transactionToReverse != null) {
        ReverseTransactionDialog(
            transaction = uiState.transactionToReverse!!,
            isSubmitting = uiState.isSubmitting,
            errorMessage = uiState.errorMessage,
            onDismiss = viewModel::closeReverseDialog,
            onConfirm = { txId, reason ->
                viewModel.confirmReverse(txId, reason)
            }
        )
    }
}

@Composable
private fun ReconciliationSection(
    isAuditing: Boolean,
    isReconciling: Boolean,
    auditResults: List<BalanceAuditResult>,
    onRunAudit: () -> Unit,
    onReconcileCustomer: (Long) -> Unit,
    onReconcileAll: () -> Unit
) {
    val discrepancies = auditResults.filter { !it.isConsistent }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 80.dp)
    ) {
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp)),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Ledger Audit & Integrity",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Compares aggregate ledger transactions with cached balances",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        IconButton(onClick = onRunAudit, enabled = !isAuditing) {
                            if (isAuditing) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp))
                            } else {
                                Icon(Icons.Default.Refresh, contentDescription = "Re-audit")
                            }
                        }
                    }

                    if (discrepancies.isEmpty() && !isAuditing) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(ReceivableDebitGreen.copy(alpha = 0.12f))
                                .padding(12.dp)
                        ) {
                            Text(
                                text = "✓ All ${auditResults.size} customer balances are in 100% agreement with immutable ledger transactions.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ReceivableDebitGreen,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    } else if (discrepancies.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.errorContainer)
                                .padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "⚠ ${discrepancies.size} discrepancy detected!",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.Bold
                                )

                                Button(
                                    onClick = onReconcileAll,
                                    enabled = !isReconciling,
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                                ) {
                                    Text(if (isReconciling) "Repairing..." else "Repair All")
                                }
                            }
                        }
                    }
                }
            }
        }

        items(auditResults, key = { it.customerId }) { item ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        if (item.isConsistent) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.error,
                        RoundedCornerShape(10.dp)
                    ),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.customerName, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "Authoritative Ledger: ${formatBalanceWithStatus(item.authoritativeBalancePaise)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Cached Balance: ${formatBalanceWithStatus(item.cachedBalancePaise)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (!item.isConsistent) {
                        Button(
                            onClick = { onReconcileCustomer(item.customerId) },
                            enabled = !isReconciling,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text("Repair", style = MaterialTheme.typography.labelSmall)
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(ReceivableDebitGreen.copy(alpha = 0.12f))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "Balanced",
                                style = MaterialTheme.typography.labelSmall,
                                color = ReceivableDebitGreen,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LedgerSummaryCard(
    netReceivablePaise: Long,
    totalDebitPaise: Long,
    totalCreditPaise: Long,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, AppColors.current.border, RoundedCornerShape(16.dp)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Net Outstanding Balance",
                        style = MaterialTheme.typography.labelMedium,
                        color = AppColors.current.secondaryText
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = formatBalanceWithStatus(netReceivablePaise),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (netReceivablePaise == 0L) MaterialTheme.colorScheme.primary else getBalanceTextColor(netReceivablePaise)
                    )
                }

                val statusBg = when {
                    netReceivablePaise > 0L -> AppColors.current.warningContainer
                    netReceivablePaise < 0L -> AppColors.current.infoContainer
                    else -> AppColors.current.secondarySurface
                }
                val statusColor = when {
                    netReceivablePaise > 0L -> AppColors.current.onWarningContainer
                    netReceivablePaise < 0L -> AppColors.current.onInfoContainer
                    else -> MaterialTheme.colorScheme.primary
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(statusBg)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = when {
                            netReceivablePaise > 0L -> "Customer Due"
                            netReceivablePaise < 0L -> "Customer Advance"
                            else -> "All Settled"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = statusColor
                    )
                }
            }

            // Subtle Divider
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(AppColors.current.subtleBorder)
            )

            // Debit vs Credit breakdown
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Total Goods Sold (Debit +)",
                        style = MaterialTheme.typography.labelSmall,
                        color = AppColors.current.secondaryText
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = CurrencyUtils.formatPaise(totalDebitPaise),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = AppColors.current.primaryText
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Total Credits (Credit -)",
                        style = MaterialTheme.typography.labelSmall,
                        color = AppColors.current.secondaryText
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = CurrencyUtils.formatPaise(totalCreditPaise),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = AppColors.current.info
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyPaymentsState(
    onRecordPaymentClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, AppColors.current.border, RoundedCornerShape(16.dp)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(AppColors.current.secondarySurface),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Payments,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = "No Payment Receipts Recorded",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Record customer payment receipts via Cash, UPI, Bank Transfer, or Cheque to settle accounts.",
                style = MaterialTheme.typography.bodyMedium,
                color = AppColors.current.secondaryText,
                textAlign = TextAlign.Center
            )
            Button(
                onClick = onRecordPaymentClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Record First Payment", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun EmptyLedgerState(
    onAddEntryClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, AppColors.current.border, RoundedCornerShape(16.dp)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(AppColors.current.secondarySurface),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = "Customer Ledger is Empty",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Record debits for goods delivered or credits for customer payments. All entries are immutably tracked.",
                style = MaterialTheme.typography.bodyMedium,
                color = AppColors.current.secondaryText,
                textAlign = TextAlign.Center
            )
            Button(
                onClick = onAddEntryClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Add First Ledger Entry", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun EmptyLedgerSearchState(
    onResetClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "No matching records found",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Try clearing search filters or changing the customer selection.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(onClick = onResetClick) {
                Text("Reset Filters")
            }
        }
    }
}
