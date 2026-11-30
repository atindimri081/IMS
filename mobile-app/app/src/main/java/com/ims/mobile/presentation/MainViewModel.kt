package com.ims.mobile.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ims.mobile.data.ai.BackendHealthInfo
import com.ims.mobile.data.ai.SecureGeminiClient
import com.ims.mobile.data.local.datastore.AppThemeMode
import com.ims.mobile.data.local.datastore.AppThemePalette
import com.ims.mobile.data.local.datastore.PreferencesManager
import com.ims.mobile.data.local.db.dao.AppSettingDao
import com.ims.mobile.data.local.db.dao.CategoryDao
import com.ims.mobile.data.local.db.dao.CustomerDao
import com.ims.mobile.data.local.db.dao.ItemDao
import com.ims.mobile.data.local.db.dao.LedgerTransactionDao
import com.ims.mobile.data.local.db.dao.TestFoundationDao
import com.ims.mobile.data.local.db.entity.AppSettingEntity
import com.ims.mobile.data.repository.InventoryRepository
import com.ims.mobile.presentation.navigation.Screen
import com.ims.mobile.util.CurrencyUtils
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

data class RecentActivityItem(
    val id: Long,
    val title: String,
    val subtitle: String,
    val amountFormatted: String,
    val isCredit: Boolean,
    val dateFormatted: String
)

data class MainUiState(
    val currentScreen: Screen = Screen.Home,
    val businessName: String = "My Business",
    val dbStatusMessage: String = "Initializing database...",
    val dbDetails: String = "",
    val categoriesCount: Long = 0,
    val itemsCount: Long = 0,
    val customersCount: Long = 0,
    val ledgerTransactionsCount: Long = 0,
    val totalReceivablesPaise: Long = 0L,
    val totalAdvancesPaise: Long = 0L,
    val lowStockCount: Int = 0,
    val reviewRequiredCount: Int = 0,
    val recentActivities: List<RecentActivityItem> = emptyList(),
    val testPersistenceResult: String = "",
    val aiBackendHealth: BackendHealthInfo? = null,
    val authUsername: String? = null,
    val authUserName: String? = null,
    val authUserRole: String? = null,
    val isLoggedIn: Boolean = false,
    val isLoginDialogVisible: Boolean = false,
    val loginError: String? = null,
    val isLoggingIn: Boolean = false
)

@HiltViewModel
class MainViewModel @Inject constructor(
    private val categoryDao: CategoryDao,
    private val customerDao: CustomerDao,
    private val itemDao: ItemDao,
    private val ledgerTransactionDao: LedgerTransactionDao,
    private val appSettingDao: AppSettingDao,
    private val testFoundationDao: TestFoundationDao,
    private val inventoryRepository: InventoryRepository,
    private val preferencesManager: PreferencesManager,
    private val secureGeminiClient: SecureGeminiClient,
    private val authRepository: com.ims.mobile.data.repository.AuthRepository
) : ViewModel() {

    val appThemeMode: StateFlow<AppThemeMode> = preferencesManager.appThemeMode.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        AppThemeMode.SYSTEM
    )

    val appThemePalette: StateFlow<AppThemePalette> = preferencesManager.appThemePalette.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        AppThemePalette.MIDNIGHT_TEAL
    )

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val dateFormat = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())

    init {
        viewModelScope.launch {
            inventoryRepository.syncApprovedCategories()
            verifyDatabaseFoundation()
        }
        viewModelScope.launch {
            preferencesManager.initializeFirstLaunchIfNeeded()
            preferencesManager.businessName.collect { name ->
                _uiState.update { it.copy(businessName = name) }
            }
        }
        viewModelScope.launch {
            authRepository.isLoggedIn.collect { loggedIn ->
                _uiState.update { it.copy(isLoggedIn = loggedIn) }
            }
        }
        viewModelScope.launch {
            authRepository.currentUsername.collect { user ->
                _uiState.update { it.copy(authUsername = user) }
            }
        }
        viewModelScope.launch {
            authRepository.currentUserName.collect { name ->
                _uiState.update { it.copy(authUserName = name) }
            }
        }
        viewModelScope.launch {
            authRepository.currentUserRole.collect { role ->
                _uiState.update { it.copy(authUserRole = role) }
            }
        }
        viewModelScope.launch {
            val health = secureGeminiClient.checkHealth()
            _uiState.update { it.copy(aiBackendHealth = health) }
        }
        // Observe customers for receivables and advances
        viewModelScope.launch {
            customerDao.getAll().collect { customers ->
                var receivables = 0L
                var advances = 0L
                for (c in customers) {
                    if (c.currentBalancePaise > 0) {
                        receivables += c.currentBalancePaise
                    } else if (c.currentBalancePaise < 0) {
                        advances += kotlin.math.abs(c.currentBalancePaise)
                    }
                }
                _uiState.update {
                    it.copy(
                        customersCount = customers.size.toLong(),
                        totalReceivablesPaise = receivables,
                        totalAdvancesPaise = advances
                    )
                }
            }
        }
        // Observe items for inventory count, low stock, and review required
        viewModelScope.launch {
            itemDao.getAllWithCategory().collect { items ->
                val lowStock = items.count { it.currentStockQty != null && it.currentStockQty > 0L && it.currentStockQty <= it.minStockAlert }
                val review = items.count { it.isReviewRequired }
                _uiState.update {
                    it.copy(
                        itemsCount = items.size.toLong(),
                        lowStockCount = lowStock,
                        reviewRequiredCount = review
                    )
                }
            }
        }
        // Observe recent ledger activities
        viewModelScope.launch {
            ledgerTransactionDao.getAllWithCustomer().collect { transactions ->
                val recent = transactions.take(5).map { tx ->
                    val isCredit = tx.creditAmountPaise > 0L
                    val amount = if (isCredit) tx.creditAmountPaise else tx.debitAmountPaise
                    val typeLabel = when (tx.transactionType) {
                        "PAYMENT" -> "Payment Received"
                        "INVOICE" -> "Sale Invoice"
                        "DEBIT_ADJUSTMENT" -> "Debit Adjustment"
                        "CREDIT_ADJUSTMENT" -> "Credit Adjustment"
                        "OPENING_BALANCE" -> "Opening Balance"
                        else -> tx.transactionType
                    }
                    RecentActivityItem(
                        id = tx.id,
                        title = tx.customerName,
                        subtitle = typeLabel,
                        amountFormatted = CurrencyUtils.formatPaise(amount),
                        isCredit = isCredit,
                        dateFormatted = dateFormat.format(Date(tx.transactionDate))
                    )
                }
                _uiState.update {
                    it.copy(
                        ledgerTransactionsCount = transactions.size.toLong(),
                        recentActivities = recent
                    )
                }
            }
        }
    }

    fun setAppThemeMode(themeMode: AppThemeMode) {
        viewModelScope.launch {
            preferencesManager.setAppThemeMode(themeMode)
        }
    }

    fun setAppThemePalette(palette: AppThemePalette) {
        viewModelScope.launch {
            preferencesManager.setAppThemePalette(palette)
        }
    }

    fun selectScreen(screen: Screen) {
        _uiState.update { it.copy(currentScreen = screen) }
    }


    fun setBusinessName(name: String) {
        viewModelScope.launch {
            preferencesManager.setBusinessName(name.trim())
        }
    }

    fun testAiBackendConnection(onResult: ((BackendHealthInfo) -> Unit)? = null) {
        viewModelScope.launch {
            val health = secureGeminiClient.checkHealth()
            _uiState.update { it.copy(aiBackendHealth = health) }
            onResult?.invoke(health)
        }
    }

    fun verifyDatabaseFoundation() {
        viewModelScope.launch {
            try {
                val catCount = testFoundationDao.getCategoriesCount()
                val itemsCount = testFoundationDao.getItemsCount()
                val stockCount = testFoundationDao.getStockMovementsCount()
                val custCount = testFoundationDao.getCustomersCount()
                val billsCount = testFoundationDao.getBillsCount()
                val billItemsCount = testFoundationDao.getBillItemsCount()
                val billPaymentsCount = testFoundationDao.getBillPaymentsCount()
                val ledgerCount = testFoundationDao.getLedgerTransactionsCount()
                val aiJobCount = testFoundationDao.getAiImportJobsCount()
                val aiStagedCount = testFoundationDao.getAiStagedTransactionsCount()
                val settingsCount = testFoundationDao.getAppSettingsCount()
                val auditCount = testFoundationDao.getAuditLogsCount()

                val details = "12 Entities Verified:\n" +
                        "• categories: $catCount\n" +
                        "• items: $itemsCount\n" +
                        "• stock_movements: $stockCount\n" +
                        "• customers: $custCount\n" +
                        "• bills: $billsCount\n" +
                        "• bill_items: $billItemsCount\n" +
                        "• bill_payments: $billPaymentsCount\n" +
                        "• ledger_transactions: $ledgerCount\n" +
                        "• ai_import_jobs: $aiJobCount\n" +
                        "• ai_staged_transactions: $aiStagedCount\n" +
                        "• app_settings: $settingsCount\n" +
                        "• audit_logs: $auditCount"

                _uiState.update {
                    it.copy(
                        dbStatusMessage = "Room SQLite Active: All 12 tables initialized and queryable in WAL mode.",
                        dbDetails = details,
                        categoriesCount = catCount,
                        itemsCount = itemsCount,
                        customersCount = custCount,
                        ledgerTransactionsCount = ledgerCount
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(dbStatusMessage = "Database verification error: ${e.message}")
                }
            }
        }
    }

    fun runPersistenceVerification() {
        viewModelScope.launch {
            try {
                val timestamp = System.currentTimeMillis()
                val testKey = "verification_test"
                val testValue = "persisted_at_$timestamp"

                // 1. Write record
                appSettingDao.set(
                    AppSettingEntity(
                        key = testKey,
                        value = testValue,
                        updatedAt = timestamp
                    )
                )

                // 2. Read back record
                val retrieved = appSettingDao.get(testKey)

                if (retrieved == testValue) {
                    val newSettingsCount = appSettingDao.count()
                    _uiState.update {
                        it.copy(
                            testPersistenceResult = "Persistence Verified! Record successfully written & read from SQLite (settings count: $newSettingsCount).",
                            dbStatusMessage = "Room SQLite Active & Verified (Record persisted: $testValue)"
                        )
                    }
                    verifyDatabaseFoundation()
                } else {
                    _uiState.update {
                        it.copy(testPersistenceResult = "Verification Mismatch: expected $testValue but got $retrieved")
                    }
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(testPersistenceResult = "Persistence Test Failed: ${e.message}")
                }
            }
        }
    }

    fun showLoginDialog(show: Boolean) {
        _uiState.update { it.copy(isLoginDialogVisible = show, loginError = null) }
    }

    fun login(username: String, password: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoggingIn = true, loginError = null) }
            when (val result = authRepository.login(username, password)) {
                is com.ims.mobile.data.repository.AuthResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoggingIn = false,
                            isLoginDialogVisible = false,
                            loginError = null
                        )
                    }
                }
                is com.ims.mobile.data.repository.AuthResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoggingIn = false,
                            loginError = result.message
                        )
                    }
                }
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            authRepository.logout()
        }
    }
}
