package com.ims.mobile.presentation.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import com.ims.mobile.presentation.billing.BillingSubScreen
import com.ims.mobile.presentation.billing.InvoiceCreationScreen
import com.ims.mobile.presentation.billing.InvoiceDetailsScreen
import com.ims.mobile.presentation.billing.InvoiceListScreen
import com.ims.mobile.presentation.billing.InvoiceViewModel

@Composable
fun BillingScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: InvoiceViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    when (val subScreen = uiState.currentSubScreen) {
        BillingSubScreen.InvoiceList -> {
            InvoiceListScreen(
                invoices = uiState.invoices,
                filteredInvoices = uiState.filteredInvoices,
                selectedFilter = uiState.statusFilter,
                searchQuery = uiState.searchQuery,
                onFilterSelect = { viewModel.setStatusFilter(it) },
                onSearchChange = { viewModel.setSearchQuery(it) },
                onInvoiceClick = { billId ->
                    viewModel.navigateTo(BillingSubScreen.InvoiceDetailsView(billId))
                },
                onNavigateToCreate = {
                    viewModel.navigateTo(BillingSubScreen.CreateInvoice)
                },
                onNavigateBack = onNavigateBack,
                modifier = modifier
            )
        }
        BillingSubScreen.CreateInvoice -> {
            InvoiceCreationScreen(
                uiState = uiState,
                viewModel = viewModel,
                onNavigateBack = {
                    viewModel.navigateBack()
                },
                modifier = modifier
            )
        }
        is BillingSubScreen.InvoiceDetailsView -> {
            InvoiceDetailsScreen(
                details = uiState.selectedInvoiceDetails,
                isLoading = uiState.isSubmitting,
                errorMessage = uiState.errorMessage,
                successMessage = uiState.successMessage,
                onNavigateBack = {
                    viewModel.navigateBack()
                },
                onRecordPayment = { amountPaise, mode, ref, notes ->
                    viewModel.recordPayment(subScreen.billId, amountPaise, mode, ref, notes)
                },
                onCancelInvoice = { reason, refundCustomer ->
                    viewModel.cancelInvoice(subScreen.billId, reason, refundCustomer)
                },
                onClearMessages = {
                    viewModel.clearMessages()
                },
                modifier = modifier
            )
        }
    }
}
