# Android Room Database Schema Specification: Local Inventory & Customer Ledger

## 1. Persistence Invariants & Financial Standards

The application uses **Android Room** over native embedded **SQLite**. The persistence layer enforces the following core standards:

### 1.1 Customer Receivable Subledger Standard
The customer ledger operates strictly as a **customer receivable subledger**:
- **Debit ($+$):** Increases what the customer owes to the business (e.g. `INVOICE_DEBIT`, `ADJUSTMENT_DEBIT`).
- **Credit ($-$):** Decreases what the customer owes to the business (e.g. `PAYMENT_CREDIT`, `RETURN_CREDIT`, `ADJUSTMENT_CREDIT`).
- **Running Balance Equation:**
  $$\text{Running Balance}_t = \text{Running Balance}_{t-1} + \text{Debit}_t - \text{Credit}_t$$
- **Account State Interpretation:**
  - $\text{Balance} > 0$: **Receivable** (Customer owes money to merchant).
  - $\text{Balance} = 0$: **Settled** (Account is balanced; zero debt).
  - $\text{Balance} < 0$: **Advance / Customer Credit** (Merchant holds advance funds from customer).

### 1.2 INR Currency Precision & Paise Arithmetic
- Default currency is **Indian Rupee (INR, ₹)**.
- All persistent monetary amounts are stored strictly as 64-bit integers (`Long` / `INTEGER`) representing **paise** (1 Rupee = 100 paise; e.g. ₹100.50 = 10050 paise).
- Floating-point representations (`Float`, `Double`, `REAL`) are prohibited for financial calculations and storage.
- Custom Room `@TypeConverter` maps between SQLite `Long` paise and Kotlin `BigDecimal` with rounding mode `RoundingMode.HALF_UP`.

### 1.3 Authoritative Ledgers & Non-Silent Reconciliation
- **Authoritative Sources of Truth:**
  - `stock_movements` is the sole source of truth for inventory counts.
  - `ledger_transactions` is the sole source of truth for customer balances.
  - `bill_payments` is the sole source of truth for invoice settlements.
- **Cached Fields:** `items.current_stock_qty`, `customers.current_balance_paise`, and `bills.paid_amount_paise` are strictly read conveniences.
- **Audit Policy:** Inconsistencies detected between cached fields and aggregate sums ($\sum \text{quantity\_delta}$, $\sum \text{debits} - \sum \text{credits}$) are logged to `audit_logs` and reported to the merchant on-screen. Inconsistencies are **never silently overwritten**.

### 1.4 Migration Safety & Schema Export
- **Explicit Migrations:** Every schema increment requires an explicit `Migration(from, to)` class with verified SQL DDL.
- **No Destructive Fallbacks:** `fallbackToDestructiveMigration()` is strictly prohibited in production builds.
- **Schema Export:** Room schemas are exported to `app/schemas/` via `room.schemaLocation` in `build.gradle.kts` for automated version-control tracking.
- **Foreign Keys & WAL Mode:** Enforced on every connection via `RoomDatabase.Callback`:
  ```kotlin
  override fun onOpen(db: SupportSQLiteDatabase) {
      super.onOpen(db)
      db.execSQL("PRAGMA foreign_keys = ON;")
      db.execSQL("PRAGMA journal_mode = WAL;")
      db.execSQL("PRAGMA busy_timeout = 5000;")
  }
  ```
- **Pre-Upgrade Backup:** The application creates a backup of the SQLite file (`safety_backups/ims_pre_upgrade_v{old}.db`) before running schema upgrades.

---

## 2. Entity Relationship Diagram

```mermaid
erDiagram
    CATEGORIES ||--o{ ITEMS : "contains"
    ITEMS ||--o{ STOCK_MOVEMENTS : "audited by"
    CUSTOMERS ||--o{ LEDGER_TRANSACTIONS : "holds"
    CUSTOMERS ||--o{ BILLS : "billed to"
    BILLS ||--o{ BILL_ITEMS : "contains"
    ITEMS ||--o{ BILL_ITEMS : "line items"
    BILLS ||--o{ BILL_PAYMENTS : "settled by"
    BILL_PAYMENTS ||--o| LEDGER_TRANSACTIONS : "creates credit"
    BILLS ||--o| LEDGER_TRANSACTIONS : "generates debit"
    AI_IMPORT_JOBS ||--o{ AI_STAGED_TRANSACTIONS : "extracts"
    CUSTOMERS ||--o{ AI_STAGED_TRANSACTIONS : "mapped to"
    AI_STAGED_TRANSACTIONS ||--o| LEDGER_TRANSACTIONS : "commits to"

    CATEGORIES {
        long id PK
        string name UK
        string description
        int display_order
        boolean is_active
        long created_at
        long updated_at
    }

    ITEMS {
        long id PK
        long category_id FK
        string sku UK
        string name
        string unit
        long cost_price_paise
        long selling_price_paise
        long current_stock_qty
        long min_stock_alert
        boolean is_active
        long created_at
        long updated_at
    }

    STOCK_MOVEMENTS {
        long id PK
        long item_id FK
        string movement_type
        long quantity_delta
        long resulting_stock
        long unit_cost_paise
        string reference_type
        long reference_id
        string notes
        long created_at
    }

    CUSTOMERS {
        long id PK
        string name
        string phone
        string email
        string address
        string notes
        long credit_limit_paise
        long opening_balance_paise
        long current_balance_paise
        boolean is_active
        long created_at
        long updated_at
    }

    LEDGER_TRANSACTIONS {
        long id PK
        long customer_id FK
        long transaction_date
        string transaction_type
        long debit_amount_paise
        long credit_amount_paise
        long running_balance_paise
        string reference_type
        long reference_id
        string description
        boolean is_voided
        long created_at
        long updated_at
    }

    BILLS {
        long id PK
        string invoice_number UK
        long customer_id FK
        long invoice_date
        long due_date
        string status
        long subtotal_paise
        long discount_paise
        long tax_paise
        long total_amount_paise
        long paid_amount_paise
        string notes
        string pdf_file_path
        long created_at
        long updated_at
    }

    BILL_ITEMS {
        long id PK
        long bill_id FK
        long item_id FK
        string item_name_snapshot
        string unit_snapshot
        long quantity
        long unit_price_paise
        long line_total_paise
    }

    BILL_PAYMENTS {
        long id PK
        long bill_id FK
        long ledger_transaction_id FK
        long amount_paise
        long payment_date
        string payment_mode
        string reference_note
        long created_at
    }

    AI_IMPORT_JOBS {
        long id PK
        string original_filename
        string stored_file_path
        string file_sha256
        string extraction_mode
        string status
        long statement_opening_balance_paise
        long statement_closing_balance_paise
        long calculated_closing_balance_paise
        boolean balance_reconciled
        string raw_extracted_text
        int total_records_extracted
        int confirmed_records_count
        string error_message
        long created_at
        long updated_at
    }

    AI_STAGED_TRANSACTIONS {
        long id PK
        long job_id FK
        long matched_customer_id FK
        string suggested_customer_name
        float customer_match_confidence
        string raw_date_text
        long parsed_date
        string raw_description
        string transaction_type
        string raw_amount_text
        long parsed_amount_paise
        float confidence_score
        boolean is_duplicate_suspect
        string duplicate_match_reason
        string uncertain_fields_json
        string review_status
        long committed_transaction_id FK
        long created_at
    }

    AUDIT_LOGS {
        long id PK
        string entity_name
        long entity_id
        string action
        string details_json
        long created_at
    }
```

---

## 3. Detailed Room Entity Specifications

### 3.1 `CategoryEntity` (`categories`)
```kotlin
@Entity(
    tableName = "categories",
    indices = [
        Index(value = ["name"], unique = true),
        Index(value = ["is_active"])
    ]
)
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "description") val description: String? = null,
    @ColumnInfo(name = "display_order") val displayOrder: Int = 0,
    @ColumnInfo(name = "is_active") val isActive: Boolean = true,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis()
)
```

> [!IMPORTANT]
> **Approved Catalog Policy (Stage 2 - Step 3):**
> The application catalog is restricted to exactly 14 approved standard mold component categories:
> 1. `Ejector pin`
> 2. `Sprew bush`
> 3. `Spring green`
> 4. `Spring blue`
> 5. `Spring Red`
> 6. `D2 punch`
> 7. `Parting lock`
> 8. `Mould Short counter`
> 9. `Ball cage`
> 10. `Ball chacher`
> 11. `Date instart`
> 12. `Taper locketar`
> 13. `Sleev pin`
> 14. `Blade ejector`
> 
> Additional category creation is strictly forbidden (`saveCategory` rejects `id == 0L`). Deletion of any of the 14 approved categories is blocked. Any existing category that has active products assigned is permanently preserved to prevent data loss and foreign key violations. Empty legacy categories are safely pruned.


---

### 3.2 `ItemEntity` (`items`)
```kotlin
@Entity(
    tableName = "items",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["category_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["category_id"]),
        Index(value = ["sku"], unique = true),
        Index(value = ["name"]),
        Index(value = ["is_active"]),
        Index(value = ["current_stock_qty", "min_stock_alert"])
    ]
)
data class ItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "category_id") val categoryId: Long,
    @ColumnInfo(name = "sku") val sku: String? = null,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "unit") val unit: String = "pcs",
    @ColumnInfo(name = "cost_price_paise") val costPricePaise: Long = 0L,
    @ColumnInfo(name = "selling_price_paise") val sellingPricePaise: Long = 0L,
    @ColumnInfo(name = "current_stock_qty") val currentStockQty: Long = 0L, // Cached
    @ColumnInfo(name = "min_stock_alert") val minStockAlert: Long = 5L,
    @ColumnInfo(name = "is_active") val isActive: Boolean = true,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis()
)
```

---

### 3.3 `StockMovementEntity` (`stock_movements` - Authoritative Source of Truth)
```kotlin
@Entity(
    tableName = "stock_movements",
    foreignKeys = [
        ForeignKey(
            entity = ItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["item_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["item_id", "created_at"]),
        Index(value = ["reference_type", "reference_id"])
    ]
)
data class StockMovementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "item_id") val itemId: Long,
    @ColumnInfo(name = "movement_type") val movementType: String, // INITIAL, PURCHASE, SALE, ADJUSTMENT_ADD, ADJUSTMENT_SUB, RETURN, DAMAGE
    @ColumnInfo(name = "quantity_delta") val quantityDelta: Long, // Signed integer
    @ColumnInfo(name = "resulting_stock") val resultingStock: Long,
    @ColumnInfo(name = "unit_cost_paise") val unitCostPaise: Long? = null,
    @ColumnInfo(name = "reference_type") val referenceType: String? = null, // BILL, MANUAL_ADJUSTMENT
    @ColumnInfo(name = "reference_id") val referenceId: Long? = null,
    @ColumnInfo(name = "notes") val notes: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis()
)
```

---

### 3.4 `CustomerEntity` (`customers`)
```kotlin
@Entity(
    tableName = "customers",
    indices = [
        Index(value = ["name"]),
        Index(value = ["phone"]),
        Index(value = ["current_balance_paise"]),
        Index(value = ["is_active"])
    ]
)
data class CustomerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "phone") val phone: String? = null,
    @ColumnInfo(name = "email") val email: String? = null,
    @ColumnInfo(name = "address") val address: String? = null,
    @ColumnInfo(name = "notes") val notes: String? = null,
    @ColumnInfo(name = "credit_limit_paise") val creditLimitPaise: Long = 0L,
    @ColumnInfo(name = "opening_balance_paise") val openingBalancePaise: Long = 0L,
    @ColumnInfo(name = "current_balance_paise") val currentBalancePaise: Long = 0L, // Cached (+ Receivable, - Advance)
    @ColumnInfo(name = "is_active") val isActive: Boolean = true,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis()
)
```

---

### 3.5 `LedgerTransactionEntity` (`ledger_transactions` - Authoritative Receivable Subledger)
```kotlin
@Entity(
    tableName = "ledger_transactions",
    foreignKeys = [
        ForeignKey(
            entity = CustomerEntity::class,
            parentColumns = ["id"],
            childColumns = ["customer_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["customer_id", "transaction_date"]),
        Index(value = ["reference_type", "reference_id"]),
        Index(value = ["is_voided"])
    ]
)
data class LedgerTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "customer_id") val customerId: Long,
    @ColumnInfo(name = "transaction_date") val transactionDate: Long,
    @ColumnInfo(name = "transaction_type") val transactionType: String, // OPENING_BALANCE, INVOICE_DEBIT, PAYMENT_CREDIT, ADJUSTMENT_DEBIT, ADJUSTMENT_CREDIT, RETURN_CREDIT
    @ColumnInfo(name = "debit_amount_paise") val debitAmountPaise: Long = 0L,   // Increases receivable
    @ColumnInfo(name = "credit_amount_paise") val creditAmountPaise: Long = 0L, // Decreases receivable
    @ColumnInfo(name = "running_balance_paise") val runningBalancePaise: Long,
    @ColumnInfo(name = "reference_type") val referenceType: String? = null, // BILL, BILL_PAYMENT, DIRECT_PAYMENT, MANUAL_ADJUSTMENT, AI_IMPORT
    @ColumnInfo(name = "reference_id") val referenceId: Long? = null,
    @ColumnInfo(name = "description") val description: String,
    @ColumnInfo(name = "is_voided") val isVoided: Boolean = false,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis()
)
```

---

### 3.6 `BillEntity` (`bills`)
```kotlin
@Entity(
    tableName = "bills",
    foreignKeys = [
        ForeignKey(
            entity = CustomerEntity::class,
            parentColumns = ["id"],
            childColumns = ["customer_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["invoice_number"], unique = true),
        Index(value = ["customer_id", "invoice_date"]),
        Index(value = ["status"])
    ]
)
data class BillEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "invoice_number") val invoiceNumber: String,
    @ColumnInfo(name = "customer_id") val customerId: Long,
    @ColumnInfo(name = "invoice_date") val invoiceDate: Long,
    @ColumnInfo(name = "due_date") val dueDate: Long? = null,
    @ColumnInfo(name = "status") val status: String = "DRAFT", // DRAFT, UNPAID, PARTIALLY_PAID, PAID, VOID
    @ColumnInfo(name = "subtotal_paise") val subtotalPaise: Long = 0L,
    @ColumnInfo(name = "discount_paise") val discountPaise: Long = 0L,
    @ColumnInfo(name = "tax_paise") val taxPaise: Long = 0L,
    @ColumnInfo(name = "total_amount_paise") val totalAmountPaise: Long = 0L, // IMMUTABLE once finalized
    @ColumnInfo(name = "paid_amount_paise") val paidAmountPaise: Long = 0L,   // Cached (Authoritative is bill_payments)
    @ColumnInfo(name = "notes") val notes: String? = null,
    @ColumnInfo(name = "pdf_file_path") val pdfFilePath: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis()
)
```

---

### 3.7 `BillItemEntity` (`bill_items`)
```kotlin
@Entity(
    tableName = "bill_items",
    foreignKeys = [
        ForeignKey(
            entity = BillEntity::class,
            parentColumns = ["id"],
            childColumns = ["bill_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = ItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["item_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["bill_id"]),
        Index(value = ["item_id"])
    ]
)
data class BillItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "bill_id") val billId: Long,
    @ColumnInfo(name = "item_id") val itemId: Long,
    @ColumnInfo(name = "item_name_snapshot") val itemNameSnapshot: String,
    @ColumnInfo(name = "unit_snapshot") val unitSnapshot: String,
    @ColumnInfo(name = "quantity") val quantity: Long,
    @ColumnInfo(name = "unit_price_paise") val unitPricePaise: Long,
    @ColumnInfo(name = "line_total_paise") val lineTotalPaise: Long
)
```

---

### 3.8 `BillPaymentEntity` (`bill_payments` - Authoritative Settlement Ledger)
```kotlin
@Entity(
    tableName = "bill_payments",
    foreignKeys = [
        ForeignKey(
            entity = BillEntity::class,
            parentColumns = ["id"],
            childColumns = ["bill_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = LedgerTransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["ledger_transaction_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["bill_id"]),
        Index(value = ["ledger_transaction_id"])
    ]
)
data class BillPaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "bill_id") val billId: Long,
    @ColumnInfo(name = "ledger_transaction_id") val ledgerTransactionId: Long,
    @ColumnInfo(name = "amount_paise") val amountPaise: Long,
    @ColumnInfo(name = "payment_date") val paymentDate: Long,
    @ColumnInfo(name = "payment_mode") val paymentMode: String = "CASH", // CASH, BANK_TRANSFER, UPI, CHEQUE, OTHER
    @ColumnInfo(name = "reference_note") val referenceNote: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis()
)
```

---

### 3.9 `AIImportJobEntity` (`ai_import_jobs`)
```kotlin
@Entity(
    tableName = "ai_import_jobs",
    indices = [
        Index(value = ["file_sha256"]),
        Index(value = ["status"])
    ]
)
data class AIImportJobEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "original_filename") val originalFilename: String,
    @ColumnInfo(name = "stored_file_path") val storedFilePath: String,
    @ColumnInfo(name = "file_sha256") val fileSha256: String,
    @ColumnInfo(name = "extraction_mode") val extractionMode: String, // PDFBOX_TEXT, MLKIT_OCR, GEMINI_VISION
    @ColumnInfo(name = "status") val status: String = "PENDING", // PENDING, PARSING, EXTRACTING, NEEDS_REVIEW, COMPLETED, FAILED
    @ColumnInfo(name = "statement_opening_balance_paise") val statementOpeningBalancePaise: Long? = null,
    @ColumnInfo(name = "statement_closing_balance_paise") val statementClosingBalancePaise: Long? = null,
    @ColumnInfo(name = "calculated_closing_balance_paise") val calculatedClosingBalancePaise: Long? = null,
    @ColumnInfo(name = "balance_reconciled") val balanceReconciled: Boolean = false,
    @ColumnInfo(name = "raw_extracted_text") val rawExtractedText: String? = null,
    @ColumnInfo(name = "total_records_extracted") val totalRecordsExtracted: Int = 0,
    @ColumnInfo(name = "confirmed_records_count") val confirmedRecordsCount: Int = 0,
    @ColumnInfo(name = "error_message") val errorMessage: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis()
)
```

---

### 3.10 `AIStagedTransactionEntity` (`ai_staged_transactions`)
```kotlin
@Entity(
    tableName = "ai_staged_transactions",
    foreignKeys = [
        ForeignKey(
            entity = AIImportJobEntity::class,
            parentColumns = ["id"],
            childColumns = ["job_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = CustomerEntity::class,
            parentColumns = ["id"],
            childColumns = ["matched_customer_id"],
            onDelete = ForeignKey.SET_NULL
        ),
        ForeignKey(
            entity = LedgerTransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["committed_transaction_id"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["job_id", "review_status"]),
        Index(value = ["matched_customer_id"]),
        Index(value = ["is_duplicate_suspect"])
    ]
)
data class AIStagedTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "job_id") val jobId: Long,
    @ColumnInfo(name = "matched_customer_id") val matchedCustomerId: Long? = null,
    @ColumnInfo(name = "suggested_customer_name") val suggestedCustomerName: String? = null,
    @ColumnInfo(name = "customer_match_confidence") val customerMatchConfidence: Float = 0.0f,
    @ColumnInfo(name = "raw_date_text") val rawDateText: String? = null,
    @ColumnInfo(name = "parsed_date") val parsedDate: Long? = null,
    @ColumnInfo(name = "raw_description") val rawDescription: String,
    @ColumnInfo(name = "transaction_type") val transactionType: String, // DEBIT or CREDIT
    @ColumnInfo(name = "raw_amount_text") val rawAmountText: String? = null,
    @ColumnInfo(name = "parsed_amount_paise") val parsedAmountPaise: Long,
    @ColumnInfo(name = "confidence_score") val confidenceScore: Float = 1.0f,
    @ColumnInfo(name = "is_duplicate_suspect") val isDuplicateSuspect: Boolean = false,
    @ColumnInfo(name = "duplicate_match_reason") val duplicateMatchReason: String? = null,
    @ColumnInfo(name = "uncertain_fields_json") val uncertainFieldsJson: String? = null, // JSON array
    @ColumnInfo(name = "review_status") val reviewStatus: String = "PENDING", // PENDING, ACCEPTED, MODIFIED, REJECTED
    @ColumnInfo(name = "committed_transaction_id") val committedTransactionId: Long? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis()
)
```

---

### 3.11 `AuditLogEntity` (`audit_logs`)
```kotlin
@Entity(
    tableName = "audit_logs",
    indices = [
        Index(value = ["entity_name", "entity_id"]),
        Index(value = ["created_at"])
    ]
)
data class AuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "entity_name") val entityName: String,
    @ColumnInfo(name = "entity_id") val entityId: Long,
    @ColumnInfo(name = "action") val action: String, // CREATE, UPDATE, VOID, STOCK_ADJUST, BILL_PAYMENT, AI_IMPORT, RECONCILE, BACKUP, RESTORE
    @ColumnInfo(name = "details_json") val detailsJson: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis()
)
```

---

## 4. Atomic Financial Invariants (@Transaction)

### 4.1 Bill Finalization Transaction
```kotlin
@Transaction
suspend fun finalizeBill(billId: Long) {
    val bill = getBillById(billId) ?: throw IllegalStateException("Bill not found")
    check(bill.status == "DRAFT") { "Only DRAFT bills can be finalized" }

    val billItems = getBillItems(billId)
    check(billItems.isNotEmpty()) { "Cannot finalize an empty bill" }

    // 1. Transition Bill Status to UNPAID
    updateBillStatus(billId, status = "UNPAID", paidAmountPaise = 0L)

    // 2. Deduct inventory & record immutable stock movements
    for (item in billItems) {
        val currentItem = getItemById(item.itemId) ?: throw IllegalStateException("Item not found")
        val newStock = currentItem.currentStockQty - item.quantity

        insertStockMovement(
            StockMovementEntity(
                itemId = item.itemId,
                movementType = "SALE",
                quantityDelta = -item.quantity,
                resultingStock = newStock,
                unitCostPaise = currentItem.costPricePaise,
                referenceType = "BILL",
                referenceId = billId,
                notes = "Invoice ${bill.invoiceNumber}"
            )
        )
        updateItemStock(item.itemId, newStock)
    }

    // 3. Post debit to Customer Receivable Subledger
    val customer = getCustomerById(bill.customerId) ?: throw IllegalStateException("Customer not found")
    val newCustomerBalance = customer.currentBalancePaise + bill.totalAmountPaise

    val ledgerTxId = insertLedgerTransaction(
        LedgerTransactionEntity(
            customerId = bill.customerId,
            transactionDate = bill.invoiceDate,
            transactionType = "INVOICE_DEBIT",
            debitAmountPaise = bill.totalAmountPaise,
            creditAmountPaise = 0L,
            runningBalancePaise = newCustomerBalance,
            referenceType = "BILL",
            referenceId = billId,
            description = "Invoice ${bill.invoiceNumber}"
        )
    )

    // 4. Update customer's cached balance
    updateCustomerBalance(bill.customerId, newCustomerBalance)
}
```

### 4.2 Bill Payment Transaction
```kotlin
@Transaction
suspend fun recordBillPayment(
    billId: Long,
    amountPaise: Long,
    paymentDate: Long,
    paymentMode: String,
    referenceNote: String?
) {
    check(amountPaise > 0) { "Payment amount must be greater than zero" }
    val bill = getBillById(billId) ?: throw IllegalStateException("Bill not found")
    check(bill.status in listOf("UNPAID", "PARTIALLY_PAID")) { "Cannot record payment on ${bill.status} bill" }

    val remainingDue = bill.totalAmountPaise - bill.paidAmountPaise
    check(amountPaise <= remainingDue) { "Payment ($amountPaise paise) exceeds remaining balance ($remainingDue paise)" }

    // 1. Post credit to Customer Receivable Subledger
    val customer = getCustomerById(bill.customerId) ?: throw IllegalStateException("Customer not found")
    val newCustomerBalance = customer.currentBalancePaise - amountPaise

    val ledgerTxId = insertLedgerTransaction(
        LedgerTransactionEntity(
            customerId = bill.customerId,
            transactionDate = paymentDate,
            transactionType = "PAYMENT_CREDIT",
            debitAmountPaise = 0L,
            creditAmountPaise = amountPaise,
            runningBalancePaise = newCustomerBalance,
            referenceType = "BILL",
            referenceId = billId,
            description = "Payment for Invoice ${bill.invoiceNumber} via $paymentMode"
        )
    )

    // 2. Insert authoritative bill payment record
    insertBillPayment(
        BillPaymentEntity(
            billId = billId,
            ledgerTransactionId = ledgerTxId,
            amountPaise = amountPaise,
            paymentDate = paymentDate,
            paymentMode = paymentMode,
            referenceNote = referenceNote
        )
    )

    // 3. Update bill paid amount and lifecycle state
    val newPaidTotal = bill.paidAmountPaise + amountPaise
    val newStatus = if (newPaidTotal >= bill.totalAmountPaise) "PAID" else "PARTIALLY_PAID"
    updateBillPaymentProgress(billId, newPaidTotal, newStatus)

    // 4. Update customer cached balance
    updateCustomerBalance(bill.customerId, newCustomerBalance)
}
```
