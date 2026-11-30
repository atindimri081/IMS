package com.ims.mobile.data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.ims.mobile.data.local.db.converter.Converters
import com.ims.mobile.data.local.db.dao.AIImportJobDao
import com.ims.mobile.data.local.db.dao.AIStagedTransactionDao
import com.ims.mobile.data.local.db.dao.AppSettingDao
import com.ims.mobile.data.local.db.dao.AuditLogDao
import com.ims.mobile.data.local.db.dao.BillDao
import com.ims.mobile.data.local.db.dao.BillItemDao
import com.ims.mobile.data.local.db.dao.BillPaymentDao
import com.ims.mobile.data.local.db.dao.CategoryDao
import com.ims.mobile.data.local.db.dao.CustomerDao
import com.ims.mobile.data.local.db.dao.CustomerPaymentDao
import com.ims.mobile.data.local.db.dao.InvoiceSequenceDao
import com.ims.mobile.data.local.db.dao.ItemDao
import com.ims.mobile.data.local.db.dao.LedgerTransactionDao
import com.ims.mobile.data.local.db.dao.ParentCategoryDao
import com.ims.mobile.data.local.db.dao.StockMovementDao
import com.ims.mobile.data.local.db.dao.TestFoundationDao
import com.ims.mobile.data.local.db.entity.AIImportJobEntity
import com.ims.mobile.data.local.db.entity.AIStagedTransactionEntity
import com.ims.mobile.data.local.db.entity.AppSettingEntity
import com.ims.mobile.data.local.db.entity.AuditLogEntity
import com.ims.mobile.data.local.db.entity.BillEntity
import com.ims.mobile.data.local.db.entity.BillItemEntity
import com.ims.mobile.data.local.db.entity.BillPaymentEntity
import com.ims.mobile.data.local.db.entity.CategoryEntity
import com.ims.mobile.data.local.db.entity.CustomerEntity
import com.ims.mobile.data.local.db.entity.CustomerPaymentEntity
import com.ims.mobile.data.local.db.entity.InvoiceSequenceEntity
import com.ims.mobile.data.local.db.entity.ItemEntity
import com.ims.mobile.data.local.db.entity.LedgerTransactionEntity
import com.ims.mobile.data.local.db.entity.ParentCategoryEntity
import com.ims.mobile.data.local.db.entity.StockMovementEntity

@Database(
    entities = [
        ParentCategoryEntity::class,
        CategoryEntity::class,
        ItemEntity::class,
        StockMovementEntity::class,
        CustomerEntity::class,
        BillEntity::class,
        BillItemEntity::class,
        BillPaymentEntity::class,
        CustomerPaymentEntity::class,
        LedgerTransactionEntity::class,
        AIImportJobEntity::class,
        AIStagedTransactionEntity::class,
        AppSettingEntity::class,
        AuditLogEntity::class,
        InvoiceSequenceEntity::class
    ],
    version = 6,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class IMSDatabase : RoomDatabase() {
    abstract fun parentCategoryDao(): ParentCategoryDao
    abstract fun categoryDao(): CategoryDao
    abstract fun itemDao(): ItemDao
    abstract fun stockMovementDao(): StockMovementDao
    abstract fun customerDao(): CustomerDao
    abstract fun customerPaymentDao(): CustomerPaymentDao
    abstract fun billDao(): BillDao
    abstract fun billItemDao(): BillItemDao
    abstract fun billPaymentDao(): BillPaymentDao
    abstract fun invoiceSequenceDao(): InvoiceSequenceDao
    abstract fun ledgerTransactionDao(): LedgerTransactionDao
    abstract fun aiImportJobDao(): AIImportJobDao
    abstract fun aiStagedTransactionDao(): AIStagedTransactionDao
    abstract fun appSettingDao(): AppSettingDao
    abstract fun auditLogDao(): AuditLogDao
    abstract fun testFoundationDao(): TestFoundationDao

    companion object {
        const val DATABASE_NAME = "ims_ledger.db"
    }
}
