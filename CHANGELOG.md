# Changelog: Local Inventory & Customer Ledger (Android Native)

All notable changes and milestones for this project will be documented in this file.

---

## [Stages 4, 5 & 6: Customer Ledger Completion, Billing & Invoices, AI PDF Ledger Import] - 2026-11-23

### Completed & Verified
- **Stage 4 — Customer Ledger Completion:**
  - **Payment Management & Settlement (Step 2):**
    - Added `CustomerPaymentEntity` with non-destructive Room `MIGRATION_2_3` (supporting `CASH`, `UPI`, `BANK_TRANSFER`, `CHEQUE`, `OTHER`, `reference_number`, `bill_id`, `ledger_transaction_id`).
    - General customer account payment recording: creating a payment atomically inserts `CustomerPaymentEntity`, inserts a `CREDIT` ledger transaction, and updates the customer's cached balance.
    - Added Payments tab and `CustomerPaymentCard` in `LedgerScreen`, plus payment recording modal in customer profile and ledger.
    - Corrected summary label to `Total Credits` in `LedgerScreen`.
  - **Reversals, Corrections & Reconciliation (Step 3):**
    - Built non-destructive transaction reversal system (`reverseTransaction`) ensuring immutability. Reversals create compensatory contra-entries (`DEBIT` reversing `CREDIT`, or `CREDIT` reversing `DEBIT`) linked via `reference_type = "REVERSAL"` and `reference_id = originalTxId`.
    - Implemented `ReverseTransactionDialog` requiring mandatory explanation notes and warning of impact.
    - Built complete Reconciliation view in `LedgerScreen` auditing all customer balances against sum of transactions (`auditAllCustomerBalances()`) with one-click re-synchronization (`reconcileCustomerBalance()` / `reconcileAllCustomers()`).
  - **Customer Statements & Native PDF Export (Step 4):**
    - Built `CustomerStatementPdfGenerator` utilizing native `android.graphics.pdf.PdfDocument` for clean, professional A4 statements with customer info, opening balance, transaction ledger, debit/credit totals, and closing balance.
    - Added `CustomerStatementDialog` with period filtering (`All Time`, `This Month`, `Last 30 Days`, `This Financial Year`) and direct system share via Android `FileProvider`.

- **Stage 5 — Billing Engine & Native PDF Tax Invoices:**
  - **Invoice Creation & Authoring (Step 1):**
    - Built `InvoiceCreationScreen` with customer selection, line items from active inventory, live available stock indicators, automatic sequential invoice numbering (`INV-YYYYMM-XXXX`), discount, tax/GST, and immediate payment option.
    - Strict 64-bit integer paise and milli-unit quantities with zero Float/Double.
  - **Invoice Finalization with Atomic Invariants (Step 2):**
    - Implemented `InvoiceRepository.finalizeInvoice`: verifies stock availability before opening transaction. In a single Room transaction:
      1. Inserts `BillEntity` (`status = "PAID" | "PARTIAL" | "ISSUED"`).
      2. Inserts all `BillItemEntity` snapshot records.
      3. Deducts item quantities from inventory and logs immutable `STOCK_OUT` in `stock_movements`.
      4. Posts `DEBIT` entry in `ledger_transactions` for the invoice total.
      5. If immediate payment was made, records payment and posts corresponding `CREDIT` in `ledger_transactions`.
      6. Updates cached customer balance and logs to `audit_logs`.
  - **Invoice Payment & Settlement (Step 3):**
    - Implemented `recordInvoicePayment`: supports multiple partial payments over time against an invoice, updating `paid_amount_paise` and updating status (`ISSUED` $\rightarrow$ `PARTIAL` $\rightarrow$ `PAID`), while posting ledger credit.
  - **Invoice Management & Restocking Cancellation (Step 4):**
    - Built `InvoiceDetailsScreen` and `InvoiceListScreen` with filter chips (`All`, `Unpaid`, `Partially Paid`, `Paid`, `Cancelled`), search, and metrics overview.
    - Cancellation flow (`cancelInvoice`): validates cancellation, restocks inventory with `STOCK_IN` movements, reverses the customer debit on ledger, marks bill `CANCELLED`, and logs reason.
  - **Native PDF Invoice Generation (Step 5):**
    - Created `InvoicePdfGenerator`: generates standard A4 tax invoice PDFs with business profile, GSTIN, invoice metadata, customer billing details, line items table, subtotal, discount, tax, totals, payment details, and terms.
    - Shareable via Android `FileProvider` and system intent chooser.

- **Stage 6 — AI-Powered PDF Ledger Statement Import:**
  - **Dual-Engine PDF Text Extraction (Step 1):**
    - Created `PdfTextExtractor`: loads PDF via `com.tom_roush:pdfbox-android` for high-fidelity digital text extraction.
    - Automatic on-device OCR fallback: if digital text is empty or sparse (< 50 chars), uses Android `PdfRenderer` to render pages to bitmap and Google ML Kit Text Recognition (`com.google.mlkit:text-recognition`) to perform 100% on-device OCR.
    - Computes SHA-256 hash for document deduplication and auditing.
  - **AI Interpretation & Secure Key Vault (Step 2):**
    - Created `GeminiStatementExtractor`: calls Google Gemini 1.5 Flash API via OkHttp with structured JSON generation prompt extracting customer name, opening/closing balance, and transaction items.
    - Secure API key storage via `app_settings` (Room) with key visibility toggle in UI.
    - Built-in deterministic heuristic fallback parser: operates 100% offline without API key or internet, parsing standard bank/ledger lines with date and currency detection.
  - **Staging & Review Workspace (Step 3):**
    - Created `AIImportViewModel` and `AIImportWorkspaceScreen`:
      - PDF document picker using Storage Access Framework (SAF `ActivityResultContracts.OpenDocument`).
      - Reconciliation overview checking opening balance + debits - credits vs closing balance with color-coded "Balanced" / "Discrepancy" badge.
      - Auto-matched customer detection with manual customer selector dropdown.
      - Staged items list with confidence score indicators, duplicate suspect warnings, reject/restore toggle, and inline editing dialog.
  - **Validation & Atomic Ledger Posting (Step 4 & 5):**
    - `commitApprovedTransactions`: in an atomic transaction, posts all accepted staged entries to `ledger_transactions` (`reference_type = "AI_IMPORT"`), recalculates customer balance, marks items `COMMITTED`, and records audit trail.
    - Import history tab: review past jobs, extraction mode, status, and records count.

- **Navigation & Architectural Integration:**
  - Preserved the 5-tab bottom navigation shell (`Home`, `Inventory`, `Customers`, `Ledger`, `More`).
  - Added "Invoices & Billing" and "AI Statement Import" shortcuts in `MoreScreen` and wired "New Invoice" in `HomeScreen`.
  - Built debug APK: `app-debug.apk` (73,103,535 bytes, ~69.7 MB) generated at `app/build/outputs/apk/debug/app-debug.apk`.
  - Verified with 100% passing unit tests (`BUILD SUCCESSFUL in 47s`).
  - Strict compliance: physical device installation refrained as requested by user.

---

## [Stage 4 - Step 1: Customer Ledger Foundation] - 2026-11-21

### Completed & Verified
- **Financial Subledger & Strict Integer Paise Accounting:**
  - Full financial integrity using 64-bit integer `Long` paise across all balances, debits, and credits (zero `Float` or `Double`).
  - Implemented core financial rules: Debit (`DEBIT`) increases receivable owed by customer (+); Credit (`CREDIT`) decreases receivable (-).
  - Accurate balance states: Positive balance = customer owes business (`Receivable`); Zero = fully settled (`Settled`); Negative balance = customer advance deposit (`Advance`).
  - Append-only immutability: posted ledger transactions cannot be edited or deleted.
  - Authoritative source of truth: customer balances are derived directly from the immutable transaction ledger, while `customers.current_balance_paise` functions as a high-performance cached snapshot.
- **Database & Repository Architecture:**
  - Non-destructive Room integration reusing verified `ledger_transactions` and `customers` schema with zero version changes.
  - Implemented `DatabaseTransactionRunner` interface with concrete `RoomTransactionRunner` (`database.withTransaction`) and test `FakeTransactionRunner`.
  - Atomic transactions: ledger record creation and customer cached balance update execute together in a single transaction.
  - Non-silent reconciliation engine: `auditCustomerBalance()` verifies consistency between ledger transaction sums and cached customer balance; `reconcileCustomerBalance()` synchronizes them with audit logging.
  - Strict transaction validation: rejects zero or negative amounts, rejects empty/blank descriptions, verifies customer existence.
  - Concurrency protection: Coroutine Mutex + 1200ms submission debounce preventing duplicate double-click postings.
- **Global Ledger Screen (`Screen.Ledger`):**
  - Full Material 3 screen accessible directly from bottom navigation Ledger tab.
  - Executive Financial Summary card displaying Net Balance (`Due from Customers` or `Advance Liability`), Total Debits (`Total Goods Sold`), and Total Credits (`Total Payments Collected`).
  - Real-time customer filter dropdown allowing isolation of transactions for any individual customer or `All Customers`.
  - Type filter chips: `All`, `Debits (+)`, and `Credits (-)`.
  - Real-time search bar filtering across customer names, phone numbers, and descriptions.
  - Reverse-chronological transaction list with debit/credit badges, customer names, contact info, timestamps, descriptions, and running balances.
  - Clean empty states for zero ledger records and zero filter matches.
  - Floating Action Button (`+ Entry`) launching the Add Transaction dialog.
- **Customer Details Ledger Section:**
  - Dedicated Ledger card embedded within `CustomerDetailsScreen`.
  - Highlights customer outstanding balance with color-coded status badge (`₹X.XX Due`, `₹0.00 Settled`, or `₹X.XX Advance`).
  - Quick `+ Add Entry` action button pre-selecting the customer for immediate debit/credit posting.
  - Customer-specific transaction filter chips (`All`, `Debits (+)`, `Credits (-)`).
  - Chronological transaction history cards showing transaction type, amount, running balance, date/time, and description.
- **Add Ledger Entry Modal Dialog (`AddLedgerEntryDialog`):**
  - Customer selector (pre-selected when opened from Customer Details).
  - Segmented type toggle: `Debit (+ Due)` vs `Credit (- Payment)`.
  - Numeric amount input in INR with live formatting and validation.
  - Real-time balance preview projecting current balance $\rightarrow$ new resulting balance before posting.
  - Quick description chip suggestions (`Payment Received`, `Goods Delivered`, `Advance Payment`, `Account Settlement`).
  - Double-click prevention and submission loading indicator.
- **Testing & Physical Hardware Verification:**
  - 66 local JVM unit tests passed with 100% success (0 failures, 0 errors, including 10 customer ledger tests).
  - 11 on-device instrumentation tests passed on physical hardware: Model `A001`, Android 16 (API 36), Serial `00209657B002424`.
  - Debug APK built and installed live on physical device via ADB streaming (`adb install -r`).
  - Launched in foreground with zero crashes, fatal exceptions, or ANRs (`mCurrentFocus=Window{...}`).
  - Strict scope boundary maintained: Step 1 only. Zero billing, invoice generation, PDF rendering, or AI imports.
- **Status:** **STAGE 4 — STEP 1 COMPLETE & VERIFIED ON HARDWARE**. Ready for Step 2.

---

## [Stage 3 - Step 2: Customer Details & Quick Actions] - 2026-11-21

### Completed & Verified
- **Customer Details Profile Screen (`CustomerDetailsScreen`):**
  - Dedicated customer profile screen opened when selecting any customer from the directory list.
  - Large initials avatar badge with active/inactive adaptive styling.
  - Full customer name, account status badge, and immediate active/inactive switch toggle with description.
  - Contact details card displaying phone number and address with copy actions.
  - Account record timestamps displaying formatted `Added on` (`createdAt`) and `Last updated` (`updatedAt`) dates.
  - Integrated `BackHandler` and top app bar back arrow for sub-screen navigation within the Customers tab.
- **Quick Actions with Native Android Intents (Zero Runtime Permissions):**
  - Phone call launcher using `Intent.ACTION_DIAL` (`tel:`) — opens system dialer without requiring `CALL_PHONE` permission.
  - SMS messaging launcher using `Intent.ACTION_SENDTO` (`smsto:`) — opens default SMS app without requiring `SEND_SMS` permission.
  - WhatsApp conversation launcher using `https://api.whatsapp.com/send?phone=` with automatic package targeting (`com.whatsapp`) and graceful fallback to browser URL (`https://wa.me/`).
  - Copy phone number and copy address actions using Compose `LocalClipboardManager` with immediate Toast feedback.
  - Edit customer profile action opening the pre-populated `CustomerFormDialog`.
  - Actions automatically disabled and dimmed when phone number or address is unavailable.
- **Improved Customer Notes Management:**
  - Dedicated Notes & Remarks card in `CustomerDetailsScreen` displaying formatted text or empty prompt.
  - Dedicated `EditNotesDialog` for fast, targeted notes updates without editing entire customer profile.
  - Implemented `CustomerRepository.updateCustomerNotes()` with atomic Room update (`UPDATE customers SET notes = :notes, updated_at = :updatedAt WHERE id = :id`).
  - Preserves existing customer notes 100% when updating other profile fields or toggling active status.
- **Customer List Improvements:**
  - Made the entire customer card/row clickable to open `CustomerDetailsScreen`.
  - Preserved real-time search by name, phone, and address, along with `All`, `Active`, and `Inactive` filter chips.
  - Added phone number and compact single-line address preview to directory cards.
  - Provided clean empty states for both empty customer directory and zero-match search results.
- **Testing & Physical Hardware Verification:**
  - 56 local JVM unit tests passed with 100% success (0 failures, 0 errors).
  - 9 on-device instrumentation tests passed on physical hardware: Model `A001`, Android 16 (API 36), Serial `00209657B002424`.
  - Debug APK built and installed live on physical device via ADB streaming (`adb install -r`).
  - Launched in foreground with zero crashes, fatal exceptions, or ANRs (`mCurrentFocus=Window{...}`).
  - Strict scope boundary maintained: zero debit/credit transactions, running balances, payment entries, or billing.
- **Status:** **STAGE 3 — STEP 2 COMPLETE & VERIFIED ON HARDWARE**. Ready for Step 3.

---

## [Stage 3 - Step 1: Customer Foundation + Dark Mode Foundation] - 2026-11-21

### Completed & Verified
- **Customer Management Foundation:**
  - Integrated customer records with Room SQLite using existing schema without unnecessary schema bump.
  - Implemented customer creation and editing with full modal dialog UI (`CustomerFormDialog`).
  - Required customer name with whitespace trimming and validation preventing empty/blank entries.
  - Optional contact fields: phone number, address, and notes.
  - Active/Inactive account toggle with visual status chips and instant filtering (`All`, `Active`, `Inactive`).
  - Search by name, phone number, and address in real time with reactive `StateFlow`.
  - Case-insensitive duplicate name detection with warning prompts.
  - Rapid double-submission protection (2000ms debounce guard).
  - Clean Material 3 customer directory (`CustomersScreen`) with initial avatar badges and quick edit/status actions.
- **Dark Mode & Appearance System:**
  - High-priority implementation resolving app brightness issues.
  - App-wide appearance settings in `MoreScreen` with 3 choices: `Light`, `Dark`, and `System Default`.
  - Persisted selection in Jetpack DataStore (`PreferencesManager`) across cold app restarts.
  - Dynamic edge-to-edge system bar (status bar and navigation bar) coloring adapting to selected theme.
  - Centralized Material 3 palette adhering strictly to specifications:
    - Primary background: `#242321`
    - Secondary surface: `#2C2A26`
    - Cards: `#35332E`
    - Elevated surface: `#403D36`
    - Primary text: `#F3F0E8`
    - Secondary text: `#C6C0B2`
    - Accent: Warm golden yellow (`#E5A93C`)
  - Refactored all screens across all five navigation tabs (`HomeScreen`, `ProductListScreen`, `LedgerScreen`, `CustomersScreen`, `MoreScreen`) to eliminate hardcoded colors and consume semantic `MaterialTheme.colorScheme` tokens.
- **Scope Discipline:**
  - Step 1 ONLY. Excluded customer debit/credit transactions, running balances, payment records, customer ledger subledger engine, and billing/invoices.
  - Intact data: Preserved existing Room database schema (v2) and all 14 mold component categories, products, and stock movements.
- **Testing & Physical Hardware Verification:**
  - 51 local JVM unit tests passed with 100% success (0 failures, 0 errors).
  - 8 on-device instrumentation tests passed on physical hardware: Model `A001`, Android 16 (API 36), Serial `00209657B002424`.
  - Zero crashes, zero fatal exceptions in Logcat, zero ANRs.
- **Status:** **STAGE 3 — STEP 1 COMPLETE & VERIFIED ON HARDWARE**. Ready for Step 2.

---

## [Stage 2 - Step 3: Integration & Final Verification (Catalog Hardening)] - 2026-11-21

### Completed & Verified
- **Catalog Hardening — Exactly 14 Approved Mold Component Categories:**
  - Standardized the category catalog to display exactly the 14 approved mold component categories across all normal screens:
    1. `Ejector pin`
    2. `Sprew bush`
    3. `Spring green`
    4. `Spring blue`
    5. `Spring Red`
    6. `D2 punch`
    7. `Parting lock`
    8. `Mould Short counter`
    9. `Ball cage`
    10. `Ball chacher`
    11. `Date instart`
    12. `Taper locketar`
    13. `Sleev pin`
    14. `Blade ejector`
  - Automated non-destructive synchronization (`syncApprovedCategories()`): Automatically provisions any missing approved categories with `is_active = 1`, safely prunes empty unapproved legacy categories, and marks unapproved categories with active products as `is_active = 0`.
  - Hidden from normal application catalogs, product dropdowns, and category counts:
    - `CategoryDao.getAllWithItemCounts()` filtered strictly by `WHERE c.is_active = 1`.
    - `CategoryDao.getAllActive()` filtered strictly by `WHERE is_active = 1`.
    - Category counts in `CategoryDao` and `TestFoundationDao` filtered by `WHERE is_active = 1` (yielding exactly 14).
    - Future Home Screen category carousel consuming active categories will display only the 14 approved categories.
  - Strict creation lock: `saveCategory` rejects new category creation (`id == 0L`), and `saveItem` verifies that all new products (`id == 0L`) must belong to one of the 14 approved mold categories.
  - Full data preservation: The legacy category row (`Groceries & Provisions`), product association (`Basmati_Rice_5kg ni`), and all stock history (`20,000 milli-units`) are 100% preserved in SQLite without deletion or reassignment.
- **UI & Presentation Integration:**
  - `CategoryManagementScreen`: Displays exactly "14 standard mold component categories"; Add FAB removed; delete blocked for standard categories.
  - `ProductFormScreen`: Quick-add button removed; category dropdown displays and selects only the 14 approved active categories; gracefully displays existing legacy category name if viewing an old product.
  - `ProductListScreen`: Category filter chips display only the 14 approved active categories; product items and stock balances preserved.
- **Testing & Physical Hardware Verification:**
  - 37 unit tests passed with 100% success (0 failures, 0 errors).
  - Debug APK built (18.6 MB) and installed on physical phone: Model `A001`, Android 16 (API 36), Serial `00209657B002424`.
  - Introspected live physical device SQLite database: verified exactly 14 active categories (`is_active = 1`), 1 preserved legacy category (`is_active = 0`), and complete product stock ledger integrity. Zero Logcat exceptions.
- **Status:** **STAGE 2 COMPLETE & APPROVED**. Ready for Stage 3.

---

## [Stage 2 - Step 2: Stock Management & Authoritative Ledger] - 2026-11-21

### Completed & Verified
- **Authoritative Stock Movements Ledger:**
  - Implemented 5 movement types: `OPENING_STOCK`, `STOCK_IN`, `STOCK_OUT`, `ADJUSTMENT_ADD`, and `ADJUSTMENT_SUB`.
  - Stored strictly as signed 64-bit integer `Long` milli-units (factor 1,000, 3 decimal places) with zero Float or Double types.
  - Recorded product ID, movement type, signed quantity delta, resulting stock, calculated previous stock (`resultingStock - quantityDelta`), timestamp, and notes.
- **Strict Database Integrity & Atomic Commit:**
  - `stock_movements` table enforced as the authoritative source of truth; `items.current_stock_qty` maintained as a cached balance.
  - Movement insertion and cached quantity update committed inside a single atomic Room transaction (`withTransaction`).
  - Automatic rollback on any failure; historical movements are immutable and never silently edited or deleted.
  - Negative stock prevention: reductions exceeding available balance are rejected with explicit feedback.
  - Duplicate submission protection: rapid duplicate submissions within 2 seconds are caught and prevented.
- **Live Stock Reconciliation Engine:**
  - Built real-time verification comparing cached current stock against the aggregate sum of all historical movements ($\sum \text{quantity\_delta}$).
  - Detected discrepancies are reported with both quantities; data is never silently overwritten.
  - Low-stock identification (`current_stock_qty <= min_stock_alert`) reflected live in catalog list, filter chips, and details warning banner.
- **Product Details Stock Management UI:**
  - Added interactive dialogs for "Add Stock" (`STOCK_IN`), "Remove Stock" (`STOCK_OUT` with reason), and "Adjust Stock" (target physical count with auto delta calculation).
  - Reverse-chronological movement history section displaying movement type badges, exact timestamps, delta, and balance transitions (`Previous → Resulting`).
  - Real-time stock ledger reconciliation card showing reconciliation health.
- **Testing & Physical Device Verification:**
  - 33 unit tests passed (0 failures) covering stock-in/out, adjustments, negative stock rejection, balance calculations, duplicate submission protection, and reconciliation.
  - Debug APK built and installed on connected physical device: Model A001, Android 16 (API 36), Serial `00209657B002424`.
  - Verified live on physical hardware: created product, added 20 pcs stock, verified ledger reconciliation, and verified complete persistence across cold application restart.
  - Zero fatal exceptions in Logcat.

---

## [Stage 2 - Step 1: Categories and Product Management] - 2026-11-21

### Completed & Verified
- **Category Management Engine:**
  - Initial 20 general store categories automatically seeded into SQLite without hardcoded limits.
  - Custom category creation and editing with case-insensitive duplicate prevention.
  - Safe deletion prevention: blocks deletion of categories containing active products with informative messages.
  - Real-time product counts per category via `CategoryWithCount` Room query.
- **Product Management Engine:**
  - Complete product authoring and editing: Name, Category, SKU (unique validation), Description, Unit of measurement, Cost Price, Selling Price, Initial Stock, Low-stock Alert Threshold, and Active/Inactive status.
  - Zero Float/Double data rules enforced: Monetary amounts stored as 64-bit integer `Long` paise; stock quantities stored as exact 64-bit `Long` milli-units (factor 1,000, 3 decimal places).
  - Atomically creates `OPENING_STOCK` movement in `stock_movements` when a product with initial stock is added.
- **Database Non-Destructive Migration (v1 -> v2):**
  - Added optional `description` column to `items` table via explicit Room `MIGRATION_1_2`.
  - Exported schemas: `1.json` and `2.json` validated in `app/schemas/`.
- **Presentation & Compose UI:**
  - `ProductListScreen`: Search bar, horizontal category filter chips, sort menu (Name, Stock, Price, Recency), low-stock toggle chip, rich empty states, and "+ Product" FAB.
  - `CategoryManagementScreen`: Category list with product badges, Add/Edit dialogs, and safe delete confirmations.
  - `ProductFormScreen`: Complete input validation, estimated profit margin calculation, and category quick-add.
  - `ProductDetailsScreen`: Stock balance cards, low-stock alerts, pricing and margin breakdown, active switch, and edit actions.
  - `InventoryScreen`: Orchestrates sub-navigation with native Android system back-handler support.
- **Verification & Hardware Testing:**
  - Unit tests: 24 tests passed (0 failures) covering `QuantityUtils`, `CurrencyUtils`, `InventoryValidationTest`, and entity models.
  - Debug APK built and installed on connected physical device: Model A001, Android 16 (API 36), Serial `00209657B002424`.
  - Zero fatal exceptions in Logcat.

---

## [Stage 1: Android Foundation & Physical Device Installation] - 2026-11-21

### Completed & Verified
- **Toolchain & Project Scaffolding:**
  - Configured Gradle Kotlin DSL root and `app/` module with AGP 8.7.3, Kotlin 2.0.21, and Compose Compiler 2.0.21.
  - Set `compileSdk = 35`, `targetSdk = 35`, `minSdk = 26`, and pinned JDK 21 in `gradle.properties`.
  - Configured Application ID `com.ims.mobile`.
- **Room ORM Database (12 Entities in Paise):**
  - Created 12 entities: `categories`, `items`, `stock_movements`, `customers`, `bills`, `bill_items`, `bill_payments`, `ledger_transactions`, `ai_import_jobs`, `ai_staged_transactions`, `app_settings`, `audit_logs`.
  - All monetary values stored strictly as 64-bit `Long` paise.
  - Enabled WAL mode via `.setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)` and SQLite foreign keys via `PRAGMA foreign_keys = ON;`.
  - Exported Room database schema version 1 to `app/schemas/com.ims.mobile.data.local.db.IMSDatabase/1.json`.
- **Dependency Injection & App State:**
  - Configured Hilt application `IMSApplication` and `@InstallIn(SingletonComponent::class)` modules for Database and DataStore.
  - Implemented `PreferencesManager` backed by Jetpack DataStore Preferences.
- **Compose Shell & UI Presentation:**
  - Implemented Material 3 theme with Warm Ivory (`#F8F7F4`), White surface (`#FFFFFF`), Muted Forest Green (`#2D5A43`), and Charcoal typography (`#1F2421`).
  - Implemented 5-tab Bottom Navigation Bar with 48dp touch targets: `Home`, `Inventory`, `Customers`, `Ledger`, `More`.
  - Polished empty-state Home screen introducing the application purpose without fabricated statistics.
  - Settings & Diagnostics screen with live SQLite entity introspection and interactive persistence verification.
- **Unit & Live Verification on Physical Device:**
  - Executed unit tests (`ConvertersTest`, `DatabaseEntityModelTest`): 10 passed, 0 failed.
  - Built debug APK `app/build/outputs/apk/debug/app-debug.apk` (18.3 MB).
  - Stream-installed and launched on connected physical device: Model A001, Android 16 (API 36), Serial `00209657B002424`.
  - Verified live SQLite persistence write & read on physical device; 0 crash exceptions in Logcat.
- **Status:** **STAGE 1 COMPLETE & APPROVED**. Ready for Stage 2.

---

## [Stage 0: Android Native Architecture & Foundation Planning — Final Refinements] - 2026-11-21

### Completed & Refined
- **Direct Android Keystore Encryption & Non-Destructive Recovery:**
  - Deprecated `androidx.security:security-crypto` and `EncryptedSharedPreferences` retired.
  - Implemented direct `AndroidKeyStore` AES-256 GCM encryption.
  - Encrypted credential file excluded from Android Auto-Backup via XML rules (`res/xml/backup_rules.xml`).
  - Specified non-destructive recovery: on `AEADBadTagException` or decryption failure, the payload is preserved/quarantined (never automatically wiped); Settings displays an explicit recovery banner prompting for re-entry; only an explicit user action deletes or replaces the key.
- **PDF Text Extraction Fidelity Realities:**
  - Removed all claims of "100% character fidelity" and "perfect reading order".
  - Configured `com.tom-roush:pdfbox-android:2.0.27.0` with `sortByPosition = true` and defensive handling for multi-column layouts and irregular tables.
  - Mandatory human review established for all extracted transactions.
- **Defensive OCR Confidence Handling:**
  - Acknowledged that Google ML Kit Text Recognition confidence scores may be missing, null, or `Float.NaN`.
  - Missing confidence is treated as uncertain; ambiguous numbers and dates mandate human review.
- **INR Currency Precision & Paise Terminology:**
  - Standardized on Indian Rupee (INR, `₹`) and **paise** terminology throughout models, Room entities, and documentation (e.g. ₹100.50 = 10050 paise).
  - Persisted strictly as `Long` paise. Float and Double math strictly banned.
- **Verified Android Compatibility Matrix (Option A):**
  - Adopted and verified Option A: `compileSdk = 35`, `targetSdk = 35`, `minSdk = 26`, Gradle `8.9`, AGP `8.7.3`, Kotlin `2.0.21`, Compose BOM `2024.10.01` (Compose Compiler `2.0.21`), Room `2.6.1`, Hilt `2.51.1`.
  - Verified via clean end-to-end sandbox build (`BUILD SUCCESSFUL in 2m 40s`).
  - Target physical device connected and ready: Model A001, Android 16 (API 36), Serial `00209657B002424`.
- **Legacy Desktop Preservation:**
  - Preserved entire previous desktop implementation in `legacy_desktop_backup/` without destructive changes.
- **Status:** **STAGE 0 COMPLETE & APPROVED**. Ready for Stage 1.
