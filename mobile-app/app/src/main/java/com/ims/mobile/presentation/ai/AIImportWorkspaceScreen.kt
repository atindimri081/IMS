package com.ims.mobile.presentation.ai

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.ims.mobile.data.local.db.entity.AIImportJobEntity
import com.ims.mobile.data.local.db.entity.AIStagedTransactionEntity
import com.ims.mobile.data.local.db.entity.CustomerEntity
import com.ims.mobile.presentation.theme.AppColors
import com.ims.mobile.presentation.theme.AdvanceCreditBlue
import com.ims.mobile.presentation.theme.ReceivableDebitGreen
import com.ims.mobile.data.ai.BackendHealthInfo
import com.ims.mobile.presentation.components.AppBadge
import com.ims.mobile.presentation.theme.ReceivableDebitGreen
import com.ims.mobile.util.CurrencyUtils
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Refresh
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AIImportWorkspaceScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AIImportViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val dateFormatter = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()) }

    var editingItem by remember { mutableStateOf<AIStagedTransactionEntity?>(null) }

    LaunchedEffect(uiState.errorMessage, uiState.successMessage) {
        if (uiState.errorMessage != null) {
            snackbarHostState.showSnackbar(uiState.errorMessage!!)
            viewModel.clearMessages()
        }
        if (uiState.successMessage != null) {
            snackbarHostState.showSnackbar(uiState.successMessage!!)
            viewModel.clearMessages()
        }
    }

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.importPdfStatement(context, uri)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "AI Statement Import",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Tab Row
            TabRow(
                selectedTabIndex = uiState.currentTab.ordinal,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                Tab(
                    selected = uiState.currentTab == AIImportTab.WORKSPACE,
                    onClick = { viewModel.selectTab(AIImportTab.WORKSPACE) },
                    text = { Text("Workspace") },
                    icon = { Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
                Tab(
                    selected = uiState.currentTab == AIImportTab.HISTORY,
                    onClick = { viewModel.selectTab(AIImportTab.HISTORY) },
                    text = { Text("History") },
                    icon = { Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
                Tab(
                    selected = uiState.currentTab == AIImportTab.SETTINGS,
                    onClick = { viewModel.selectTab(AIImportTab.SETTINGS) },
                    text = { Text("AI Status") },
                    icon = { Icon(Icons.Outlined.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
            }

            when (uiState.currentTab) {
                AIImportTab.WORKSPACE -> {
                    WorkspaceTabContent(
                        uiState = uiState,
                        onPickPdf = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
                        onSelectCustomer = { viewModel.selectCustomer(it) },
                        onToggleRejection = { viewModel.toggleItemRejection(it) },
                        onEditItem = { editingItem = it },
                        onDeleteItem = { viewModel.deleteStagedItem(it) },
                        onCommit = { jobId -> viewModel.commitVerifiedEntries(jobId) },
                        onSelectJob = { viewModel.selectJob(it) }
                    )
                }
                AIImportTab.HISTORY -> {
                    HistoryTabContent(
                        jobs = uiState.jobs,
                        onSelectJob = { viewModel.selectJob(it) }
                    )
                }
                AIImportTab.SETTINGS -> {
                    SettingsTabContent(
                        backendHealth = uiState.backendHealth,
                        onTestConnection = { viewModel.testBackendConnection() }
                    )
                }
            }
        }
    }

    // Edit item dialog
    if (editingItem != null) {
        EditStagedItemDialog(
            item = editingItem!!,
            onDismiss = { editingItem = null },
            onConfirm = { updated ->
                viewModel.updateStagedItem(updated)
                editingItem = null
            }
        )
    }
}

@Composable
fun WorkspaceTabContent(
    uiState: AIImportUiState,
    onPickPdf: () -> Unit,
    onSelectCustomer: (CustomerEntity) -> Unit,
    onToggleRejection: (AIStagedTransactionEntity) -> Unit,
    onEditItem: (AIStagedTransactionEntity) -> Unit,
    onDeleteItem: (Long) -> Unit,
    onCommit: (Long) -> Unit,
    onSelectJob: (Long) -> Unit
) {
    val activeJob = uiState.activeJob
    val stagedItems = uiState.stagedTransactions
    val validItems = stagedItems.filter { it.reviewStatus != "REJECTED" && it.reviewStatus != "COMMITTED" }

    if (uiState.isProcessing) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                CircularProgressIndicator(modifier = Modifier.size(48.dp))
                Text(
                    text = uiState.processingStep.ifBlank { "Processing..." },
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "Running local text extraction & AI analysis",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }

    if (activeJob == null) {
        // Empty State: Prompt user to upload statement
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(28.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.PictureAsPdf,
                                contentDescription = null,
                                modifier = Modifier.size(32.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }

                        Text(
                            text = "Import PDF Statement",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            text = "Extract ledger and bank transactions automatically using Gemini AI and on-device OCR. Staged entries can be reviewed and edited before posting.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        Button(
                            onClick = onPickPdf,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.UploadFile, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Select PDF Statement")
                        }
                    }
                }
            }

            if (uiState.jobs.isNotEmpty()) {
                item {
                    Text(
                        text = "Recent Import Jobs",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                items(uiState.jobs.take(5)) { job ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectJob(job.id) },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(job.originalFilename, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = "Mode: ${job.extractionMode} | Records: ${job.totalRecordsExtracted} | Status: ${job.status}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text("Open", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    } else {
        // Active Workspace View
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Job header & Upload new button
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(activeJob.originalFilename, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("Extraction: ${activeJob.extractionMode} | Total Extracted: ${activeJob.totalRecordsExtracted}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }

                            OutlinedButton(onClick = onPickPdf) {
                                Text("Pick Another")
                            }
                        }

                        // Customer Selection
                        CustomerSelectorRow(
                            selectedCustomer = uiState.selectedCustomer,
                            customers = uiState.customers,
                            onSelectCustomer = onSelectCustomer
                        )
                    }
                }
            }

            // Reconciliation Summary Card
            item {
                val totalDebits = stagedItems.filter { it.reviewStatus != "REJECTED" && it.transactionType == "DEBIT" }.sumOf { it.parsedAmountPaise }
                val totalCredits = stagedItems.filter { it.reviewStatus != "REJECTED" && it.transactionType == "CREDIT" }.sumOf { it.parsedAmountPaise }
                val opening = activeJob.statementOpeningBalancePaise ?: 0L
                val calculatedClosing = opening + totalDebits - totalCredits
                val statedClosing = activeJob.statementClosingBalancePaise

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Reconciliation Check", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            if (statedClosing != null) {
                                val isReconciled = calculatedClosing == statedClosing
                                val badgeColor = if (isReconciled) ReceivableDebitGreen else Color(0xFFE65100)
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(badgeColor.copy(alpha = 0.15f))
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = if (isReconciled) "Balanced" else "Discrepancy",
                                        color = badgeColor,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Debits Total (+):", style = MaterialTheme.typography.bodySmall)
                            Text(CurrencyUtils.formatPaise(totalDebits), style = MaterialTheme.typography.bodySmall, color = ReceivableDebitGreen, fontWeight = FontWeight.SemiBold)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Credits Total (-):", style = MaterialTheme.typography.bodySmall)
                            Text(CurrencyUtils.formatPaise(totalCredits), style = MaterialTheme.typography.bodySmall, color = AdvanceCreditBlue, fontWeight = FontWeight.SemiBold)
                        }
                        if (statedClosing != null) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Stated Closing:", style = MaterialTheme.typography.bodySmall)
                                Text(CurrencyUtils.formatPaise(statedClosing), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            // Staged Items Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Staged Transactions (${stagedItems.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${validItems.size} will be posted",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // List of Staged Transactions
            items(stagedItems, key = { it.id }) { item ->
                StagedItemCard(
                    item = item,
                    onToggleRejection = { onToggleRejection(item) },
                    onEdit = { onEditItem(item) },
                    onDelete = { onDeleteItem(item.id) }
                )
            }

            // Post verified entries button
            item {
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = { onCommit(activeJob.id) },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = validItems.isNotEmpty() && uiState.selectedCustomer != null && activeJob.status != "COMMITTED",
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        if (activeJob.status == "COMMITTED") "Already Committed to Ledger"
                        else "Post ${validItems.size} Verified Entries to Ledger"
                    )
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
fun CustomerSelectorRow(
    selectedCustomer: CustomerEntity?,
    customers: List<CustomerEntity>,
    onSelectCustomer: (CustomerEntity) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Target Customer Account *", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
        Box {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                    .clickable { expanded = true }
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = selectedCustomer?.name ?: "Select Customer to link transactions...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (selectedCustomer != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error,
                        fontWeight = if (selectedCustomer != null) FontWeight.Medium else FontWeight.Normal
                    )
                    Text("Change", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }

            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                customers.forEach { cust ->
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(cust.name, fontWeight = FontWeight.SemiBold)
                                if (!cust.phone.isNullOrBlank()) {
                                    Text(cust.phone, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        },
                        onClick = {
                            onSelectCustomer(cust)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun StagedItemCard(
    item: AIStagedTransactionEntity,
    onToggleRejection: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val isRejected = item.reviewStatus == "REJECTED"
    val isCommitted = item.reviewStatus == "COMMITTED"
    val isVerified = item.reviewStatus == "VERIFIED"
    val isPending = item.reviewStatus == "PENDING"
    val isDebit = item.transactionType == "DEBIT"
    val typeColor = if (isDebit) AppColors.current.primaryText else AppColors.current.success

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp)),
        colors = CardDefaults.cardColors(
            containerColor = if (isRejected) AppColors.current.secondarySurface.copy(alpha = 0.4f)
            else MaterialTheme.colorScheme.surface
        ),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Source & Review Status Badge Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Status badge: Distinguish AI Suggestion vs User Approved
                val (reviewLabel, reviewBg, reviewColor) = when {
                    isCommitted -> Triple("Posted to Ledger", AppColors.current.successContainer, AppColors.current.success)
                    isVerified -> Triple("User Verified", AppColors.current.successContainer, AppColors.current.success)
                    isRejected -> Triple("Rejected", AppColors.current.secondarySurface, AppColors.current.secondaryText)
                    else -> Triple("AI Suggestion • Needs Review", AppColors.current.warningContainer, AppColors.current.warning)
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(reviewBg)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = reviewLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = reviewColor
                    )
                }

                if (item.confidenceScore > 0f) {
                    Text(
                        text = "Confidence: ${(item.confidenceScore * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = AppColors.current.secondaryText
                    )
                }
            }

            // Duplicate warning if any
            if (item.isDuplicateSuspect && !isRejected && !isCommitted) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(AppColors.current.warningContainer)
                        .border(1.dp, AppColors.current.warning.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = AppColors.current.warning, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = item.duplicateMatchReason ?: "Suspect duplicate transaction",
                        style = MaterialTheme.typography.labelSmall,
                        color = AppColors.current.warning,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.rawDescription,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textDecoration = if (isRejected) TextDecoration.LineThrough else TextDecoration.None
                    )
                    Text(
                        text = item.rawDateText ?: "No Date",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppColors.current.secondaryText
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = CurrencyUtils.formatPaise(item.parsedAmountPaise),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isRejected) AppColors.current.secondaryText else typeColor,
                        textDecoration = if (isRejected) TextDecoration.LineThrough else TextDecoration.None
                    )

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(
                                if (isDebit) AppColors.current.secondarySurface
                                else AppColors.current.successContainer
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = item.transactionType,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isDebit) MaterialTheme.colorScheme.onSurface else AppColors.current.success,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (!isCommitted) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onToggleRejection,
                        modifier = Modifier.height(32.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp)
                    ) {
                        Text(if (isRejected) "Restore" else "Reject", style = MaterialTheme.typography.labelSmall)
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit", modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                    }
                }
            } else {
                Text(
                    text = "✓ Committed to Ledger",
                    style = MaterialTheme.typography.labelSmall,
                    color = AppColors.current.success,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun EditStagedItemDialog(
    item: AIStagedTransactionEntity,
    onDismiss: () -> Unit,
    onConfirm: (AIStagedTransactionEntity) -> Unit
) {
    var description by remember { mutableStateOf(item.rawDescription) }
    var amountText by remember { mutableStateOf(CurrencyUtils.formatForInput(item.parsedAmountPaise)) }
    var selectedType by remember { mutableStateOf(item.transactionType) }
    var dateText by remember { mutableStateOf(item.rawDateText ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Staged Entry", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description") },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedType == "DEBIT",
                        onClick = { selectedType = "DEBIT" },
                        label = { Text("DEBIT (+)") }
                    )
                    FilterChip(
                        selected = selectedType == "CREDIT",
                        onClick = { selectedType = "CREDIT" },
                        label = { Text("CREDIT (-)") }
                    )
                }

                OutlinedTextField(
                    value = dateText,
                    onValueChange = { dateText = it },
                    label = { Text("Date (e.g. 15/11/2026)") },
                    modifier = Modifier.fillMaxWidth()
                )

                if (error != null) {
                    Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val parsedPaise = CurrencyUtils.parseRupeesToPaise(amountText)
                if (parsedPaise == null || parsedPaise <= 0L) {
                    error = "Enter a valid amount"
                    return@Button
                }
                onConfirm(
                    item.copy(
                        rawDescription = description.trim(),
                        rawAmountText = parsedPaise.toString(),
                        parsedAmountPaise = parsedPaise,
                        transactionType = selectedType,
                        rawDateText = dateText.trim(),
                        reviewStatus = "EDITED"
                    )
                )
            }) {
                Text("Save Changes")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun HistoryTabContent(
    jobs: List<AIImportJobEntity>,
    onSelectJob: (Long) -> Unit
) {
    val dateFormatter = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()) }

    if (jobs.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No statement import history yet", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(jobs) { job ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectJob(job.id) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(job.originalFilename, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            val isCommitted = job.status == "COMMITTED"
                            val color = if (isCommitted) ReceivableDebitGreen else Color(0xFFE65100)
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(color.copy(alpha = 0.15f))
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(job.status, color = color, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                        }

                        Text(
                            text = "${dateFormatter.format(Date(job.createdAt))} • ${job.extractionMode} • ${job.totalRecordsExtracted} records",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsTabContent(
    backendHealth: BackendHealthInfo?,
    onTestConnection: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Secure Gemini AI Proxy",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Firebase Cloud Functions 2nd Gen backend",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    val isConnected = backendHealth?.status == "Connected"
                    AppBadge(
                        text = if (isConnected) "Connected" else "Offline Fallback",
                        containerColor = if (isConnected) ReceivableDebitGreen.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (isConnected) ReceivableDebitGreen else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                Text(
                    text = "• Server-Side Security: GEMINI_API_KEY is stored exclusively in Google Cloud Secret Manager. No client API key is required.\n" +
                            "• Active Model: ${backendHealth?.model ?: "gemini-1.5-flash"}\n" +
                            "• Offline Resiliency: Built-in Google ML Kit OCR and regex heuristic parser automatically activate when offline or if server is unreachable.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (backendHealth != null) {
                    if (backendHealth.status == "Connected") {
                        Text(
                            text = "✓ Proxy Latency: ${backendHealth.latencyMs}ms | Secret: Configured",
                            style = MaterialTheme.typography.bodySmall,
                            color = ReceivableDebitGreen
                        )
                    } else if (backendHealth.errorMessage != null) {
                        Text(
                            text = "Status: ${backendHealth.errorMessage}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                Button(
                    onClick = onTestConnection,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Test AI Backend Connection")
                }
            }
        }
    }
}
