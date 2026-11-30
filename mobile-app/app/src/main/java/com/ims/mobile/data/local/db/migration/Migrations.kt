package com.ims.mobile.data.local.db.migration

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Explicit, non-destructive Room database migrations.
 * Destructive fallback is strictly forbidden.
 */
object Migrations {

    /**
     * Migration 1 -> 2:
     * Adds the optional `description` column to the `items` table.
     */
    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE items ADD COLUMN description TEXT DEFAULT NULL")
        }
    }

    /**
     * Migration 2 -> 3:
     * Adds `customer_payments` table for general and bill-linked customer payments.
     */
    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS `customer_payments` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `customer_id` INTEGER NOT NULL,
                    `bill_id` INTEGER,
                    `ledger_transaction_id` INTEGER NOT NULL,
                    `amount_paise` INTEGER NOT NULL,
                    `payment_date` INTEGER NOT NULL,
                    `payment_mode` TEXT NOT NULL,
                    `reference_number` TEXT,
                    `notes` TEXT,
                    `created_at` INTEGER NOT NULL,
                    `FOREIGN KEY(`customer_id`) REFERENCES `customers`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(`bill_id`) REFERENCES `bills`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL,
                    FOREIGN KEY(`ledger_transaction_id`) REFERENCES `ledger_transactions`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
            """.trimIndent())
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_customer_payments_customer_id_payment_date` ON `customer_payments` (`customer_id`, `payment_date`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_customer_payments_bill_id` ON `customer_payments` (`bill_id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_customer_payments_ledger_transaction_id` ON `customer_payments` (`ledger_transaction_id`)")
        }
    }

    /**
     * Migration 3 -> 4:
     * Adds `parent_categories` table and hierarchical links for 3-tier product catalogue
     * (Parent Category -> Subcategory -> Product Variant).
     * Adds `parent_category_id` to `categories` and `items`, plus review and source fields to `items`.
     */
    val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            // 1. Create parent_categories table
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS `parent_categories` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `name` TEXT NOT NULL,
                    `description` TEXT,
                    `display_order` INTEGER NOT NULL DEFAULT 0,
                    `is_active` INTEGER NOT NULL DEFAULT 1,
                    `created_at` INTEGER NOT NULL,
                    `updated_at` INTEGER NOT NULL
                )
            """.trimIndent())
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_parent_categories_name` ON `parent_categories` (`name`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_parent_categories_is_active` ON `parent_categories` (`is_active`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_parent_categories_display_order` ON `parent_categories` (`display_order`)")

            // 2. Add parent_category_id to categories
            db.execSQL("ALTER TABLE categories ADD COLUMN parent_category_id INTEGER REFERENCES parent_categories(id) ON UPDATE NO ACTION ON DELETE RESTRICT")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_categories_parent_category_id` ON `categories` (`parent_category_id`)")

            // 3. Add parent_category_id, is_review_required, source_raw_quantity, source_notes to items
            db.execSQL("ALTER TABLE items ADD COLUMN parent_category_id INTEGER REFERENCES parent_categories(id) ON UPDATE NO ACTION ON DELETE RESTRICT")
            db.execSQL("ALTER TABLE items ADD COLUMN is_review_required INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE items ADD COLUMN source_raw_quantity TEXT DEFAULT NULL")
            db.execSQL("ALTER TABLE items ADD COLUMN source_notes TEXT DEFAULT NULL")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_items_parent_category_id` ON `items` (`parent_category_id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_items_is_review_required` ON `items` (`is_review_required`)")
        }
    }

    /**
     * Migration 4 -> 5:
     * Data integrity upgrade for products:
     * - Rebuilds `items` table so that `selling_price_paise` and `current_stock_qty` are nullable.
     * - Preserves confirmed 0 stock (0L) vs unknown stock (NULL).
     * - Preserves confirmed 0 price (0L) vs missing/unresolved price (NULL).
     * - Recreates all indices non-destructively.
     */
    val MIGRATION_4_5 = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS `items_new` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `category_id` INTEGER NOT NULL,
                    `parent_category_id` INTEGER,
                    `sku` TEXT,
                    `name` TEXT NOT NULL,
                    `description` TEXT,
                    `unit` TEXT NOT NULL,
                    `cost_price_paise` INTEGER NOT NULL,
                    `selling_price_paise` INTEGER,
                    `current_stock_qty` INTEGER,
                    `min_stock_alert` INTEGER NOT NULL,
                    `is_active` INTEGER NOT NULL,
                    `is_review_required` INTEGER NOT NULL,
                    `source_raw_quantity` TEXT,
                    `source_notes` TEXT,
                    `created_at` INTEGER NOT NULL,
                    `updated_at` INTEGER NOT NULL,
                    FOREIGN KEY(`category_id`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(`parent_category_id`) REFERENCES `parent_categories`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
            """.trimIndent())

            db.execSQL("""
                INSERT INTO `items_new` (
                    `id`, `category_id`, `parent_category_id`, `sku`, `name`, `description`, `unit`,
                    `cost_price_paise`, `selling_price_paise`, `current_stock_qty`, `min_stock_alert`,
                    `is_active`, `is_review_required`, `source_raw_quantity`, `source_notes`, `created_at`, `updated_at`
                )
                SELECT
                    `id`, `category_id`, `parent_category_id`, `sku`, `name`, `description`, `unit`,
                    `cost_price_paise`, `selling_price_paise`, `current_stock_qty`, `min_stock_alert`,
                    `is_active`, `is_review_required`, `source_raw_quantity`, `source_notes`, `created_at`, `updated_at`
                FROM `items`
            """.trimIndent())

            db.execSQL("DROP TABLE `items`")
            db.execSQL("ALTER TABLE `items_new` RENAME TO `items`")

            db.execSQL("CREATE INDEX IF NOT EXISTS `index_items_category_id` ON `items` (`category_id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_items_parent_category_id` ON `items` (`parent_category_id`)")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_items_sku` ON `items` (`sku`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_items_name` ON `items` (`name`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_items_is_active` ON `items` (`is_active`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_items_is_review_required` ON `items` (`is_review_required`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_items_current_stock_qty_min_stock_alert` ON `items` (`current_stock_qty`, `min_stock_alert`)")
        }
    }

    val MIGRATION_5_6 = object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            // 1. Add HSN and GST rate to items table
            db.execSQL("ALTER TABLE `items` ADD COLUMN `hsn_code` TEXT")
            db.execSQL("ALTER TABLE `items` ADD COLUMN `gst_rate_percent` REAL")

            // 2. Add GSTIN and state info to customers table
            db.execSQL("ALTER TABLE `customers` ADD COLUMN `gstin` TEXT")
            db.execSQL("ALTER TABLE `customers` ADD COLUMN `state` TEXT")
            db.execSQL("ALTER TABLE `customers` ADD COLUMN `state_code` TEXT")

            // 3. Add GST, Place of Supply and snapshot columns to bills table
            db.execSQL("ALTER TABLE `bills` ADD COLUMN `place_of_supply_state` TEXT NOT NULL DEFAULT 'Uttar Pradesh'")
            db.execSQL("ALTER TABLE `bills` ADD COLUMN `place_of_supply_code` TEXT NOT NULL DEFAULT '09'")
            db.execSQL("ALTER TABLE `bills` ADD COLUMN `is_inter_state` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `bills` ADD COLUMN `taxable_amount_paise` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `bills` ADD COLUMN `cgst_paise` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `bills` ADD COLUMN `sgst_paise` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `bills` ADD COLUMN `igst_paise` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `bills` ADD COLUMN `round_off_paise` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `bills` ADD COLUMN `payment_terms` TEXT")
            db.execSQL("ALTER TABLE `bills` ADD COLUMN `delivery_terms` TEXT")
            db.execSQL("ALTER TABLE `bills` ADD COLUMN `supplier_gstin_snapshot` TEXT")
            db.execSQL("ALTER TABLE `bills` ADD COLUMN `customer_gstin_snapshot` TEXT")
            db.execSQL("ALTER TABLE `bills` ADD COLUMN `customer_name_snapshot` TEXT")
            db.execSQL("ALTER TABLE `bills` ADD COLUMN `customer_address_snapshot` TEXT")

            // 4. Add HSN, GST rate, discount and tax columns to bill_items table
            db.execSQL("ALTER TABLE `bill_items` ADD COLUMN `hsn_snapshot` TEXT")
            db.execSQL("ALTER TABLE `bill_items` ADD COLUMN `gst_rate_percent` REAL")
            db.execSQL("ALTER TABLE `bill_items` ADD COLUMN `discount_paise` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `bill_items` ADD COLUMN `taxable_amount_paise` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `bill_items` ADD COLUMN `cgst_paise` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `bill_items` ADD COLUMN `sgst_paise` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `bill_items` ADD COLUMN `igst_paise` INTEGER NOT NULL DEFAULT 0")

            // 5. Create transaction-protected invoice sequence generator table
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS `invoice_sequences` (
                    `prefix` TEXT PRIMARY KEY NOT NULL,
                    `last_number` INTEGER NOT NULL,
                    `updated_at` INTEGER NOT NULL
                )
            """.trimIndent())
        }
    }

    val ALL_MIGRATIONS = arrayOf(
        MIGRATION_1_2,
        MIGRATION_2_3,
        MIGRATION_3_4,
        MIGRATION_4_5,
        MIGRATION_5_6
    )
}
