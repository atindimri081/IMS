package com.ims.mobile.presentation.ai

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ims.mobile.data.ai.BackendHealthInfo
import com.ims.mobile.data.ai.GeminiStatementExtractor
import com.ims.mobile.data.local.db.entity.AIImportJobEntity
import com.ims.mobile.data.local.db.entity.AIStagedTransactionEntity
import com.ims.mobile.data.local.db.entity.CustomerEntity
import com.ims.mobile.data.repository.AIImportRepository
import com.ims.mobile.data.repository.CustomerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class AIImportTab {
    WORKSPACE,
    HISTORY,
    SETTINGS
}

data class AIImportUiState(
    val currentTab: AIImportTab = AIImportTab.WORKSPACE,
    val jobs: List<AIImportJobEntity> = emptyList(),
    val activeJob: AIImportJobEntity? = null,
    val stagedTransactions: List<AIStagedTransactionEntity> = emptyList(),
    val customers: List<CustomerEntity> = emptyList(),
    val selectedCustomer: CustomerEntity? = null,
    val isProcessing: Boolean = false,
    val processingStep: String = "",
    val backendHealth: BackendHealthInfo? = null,
    val errorMessage: String? = null,
    val successMessage: String? = null
)

@HiltViewModel
class AIImportViewModel @Inject constructor(
    private val aiImportRepository: AIImportRepository,
    private val customerRepository: CustomerRepository,
    private val geminiStatementExtractor: GeminiStatementExtractor
) : ViewModel() {

    private val _currentTab = MutableStateFlow(AIImportTab.WORKSPACE)
    private val _activeJobId = MutableStateFlow<Long?>(null)
    private val _selectedCustomer = MutableStateFlow<CustomerEntity?>(null)
    private val _isProcessing = MutableStateFlow(false)
    private val _processingStep = MutableStateFlow("")
    private val _backendHealth = MutableStateFlow<BackendHealthInfo?>(null)
    private val _messages = MutableStateFlow<Pair<String?, String?>>(Pair(null, null))

    init {
        testBackendConnection()
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val _stagedTxFlow = _activeJobId.flatMapLatest { jobId ->
        if (jobId != null) {
            aiImportRepository.getStagedTransactions(jobId)
        } else {
            flowOf(emptyList())
        }
    }

    @Suppress("UNCHECKED_CAST")
    val uiState: StateFlow<AIImportUiState> = combine(
        _currentTab,
        aiImportRepository.getAllJobs(),
        _activeJobId,
        _stagedTxFlow,
        customerRepository.getAllCustomers(),
        _selectedCustomer,
        _isProcessing,
        _processingStep,
        _backendHealth,
        _messages
    ) { args ->
        val tab = args[0] as AIImportTab
        val jobs = args[1] as List<AIImportJobEntity>
        val activeJobId = args[2] as? Long
        val stagedList = args[3] as List<AIStagedTransactionEntity>
        val customers = args[4] as List<CustomerEntity>
        val selectedCustomer = args[5] as? CustomerEntity
        val isProcessing = args[6] as Boolean
        val processingStep = args[7] as String
        val backendHealth = args[8] as? BackendHealthInfo
        val messages = args[9] as Pair<*, *>

        val activeJob = jobs.find { it.id == activeJobId } ?: jobs.firstOrNull()

        // Auto-select matched customer if not manually chosen
        val effectiveCustomer = selectedCustomer ?: activeJob?.let { job ->
            stagedList.firstOrNull { it.matchedCustomerId != null }?.matchedCustomerId?.let { id ->
                customers.find { it.id == id }
            }
        }

        AIImportUiState(
            currentTab = tab,
            jobs = jobs,
            activeJob = activeJob,
            stagedTransactions = stagedList,
            customers = customers,
            selectedCustomer = effectiveCustomer,
            isProcessing = isProcessing,
            processingStep = processingStep,
            backendHealth = backendHealth,
            errorMessage = messages.first as? String,
            successMessage = messages.second as? String
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        AIImportUiState()
    )

    fun selectTab(tab: AIImportTab) {
        _currentTab.value = tab
    }

    fun selectJob(jobId: Long) {
        _activeJobId.value = jobId
        _currentTab.value = AIImportTab.WORKSPACE
    }

    fun selectCustomer(customer: CustomerEntity) {
        _selectedCustomer.value = customer
    }

    fun testBackendConnection() {
        viewModelScope.launch {
            val health = geminiStatementExtractor.checkBackendHealth()
            _backendHealth.value = health
        }
    }

    fun importPdfStatement(context: Context, uri: Uri) {
        viewModelScope.launch {
            _isProcessing.value = true
            _processingStep.value = "Reading and extracting text from PDF..."
            _messages.value = Pair(null, null)

            val result = aiImportRepository.processPdfStatement(context, uri)
            result.fold(
                onSuccess = { jobId ->
                    _activeJobId.value = jobId
                    _isProcessing.value = false
                    _processingStep.value = ""
                    _messages.value = Pair(null, "PDF processed successfully. Review staged entries below.")
                },
                onFailure = { error ->
                    _isProcessing.value = false
                    _processingStep.value = ""
                    _messages.value = Pair(error.message ?: "Failed to process PDF statement", null)
                }
            )
        }
    }

    fun updateStagedItem(transaction: AIStagedTransactionEntity) {
        viewModelScope.launch {
            aiImportRepository.updateStagedTransaction(transaction)
        }
    }

    fun toggleItemRejection(item: AIStagedTransactionEntity) {
        viewModelScope.launch {
            val newStatus = if (item.reviewStatus == "REJECTED") "PENDING" else "REJECTED"
            aiImportRepository.updateReviewStatus(item.id, newStatus)
        }
    }

    fun deleteStagedItem(id: Long) {
        viewModelScope.launch {
            aiImportRepository.deleteStagedTransaction(id)
        }
    }

    fun commitVerifiedEntries(jobId: Long) {
        val customer = _selectedCustomer.value
        if (customer == null) {
            _messages.value = Pair("Please select a target customer to post transactions", null)
            return
        }

        viewModelScope.launch {
            _isProcessing.value = true
            _processingStep.value = "Posting verified entries to ledger and updating customer balance..."
            _messages.value = Pair(null, null)

            val result = aiImportRepository.commitApprovedTransactions(jobId, customer.id)
            result.fold(
                onSuccess = { count ->
                    _isProcessing.value = false
                    _processingStep.value = ""
                    _messages.value = Pair(null, "Successfully posted $count entries to ${customer.name}'s ledger!")
                },
                onFailure = { error ->
                    _isProcessing.value = false
                    _processingStep.value = ""
                    _messages.value = Pair(error.message ?: "Failed to post entries to ledger", null)
                }
            )
        }
    }

    fun clearMessages() {
        _messages.value = Pair(null, null)
    }
}
