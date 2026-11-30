package com.ims.mobile.presentation.billing

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ims.mobile.data.local.db.entity.CategoryEntity
import com.ims.mobile.data.local.db.entity.CustomerEntity
import com.ims.mobile.data.local.db.entity.ParentCategoryEntity
import com.ims.mobile.data.local.db.model.BusinessProfile
import com.ims.mobile.data.local.db.model.InvoiceItemDraft
import com.ims.mobile.data.local.db.model.ItemWithCategory
import com.ims.mobile.data.local.db.model.PaymentMethod
import com.ims.mobile.presentation.theme.AdvanceCreditBlue
import com.ims.mobile.presentation.theme.ReceivableDebitGreen
import com.ims.mobile.util.CurrencyUtils
import com.ims.mobile.util.GstInvoiceCalculationResult
import com.ims.mobile.util.GstValidationUtils
import com.ims.mobile.util.QuantityUtils

@Composable
fun InvoiceCreationScreen(
    uiState: BillingUiState,
    viewModel: InvoiceViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val draft = uiState.creationDraft
    val currentStep = draft.currentStep

    BackHandler {
        if (currentStep != InvoiceCreationStep.CUSTOMER) {
            viewModel.previousCreationStep()
        } else {
            onNavigateBack()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            InvoiceCreationTopBar(
                currentStep = currentStep,
                invoiceNumber = draft.invoiceNumber,
                onBackClick = {
                    if (currentStep != InvoiceCreationStep.CUSTOMER) {
                        viewModel.previousCreationStep()
                    } else {
                        onNavigateBack()
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Stepper indicator
            InvoiceCreationStepper(
                currentStep = currentStep,
                onStepClick = { step ->
                    // Allow navigating back to completed steps
                    if (step.stepNumber <= currentStep.stepNumber) {
                        viewModel.setCreationStep(step)
                    }
                }
            )

            // Step Content
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when (currentStep) {
                    InvoiceCreationStep.CUSTOMER -> Step1CustomerSelection(
                        customers = uiState.customers,
                        selectedCustomer = draft.selectedCustomer,
                        onSelectCustomer = { customer ->
                            viewModel.selectDraftCustomer(customer)
                        },
                        onQuickAddCustomer = { name, phone, gstin, state, stateCode, addr ->
                            viewModel.quickAddCustomer(name, phone, gstin, state, stateCode, addr) {
                                // Customer is auto-selected
                            }
                        },
                        onProceedNext = { viewModel.nextCreationStep() }
                    )

                    InvoiceCreationStep.PRODUCTS -> Step2ProductSelection(
                        allItems = uiState.itemsWithCategory,
                        parentCategories = uiState.parentCategories,
                        categories = uiState.categories,
                        selectedDraftItems = draft.items,
                        onAddProduct = { product ->
                            viewModel.addDraftProduct(product)
                        },
                        onProceedNext = { viewModel.nextCreationStep() }
                    )

                    InvoiceCreationStep.QUANTITIES -> Step3QuantitiesConfig(
                        items = draft.items,
                        onUpdateQuantity = { id, qty -> viewModel.updateDraftItemQuantity(id, qty) },
                        onUpdateDiscount = { id, disc -> viewModel.updateDraftItemDiscount(id, disc) },
                        onRemoveItem = { id -> viewModel.removeDraftItem(id) },
                        onAddMoreProducts = { viewModel.setCreationStep(InvoiceCreationStep.PRODUCTS) },
                        onProceedNext = { viewModel.nextCreationStep() }
                    )

                    InvoiceCreationStep.TAX_DISCOUNTS -> Step4TaxEngine(
                        draft = draft,
                        gstCalc = uiState.liveGstCalculation,
                        supplierStateCode = uiState.businessProfile.stateCode,
                        onUpdatePlaceOfSupply = { state, code -> viewModel.updatePlaceOfSupply(state, code) },
                        onUpdateInvoiceDiscount = { disc -> viewModel.updateInvoiceDiscount(disc) },
                        onProceedNext = { viewModel.nextCreationStep() }
                    )

                    InvoiceCreationStep.PAYMENT -> Step5PaymentSettlement(
                        draft = draft,
                        gstCalc = uiState.liveGstCalculation,
                        onUpdatePayment = { immediatePay, mode, ref, terms, delTerms, notes ->
                            viewModel.updatePaymentDetails(immediatePay, mode, ref, terms, delTerms, notes)
                        },
                        onProceedNext = { viewModel.nextCreationStep() }
                    )

                    InvoiceCreationStep.REVIEW -> Step6ReviewAndFinalize(
                        draft = draft,
                        gstCalc = uiState.liveGstCalculation,
                        businessProfile = uiState.businessProfile,
                        isSubmitting = uiState.isSubmitting,
                        errorMessage = uiState.errorMessage,
                        onFinalizeInvoice = {
                            viewModel.finalizeCurrentInvoice { billId ->
                                viewModel.navigateTo(BillingSubScreen.InvoiceDetailsView(billId))
                            }
                        }
                    )
                }
            }
        }
    }
}

// =============================================================================
// TopBar & Stepper
// =============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InvoiceCreationTopBar(
    currentStep: InvoiceCreationStep,
    invoiceNumber: String,
    onBackClick: () -> Unit
) {
    TopAppBar(
        title = {
            Column {
                Text(
                    text = "New Customer Invoice",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Step ${currentStep.stepNumber} of 6: ${currentStep.title}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        navigationIcon = {
            IconButton(onClick = onBackClick) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
        },
        actions = {
            if (invoiceNumber.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .padding(end = 12.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = invoiceNumber,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    )
}

@Composable
private fun InvoiceCreationStepper(
    currentStep: InvoiceCreationStep,
    onStepClick: (InvoiceCreationStep) -> Unit
) {
    val steps = InvoiceCreationStep.entries
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        steps.forEach { step ->
            val isCurrent = step == currentStep
            val isDone = step.stepNumber < currentStep.stepNumber
            val stepColor = when {
                isCurrent -> MaterialTheme.colorScheme.primary
                isDone -> ReceivableDebitGreen
                else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (isCurrent) MaterialTheme.colorScheme.primary else if (isDone) ReceivableDebitGreen.copy(alpha = 0.15f) else Color.Transparent)
                    .border(
                        1.dp,
                        if (isCurrent) MaterialTheme.colorScheme.primary else if (isDone) ReceivableDebitGreen.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                        RoundedCornerShape(20.dp)
                    )
                    .clickable(enabled = isDone) { onStepClick(step) }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = if (isDone) "✓" else "${step.stepNumber}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isCurrent) MaterialTheme.colorScheme.onPrimary else stepColor
                    )
                    Text(
                        text = step.title,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                        color = if (isCurrent) MaterialTheme.colorScheme.onPrimary else if (isDone) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

// =============================================================================
// STEP 1: CUSTOMER SELECTION
// =============================================================================

@Composable
private fun Step1CustomerSelection(
    customers: List<CustomerEntity>,
    selectedCustomer: CustomerEntity?,
    onSelectCustomer: (CustomerEntity) -> Unit,
    onQuickAddCustomer: (name: String, phone: String?, gstin: String?, state: String?, stateCode: String?, address: String?) -> Unit,
    onProceedNext: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var showQuickAddDialog by remember { mutableStateOf(false) }

    val filteredCustomers = remember(customers, searchQuery) {
        if (searchQuery.isBlank()) customers
        else {
            val q = searchQuery.trim().lowercase()
            customers.filter {
                it.name.lowercase().contains(q) ||
                        (it.phone?.contains(q) == true) ||
                        (it.gstin?.lowercase()?.contains(q) == true)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        // Search & Quick Add Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search customer by name, phone or GSTIN...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.weight(1f),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                )
            )

            Button(
                onClick = { showQuickAddDialog = true },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("New")
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Selected Customer Notice Banner
        if (selectedCustomer != null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Selected Customer:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = selectedCustomer.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val gstinText = selectedCustomer.gstin ?: "Unregistered / Consumer"
                        val stateText = selectedCustomer.state ?: "Uttar Pradesh (09)"
                        Text(
                            text = "GSTIN: $gstinText • POS: $stateText",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = ReceivableDebitGreen,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        // Customer List
        Text(
            text = "Choose Recipient Customer (${filteredCustomers.size})",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(8.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (filteredCustomers.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No customers found. Click '+ New' to create one.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(filteredCustomers, key = { it.id }) { customer ->
                    val isSelected = selectedCustomer?.id == customer.id
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectCustomer(customer) },
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                            else MaterialTheme.colorScheme.surface
                        ),
                        border = androidx.compose.foundation.BorderStroke(
                            if (isSelected) 2.dp else 1.dp,
                            if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = customer.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (!customer.phone.isNullOrBlank()) {
                                        Text(
                                            text = "📞 ${customer.phone}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (!customer.gstin.isNullOrBlank()) {
                                        Text(
                                            text = "GST: ${customer.gstin}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                val bal = customer.currentBalancePaise
                                Text(
                                    text = if (bal > 0) "Due: ${CurrencyUtils.formatPaise(bal)}"
                                    else if (bal < 0) "Adv: ${CurrencyUtils.formatPaise(-bal)}"
                                    else "Settled (₹0)",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (bal > 0) ReceivableDebitGreen else if (bal < 0) AdvanceCreditBlue else Color.Gray
                                )
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Bottom Proceed Button
        Button(
            onClick = onProceedNext,
            enabled = selectedCustomer != null,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
        ) {
            Text("Proceed to Products Selection")
            Spacer(modifier = Modifier.width(6.dp))
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
        }
    }

    if (showQuickAddDialog) {
        QuickAddCustomerDialog(
            onDismiss = { showQuickAddDialog = false },
            onConfirm = { name, phone, gstin, state, stateCode, addr ->
                showQuickAddDialog = false
                onQuickAddCustomer(name, phone, gstin, state, stateCode, addr)
            }
        )
    }
}

@Composable
private fun QuickAddCustomerDialog(
    onDismiss: () -> Unit,
    onConfirm: (name: String, phone: String?, gstin: String?, state: String?, stateCode: String?, address: String?) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var gstin by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var selectedState by remember { mutableStateOf("Uttar Pradesh") }
    var selectedStateCode by remember { mutableStateOf("09") }
    var stateDropdownOpen by remember { mutableStateOf(false) }

    var gstinValidation by remember { mutableStateOf<GstValidationUtils.GstinValidationResult?>(null) }

    fun onGstinChange(input: String) {
        val uppercase = input.uppercase()
        gstin = uppercase
        if (uppercase.length == 15) {
            val res = GstValidationUtils.validateGstin(uppercase)
            gstinValidation = res
            if (res.isValid && res.stateCode != null) {
                val stateName = GstValidationUtils.getStateNameByCode(res.stateCode)
                if (stateName != null) {
                    selectedState = stateName
                    selectedStateCode = res.stateCode
                }
            }
        } else {
            gstinValidation = null
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Quick Add Customer", fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Customer / Firm Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone Number") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = gstin,
                    onValueChange = ::onGstinChange,
                    label = { Text("GSTIN (Optional)") },
                    placeholder = { Text("15-digit GSTIN (e.g. 09ABCDE1234F1Z5)") },
                    singleLine = true,
                    isError = gstinValidation != null && !gstinValidation!!.isValid,
                    supportingText = gstinValidation?.let {
                        if (!it.isValid) {
                            { Text(it.errorMessage ?: "Invalid GSTIN", color = MaterialTheme.colorScheme.error) }
                        } else {
                            { Text("✓ Valid Indian GSTIN (${it.stateName})", color = ReceivableDebitGreen) }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                // State Selector
                Column {
                    Text("State / Place of Supply *", style = MaterialTheme.typography.labelSmall)
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                            .clickable { stateDropdownOpen = true }
                            .padding(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("$selectedState ($selectedStateCode)", style = MaterialTheme.typography.bodyMedium)
                            Icon(Icons.Default.KeyboardArrowDown, contentDescription = null)
                        }

                        DropdownMenu(
                            expanded = stateDropdownOpen,
                            onDismissRequest = { stateDropdownOpen = false }
                        ) {
                            GstValidationUtils.INDIAN_STATES.forEach { stateItem ->
                                DropdownMenuItem(
                                    text = { Text("${stateItem.name} (${stateItem.code})") },
                                    onClick = {
                                        selectedState = stateItem.name
                                        selectedStateCode = stateItem.code
                                        stateDropdownOpen = false
                                    }
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Address / City (Optional)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onConfirm(name.trim(), phone.trim().ifBlank { null }, gstin.trim().ifBlank { null }, selectedState, selectedStateCode, address.trim().ifBlank { null })
                    }
                },
                enabled = name.isNotBlank()
            ) {
                Text("Add Customer")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

// =============================================================================
// STEP 2: PRODUCT SELECTION (Hierarchical Browsing + Search)
// =============================================================================

@Composable
private fun Step2ProductSelection(
    allItems: List<ItemWithCategory>,
    parentCategories: List<ParentCategoryEntity>,
    categories: List<CategoryEntity>,
    selectedDraftItems: List<InvoiceItemDraft>,
    onAddProduct: (ItemWithCategory) -> Unit,
    onProceedNext: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedParentId by remember { mutableStateOf<Long?>(null) }
    var selectedSubcategoryId by remember { mutableStateOf<Long?>(null) }

    // Filtered Subcategories for selected Parent
    val subcategoriesForParent = remember(selectedParentId, categories) {
        if (selectedParentId == null) categories
        else categories.filter { it.parentCategoryId == selectedParentId }
    }

    // Filter items based on hierarchy and search query
    val visibleItems = remember(allItems, searchQuery, selectedParentId, selectedSubcategoryId) {
        allItems.filter { item ->
            if (searchQuery.isNotBlank()) {
                val q = searchQuery.trim().lowercase()
                item.name.lowercase().contains(q) ||
                        (item.sku?.lowercase()?.contains(q) == true) ||
                        item.categoryName.lowercase().contains(q) ||
                        (item.parentCategoryName?.lowercase()?.contains(q) == true)
            } else if (selectedSubcategoryId != null) {
                item.categoryId == selectedSubcategoryId
            } else if (selectedParentId != null) {
                item.parentCategoryId == selectedParentId
            } else {
                true
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        // Catalogue Search bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search product name, size (e.g. 2x100) or SKU...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = if (searchQuery.isNotEmpty()) {
                {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear")
                    }
                }
            } else null,
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline
            )
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Parent Category Tabs
        if (searchQuery.isBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val isAllParentsSelected = selectedParentId == null
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (isAllParentsSelected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        )
                        .clickable {
                            selectedParentId = null
                            selectedSubcategoryId = null
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "All Categories",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isAllParentsSelected) FontWeight.Bold else FontWeight.Normal,
                        color = if (isAllParentsSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                    )
                }

                parentCategories.forEach { parent ->
                    val isSelected = selectedParentId == parent.id
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            )
                            .clickable {
                                selectedParentId = parent.id
                                selectedSubcategoryId = null
                            }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = parent.name,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Subcategory Chips (e.g. Diameters for Ejector Pin)
            if (subcategoriesForParent.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val isAllSelected = selectedSubcategoryId == null
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isAllSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
                            .border(1.dp, if (isAllSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                            .clickable { selectedSubcategoryId = null }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "All Subcategories",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isAllSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isAllSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }

                    subcategoriesForParent.forEach { sub ->
                        val isSubSelected = selectedSubcategoryId == sub.id
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSubSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
                                .border(1.dp, if (isSubSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                            .clickable { selectedSubcategoryId = sub.id }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = sub.name,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSubSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSubSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Product Variants List
        if (visibleItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "No products found",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Try clearing search or selecting All Categories",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                    TextButton(onClick = {
                        searchQuery = ""
                        selectedParentId = null
                        selectedSubcategoryId = null
                    }) {
                        Text("Show All Products")
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(visibleItems, key = { it.id }) { item ->
                    val draftEntry = selectedDraftItems.firstOrNull { it.itemId == item.id }
                    val isAdded = draftEntry != null

                    val isUnknownStock = item.currentStockQty == null || !item.sourceRawQuantity.isNullOrBlank()
                    val isOutOfStock = !isUnknownStock && (item.currentStockQty ?: 0L) <= 0L

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onAddProduct(item) },
                        colors = CardDefaults.cardColors(
                            containerColor = if (isAdded) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.2f)
                            else MaterialTheme.colorScheme.surface
                        ),
                        border = androidx.compose.foundation.BorderStroke(
                            if (isAdded) 1.5.dp else 1.dp,
                            if (isAdded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                val hierarchyStr = listOfNotNull(item.parentCategoryName, item.categoryName).joinToString(" > ")
                                if (hierarchyStr.isNotBlank()) {
                                    Text(
                                        text = hierarchyStr,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                }

                                // Product Price (Clean without any GST labels)
                                Text(
                                    text = item.sellingPricePaise?.let { CurrencyUtils.formatPaise(it) } ?: "₹0.00",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                // Stock badge (Clean without GST text)
                                val (stockText, stockColor) = when {
                                    isUnknownStock -> "Stock: Pending" to MaterialTheme.colorScheme.onSurfaceVariant
                                    isOutOfStock -> "0 ${item.unit} (Out of stock)" to MaterialTheme.colorScheme.outline
                                    else -> "Avail: ${QuantityUtils.formatQuantity(item.currentStockQty ?: 0L, item.unit)}" to ReceivableDebitGreen
                                }

                                Text(
                                    text = stockText,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                    color = stockColor
                                )

                                Spacer(modifier = Modifier.height(6.dp))

                                Button(
                                    onClick = { onAddProduct(item) },
                                    enabled = true,
                                    shape = RoundedCornerShape(8.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isAdded) ReceivableDebitGreen else MaterialTheme.colorScheme.primary
                                    )
                                ) {
                                    if (isAdded) {
                                        Text("✓ Added (${QuantityUtils.formatQuantity(draftEntry!!.quantityMilli)})")
                                    } else {
                                        Text("+ Add")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Selected Products Sticky Bar
        Button(
            onClick = onProceedNext,
            enabled = selectedDraftItems.isNotEmpty(),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
        ) {
            Text("${selectedDraftItems.size} Product(s) Selected • Next: Set Quantities")
            Spacer(modifier = Modifier.width(6.dp))
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
        }
    }
}

// =============================================================================
// STEP 3: QUANTITIES & LINE ITEM CONFIGURATION
// =============================================================================

@Composable
private fun Step3QuantitiesConfig(
    items: List<InvoiceItemDraft>,
    onUpdateQuantity: (itemId: Long, quantityMilli: Long) -> Unit,
    onUpdateDiscount: (itemId: Long, discountPaise: Long) -> Unit,
    onRemoveItem: (itemId: Long) -> Unit,
    onAddMoreProducts: () -> Unit,
    onProceedNext: () -> Unit
) {
    val hasStockError = items.any { item ->
        item.availableStockMilli != null && item.quantityMilli > item.availableStockMilli
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Configure Quantities (${items.size} Items)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            OutlinedButton(
                onClick = onAddMoreProducts,
                shape = RoundedCornerShape(8.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Add More")
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(items, key = { it.itemId }) { item ->
                val isOverStock = item.availableStockMilli != null && item.quantityMilli > item.availableStockMilli

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = androidx.compose.foundation.BorderStroke(
                        if (isOverStock) 1.5.dp else 1.dp,
                        if (isOverStock) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.itemName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Rate: ${CurrencyUtils.formatPaise(item.unitPricePaise)} / ${item.unit} • HSN: ${item.hsnCode ?: "N/A"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            IconButton(onClick = { onRemoveItem(item.itemId) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Remove", tint = MaterialTheme.colorScheme.error)
                            }
                        }

                        // Quantity Counter Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Quantity (${item.unit}):",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                val availStr = item.availableStockMilli?.let { "Max: ${QuantityUtils.formatQuantity(it)} ${item.unit}" } ?: "Stock: Unknown"
                                Text(
                                    text = availStr,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isOverStock) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                )
                            }

                            // Stepper (- and +)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        val newQty = (item.quantityMilli - 1000L).coerceAtLeast(0L)
                                        onUpdateQuantity(item.itemId, newQty)
                                    },
                                    shape = CircleShape,
                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(Icons.Default.Remove, contentDescription = null, modifier = Modifier.size(16.dp))
                                }

                                Text(
                                    text = QuantityUtils.formatQuantity(item.quantityMilli),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                )

                                OutlinedButton(
                                    onClick = {
                                        val newQty = item.quantityMilli + 1000L
                                        onUpdateQuantity(item.itemId, newQty)
                                    },
                                    shape = CircleShape,
                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                            }
                        }

                        if (isOverStock) {
                            Text(
                                text = "⚠️ Quantity requested exceeds confirmed stock in inventory!",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                        // Line Total
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Line Subtotal:",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = CurrencyUtils.formatPaise(item.lineTotalPaise),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (hasStockError) {
            Text(
                text = "⚠️ Notice: Some items exceed current recorded stock. Will bill as backorder/negative stock.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(bottom = 6.dp)
            )
        }

        Button(
            onClick = onProceedNext,
            enabled = items.isNotEmpty(),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
        ) {
            Text("Proceed to Taxes & Engine")
            Spacer(modifier = Modifier.width(6.dp))
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
        }
    }
}

// =============================================================================
// STEP 4: TAX ENGINE & PLACE OF SUPPLY
// =============================================================================

@Composable
private fun Step4TaxEngine(
    draft: InvoiceCreationDraftState,
    gstCalc: GstInvoiceCalculationResult?,
    supplierStateCode: String,
    onUpdatePlaceOfSupply: (state: String, code: String) -> Unit,
    onUpdateInvoiceDiscount: (discountPaise: Long) -> Unit,
    onProceedNext: () -> Unit
) {
    var stateDropdownOpen by remember { mutableStateOf(false) }
    var discountRupeesInput by rememberSaveable {
        mutableStateOf(if (draft.discountPaise > 0L) CurrencyUtils.formatForInput(draft.discountPaise) else "")
    }

    val isIntraState = draft.placeOfSupplyCode == supplierStateCode.ifBlank { "09" }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Place of Supply Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
            shape = RoundedCornerShape(14.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Place of Supply & GST Treatment",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Supplier Location:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("JP Tools • Uttar Pradesh (${supplierStateCode.ifBlank { "09" }})", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isIntraState) ReceivableDebitGreen.copy(alpha = 0.15f) else AdvanceCreditBlue.copy(alpha = 0.15f))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = if (isIntraState) "INTRA-STATE (CGST + SGST)" else "INTER-STATE (IGST)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isIntraState) ReceivableDebitGreen else AdvanceCreditBlue
                        )
                    }
                }

                // State Selector Dropdown
                Column {
                    Text("Place of Supply State *", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                            .clickable { stateDropdownOpen = true }
                            .padding(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${draft.placeOfSupplyState} (${draft.placeOfSupplyCode})", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Icon(Icons.Default.KeyboardArrowDown, contentDescription = null)
                        }

                        DropdownMenu(
                            expanded = stateDropdownOpen,
                            onDismissRequest = { stateDropdownOpen = false }
                        ) {
                            GstValidationUtils.INDIAN_STATES.forEach { stateItem ->
                                DropdownMenuItem(
                                    text = { Text("${stateItem.name} (${stateItem.code})") },
                                    onClick = {
                                        onUpdatePlaceOfSupply(stateItem.name, stateItem.code)
                                        stateDropdownOpen = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Invoice Discount Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
            shape = RoundedCornerShape(14.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Overall Invoice Discount (Optional)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = discountRupeesInput,
                    onValueChange = { input ->
                        discountRupeesInput = input
                        val parsed = CurrencyUtils.parseRupeesToPaise(input) ?: 0L
                        onUpdateInvoiceDiscount(parsed)
                    },
                    label = { Text("Discount Amount (₹)") },
                    placeholder = { Text("0.00") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Live Deterministic GST Calculation Card
        if (gstCalc != null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("GST Calculation Engine Summary", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)

                    SummaryLine("Subtotal (excl. Tax)", CurrencyUtils.formatPaise(gstCalc.subtotalPaise))

                    if (gstCalc.totalDiscountPaise > 0L) {
                        SummaryLine("Invoice Discount", "- ${CurrencyUtils.formatPaise(gstCalc.totalDiscountPaise)}", color = AdvanceCreditBlue)
                    }

                    SummaryLine("Taxable Value", CurrencyUtils.formatPaise(gstCalc.totalTaxablePaise), isBold = true)

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

                    if (gstCalc.isInterState) {
                        SummaryLine("IGST (Integrated Tax)", "+ ${CurrencyUtils.formatPaise(gstCalc.totalIgstPaise)}", color = MaterialTheme.colorScheme.primary)
                    } else {
                        SummaryLine("CGST (Central Tax 50%)", "+ ${CurrencyUtils.formatPaise(gstCalc.totalCgstPaise)}", color = MaterialTheme.colorScheme.primary)
                        SummaryLine("SGST (State Tax 50%)", "+ ${CurrencyUtils.formatPaise(gstCalc.totalSgstPaise)}", color = MaterialTheme.colorScheme.primary)
                    }

                    if (gstCalc.roundOffPaise != 0L) {
                        val roundSign = if (gstCalc.roundOffPaise > 0L) "+" else ""
                        SummaryLine("Round Off Adjustment", "$roundSign${CurrencyUtils.formatPaise(gstCalc.roundOffPaise)}")
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Invoice Grand Total:", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            text = CurrencyUtils.formatPaise(gstCalc.grandTotalPaise),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    // HSN Summary Table
                    if (gstCalc.hsnSummaries.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("HSN / SAC Tax Distribution:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        gstCalc.hsnSummaries.forEach { hsn ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("HSN ${hsn.hsnCode} (${hsn.gstRatePercent}%)", style = MaterialTheme.typography.bodySmall)
                                Text("Taxable: ${CurrencyUtils.formatPaise(hsn.taxableAmountPaise)} • Tax: ${CurrencyUtils.formatPaise(hsn.totalTaxPaise)}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Button(
            onClick = onProceedNext,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
        ) {
            Text("Proceed to Payment Settlement")
            Spacer(modifier = Modifier.width(6.dp))
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
        }
    }
}

// =============================================================================
// STEP 5: PAYMENT SETTLEMENT
// =============================================================================

@Composable
private fun Step5PaymentSettlement(
    draft: InvoiceCreationDraftState,
    gstCalc: GstInvoiceCalculationResult?,
    onUpdatePayment: (immediatePay: Long, mode: String, ref: String?, terms: String?, delTerms: String?, notes: String) -> Unit,
    onProceedNext: () -> Unit
) {
    val grandTotal = gstCalc?.grandTotalPaise ?: 0L

    var settlementType by rememberSaveable {
        mutableStateOf(
            when {
                draft.immediatePaymentPaise >= grandTotal && grandTotal > 0L -> "FULL"
                draft.immediatePaymentPaise > 0L -> "PARTIAL"
                else -> "CREDIT"
            }
        )
    }

    var paymentAmountInput by rememberSaveable {
        mutableStateOf(if (draft.immediatePaymentPaise > 0L) CurrencyUtils.formatForInput(draft.immediatePaymentPaise) else "")
    }
    var paymentMode by rememberSaveable { mutableStateOf(draft.paymentMode) }
    var paymentReference by rememberSaveable { mutableStateOf(draft.paymentReference ?: "") }
    var paymentTerms by rememberSaveable { mutableStateOf(draft.paymentTerms ?: "Net 30") }
    var deliveryTerms by rememberSaveable { mutableStateOf(draft.deliveryTerms ?: "Ex-Works Noida") }
    var notes by rememberSaveable { mutableStateOf(draft.notes) }

    fun syncPayment(type: String, customAmountPaise: Long? = null) {
        val payPaise = when (type) {
            "FULL" -> grandTotal
            "CREDIT" -> 0L
            "PARTIAL" -> customAmountPaise ?: (CurrencyUtils.parseRupeesToPaise(paymentAmountInput) ?: 0L)
            else -> 0L
        }
        onUpdatePayment(payPaise, paymentMode, paymentReference.ifBlank { null }, paymentTerms, deliveryTerms, notes)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Grand Total Banner
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)),
            shape = RoundedCornerShape(14.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Total Invoice Amount:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(CurrencyUtils.formatPaise(grandTotal), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                }

                val balanceDue = (grandTotal - draft.immediatePaymentPaise).coerceAtLeast(0L)
                Column(horizontalAlignment = Alignment.End) {
                    Text("Balance On Credit:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(CurrencyUtils.formatPaise(balanceDue), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = if (balanceDue > 0L) ReceivableDebitGreen else Color.Gray)
                }
            }
        }

        // Settlement Choice Chips
        Text("Payment Settlement Mode", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("CREDIT" to "On Credit / Unpaid", "PARTIAL" to "Partial Payment", "FULL" to "Full Settlement").forEach { (code, label) ->
                val isSelected = settlementType == code
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        .clickable {
                            settlementType = code
                            syncPayment(code)
                        }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        // If Partial Settlement: Amount Field
        if (settlementType == "PARTIAL") {
            OutlinedTextField(
                value = paymentAmountInput,
                onValueChange = {
                    paymentAmountInput = it
                    val parsed = CurrencyUtils.parseRupeesToPaise(it) ?: 0L
                    syncPayment("PARTIAL", parsed)
                },
                label = { Text("Immediate Payment Amount (₹) *") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // If Payment Made: Payment Method & Reference
        if (settlementType != "CREDIT") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Payment Instrument", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                    val modes = listOf("CASH" to "Cash", "UPI" to "UPI", "BANK_TRANSFER" to "Bank Transfer", "CHEQUE" to "Cheque")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        modes.forEach { (mCode, mLabel) ->
                            val isSelected = paymentMode == mCode
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
                                    .border(1.dp, if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                                    .clickable {
                                        paymentMode = mCode
                                        syncPayment(settlementType)
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = mLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = paymentReference,
                        onValueChange = {
                            paymentReference = it
                            syncPayment(settlementType)
                        },
                        label = { Text("Payment Reference / UTR / Cheque # (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Commercial Terms
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
            shape = RoundedCornerShape(14.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Commercial Terms & Remarks", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                OutlinedTextField(
                    value = paymentTerms,
                    onValueChange = {
                        paymentTerms = it
                        syncPayment(settlementType)
                    },
                    label = { Text("Payment Terms (e.g. Net 30, Immediate)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = deliveryTerms,
                    onValueChange = {
                        deliveryTerms = it
                        syncPayment(settlementType)
                    },
                    label = { Text("Delivery Terms (e.g. Ex-Works Noida)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = {
                        notes = it
                        syncPayment(settlementType)
                    },
                    label = { Text("Customer Notes / Remarks") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Button(
            onClick = onProceedNext,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
        ) {
            Text("Review Invoice Before Finalizing")
            Spacer(modifier = Modifier.width(6.dp))
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
        }
    }
}

// =============================================================================
// STEP 6: REVIEW & FINALIZE
// =============================================================================

@Composable
private fun Step6ReviewAndFinalize(
    draft: InvoiceCreationDraftState,
    gstCalc: GstInvoiceCalculationResult?,
    businessProfile: BusinessProfile,
    isSubmitting: Boolean,
    errorMessage: String?,
    onFinalizeInvoice: () -> Unit
) {
    val customer = draft.selectedCustomer

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (!errorMessage.isNullOrBlank()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                shape = RoundedCornerShape(10.dp)
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Text(errorMessage, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        // Comprehensive Review Document Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header: JP Tools
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(businessProfile.businessName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Text("${businessProfile.addressLine1}, ${businessProfile.sectorOrArea}, ${businessProfile.city}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("GSTIN: ${businessProfile.gstin}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text("TAX INVOICE", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(draft.invoiceNumber, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                // Recipient / Bill To
                Text("Billed To (Recipient):", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(customer?.name ?: "Unknown Customer", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (!customer?.phone.isNullOrBlank()) Text("Phone: ${customer?.phone}", style = MaterialTheme.typography.bodySmall)
                Text("GSTIN: ${customer?.gstin ?: "Unregistered / Consumer"}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                Text("Place of Supply: ${draft.placeOfSupplyState} (${draft.placeOfSupplyCode})", style = MaterialTheme.typography.bodySmall)

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                // Line Items Table
                Text("Line Items (${draft.items.size}):", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                draft.items.forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.itemName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "${QuantityUtils.formatQuantity(item.quantityMilli)} ${item.unit} × ${CurrencyUtils.formatPaise(item.unitPricePaise)} (HSN ${item.hsnCode ?: "N/A"})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(CurrencyUtils.formatPaise(item.lineTotalPaise), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                // Financial Breakdown
                if (gstCalc != null) {
                    SummaryLine("Subtotal", CurrencyUtils.formatPaise(gstCalc.subtotalPaise))
                    if (gstCalc.totalDiscountPaise > 0L) {
                        SummaryLine("Discount", "- ${CurrencyUtils.formatPaise(gstCalc.totalDiscountPaise)}", color = AdvanceCreditBlue)
                    }
                    SummaryLine("Taxable Value", CurrencyUtils.formatPaise(gstCalc.totalTaxablePaise))
                    if (gstCalc.isInterState) {
                        SummaryLine("IGST", "+ ${CurrencyUtils.formatPaise(gstCalc.totalIgstPaise)}")
                    } else {
                        SummaryLine("CGST (Central)", "+ ${CurrencyUtils.formatPaise(gstCalc.totalCgstPaise)}")
                        SummaryLine("SGST (State)", "+ ${CurrencyUtils.formatPaise(gstCalc.totalSgstPaise)}")
                    }
                    if (gstCalc.roundOffPaise != 0L) {
                        val sign = if (gstCalc.roundOffPaise > 0L) "+" else ""
                        SummaryLine("Round Off", "$sign${CurrencyUtils.formatPaise(gstCalc.roundOffPaise)}")
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Grand Total:", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(CurrencyUtils.formatPaise(gstCalc.grandTotalPaise), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Settlement (${draft.paymentMode}):", style = MaterialTheme.typography.bodyMedium, color = AdvanceCreditBlue)
                        Text(CurrencyUtils.formatPaise(draft.immediatePaymentPaise), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = AdvanceCreditBlue)
                    }

                    val balDue = (gstCalc.grandTotalPaise - draft.immediatePaymentPaise).coerceAtLeast(0L)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Ledger Balance Due:", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = if (balDue > 0L) ReceivableDebitGreen else Color.Gray)
                        Text(CurrencyUtils.formatPaise(balDue), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = if (balDue > 0L) ReceivableDebitGreen else Color.Gray)
                    }
                }
            }
        }

        // Finalize Action
        Button(
            onClick = onFinalizeInvoice,
            enabled = !isSubmitting,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ReceivableDebitGreen)
        ) {
            if (isSubmitting) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp), color = Color.White, strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Finalizing & Writing Ledger...", color = Color.White)
            } else {
                Icon(Icons.AutoMirrored.Outlined.ReceiptLong, contentDescription = null, tint = Color.White)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Finalize & Issue Invoice", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun SummaryLine(
    label: String,
    value: String,
    color: Color = Color.Unspecified,
    isBold: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (isBold) FontWeight.Bold else FontWeight.SemiBold,
            color = if (color != Color.Unspecified) color else MaterialTheme.colorScheme.onSurface
        )
    }
}
