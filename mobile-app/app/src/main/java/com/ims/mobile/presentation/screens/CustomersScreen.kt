package com.ims.mobile.presentation.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.ims.mobile.data.local.db.entity.CustomerEntity
import com.ims.mobile.presentation.customer.CustomerDetailsScreen
import com.ims.mobile.presentation.customer.CustomerFilter
import com.ims.mobile.presentation.customer.CustomerFormDialog
import com.ims.mobile.presentation.customer.CustomerSubScreen
import com.ims.mobile.presentation.customer.CustomerUiState
import com.ims.mobile.presentation.customer.CustomerViewModel
import com.ims.mobile.presentation.customer.EditNotesDialog
import com.ims.mobile.presentation.ledger.AddLedgerEntryDialog
import com.ims.mobile.presentation.ledger.CustomerStatementDialog
import com.ims.mobile.presentation.ledger.RecordPaymentDialog
import com.ims.mobile.presentation.ledger.ReverseTransactionDialog
import com.ims.mobile.presentation.components.AppBadge
import com.ims.mobile.presentation.components.AppCard
import com.ims.mobile.presentation.theme.AppColors
import com.ims.mobile.util.CurrencyUtils
import com.ims.mobile.presentation.theme.ReceivableDebitGreen

@Composable
fun CustomersScreen(
    customersCount: Long = 0L,
    viewModel: CustomerViewModel = hiltViewModel(),
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()

    // Handle system back button when inside sub-screens
    BackHandler(enabled = uiState.currentSubScreen !is CustomerSubScreen.CustomerList) {
        viewModel.navigateBack()
    }

    when (uiState.currentSubScreen) {
        is CustomerSubScreen.CustomerDetails -> {
            CustomerDetailsScreen(
                customer = uiState.selectedCustomer,
                transactions = uiState.filteredCustomerTransactions,
                ledgerTypeFilter = uiState.customerLedgerTypeFilter,
                onTypeFilterChange = viewModel::setCustomerLedgerTypeFilter,
                onAddTransactionClick = viewModel::openAddCustomerTransaction,
                onAddPaymentClick = viewModel::openRecordPayment,
                onStatementClick = viewModel::openStatementDialog,
                onReverseClick = viewModel::openReverseDialog,
                onBackClick = viewModel::navigateBack,
                onEditClick = { customer ->
                    viewModel.openEditForm(customer)
                },
                onToggleActive = {
                    uiState.selectedCustomer?.let { viewModel.toggleCustomerActive(it.id) }
                },
                onEditNotesClick = viewModel::openEditNotes,
                errorMessage = uiState.errorMessage,
                successMessage = uiState.successMessage,
                onClearMessage = viewModel::clearMessages,
                modifier = modifier
            )
        }

        is CustomerSubScreen.CustomerList -> {
            CustomerListContent(
                uiState = uiState,
                viewModel = viewModel,
                onCustomerClick = { customerId ->
                    viewModel.selectCustomer(customerId)
                },
                modifier = modifier
            )
        }
    }

    // Customer Form Dialog (Create or Edit)
    if (uiState.isFormOpen) {
        CustomerFormDialog(
            customer = uiState.editingCustomer,
            isSubmitting = uiState.isSubmitting,
            errorMessage = uiState.errorMessage,
            onDismiss = viewModel::closeForm,
            onSave = { id, name, phone, email, address, notes, isActive ->
                viewModel.saveCustomer(
                    id = id,
                    name = name,
                    phone = phone,
                    email = email,
                    address = address,
                    notes = notes,
                    isActive = isActive
                )
            }
        )
    }

    // Edit Notes Dialog (from Customer Details)
    if (uiState.isEditNotesOpen && uiState.selectedCustomer != null) {
        EditNotesDialog(
            initialNotes = uiState.selectedCustomer?.notes,
            isSubmitting = uiState.isSubmitting,
            onDismiss = viewModel::closeEditNotes,
            onSave = { updatedNotes ->
                uiState.selectedCustomer?.let { customer ->
                    viewModel.updateNotes(customer.id, updatedNotes)
                }
            }
        )
    }

    // Add Ledger Entry Dialog (from Customer Details)
    if (uiState.isAddTransactionOpen && uiState.selectedCustomer != null) {
        AddLedgerEntryDialog(
            preselectedCustomer = uiState.selectedCustomer,
            customers = uiState.customers,
            isSubmitting = uiState.isSubmitting,
            errorMessage = uiState.errorMessage,
            onDismiss = viewModel::closeAddCustomerTransaction,
            onSave = { customerId, type, amountPaise, date, description ->
                viewModel.recordCustomerTransaction(
                    customerId = customerId,
                    type = type,
                    amountPaise = amountPaise,
                    transactionDate = date,
                    description = description
                )
            }
        )
    }

    // Record Payment Dialog (from Customer Details)
    if (uiState.isRecordPaymentOpen && uiState.selectedCustomer != null) {
        RecordPaymentDialog(
            preselectedCustomer = uiState.selectedCustomer,
            customers = uiState.customers,
            isSubmitting = uiState.isSubmitting,
            errorMessage = uiState.errorMessage,
            onDismiss = viewModel::closeRecordPayment,
            onSave = { customerId, amountPaise, date, mode, ref, notes ->
                viewModel.recordCustomerPayment(
                    amountPaise = amountPaise,
                    paymentDate = date,
                    paymentMode = mode,
                    referenceNumber = ref,
                    notes = notes
                )
            }
        )
    }

    // Customer Account Statement Dialog
    if (uiState.isStatementOpen && uiState.selectedCustomer != null) {
        CustomerStatementDialog(
            customer = uiState.selectedCustomer!!,
            ledgerRepository = viewModel.ledgerRepository,
            onDismiss = viewModel::closeStatementDialog
        )
    }

    // Reverse Transaction Dialog (from Customer Details)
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
private fun CustomerListContent(
    uiState: CustomerUiState,
    viewModel: CustomerViewModel,
    onCustomerClick: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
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
                        text = "Customer Accounts",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Profiles, contact details, and account directory",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Summary Badge
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "${uiState.activeCount} Active / ${uiState.totalCount} Total",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Search Bar
            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = viewModel::setSearchQuery,
                placeholder = {
                    Text(
                        text = "Search by customer name, phone, or address...",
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
                                contentDescription = "Clear search",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Filter Chips Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CustomerFilter.entries.forEach { filterOption ->
                    val selected = uiState.filter == filterOption
                    val count = when (filterOption) {
                        CustomerFilter.ALL -> uiState.totalCount
                        CustomerFilter.ACTIVE -> uiState.activeCount
                        CustomerFilter.INACTIVE -> uiState.totalCount - uiState.activeCount
                    }

                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.setFilter(filterOption) },
                        label = {
                            Text("${filterOption.displayName} ($count)")
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            containerColor = MaterialTheme.colorScheme.surface,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                        ),
                        shape = RoundedCornerShape(8.dp)
                    )
                }
            }

            // Notification / Banner
            if (uiState.errorMessage != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.error.copy(alpha = 0.12f))
                        .border(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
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
                                color = MaterialTheme.colorScheme.error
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

            // Customer List or Empty State
            if (uiState.customers.isEmpty()) {
                EmptyCustomerDirectoryState(
                    onAddCustomerClick = viewModel::openCreateForm
                )
            } else if (uiState.filteredCustomers.isEmpty()) {
                EmptySearchResultState(
                    query = uiState.searchQuery,
                    onResetClick = {
                        viewModel.setSearchQuery("")
                        viewModel.setFilter(CustomerFilter.ALL)
                    }
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 80.dp)
                ) {
                    items(
                        items = uiState.filteredCustomers,
                        key = { it.id }
                    ) { customer ->
                        CustomerCard(
                            customer = customer,
                            onClick = { onCustomerClick(customer.id) },
                            onEditClick = { viewModel.openEditForm(customer) }
                        )
                    }
                }
            }
        }

        // Floating Action Button (+ Customer)
        FloatingActionButton(
            onClick = viewModel::openCreateForm,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .size(56.dp),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shape = CircleShape
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = "New Customer",
                modifier = Modifier.size(26.dp)
            )
        }
    }
}

@Composable
private fun CustomerCard(
    customer: CustomerEntity,
    onClick: () -> Unit,
    onEditClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    AppCard(
        modifier = modifier.fillMaxWidth(),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    // Initials Avatar
                    val initials = getInitials(customer.name)
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(
                                if (customer.isActive) AppColors.current.secondarySurface
                                else AppColors.current.secondarySurface.copy(alpha = 0.5f)
                            )
                            .border(1.dp, AppColors.current.subtleBorder, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = initials,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (customer.isActive) MaterialTheme.colorScheme.primary
                            else AppColors.current.secondaryText
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = customer.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(modifier = Modifier.height(2.dp))

                        // Status Badge
                        AppBadge(
                            text = if (customer.isActive) "Active" else "Inactive",
                            containerColor = if (customer.isActive) AppColors.current.successContainer
                            else AppColors.current.secondarySurface,
                            contentColor = if (customer.isActive) AppColors.current.onSuccessContainer
                            else AppColors.current.secondaryText
                        )
                    }
                }

                // Balance summary badge on the right
                val balancePaise = customer.currentBalancePaise
                val (balLabel, balBg, balColor) = when {
                    balancePaise > 0L -> Triple(
                        "Due: ${CurrencyUtils.formatPaise(balancePaise)}",
                        AppColors.current.errorContainer,
                        AppColors.current.error
                    )
                    balancePaise < 0L -> Triple(
                        "Adv: ${CurrencyUtils.formatPaise(kotlin.math.abs(balancePaise))}",
                        AppColors.current.infoContainer,
                        AppColors.current.info
                    )
                    else -> Triple(
                        "Settled",
                        AppColors.current.successContainer,
                        AppColors.current.success
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(balBg)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = balLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = balColor
                    )
                }
            }

            // Optional Details: Phone & Address Preview
            if (!customer.phone.isNullOrBlank() || !customer.address.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))

                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (!customer.phone.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Phone,
                                contentDescription = "Phone",
                                tint = AppColors.current.secondaryText,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = customer.phone,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    if (!customer.address.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = "Address",
                                tint = AppColors.current.secondaryText,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = customer.address,
                                style = MaterialTheme.typography.bodySmall,
                                color = AppColors.current.secondaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyCustomerDirectoryState(
    onAddCustomerClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.PersonAdd,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "No Customer Accounts Yet",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Add customers to start maintaining individual customer accounts, ledger history, and invoices.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(20.dp))

            Button(
                onClick = onAddCustomerClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Create First Customer")
            }
        }
    }
}

@Composable
private fun EmptySearchResultState(
    query: String,
    onResetClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Person,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(40.dp)
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "No Customers Found",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = if (query.isNotBlank()) "No customer matched \"$query\"" else "No customers match the selected filter.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = onResetClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Reset Filters")
            }
        }
    }
}

private fun getInitials(name: String): String {
    val words = name.trim().split("\\s+".toRegex()).filter { it.isNotBlank() }
    return when {
        words.isEmpty() -> "?"
        words.size == 1 -> words[0].take(2).uppercase()
        else -> "${words[0].first()}${words[1].first()}".uppercase()
    }
}
