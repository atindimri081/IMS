package com.ims.mobile.presentation.customer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ims.mobile.data.local.db.entity.CustomerEntity
import com.ims.mobile.data.local.db.model.LedgerTransactionType
import com.ims.mobile.data.local.db.model.LedgerTransactionWithCustomer
import com.ims.mobile.data.repository.CustomerRepository
import com.ims.mobile.data.repository.LedgerRepository
import com.ims.mobile.presentation.ledger.LedgerTypeFilter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface CustomerSubScreen {
    data object CustomerList : CustomerSubScreen
    data class CustomerDetails(val customerId: Long) : CustomerSubScreen
}

enum class CustomerFilter(val displayName: String) {
    ALL("All"),
    ACTIVE("Active"),
    INACTIVE("Inactive")
}

data class CustomerUiState(
    val currentSubScreen: CustomerSubScreen = CustomerSubScreen.CustomerList,
    val customers: List<CustomerEntity> = emptyList(),
    val filteredCustomers: List<CustomerEntity> = emptyList(),
    val totalCount: Int = 0,
    val activeCount: Int = 0,
    val searchQuery: String = "",
    val filter: CustomerFilter = CustomerFilter.ALL,
    val selectedCustomer: CustomerEntity? = null,
    val customerTransactions: List<LedgerTransactionWithCustomer> = emptyList(),
    val filteredCustomerTransactions: List<LedgerTransactionWithCustomer> = emptyList(),
    val customerLedgerTypeFilter: LedgerTypeFilter = LedgerTypeFilter.ALL,
    val isAddTransactionOpen: Boolean = false,
    val isRecordPaymentOpen: Boolean = false,
    val isStatementOpen: Boolean = false,
    val transactionToReverse: LedgerTransactionWithCustomer? = null,
    val isFormOpen: Boolean = false,
    val editingCustomer: CustomerEntity? = null,
    val isEditNotesOpen: Boolean = false,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null
)

@HiltViewModel
class CustomerViewModel @Inject constructor(
    private val customerRepository: CustomerRepository,
    val ledgerRepository: LedgerRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(CustomerUiState())
    val uiState: StateFlow<CustomerUiState> = _uiState.asStateFlow()

    private var detailsJob: Job? = null
    private var transactionsJob: Job? = null

    init {
        viewModelScope.launch {
            customerRepository.getAllCustomers().collect { allCustomers ->
                _uiState.update { state ->
                    val filtered = applyFilterAndSearch(allCustomers, state.searchQuery, state.filter)
                    val updatedSelected = if (state.currentSubScreen is CustomerSubScreen.CustomerDetails) {
                        val id = (state.currentSubScreen as CustomerSubScreen.CustomerDetails).customerId
                        allCustomers.find { it.id == id } ?: state.selectedCustomer
                    } else {
                        state.selectedCustomer
                    }

                    state.copy(
                        customers = allCustomers,
                        filteredCustomers = filtered,
                        totalCount = allCustomers.size,
                        activeCount = allCustomers.count { it.isActive },
                        selectedCustomer = updatedSelected
                    )
                }
            }
        }
    }

    fun setSearchQuery(query: String) {
        _uiState.update { state ->
            val filtered = applyFilterAndSearch(state.customers, query, state.filter)
            state.copy(searchQuery = query, filteredCustomers = filtered)
        }
    }

    fun setFilter(filter: CustomerFilter) {
        _uiState.update { state ->
            val filtered = applyFilterAndSearch(state.customers, state.searchQuery, filter)
            state.copy(filter = filter, filteredCustomers = filtered)
        }
    }

    fun selectCustomer(customerId: Long) {
        val customer = _uiState.value.customers.find { it.id == customerId }
        _uiState.update {
            it.copy(
                currentSubScreen = CustomerSubScreen.CustomerDetails(customerId),
                selectedCustomer = customer,
                errorMessage = null
            )
        }
        observeCustomerDetails(customerId)
    }

    private fun observeCustomerDetails(customerId: Long) {
        detailsJob?.cancel()
        detailsJob = viewModelScope.launch {
            customerRepository.getCustomerByIdFlow(customerId).collect { customer ->
                _uiState.update { it.copy(selectedCustomer = customer) }
            }
        }

        transactionsJob?.cancel()
        transactionsJob = viewModelScope.launch {
            ledgerRepository.getTransactionsByCustomerId(customerId).collect { transactions ->
                _uiState.update { state ->
                    val filtered = filterCustomerTransactions(transactions, state.customerLedgerTypeFilter)
                    state.copy(
                        customerTransactions = transactions,
                        filteredCustomerTransactions = filtered
                    )
                }
            }
        }
    }

    fun setCustomerLedgerTypeFilter(filter: LedgerTypeFilter) {
        _uiState.update { state ->
            val filtered = filterCustomerTransactions(state.customerTransactions, filter)
            state.copy(customerLedgerTypeFilter = filter, filteredCustomerTransactions = filtered)
        }
    }

    fun openAddCustomerTransaction() {
        _uiState.update { it.copy(isAddTransactionOpen = true, errorMessage = null) }
    }

    fun closeAddCustomerTransaction() {
        _uiState.update { it.copy(isAddTransactionOpen = false) }
    }

    fun recordCustomerTransaction(
        customerId: Long,
        type: LedgerTransactionType,
        amountPaise: Long,
        transactionDate: Long,
        description: String
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            val result = ledgerRepository.recordTransaction(
                customerId = customerId,
                type = type,
                amountPaise = amountPaise,
                transactionDate = transactionDate,
                description = description
            )
            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            isAddTransactionOpen = false,
                            successMessage = "Transaction of ${type.displayName} posted"
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = error.message ?: "Failed to post transaction"
                        )
                    }
                }
            )
        }
    }

    fun navigateBack() {
        detailsJob?.cancel()
        transactionsJob?.cancel()
        _uiState.update {
            it.copy(
                currentSubScreen = CustomerSubScreen.CustomerList,
                selectedCustomer = null,
                customerTransactions = emptyList(),
                filteredCustomerTransactions = emptyList(),
                isEditNotesOpen = false,
                isAddTransactionOpen = false,
                errorMessage = null
            )
        }
    }

    fun openCreateForm() {
        _uiState.update {
            it.copy(
                isFormOpen = true,
                editingCustomer = null,
                errorMessage = null
            )
        }
    }

    fun openEditForm(customer: CustomerEntity) {
        _uiState.update {
            it.copy(
                isFormOpen = true,
                editingCustomer = customer,
                errorMessage = null
            )
        }
    }

    fun closeForm() {
        _uiState.update {
            it.copy(
                isFormOpen = false,
                editingCustomer = null
            )
        }
    }

    fun openEditNotes() {
        _uiState.update { it.copy(isEditNotesOpen = true, errorMessage = null) }
    }

    fun closeEditNotes() {
        _uiState.update { it.copy(isEditNotesOpen = false) }
    }

    fun updateNotes(customerId: Long, notes: String?) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            val result = customerRepository.updateCustomerNotes(customerId, notes)
            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            isEditNotesOpen = false,
                            successMessage = "Customer notes updated successfully"
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = error.message ?: "Failed to update notes"
                        )
                    }
                }
            )
        }
    }

    fun saveCustomer(
        id: Long = 0L,
        name: String,
        phone: String?,
        email: String?,
        address: String?,
        notes: String?,
        isActive: Boolean,
        onSuccess: (() -> Unit)? = null
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }

            val result = customerRepository.saveCustomer(
                id = id,
                name = name,
                phone = phone,
                email = email,
                address = address,
                notes = notes,
                isActive = isActive
            )

            result.fold(
                onSuccess = { savedId ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            isFormOpen = false,
                            editingCustomer = null,
                            successMessage = if (id == 0L) "Customer '$name' created successfully" else "Customer '$name' updated"
                        )
                    }
                    onSuccess?.invoke()
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = error.message ?: "Failed to save customer"
                        )
                    }
                }
            )
        }
    }

    fun toggleCustomerActive(id: Long) {
        viewModelScope.launch {
            val result = customerRepository.toggleCustomerActive(id)
            result.fold(
                onSuccess = { newActive ->
                    val statusText = if (newActive) "activated" else "marked inactive"
                    _uiState.update { it.copy(successMessage = "Customer $statusText") }
                },
                onFailure = { error ->
                    _uiState.update { it.copy(errorMessage = error.message ?: "Failed to update status") }
                }
            )
        }
    }

    fun openRecordPayment() {
        _uiState.update { it.copy(isRecordPaymentOpen = true, errorMessage = null) }
    }

    fun closeRecordPayment() {
        _uiState.update { it.copy(isRecordPaymentOpen = false) }
    }

    fun recordCustomerPayment(
        amountPaise: Long,
        paymentDate: Long,
        paymentMode: String,
        referenceNumber: String?,
        notes: String?
    ) {
        val customer = _uiState.value.selectedCustomer ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            val result = ledgerRepository.recordCustomerPayment(
                customerId = customer.id,
                amountPaise = amountPaise,
                paymentDate = paymentDate,
                paymentMode = paymentMode,
                referenceNumber = referenceNumber,
                notes = notes
            )
            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            isRecordPaymentOpen = false,
                            successMessage = "Payment of ${com.ims.mobile.util.CurrencyUtils.formatPaise(amountPaise)} recorded successfully"
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = error.message ?: "Failed to record payment"
                        )
                    }
                }
            )
        }
    }

    fun openStatementDialog() {
        _uiState.update { it.copy(isStatementOpen = true) }
    }

    fun closeStatementDialog() {
        _uiState.update { it.copy(isStatementOpen = false) }
    }

    fun openReverseDialog(transaction: LedgerTransactionWithCustomer) {
        _uiState.update { it.copy(transactionToReverse = transaction, errorMessage = null) }
    }

    fun closeReverseDialog() {
        _uiState.update { it.copy(transactionToReverse = null) }
    }

    fun confirmReverse(transactionId: Long, reason: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            val result = ledgerRepository.reverseTransaction(transactionId, reason)
            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            transactionToReverse = null,
                            successMessage = "Compensating reversal transaction posted successfully"
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = error.message ?: "Failed to reverse transaction"
                        )
                    }
                }
            )
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, successMessage = null) }
    }

    private fun applyFilterAndSearch(
        customers: List<CustomerEntity>,
        query: String,
        filter: CustomerFilter
    ): List<CustomerEntity> {
        val trimmed = query.trim()
        return customers.filter { customer ->
            val matchesSearch = if (trimmed.isEmpty()) {
                true
            } else {
                customer.name.contains(trimmed, ignoreCase = true) ||
                        (customer.phone != null && customer.phone.contains(trimmed, ignoreCase = true)) ||
                        (customer.address != null && customer.address.contains(trimmed, ignoreCase = true))
            }

            val matchesStatus = when (filter) {
                CustomerFilter.ALL -> true
                CustomerFilter.ACTIVE -> customer.isActive
                CustomerFilter.INACTIVE -> !customer.isActive
            }

            matchesSearch && matchesStatus
        }
    }

    private fun filterCustomerTransactions(
        transactions: List<LedgerTransactionWithCustomer>,
        filter: LedgerTypeFilter
    ): List<LedgerTransactionWithCustomer> {
        return when (filter) {
            LedgerTypeFilter.ALL -> transactions
            LedgerTypeFilter.DEBITS_ONLY -> transactions.filter { it.debitAmountPaise > 0L }
            LedgerTypeFilter.CREDITS_ONLY -> transactions.filter { it.creditAmountPaise > 0L }
        }
    }
}
