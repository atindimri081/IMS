package com.ims.mobile.di

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.ims.mobile.data.local.db.DatabaseTransactionRunner
import com.ims.mobile.data.local.db.IMSDatabase
import com.ims.mobile.data.local.db.RoomTransactionRunner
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
import com.ims.mobile.data.local.db.migration.Migrations
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context
    ): IMSDatabase {
        return Room.databaseBuilder(
            context,
            IMSDatabase::class.java,
            IMSDatabase.DATABASE_NAME
        )
            .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
            .addCallback(object : RoomDatabase.Callback() {
                override fun onOpen(db: SupportSQLiteDatabase) {
                    super.onOpen(db)
                    // Enforce database invariants
                    db.execSQL("PRAGMA foreign_keys = ON;")
                }
            })
            .addMigrations(*Migrations.ALL_MIGRATIONS)
            // NOTE: Destructive migration is strictly forbidden
            .build()
    }

    @Provides
    fun provideParentCategoryDao(database: IMSDatabase): ParentCategoryDao = database.parentCategoryDao()

    @Provides
    fun provideCategoryDao(database: IMSDatabase): CategoryDao = database.categoryDao()

    @Provides
    fun provideItemDao(database: IMSDatabase): ItemDao = database.itemDao()

    @Provides
    fun provideStockMovementDao(database: IMSDatabase): StockMovementDao = database.stockMovementDao()

    @Provides
    fun provideCustomerDao(database: IMSDatabase): CustomerDao = database.customerDao()

    @Provides
    fun provideCustomerPaymentDao(database: IMSDatabase): CustomerPaymentDao = database.customerPaymentDao()

    @Provides
    fun provideBillDao(database: IMSDatabase): BillDao = database.billDao()

    @Provides
    fun provideBillItemDao(database: IMSDatabase): BillItemDao = database.billItemDao()

    @Provides
    fun provideBillPaymentDao(database: IMSDatabase): BillPaymentDao = database.billPaymentDao()

    @Provides
    fun provideLedgerTransactionDao(database: IMSDatabase): LedgerTransactionDao = database.ledgerTransactionDao()

    @Provides
    fun provideAIImportJobDao(database: IMSDatabase): AIImportJobDao = database.aiImportJobDao()

    @Provides
    fun provideAIStagedTransactionDao(database: IMSDatabase): AIStagedTransactionDao = database.aiStagedTransactionDao()

    @Provides
    fun provideAppSettingDao(database: IMSDatabase): AppSettingDao = database.appSettingDao()

    @Provides
    fun provideAuditLogDao(database: IMSDatabase): AuditLogDao = database.auditLogDao()

    @Provides
    fun provideInvoiceSequenceDao(database: IMSDatabase): InvoiceSequenceDao = database.invoiceSequenceDao()

    @Provides
    fun provideTestFoundationDao(database: IMSDatabase): TestFoundationDao = database.testFoundationDao()

    @Provides
    @Singleton
    fun provideTransactionRunner(database: IMSDatabase): DatabaseTransactionRunner {
        return RoomTransactionRunner(database)
    }
}
