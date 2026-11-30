package com.ims.mobile.presentation.ledger

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ims.mobile.data.local.db.entity.CustomerEntity
import com.ims.mobile.data.local.db.model.BalanceAuditResult
import com.ims.mobile.data.local.db.model.CustomerPaymentWithDetails
import com.ims.mobile.data.local.db.model.LedgerSummary
import com.ims.mobile.data.local.db.model.LedgerTransactionType
import com.ims.mobile.data.local.db.model.LedgerTransactionWithCustomer
import com.ims.mobile.data.repository.CustomerRepository
import com.ims.mobile.data.repository.LedgerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class LedgerTab(val title: String) {
    TRANSACTIONS("Transactions"),
    PAYMENTS("Payments"),
    RECONCILIATION("Audit & Reconcile")
}

enum class LedgerTypeFilter(val displayName: String) {
    ALL("All Entries"),
    DEBITS_ONLY("Debits (+)"),
    CREDITS_ONLY("Credits (-)")
}

data class LedgerUiState(
    val selectedTab: LedgerTab = LedgerTab.TRANSACTIONS,
    val transactions: List<LedgerTransactionWithCustomer> = emptyList(),
    val filteredTransactions: List<LedgerTransactionWithCustomer> = emptyList(),
    val payments: List<CustomerPaymentWithDetails> = emptyList(),
    val filteredPayments: List<CustomerPaymentWithDetails> = emptyList(),
    val customers: List<CustomerEntity> = emptyList(),
    val summary: LedgerSummary = LedgerSummary(),
    val selectedCustomerId: Long? = null,
    val selectedCustomer: CustomerEntity? = null,
    val typeFilter: LedgerTypeFilter = LedgerTypeFilter.ALL,
    val searchQuery: String = "",
    val isAddEntryOpen: Boolean = false,
    val entryPreselectedCustomer: CustomerEntity? = null,
    val isRecordPaymentOpen: Boolean = false,
    val paymentPreselectedCustomer: CustomerEntity? = null,
    val transactionToReverse: LedgerTransactionWithCustomer? = null,
    val isSubmitting: Boolean = false,
    val isAuditing: Boolean = false,
    val isReconciling: Boolean = false,
    val auditResults: List<BalanceAuditResult> = emptyList(),
    val errorMessage: String? = null,
    val successMessage: String? = null
)

@HiltViewModel
class LedgerViewModel @Inject constructor(
    private val ledgerRepository: LedgerRepository,
    private val customerRepository: CustomerRepository
) : ViewModel() {

    private val _selectedTab = MutableStateFlow(LedgerTab.TRANSACTIONS)
    private val _selectedCustomerId = MutableStateFlow<Long?>(null)
    private val _typeFilter = MutableStateFlow(LedgerTypeFilter.ALL)
    private val _searchQuery = MutableStateFlow("")

    private val _dialogState = MutableStateFlow(DialogState())
    private val _paymentDialogState = MutableStateFlow(PaymentDialogState())
    private val _reversalDialogState = MutableStateFlow(ReversalDialogState())
    private val _auditState = MutableStateFlow(AuditState())
    private val _messages = MutableStateFlow(MessageState())

    private data class DialogState(
        val isOpen: Boolean = false,
        val preselectedCustomer: CustomerEntity? = null,
        val isSubmitting: Boolean = false
    )

    private data class PaymentDialogState(
        val isOpen: Boolean = false,
        val preselectedCustomer: CustomerEntity? = null,
        val isSubmitting: Boolean = false
    )

    private data class ReversalDialogState(
        val transaction: LedgerTransactionWithCustomer? = null,
        val isSubmitting: Boolean = false
    )

    private data class AuditState(
        val isAuditing: Boolean = false,
        val isReconciling: Boolean = false,
        val results: List<BalanceAuditResult> = emptyList()
    )

    private data class MessageState(
        val errorMessage: String? = null,
        val successMessage: String? = null
    )

    // Combine transactions, payments, customers, and summary
    private val _baseData = combine(
        ledgerRepository.getAllTransactions(),
        ledgerRepository.getAllPayments(),
        customerRepository.getAllCustomers(),
        ledgerRepository.getLedgerSummary()
    ) { transactions, payments, customers, summary ->
        DataSnapshot(transactions, payments, customers, summary)
    }

    private data class DataSnapshot(
        val transactions: List<LedgerTransactionWithCustomer>,
        val payments: List<CustomerPaymentWithDetails>,
        val customers: List<CustomerEntity>,
        val summary: LedgerSummary
    )

    private data class FilterState(
        val tab: LedgerTab,
        val customerId: Long?,
        val typeFilter: LedgerTypeFilter,
        val searchQuery: String
    )

    private val _filterState = combine(
        _selectedTab,
        _selectedCustomerId,
        _typeFilter,
        _searchQuery
    ) { tab, customerId, typeFilter, query ->
        FilterState(tab, customerId, typeFilter, query)
    }

    private data class DialogsSnapshot(
        val entryDialog: DialogState,
        val paymentDialog: PaymentDialogState,
        val reversalDialog: ReversalDialogState,
        val audit: AuditState
    )

    private val _allDialogs = combine(
        _dialogState,
        _paymentDialogState,
        _reversalDialogState,
        _auditState
    ) { d, p, r, a ->
        DialogsSnapshot(d, p, r, a)
    }

    val uiState: StateFlow<LedgerUiState> = combine(
        _baseData,
        _filterState,
        _allDialogs,
        _messages
    ) { baseData, filters, dialogs, messages ->
        val customerId = filters.customerId
        val typeFilter = filters.typeFilter
        val trimmedQuery = filters.searchQuery.trim()

        // Filter Transactions
        val filteredTx = baseData.transactions.filter { tx ->
            val matchesCustomer = (customerId == null || tx.customerId == customerId)
            val matchesType = when (typeFilter) {
                LedgerTypeFilter.ALL -> true
                LedgerTypeFilter.DEBITS_ONLY -> tx.debitAmountPaise > 0L
                LedgerTypeFilter.CREDITS_ONLY -> tx.creditAmountPaise > 0L
            }
            val matchesSearch = if (trimmedQuery.isEmpty()) {
                true
            } else {
                tx.customerName.contains(trimmedQuery, ignoreCase = true) ||
                        (tx.customerPhone != null && tx.customerPhone.contains(trimmedQuery, ignoreCase = true)) ||
                        tx.description.contains(trimmedQuery, ignoreCase = true)
            }
            matchesCustomer && matchesType && matchesSearch
        }

        // Filter Payments
        val filteredPay = baseData.payments.filter { pay ->
            val matchesCustomer = (customerId == null || pay.customerId == customerId)
            val matchesSearch = if (trimmedQuery.isEmpty()) {
                true
            } else {
                pay.customerName.contains(trimmedQuery, ignoreCase = true) ||
                        (pay.customerPhone != null && pay.customerPhone.contains(trimmedQuery, ignoreCase = true)) ||
                        (pay.referenceNumber != null && pay.referenceNumber.contains(trimmedQuery, ignoreCase = true)) ||
                        (pay.notes != null && pay.notes.contains(trimmedQuery, ignoreCase = true))
            }
            matchesCustomer && matchesSearch
        }

        val activeCustomer = baseData.customers.find { it.id == customerId }

        LedgerUiState(
            selectedTab = filters.tab,
            transactions = baseData.transactions,
            filteredTransactions = filteredTx,
            payments = baseData.payments,
            filteredPayments = filteredPay,
            customers = baseData.customers,
            summary = baseData.summary,
            selectedCustomerId = customerId,
            selectedCustomer = activeCustomer,
            typeFilter = typeFilter,
            searchQuery = filters.searchQuery,
            isAddEntryOpen = dialogs.entryDialog.isOpen,
            entryPreselectedCustomer = dialogs.entryDialog.preselectedCustomer,
            isRecordPaymentOpen = dialogs.paymentDialog.isOpen,
            paymentPreselectedCustomer = dialogs.paymentDialog.preselectedCustomer,
            transactionToReverse = dialogs.reversalDialog.transaction,
            isSubmitting = dialogs.entryDialog.isSubmitting || dialogs.paymentDialog.isSubmitting || dialogs.reversalDialog.isSubmitting,
            isAuditing = dialogs.audit.isAuditing,
            isReconciling = dialogs.audit.isReconciling,
            auditResults = dialogs.audit.results,
            errorMessage = messages.errorMessage,
            successMessage = messages.successMessage
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        LedgerUiState()
    )

    fun setSelectedTab(tab: LedgerTab) {
        _selectedTab.value = tab
        if (tab == LedgerTab.RECONCILIATION && _auditState.value.results.isEmpty()) {
            runAudit()
        }
    }

    fun selectCustomerFilter(customerId: Long?) {
        _selectedCustomerId.value = customerId
    }

    fun setTypeFilter(typeFilter: LedgerTypeFilter) {
        _typeFilter.value = typeFilter
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    // Add Manual Entry Dialog
    fun openAddEntry(customer: CustomerEntity? = null) {
        _messages.update { it.copy(errorMessage = null) }
        _dialogState.value = DialogState(isOpen = true, preselectedCustomer = customer)
    }

    fun closeAddEntry() {
        _dialogState.value = DialogState(isOpen = false, preselectedCustomer = null)
    }

    fun recordTransaction(
        customerId: Long,
        type: LedgerTransactionType,
        amountPaise: Long,
        transactionDate: Long,
        description: String,
        onSuccess: (() -> Unit)? = null
    ) {
        viewModelScope.launch {
            _dialogState.update { it.copy(isSubmitting = true) }
            _messages.update { it.copy(errorMessage = null) }

            val result = ledgerRepository.recordTransaction(
                customerId = customerId,
                type = type,
                amountPaise = amountPaise,
                transactionDate = transactionDate,
                description = description
            )

            result.fold(
                onSuccess = {
                    _dialogState.value = DialogState(isOpen = false, preselectedCustomer = null)
                    _messages.value = MessageState(
                        successMessage = "Transaction of ${type.displayName} posted successfully"
                    )
                    onSuccess?.invoke()
                },
                onFailure = { error ->
                    _dialogState.update { it.copy(isSubmitting = false) }
                    _messages.update { it.copy(errorMessage = error.message ?: "Failed to post transaction") }
                }
            )
        }
    }

    // Record Payment Dialog
    fun openRecordPayment(customer: CustomerEntity? = null) {
        _messages.update { it.copy(errorMessage = null) }
        _paymentDialogState.value = PaymentDialogState(isOpen = true, preselectedCustomer = customer)
    }

    fun closeRecordPayment() {
        _paymentDialogState.value = PaymentDialogState(isOpen = false, preselectedCustomer = null)
    }

    fun recordPayment(
        customerId: Long,
        amountPaise: Long,
        paymentDate: Long,
        paymentMode: String,
        referenceNumber: String?,
        notes: String?,
        billId: Long? = null,
        onSuccess: (() -> Unit)? = null
    ) {
        viewModelScope.launch {
            _paymentDialogState.update { it.copy(isSubmitting = true) }
            _messages.update { it.copy(errorMessage = null) }

            val result = ledgerRepository.recordCustomerPayment(
                customerId = customerId,
                amountPaise = amountPaise,
                paymentDate = paymentDate,
                paymentMode = paymentMode,
                referenceNumber = referenceNumber,
                notes = notes,
                billId = billId
            )

            result.fold(
                onSuccess = {
                    _paymentDialogState.value = PaymentDialogState(isOpen = false, preselectedCustomer = null)
                    _messages.value = MessageState(
                        successMessage = "Payment of ${com.ims.mobile.util.CurrencyUtils.formatPaise(amountPaise)} recorded successfully"
                    )
                    onSuccess?.invoke()
                },
                onFailure = { error ->
                    _paymentDialogState.update { it.copy(isSubmitting = false) }
                    _messages.update { it.copy(errorMessage = error.message ?: "Failed to record payment") }
                }
            )
        }
    }

    // Reversal Dialog
    fun openReverseDialog(transaction: LedgerTransactionWithCustomer) {
        _messages.update { it.copy(errorMessage = null) }
        _reversalDialogState.value = ReversalDialogState(transaction = transaction)
    }

    fun closeReverseDialog() {
        _reversalDialogState.value = ReversalDialogState(transaction = null)
    }

    fun confirmReverse(
        transactionId: Long,
        reason: String,
        onSuccess: (() -> Unit)? = null
    ) {
        viewModelScope.launch {
            _reversalDialogState.update { it.copy(isSubmitting = true) }
            _messages.update { it.copy(errorMessage = null) }

            val result = ledgerRepository.reverseTransaction(transactionId, reason)

            result.fold(
                onSuccess = {
                    _reversalDialogState.value = ReversalDialogState(transaction = null)
                    _messages.value = MessageState(
                        successMessage = "Compensating reversal transaction posted successfully"
                    )
                    onSuccess?.invoke()
                },
                onFailure = { error ->
                    _reversalDialogState.update { it.copy(isSubmitting = false) }
                    _messages.update { it.copy(errorMessage = error.message ?: "Failed to reverse transaction") }
                }
            )
        }
    }

    // Audit & Reconciliation
    fun runAudit() {
        viewModelScope.launch {
            _auditState.update { it.copy(isAuditing = true) }
            val results = ledgerRepository.auditAllCustomerBalances()
            _auditState.update { it.copy(isAuditing = false, results = results) }
        }
    }

    fun reconcileCustomer(customerId: Long) {
        viewModelScope.launch {
            _auditState.update { it.copy(isReconciling = true) }
            val result = ledgerRepository.reconcileCustomerBalance(customerId)
            result.fold(
                onSuccess = {
                    runAudit()
                    _messages.value = MessageState(successMessage = "Customer balance synchronized with ledger")
                },
                onFailure = { error ->
                    _messages.update { it.copy(errorMessage = error.message ?: "Reconciliation failed") }
                }
            )
            _auditState.update { it.copy(isReconciling = false) }
        }
    }

    fun reconcileAllDiscrepancies() {
        viewModelScope.launch {
            _auditState.update { it.copy(isReconciling = true) }
            val result = ledgerRepository.reconcileAllCustomers()
            result.fold(
                onSuccess = { count ->
                    runAudit()
                    _messages.value = MessageState(successMessage = "Reconciled $count customer account(s)")
                },
                onFailure = { error ->
                    _messages.update { it.copy(errorMessage = error.message ?: "Global reconciliation failed") }
                }
            )
            _auditState.update { it.copy(isReconciling = false) }
        }
    }

    fun clearMessages() {
        _messages.value = MessageState()
    }
}
