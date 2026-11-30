package com.ims.mobile.data.local.db.dao

import androidx.room.Dao
import androidx.room.Query

data class TableCountSummary(
    val categoriesCount: Long,
    val itemsCount: Long,
    val stockMovementsCount: Long,
    val customersCount: Long,
    val billsCount: Long,
    val billItemsCount: Long,
    val billPaymentsCount: Long,
    val ledgerTransactionsCount: Long,
    val aiImportJobsCount: Long,
    val aiStagedTransactionsCount: Long,
    val appSettingsCount: Long,
    val auditLogsCount: Long
)

@Dao
interface TestFoundationDao {
    @Query("SELECT COUNT(*) FROM categories WHERE is_active = 1")
    suspend fun getCategoriesCount(): Long

    @Query("SELECT COUNT(*) FROM items")
    suspend fun getItemsCount(): Long

    @Query("SELECT COUNT(*) FROM stock_movements")
    suspend fun getStockMovementsCount(): Long

    @Query("SELECT COUNT(*) FROM customers")
    suspend fun getCustomersCount(): Long

    @Query("SELECT COUNT(*) FROM bills")
    suspend fun getBillsCount(): Long

    @Query("SELECT COUNT(*) FROM bill_items")
    suspend fun getBillItemsCount(): Long

    @Query("SELECT COUNT(*) FROM bill_payments")
    suspend fun getBillPaymentsCount(): Long

    @Query("SELECT COUNT(*) FROM ledger_transactions")
    suspend fun getLedgerTransactionsCount(): Long

    @Query("SELECT COUNT(*) FROM ai_import_jobs")
    suspend fun getAiImportJobsCount(): Long

    @Query("SELECT COUNT(*) FROM ai_staged_transactions")
    suspend fun getAiStagedTransactionsCount(): Long

    @Query("SELECT COUNT(*) FROM app_settings")
    suspend fun getAppSettingsCount(): Long

    @Query("SELECT COUNT(*) FROM audit_logs")
    suspend fun getAuditLogsCount(): Long
}
