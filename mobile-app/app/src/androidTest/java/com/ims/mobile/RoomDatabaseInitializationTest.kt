package com.ims.mobile

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ims.mobile.data.local.db.IMSDatabase
import com.ims.mobile.data.local.db.entity.AppSettingEntity
import com.ims.mobile.data.local.db.entity.CategoryEntity
import com.ims.mobile.data.local.db.entity.CustomerEntity
import com.ims.mobile.data.local.db.entity.ItemEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoomDatabaseInitializationTest {

    private lateinit var db: IMSDatabase

    @Before
    fun createDb() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, IMSDatabase::class.java)
            .addCallback(object : RoomDatabase.Callback() {
                override fun onOpen(sqliteDb: SupportSQLiteDatabase) {
                    super.onOpen(sqliteDb)
                    sqliteDb.execSQL("PRAGMA foreign_keys = ON;")
                }
            })
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun closeDb() {
        db.close()
    }

    @Test
    fun testDatabaseInitializationAndEntityInsertion() = runBlocking {
        // 1. Insert Category
        val categoryId = db.categoryDao().insert(
            CategoryEntity(name = "General", description = "Default Category")
        )
        assertTrue(categoryId > 0)

        // 2. Insert Item referencing Category
        val itemId = db.itemDao().insert(
            ItemEntity(
                categoryId = categoryId,
                sku = "SKU-001",
                name = "Test Item",
                costPricePaise = 5000L,
                sellingPricePaise = 7500L
            )
        )
        assertTrue(itemId > 0)

        // 3. Insert Customer
        val customerId = db.customerDao().insert(
            CustomerEntity(
                name = "Test Customer",
                phone = "9876543210",
                openingBalancePaise = 10000L
            )
        )
        assertTrue(customerId > 0)

        // 4. Insert App Setting
        db.appSettingDao().set(
            AppSettingEntity(key = "theme_mode", value = "light")
        )
        val settingValue = db.appSettingDao().get("theme_mode")
        assertEquals("light", settingValue)

        // 5. Verify Table Counts via TestFoundationDao
        val counts = db.testFoundationDao()
        assertEquals(1L, counts.getCategoriesCount())
        assertEquals(1L, counts.getItemsCount())
        assertEquals(1L, counts.getCustomersCount())
        assertEquals(1L, counts.getAppSettingsCount())
        assertEquals(0L, counts.getBillsCount())
        assertEquals(0L, counts.getAuditLogsCount())
    }

    @Test
    fun testForeignKeyConstraintEnforcement() = runBlocking {
        // Attempting to insert an item with non-existent category ID (999) must fail
        val invalidItem = ItemEntity(
            categoryId = 999L, // Does not exist
            name = "Orphan Item"
        )

        try {
            db.itemDao().insert(invalidItem)
            fail("Expected SQLiteConstraintException due to foreign key violation")
        } catch (e: SQLiteConstraintException) {
            // Expected foreign key violation
            assertNotNull(e)
        }
    }
}
