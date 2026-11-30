# Database Schema Specification: Local Inventory & Customer Ledger

## 1. Overview, Conventions & Integrity Strategy

The application uses **SQLite 3** as its local database engine. To guarantee financial, inventory, and operational data integrity, the database design enforces the following core principles:

### 1.1 Customer Ledger Accounting Convention
The customer ledger follows standard single-party merchant debtor accounting:
- **Debit ($+$):** Increases the customer's outstanding balance (increases what the customer owes to the merchant). Examples: Finalizing an invoice (`INVOICE_DEBIT`), debit adjustments, bank return fees.
- **Credit ($-$):** Decreases the customer's outstanding balance (reduces what the customer owes to the merchant). Examples: Customer payment received (`PAYMENT_CREDIT`), goods returned / credit note (`RETURN_CREDIT`), merchant credit adjustment.
- **Running Balance Formula:**
  $$\text{Running Balance} = \text{Previous Balance} + \text{Debit Amount} - \text{Credit Amount}$$
- **Balance Interpretation:**
  - **Positive Balance ($> 0$):** **Receivable** (The customer owes money to the business).
  - **Zero Balance ($= 0$):** **Settled** (Account is balanced; no debt).
  - **Negative Balance ($< 0$):** **Advance / Customer Credit** (Customer has overpaid or holds advance credit with the merchant).

### 1.2 Single Source of Truth & Reconciliation
- **Inventory Authoritative Record:** The append-only `stock_movements` table is the sole source of truth for stock quantities. Any item's actual stock is always:
  $$\text{Actual Stock} = \sum_{\text{movements}} \text{quantity\_delta}$$
  The column `items.current_stock_qty` is a cached field maintained for high-performance UI display.
- **Customer Balance Authoritative Record:** The append-only `ledger_transactions` table is the sole source of truth for customer balances. Any customer's actual balance is always:
  $$\text{Actual Balance} = \text{opening\_balance\_cents} + \sum_{\text{transactions}} (\text{debit\_amount\_cents} - \text{credit\_amount\_cents})$$
  The column `customers.current_balance_cents` is a cached field.
- **Bill Payment Authoritative Record:** The `bill_payments` table is the sole source of truth for payments made against a bill.
  $$\text{Actual Paid Amount} = \sum_{\text{payments}} \text{amount\_cents}$$
  The column `bills.paid_amount_cents` is a cached field.
- **Reconciliation Engine:** A built-in service periodically or on demand re-sums ledger and stock transactions, verifying and correcting any drift in cached fields.

### 1.3 Bill Payment Management
- Bills support 5 distinct lifecycle states: `DRAFT`, `UNPAID`, `PARTIALLY_PAID`, `PAID`, and `VOID`.
- **Multiple Partial Payments:** Customers can make multiple partial payments against a single bill.
- **Invoice Total Immutability:** Recording a payment **never** modifies the original `bills.total_amount_cents`. The invoice total remains permanently fixed.
- **Ledger Integration:** Every bill payment automatically posts a corresponding `PAYMENT_CREDIT` transaction to `ledger_transactions`, reducing the customer's total outstanding receivable.

### 1.4 AI Import Validation & Safeguards
- **Staging Isolation:** AI models **never** write directly to `ledger_transactions`. All extractions are held in `ai_staged_transactions`.
- **Four-Pillar Verification:**
  1. *Duplicate Detection:* SHA-256 PDF file hashing plus transaction-level matching `(customer_id, date, amount, description)`.
  2. *Uncertain-Field Detection:* Flags ambiguous amounts, unparseable dates, and confidence scores below 0.85 with amber/red warnings in the UI.
  3. *Customer Matching Validation:* Exact and fuzzy matching against existing customer master records; explicit customer confirmation required.
  4. *Opening/Closing Balance Reconciliation:* Verifies that statement $\Delta_{\text{statement}} = \text{Closing} - \text{Opening}$ equals $\sum \text{Extracted Debits} - \sum \text{Extracted Credits}$.

### 1.5 Credential & Data Security
- **No Raw API Keys in SQLite:** The raw Google Gemini API key is **never** stored in SQLite, plain files, or frontend code. It is stored securely in **Windows Credential Manager** via the Python `keyring` service. SQLite `app_settings` only holds a boolean flag (`has_gemini_api_key: true`).
- **Backup & Restore Safety:**
  - Backups archive the SQLite database (via online vacuum snapshot), original uploaded PDFs, and generated invoice PDFs.
  - Before any restore, `PRAGMA integrity_check;` and `PRAGMA foreign_key_check;` are executed on the backup candidate.
  - The restore engine creates an automatic pre-restore backup of the active database before overwriting.

### 1.6 Database Engine Configuration
- **Strict Foreign Keys:** `PRAGMA foreign_keys = ON;` executed on every connection.
- **Write-Ahead Logging:** `PRAGMA journal_mode = WAL;` and `PRAGMA busy_timeout = 5000;`.
- **Decimal Safety:** All monetary figures stored as 64-bit integers (`INTEGER`) representing minor units (cents / paise). Floating-point values are strictly prohibited.
- **Migrations:** Managed via **Alembic** (`backend/alembic/`).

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
        int id PK
        string name UK
        string description
        int display_order
        boolean is_active
        datetime created_at
        datetime updated_at
    }

    ITEMS {
        int id PK
        int category_id FK
        string sku UK
        string name
        string unit
        bigint cost_price_cents
        bigint selling_price_cents
        bigint current_stock_qty
        bigint min_stock_alert
        boolean is_active
        datetime created_at
        datetime updated_at
    }

    STOCK_MOVEMENTS {
        int id PK
        int item_id FK
        string movement_type
        bigint quantity_delta
        bigint resulting_stock
        bigint unit_cost_cents
        string reference_type
        int reference_id
        string notes
        datetime created_at
    }

    CUSTOMERS {
        int id PK
        string name
        string phone
        string email
        string address
        string notes
        bigint credit_limit_cents
        bigint opening_balance_cents
        bigint current_balance_cents
        boolean is_active
        datetime created_at
        datetime updated_at
    }

    LEDGER_TRANSACTIONS {
        int id PK
        int customer_id FK
        datetime transaction_date
        string transaction_type
        bigint debit_amount_cents
        bigint credit_amount_cents
        bigint running_balance_cents
        string reference_type
        int reference_id
        string description
        boolean is_voided
        datetime created_at
        datetime updated_at
    }

    BILLS {
        int id PK
        string invoice_number UK
        int customer_id FK
        date invoice_date
        date due_date
        string status
        bigint subtotal_cents
        bigint discount_cents
        bigint tax_cents
        bigint total_amount_cents
        bigint paid_amount_cents
        string notes
        string pdf_file_path
        datetime created_at
        datetime updated_at
    }

    BILL_ITEMS {
        int id PK
        int bill_id FK
        int item_id FK
        string item_name_snapshot
        string unit_snapshot
        bigint quantity
        bigint unit_price_cents
        bigint line_total_cents
    }

    BILL_PAYMENTS {
        int id PK
        int bill_id FK
        int ledger_transaction_id FK
        bigint amount_cents
        date payment_date
        string payment_mode
        string reference_note
        datetime created_at
    }

    AI_IMPORT_JOBS {
        int id PK
        string original_filename
        string stored_file_path
        string file_sha256
        string extraction_mode
        string status
        bigint statement_opening_balance_cents
        bigint statement_closing_balance_cents
        bigint calculated_closing_balance_cents
        boolean balance_reconciled
        text raw_extracted_text
        int total_records_extracted
        int confirmed_records_count
        text error_message
        datetime created_at
        datetime updated_at
    }

    AI_STAGED_TRANSACTIONS {
        int id PK
        int job_id FK
        int matched_customer_id FK
        string suggested_customer_name
        float customer_match_confidence
        string raw_date_text
        date parsed_date
        string raw_description
        string transaction_type
        string raw_amount_text
        bigint parsed_amount_cents
        float confidence_score
        boolean is_duplicate_suspect
        string duplicate_match_reason
        text uncertain_fields_json
        string review_status
        int committed_transaction_id FK
        datetime created_at
    }

    APP_SETTINGS {
        string key PK
        text value_json
        string description
        datetime updated_at
    }

    AUDIT_LOGS {
        int id PK
        string entity_name
        int entity_id
        string action
        text details_json
        datetime created_at
    }
```

---

## 3. Detailed Table Specifications

### 3.1 `categories`
Stores product categories (up to ~20 configurable categories for Phase 1).

| Column | Type | Constraints | Description |
|---|---|---|---|
| `id` | INTEGER | PRIMARY KEY AUTOINCREMENT | Category unique ID |
| `name` | VARCHAR(100) | NOT NULL UNIQUE | Name of category |
| `description` | VARCHAR(255) | NULLABLE | Optional description |
| `display_order` | INTEGER | DEFAULT 0 | Sorting order in UI |
| `is_active` | BOOLEAN | NOT NULL DEFAULT 1 | Active status flag |
| `created_at` | DATETIME | NOT NULL DEFAULT CURRENT_TIMESTAMP | Creation timestamp |
| `updated_at` | DATETIME | NOT NULL DEFAULT CURRENT_TIMESTAMP | Update timestamp |

---

### 3.2 `items`
Catalog of products maintained under categories.

| Column | Type | Constraints | Description |
|---|---|---|---|
| `id` | INTEGER | PRIMARY KEY AUTOINCREMENT | Item unique ID |
| `category_id` | INTEGER | NOT NULL, REFERENCES `categories(id)` ON DELETE RESTRICT | Assigned category |
| `sku` | VARCHAR(50) | NULLABLE UNIQUE | Optional SKU code |
| `name` | VARCHAR(200) | NOT NULL | Item name |
| `unit` | VARCHAR(20) | NOT NULL DEFAULT 'pcs' | Measurement unit ('pcs', 'kg', 'box', etc.) |
| `cost_price_cents` | INTEGER | NOT NULL DEFAULT 0 | Unit cost in minor currency units |
| `selling_price_cents` | INTEGER | NOT NULL DEFAULT 0 | Unit selling price in minor currency units |
| `current_stock_qty` | INTEGER | NOT NULL DEFAULT 0 | **Cached current stock count** (reconcilable against `stock_movements`) |
| `min_stock_alert` | INTEGER | NOT NULL DEFAULT 5 | Low-stock threshold |
| `is_active` | BOOLEAN | NOT NULL DEFAULT 1 | Active state |
| `created_at` | DATETIME | NOT NULL DEFAULT CURRENT_TIMESTAMP | Creation timestamp |
| `updated_at` | DATETIME | NOT NULL DEFAULT CURRENT_TIMESTAMP | Update timestamp |

**Indexes:**
- `idx_items_category_id` ON `items(category_id)`
- `idx_items_name` ON `items(name)`
- `idx_items_sku` ON `items(sku)`
- `idx_items_stock_alert` ON `items(current_stock_qty, min_stock_alert)`

---

### 3.3 `stock_movements` (Authoritative Source of Truth)
Append-only immutable ledger of every inventory change.

| Column | Type | Constraints | Description |
|---|---|---|---|
| `id` | INTEGER | PRIMARY KEY AUTOINCREMENT | Movement record ID |
| `item_id` | INTEGER | NOT NULL, REFERENCES `items(id)` ON DELETE RESTRICT | Item affected |
| `movement_type` | VARCHAR(30) | NOT NULL | Enum: `INITIAL`, `PURCHASE`, `SALE`, `ADJUSTMENT_ADD`, `ADJUSTMENT_SUB`, `RETURN`, `DAMAGE` |
| `quantity_delta` | INTEGER | NOT NULL | Signed integer change (+10, -5, etc.) |
| `resulting_stock` | INTEGER | NOT NULL | Stock quantity immediately following transaction |
| `unit_cost_cents` | INTEGER | NULLABLE | Unit cost at time of movement |
| `reference_type` | VARCHAR(30) | NULLABLE | `BILL`, `MANUAL_ADJUSTMENT`, `INITIAL_SETUP` |
| `reference_id` | INTEGER | NULLABLE | Referencing entity ID (e.g. `bill_id`) |
| `notes` | VARCHAR(255) | NULLABLE | Reason or explanation |
| `created_at` | DATETIME | NOT NULL DEFAULT CURRENT_TIMESTAMP | Movement timestamp |

**Indexes:**
- `idx_stock_movements_item_date` ON `stock_movements(item_id, created_at)`
- `idx_stock_movements_ref` ON `stock_movements(reference_type, reference_id)`

---

### 3.4 `customers`
Customer master records.

| Column | Type | Constraints | Description |
|---|---|---|---|
| `id` | INTEGER | PRIMARY KEY AUTOINCREMENT | Customer unique ID |
| `name` | VARCHAR(150) | NOT NULL | Customer full name or business name |
| `phone` | VARCHAR(30) | NULLABLE | Primary contact phone number |
| `email` | VARCHAR(100) | NULLABLE | Email address |
| `address` | TEXT | NULLABLE | Physical or billing address |
| `notes` | TEXT | NULLABLE | Internal merchant notes |
| `credit_limit_cents` | INTEGER | NOT NULL DEFAULT 0 | Maximum allowed credit (0 = unrestricted) |
| `opening_balance_cents`| INTEGER | NOT NULL DEFAULT 0 | Signed opening balance (+ for receivable, - for advance) |
| `current_balance_cents`| INTEGER | NOT NULL DEFAULT 0 | **Cached running balance** (+ receivable, - advance credit; reconcilable against `ledger_transactions`) |
| `is_active` | BOOLEAN | NOT NULL DEFAULT 1 | Active state |
| `created_at` | DATETIME | NOT NULL DEFAULT CURRENT_TIMESTAMP | Creation timestamp |
| `updated_at` | DATETIME | NOT NULL DEFAULT CURRENT_TIMESTAMP | Update timestamp |

**Indexes:**
- `idx_customers_name` ON `customers(name)`
- `idx_customers_phone` ON `customers(phone)`
- `idx_customers_balance` ON `customers(current_balance_cents)`

---

### 3.5 `ledger_transactions` (Authoritative Source of Truth)
The double-entry running balance financial ledger for customer accounts.

| Column | Type | Constraints | Description |
|---|---|---|---|
| `id` | INTEGER | PRIMARY KEY AUTOINCREMENT | Ledger record ID |
| `customer_id` | INTEGER | NOT NULL, REFERENCES `customers(id)` ON DELETE RESTRICT | Account owner |
| `transaction_date` | DATETIME | NOT NULL | Date and time of financial event |
| `transaction_type` | VARCHAR(30) | NOT NULL | Enum: `OPENING_BALANCE`, `INVOICE_DEBIT`, `PAYMENT_CREDIT`, `ADJUSTMENT_DEBIT`, `ADJUSTMENT_CREDIT`, `RETURN_CREDIT` |
| `debit_amount_cents` | INTEGER | NOT NULL DEFAULT 0 | **Increases receivable** (customer debt) |
| `credit_amount_cents`| INTEGER | NOT NULL DEFAULT 0 | **Decreases receivable** (customer payment/credit) |
| `running_balance_cents`| INTEGER | NOT NULL | Customer balance immediately following entry |
| `reference_type` | VARCHAR(30) | NULLABLE | Enum: `BILL`, `BILL_PAYMENT`, `DIRECT_PAYMENT`, `MANUAL_ADJUSTMENT`, `AI_IMPORT` |
| `reference_id` | INTEGER | NULLABLE | ID of referencing entity |
| `description` | VARCHAR(255) | NOT NULL | Human-readable memo |
| `is_voided` | BOOLEAN | NOT NULL DEFAULT 0 | Void status flag |
| `created_at` | DATETIME | NOT NULL DEFAULT CURRENT_TIMESTAMP | Creation timestamp |
| `updated_at` | DATETIME | NOT NULL DEFAULT CURRENT_TIMESTAMP | Update timestamp |

**Indexes:**
- `idx_ledger_customer_date` ON `ledger_transactions(customer_id, transaction_date)`
- `idx_ledger_ref` ON `ledger_transactions(reference_type, reference_id)`
- `idx_ledger_void` ON `ledger_transactions(is_voided)`

---

### 3.6 `bills`
Invoices issued to customers.

| Column | Type | Constraints | Description |
|---|---|---|---|
| `id` | INTEGER | PRIMARY KEY AUTOINCREMENT | Bill ID |
| `invoice_number` | VARCHAR(50) | NOT NULL UNIQUE | Human-readable sequential code (e.g., `INV-2026-0001`) |
| `customer_id` | INTEGER | NOT NULL, REFERENCES `customers(id)` ON DELETE RESTRICT | Customer billed |
| `invoice_date` | DATE | NOT NULL | Date of invoice |
| `due_date` | DATE | NULLABLE | Payment due date |
| `status` | VARCHAR(20) | NOT NULL DEFAULT 'DRAFT' | Enum: `DRAFT`, `UNPAID`, `PARTIALLY_PAID`, `PAID`, `VOID` |
| `subtotal_cents` | INTEGER | NOT NULL DEFAULT 0 | Sum of item lines before tax/discount |
| `discount_cents` | INTEGER | NOT NULL DEFAULT 0 | Total discount applied |
| `tax_cents` | INTEGER | NOT NULL DEFAULT 0 | Tax applied |
| `total_amount_cents` | INTEGER | NOT NULL DEFAULT 0 | **Immutable final payable:** `subtotal - discount + tax` (NEVER modified by payments) |
| `paid_amount_cents` | INTEGER | NOT NULL DEFAULT 0 | **Cached cumulative paid amount** (reconcilable against `bill_payments`) |
| `notes` | TEXT | NULLABLE | Terms, customer remarks |
| `pdf_file_path` | VARCHAR(500) | NULLABLE | Path to generated ReportLab PDF |
| `created_at` | DATETIME | NOT NULL DEFAULT CURRENT_TIMESTAMP | Creation timestamp |
| `updated_at` | DATETIME | NOT NULL DEFAULT CURRENT_TIMESTAMP | Update timestamp |

**Indexes:**
- `idx_bills_invoice_num` ON `bills(invoice_number)`
- `idx_bills_customer_date` ON `bills(customer_id, invoice_date)`
- `idx_bills_status` ON `bills(status)`

---

### 3.7 `bill_items`
Individual line items associated with a bill.

| Column | Type | Constraints | Description |
|---|---|---|---|
| `id` | INTEGER | PRIMARY KEY AUTOINCREMENT | Line item ID |
| `bill_id` | INTEGER | NOT NULL, REFERENCES `bills(id)` ON DELETE CASCADE | Associated bill |
| `item_id` | INTEGER | NOT NULL, REFERENCES `items(id)` ON DELETE RESTRICT | Item sold |
| `item_name_snapshot` | VARCHAR(200) | NOT NULL | Item name frozen at invoice creation |
| `unit_snapshot` | VARCHAR(20) | NOT NULL | Unit frozen at invoice creation |
| `quantity` | INTEGER | NOT NULL | Quantity sold |
| `unit_price_cents` | INTEGER | NOT NULL | Unit sale price in minor units |
| `line_total_cents` | INTEGER | NOT NULL | `quantity * unit_price_cents` |

---

### 3.8 `bill_payments` (Authoritative Source of Truth for Bill Settlement)
Records individual payments made against a specific bill. Supports multiple partial payments.

| Column | Type | Constraints | Description |
|---|---|---|---|
| `id` | INTEGER | PRIMARY KEY AUTOINCREMENT | Payment ID |
| `bill_id` | INTEGER | NOT NULL, REFERENCES `bills(id)` ON DELETE RESTRICT | Associated bill |
| `ledger_transaction_id` | INTEGER | NOT NULL, REFERENCES `ledger_transactions(id)` ON DELETE RESTRICT | Linked customer ledger payment credit |
| `amount_cents` | INTEGER | NOT NULL | Payment amount in minor units |
| `payment_date` | DATE | NOT NULL | Date payment received |
| `payment_mode` | VARCHAR(30) | NOT NULL DEFAULT 'CASH' | Enum: `CASH`, `BANK_TRANSFER`, `UPI`, `CHEQUE`, `OTHER` |
| `reference_note` | VARCHAR(255) | NULLABLE | Cheque number, UTR number, receipt memo |
| `created_at` | DATETIME | NOT NULL DEFAULT CURRENT_TIMESTAMP | Creation timestamp |

**Indexes:**
- `idx_bill_payments_bill_id` ON `bill_payments(bill_id)`
- `idx_bill_payments_ledger_id` ON `bill_payments(ledger_transaction_id)`

---

### 3.9 `ai_import_jobs`
Tracks PDF document uploads, text extraction, balance reconciliation, and AI processing status.

| Column | Type | Constraints | Description |
|---|---|---|---|
| `id` | INTEGER | PRIMARY KEY AUTOINCREMENT | Job ID |
| `original_filename` | VARCHAR(255) | NOT NULL | Name of uploaded PDF |
| `stored_file_path` | VARCHAR(500) | NOT NULL | Local path where original PDF is preserved |
| `file_sha256` | VARCHAR(64) | NOT NULL | SHA-256 hash to prevent duplicate imports |
| `extraction_mode` | VARCHAR(30) | NOT NULL | Enum: `PYMUPDF_TEXT`, `OCR_FALLBACK`, `GEMINI_VISION` |
| `status` | VARCHAR(30) | NOT NULL DEFAULT 'PENDING' | Enum: `PENDING`, `PARSING`, `EXTRACTING`, `NEEDS_REVIEW`, `COMPLETED`, `FAILED` |
| `statement_opening_balance_cents` | INTEGER | NULLABLE | Statement opening balance extracted from document |
| `statement_closing_balance_cents` | INTEGER | NULLABLE | Statement closing balance extracted from document |
| `calculated_closing_balance_cents`| INTEGER | NULLABLE | Opening + Debits - Credits derived from extracted rows |
| `balance_reconciled` | BOOLEAN | NOT NULL DEFAULT 0 | True if statement closing matches calculated closing |
| `raw_extracted_text` | TEXT | NULLABLE | Raw text extracted from document |
| `total_records_extracted`| INTEGER | NOT NULL DEFAULT 0 | Count of transaction rows identified by AI |
| `confirmed_records_count`| INTEGER | NOT NULL DEFAULT 0 | Count of records approved by user |
| `error_message` | TEXT | NULLABLE | Failure reason if process failed |
| `created_at` | DATETIME | NOT NULL DEFAULT CURRENT_TIMESTAMP | Upload timestamp |
| `updated_at` | DATETIME | NOT NULL DEFAULT CURRENT_TIMESTAMP | Completion timestamp |

**Indexes:**
- `idx_ai_import_jobs_hash` ON `ai_import_jobs(file_sha256)`
- `idx_ai_import_jobs_status` ON `ai_import_jobs(status)`

---

### 3.10 `ai_staged_transactions`
Temporary staging table for AI-extracted records awaiting human verification.

| Column | Type | Constraints | Description |
|---|---|---|---|
| `id` | INTEGER | PRIMARY KEY AUTOINCREMENT | Staged record ID |
| `job_id` | INTEGER | NOT NULL, REFERENCES `ai_import_jobs(id)` ON DELETE CASCADE | Parent import job |
| `matched_customer_id` | INTEGER | NULLABLE, REFERENCES `customers(id)` ON DELETE SET NULL | Matched customer ID |
| `suggested_customer_name`| VARCHAR(150) | NULLABLE | Name string extracted from document |
| `customer_match_confidence`| REAL | NOT NULL DEFAULT 0.0 | Confidence of matching customer (0.0 to 1.0) |
| `raw_date_text` | VARCHAR(50) | NULLABLE | Unparsed date string |
| `parsed_date` | DATE | NULLABLE | Cleaned date value |
| `raw_description` | VARCHAR(255) | NOT NULL | Transaction memo |
| `transaction_type` | VARCHAR(30) | NOT NULL | Enum: `DEBIT` (invoice/charge) or `CREDIT` (payment) |
| `raw_amount_text` | VARCHAR(50) | NULLABLE | Unparsed amount string |
| `parsed_amount_cents` | INTEGER | NOT NULL | Normalized amount in minor units |
| `confidence_score` | REAL | NOT NULL DEFAULT 1.0 | AI model confidence (0.0 to 1.0) |
| `is_duplicate_suspect` | BOOLEAN | NOT NULL DEFAULT 0 | Flagged if matching transaction exists in ledger |
| `duplicate_match_reason` | VARCHAR(255) | NULLABLE | Reason for duplicate suspicion |
| `uncertain_fields_json`| TEXT | NULLABLE | JSON list of uncertain fields requiring manual check (e.g. `["amount"]`) |
| `review_status` | VARCHAR(20) | NOT NULL DEFAULT 'PENDING' | Enum: `PENDING`, `ACCEPTED`, `MODIFIED`, `REJECTED` |
| `committed_transaction_id`| INTEGER | NULLABLE, REFERENCES `ledger_transactions(id)` | Linked ledger entry upon confirmation |
| `created_at` | DATETIME | NOT NULL DEFAULT CURRENT_TIMESTAMP | Creation timestamp |

**Indexes:**
- `idx_ai_staged_job_status` ON `ai_staged_transactions(job_id, review_status)`
- `idx_ai_staged_customer` ON `ai_staged_transactions(matched_customer_id)`
- `idx_ai_staged_duplicate` ON `ai_staged_transactions(is_duplicate_suspect)`

---

### 3.11 `app_settings`
Key-value store for application configuration. **No raw API keys or passwords are stored here.**

| Column | Type | Constraints | Description |
|---|---|---|---|
| `key` | VARCHAR(50) | PRIMARY KEY | Setting key name |
| `value_json` | TEXT | NOT NULL | JSON-encoded configuration payload |
| `description` | VARCHAR(255) | NULLABLE | Human-readable explanation of setting |
| `updated_at` | DATETIME | NOT NULL DEFAULT CURRENT_TIMESTAMP | Last modified timestamp |

**Default Keys:**
- `business_profile`: Business name, address, phone, tax ID, currency symbol (`₹`, `$`, etc.), decimal places (`2`).
- `invoice_settings`: Next invoice sequence number, prefix (`INV-`), payment terms note.
- `ai_provider_config`: Provider name (`gemini`), model name (`gemini-2.5-flash`), `has_api_key_configured: true/false`, OCR preference. *(Actual key in Windows Credential Manager)*.
- `backup_settings`: Backup directory path, auto-backup on close flag.

---

### 3.12 `audit_logs`
Records critical administrative and business events for accountability.

| Column | Type | Constraints | Description |
|---|---|---|---|
| `id` | INTEGER | PRIMARY KEY AUTOINCREMENT | Log entry ID |
| `entity_name` | VARCHAR(50) | NOT NULL | Table affected (`customers`, `bills`, `items`, etc.) |
| `entity_id` | INTEGER | NOT NULL | ID of affected entity |
| `action` | VARCHAR(30) | NOT NULL | Enum: `CREATE`, `UPDATE`, `VOID`, `STOCK_ADJUST`, `BILL_PAYMENT`, `AI_IMPORT`, `BACKUP`, `RESTORE` |
| `details_json` | TEXT | NULLABLE | JSON snapshot of previous/new values or action metadata |
| `created_at` | DATETIME | NOT NULL DEFAULT CURRENT_TIMESTAMP | Event timestamp |

---

## 4. Atomic Transaction Integrity Rules

### Rule 1: Bill Finalization Transaction
When a bill transitions from `DRAFT` to `UNPAID`:
1. Lock the `bills` row and verify current status is `DRAFT`.
2. Transition bill status to `UNPAID` (with `paid_amount_cents = 0`).
3. For each `bill_items` entry:
   - Deduct `quantity` from `items.current_stock_qty`.
   - Append immutable record into `stock_movements` (`movement_type = 'SALE'`, `reference_type = 'BILL'`, `reference_id = bill.id`).
4. Append an entry to `ledger_transactions`:
   - `transaction_type = 'INVOICE_DEBIT'`
   - `debit_amount_cents = bill.total_amount_cents`
   - `credit_amount_cents = 0`
   - `running_balance_cents = customer.current_balance_cents + bill.total_amount_cents`
   - `reference_type = 'BILL'`, `reference_id = bill.id`
5. Update `customers.current_balance_cents` with the new running balance.
6. Commit transaction atomically.

### Rule 2: Bill Payment Transaction (Single or Partial Payment)
When a payment is recorded against an invoice:
1. Verify bill status is `UNPAID` or `PARTIALLY_PAID`.
2. Verify `payment_amount_cents > 0` and `payment_amount_cents <= (bill.total_amount_cents - bill.paid_amount_cents)`.
3. Append a payment credit entry to `ledger_transactions`:
   - `transaction_type = 'PAYMENT_CREDIT'`
   - `debit_amount_cents = 0`
   - `credit_amount_cents = payment_amount_cents`
   - `running_balance_cents = customer.current_balance_cents - payment_amount_cents`
   - `reference_type = 'BILL'`, `reference_id = bill.id`
4. Insert record into `bill_payments` linking `bill_id`, `ledger_transaction_id`, amount, and payment mode.
5. Update `bills.paid_amount_cents = bills.paid_amount_cents + payment_amount_cents`.
   - **Note:** `bills.total_amount_cents` remains strictly untouched.
6. Update bill status:
   - If `bills.paid_amount_cents == bills.total_amount_cents` $\rightarrow$ `PAID`.
   - If `bills.paid_amount_cents < bills.total_amount_cents` $\rightarrow$ `PARTIALLY_PAID`.
7. Update `customers.current_balance_cents`.
8. Commit transaction atomically.

### Rule 3: Voiding a Bill
When a bill is voided:
1. Verify bill is `UNPAID` (if payments exist, user must first reverse/refund the payments).
2. Mark bill status as `VOID`.
3. Restore stock: for each item, increment `items.current_stock_qty` and insert a compensating `stock_movements` record (`movement_type = 'RETURN'`).
4. Adjust customer ledger: append a compensating `ledger_transactions` entry (`credit_amount_cents = bill.total_amount_cents`, `transaction_type = 'RETURN_CREDIT'`, `description = 'Void Invoice ' || bill.invoice_number`).
5. Update `customers.current_balance_cents`.
6. Commit transaction atomically.

### Rule 4: AI Import Confirmation Transaction
When the user clicks "Confirm Selected Transactions" in the AI verification view:
1. Verify that all accepted rows have a valid `matched_customer_id` and have resolved all `uncertain_fields_json`.
2. Start database transaction.
3. For each accepted staged record:
   - If `transaction_type == 'DEBIT'`:
     - `debit_amount_cents = parsed_amount_cents`, `credit_amount_cents = 0`
     - `running_balance = customer.current_balance + parsed_amount_cents`
   - If `transaction_type == 'CREDIT'`:
     - `debit_amount_cents = 0`, `credit_amount_cents = parsed_amount_cents`
     - `running_balance = customer.current_balance - parsed_amount_cents`
   - Insert into `ledger_transactions` (`reference_type = 'AI_IMPORT'`, `reference_id = staged.id`).
   - Update customer's `current_balance_cents`.
   - Mark `ai_staged_transactions.review_status = 'ACCEPTED'` and save `committed_transaction_id`.
4. Update `ai_import_jobs.confirmed_records_count` and set job status to `COMPLETED`.
5. Commit transaction.

### Rule 5: Database Backup & Restore Safety
1. **Backup Creation:**
   - Execute SQLite online backup / `VACUUM INTO` to produce a consistent point-in-time snapshot.
   - Bundle the database snapshot with `storage/uploads/` and `storage/invoices/` into an archive with `manifest.json`.
2. **Restore Execution:**
   - Extract backup archive into a sandbox directory.
   - Run `PRAGMA integrity_check;` and `PRAGMA foreign_key_check;` on the restored database.
   - Automatically generate a pre-restore safety snapshot of the active database (`ims_pre_restore_{timestamp}.db`).
   - Atomically replace the active database file and reconnect the connection pool.
