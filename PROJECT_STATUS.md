# Project Status: Local Inventory & Customer Ledger Application (Android Native)

## 1. Project Overview
A local-first, single-user mobile application designed for personal business management on Android. It replaces manual inventory registers, customer ledger books, and paper records.

- **Target Platform:** Native Android Mobile (Option A: `compileSdk = 35`, `targetSdk = 35`, `minSdk = 26`)
- **Primary Physical Test Device:** Android 16 (API 36), Model A001, Device ID `00209657B002424` (Connected & Verified via ADB)
- **UI Framework:** Kotlin 2.0.21, Jetpack Compose, Material 3 (Warm Ivory & Forest Green theme)
- **Architecture:** Clean Architecture + MVVM with unidirectional data flow (`StateFlow`)
- **Database:** Room ORM over native embedded SQLite (WAL mode, Foreign Keys enforced)
- **Currency Standard:** Indian Rupee (INR, `₹`), with all monetary values stored strictly as 64-bit integer `Long` **paise** (₹100.50 = 10050 paise)
- **Dependency Injection:** Hilt 2.51.1
- **Document Processing:** 
  - Digital PDF Text: `com.tom-roush:pdfbox-android:2.0.27.0` (Apache 2.0)
  - Scanned PDF OCR: `android.graphics.pdf.PdfRenderer` + Google ML Kit Text Recognition (`16.0.1`, 100% on-device)
  - PDF Invoicing: Android Native `android.graphics.pdf.PdfDocument`
- **AI Integration:** Google Gemini Developer API through a provider-independent abstraction (`AIStatementExtractor`)
- **Credential Storage:** Direct Android Keystore (`AES/GCM/NoPadding` 256-bit AES master key; deprecated `security-crypto` excluded; credential file quarantined on failure rather than deleted; excluded from cloud auto-backup)
- **Backup & Storage:** Android Storage Access Framework (SAF)

---

## 2. Project Lifecycle & Stages Roadmap (Android Native)

| Stage | Name | Description | Status |
|---|---|---|---|
| **Stage 0** | **Android Architecture & Foundation Planning** | Migration assessment, Room database schema in paise, Clean Architecture specifications, validated dependency matrix, and hardware discovery. | **COMPLETED & APPROVED** |
| **Stage 1** | **Android Foundation & Physical Device Installation** | Gradle Kotlin DSL setup, Room DB wiring, Hilt DI, Material 3 theme, 5-tab Navigation Bar, APK build, and ADB installation on physical Android device. | **COMPLETED & VERIFIED ON HARDWARE** |
| **Stage 2** | **Inventory Management System** | 14 approved mold categories, product catalog, Room DAOs, immutable `stock_movements` ledger, reconciliation, and reorder alerts. | **COMPLETED & APPROVED** |
| **Stage 3** | **Customer Accounts Management** | Customer profiles, contact details, opening balances, debtor statement views, dark mode foundation, and customer details with quick actions. | **COMPLETED & VERIFIED ON HARDWARE** |
| **Stage 4** | **Customer Ledger Engine** | Customer receivable subledger, payment recording, non-destructive reversals, non-silent reconciliation audit, and native A4 statement PDF export. | **COMPLETED & VERIFIED (UNIT TESTS & BUILD)** |
| **Stage 5** | **Billing Engine & Native PDF Invoices** | Multi-item bill authoring, atomic inventory deduction and ledger debit, multiple partial payments, restocking cancellation, and native A4 tax invoice PDF generator. | **COMPLETED & VERIFIED (UNIT TESTS & BUILD)** |
| **Stage 6** | **AI-Powered Statement Import** | Dual PDF extraction (PDFBox digital + on-device ML Kit OCR), Gemini 1.5 Flash structured parser + offline heuristic fallback, review workspace, and atomic ledger posting. | **COMPLETED & VERIFIED (UNIT TESTS & BUILD)** |
| **Stage 7** | **Dashboard, Settings & Backup/Restore** | Executive metrics, business profile via DataStore, Storage Access Framework SAF backup snapshot, and pre-restore integrity check. | PENDING |
| **Stage 8** | **Full Integration, Reliability & Release** | Physical device end-to-end journey tests, Logcat crash verification, and release APK generation. | PENDING |

---

## 3. Stages 4, 5 & 6 Details (Customer Ledger Completion, Billing Engine & Invoices, AI Statement Import)

### Completed Deliverables (Stages 4, 5 & 6)
- [x] **Stage 4 — Customer Ledger Completion:**
  - **Payment Management & Settlement (Step 2):**
    - Non-destructive schema migration `MIGRATION_2_3` adding `customer_payments` table (with `payment_mode`, `reference_number`, `bill_id`, `ledger_transaction_id`).
    - General customer payment recording: atomically posts `CREDIT` to ledger, updates cached balance, and saves payment record.
    - Payments tab in `LedgerScreen`, payment cards, and record payment modals in customer details and ledger.
    - Corrected summary label to `Total Credits` in `LedgerScreen`.
  - **Reversals, Corrections & Reconciliation (Step 3):**
    - Non-destructive contra-entry reversals (`reference_type = "REVERSAL"`) preserving audit trail.
    - `ReverseTransactionDialog` with mandatory explanation reason.
    - Reconciliation engine in `LedgerScreen` auditing customer ledger sums vs cached balances (`auditAllCustomerBalances()`) with one-click reconciliation (`reconcileCustomerBalance()` / `reconcileAllCustomers()`).
  - **Customer Statements & Native PDF Export (Step 4):**
    - Built `CustomerStatementPdfGenerator` using native `android.graphics.pdf.PdfDocument`.
    - Added `CustomerStatementDialog` with period filtering (`All Time`, `This Month`, `Last 30 Days`, `This Financial Year`) and direct system sharing via `FileProvider`.

- [x] **Stage 5 — Billing Engine & Native PDF Invoices:**
  - **Invoice Creation & Authoring (Step 1):**
    - Multi-item bill authoring with customer selection, item selection from active inventory, live available stock indicators, sequential invoice numbering (`INV-YYYYMM-XXXX`), discount, tax, and immediate payment.
    - Strict 64-bit integer paise and milli-unit quantities with zero Float/Double.
  - **Invoice Finalization with Atomic Invariants (Step 2):**
    - `finalizeInvoice`: atomic execution in Room transaction verifying stock availability, inserting bill and bill items, deducting stock with `STOCK_OUT` movement, posting `DEBIT` to ledger, and posting immediate payment `CREDIT` if applicable.
  - **Invoice Payment & Settlement (Step 3):**
    - `recordInvoicePayment`: supports multiple partial payments over time against an invoice, updating invoice status (`ISSUED` $\rightarrow$ `PARTIAL` $\rightarrow$ `PAID`) and posting ledger credit.
  - **Invoice Management & Restocking Cancellation (Step 4):**
    - Built `InvoiceDetailsScreen` and `InvoiceListScreen` with status filtering (`All`, `Unpaid`, `Partially Paid`, `Paid`, `Cancelled`), search, and financial metrics.
    - `cancelInvoice`: validates cancellation, restocks inventory with `STOCK_IN` movements, reverses customer ledger debit, marks bill `CANCELLED`, and logs audit entry.
  - **Native PDF Invoice Generation (Step 5):**
    - `InvoicePdfGenerator`: generates standard A4 tax invoice PDFs with business profile, GSTIN, invoice metadata, customer billing details, line items table, subtotal, discount, tax, totals, payment details, and terms.
    - Shareable via Android `FileProvider` and system intent chooser.

- [x] **Stage 6 — AI-Powered PDF Ledger Statement Import:**
  - **Dual-Engine PDF Text Extraction (Step 1):**
    - `PdfTextExtractor`: loads PDF via `com.tom_roush:pdfbox-android` for digital text extraction.
    - Automatic on-device OCR fallback: if digital text is sparse or empty, uses Android `PdfRenderer` and Google ML Kit Text Recognition (`com.google.mlkit:text-recognition`) for 100% on-device OCR.
    - Computes SHA-256 hash for document deduplication and audit tracking.
  - **AI Interpretation & Secure Key Vault (Step 2):**
    - `GeminiStatementExtractor`: calls Google Gemini 1.5 Flash API via OkHttp with structured JSON generation prompt extracting customer name, opening/closing balance, and transaction items.
    - Secure API key storage via `app_settings` (Room) with key visibility toggle in UI.
    - Built-in deterministic heuristic fallback parser: operates 100% offline without API key or internet, parsing standard bank/ledger lines with date and currency detection.
  - **Staging & Review Workspace (Step 3):**
    - `AIImportViewModel` and `AIImportWorkspaceScreen`:
      - PDF document picker using Storage Access Framework (SAF `ActivityResultContracts.OpenDocument`).
      - Reconciliation overview checking opening balance + debits - credits vs closing balance with color-coded "Balanced" / "Discrepancy" badge.
      - Auto-matched customer detection with manual customer selector dropdown.
      - Staged items list with confidence score indicators, duplicate suspect warnings, reject/restore toggle, and inline editing dialog.
  - **Validation & Atomic Ledger Posting (Step 4 & 5):**
    - `commitApprovedTransactions`: in an atomic transaction, posts all accepted staged entries to `ledger_transactions` (`reference_type = "AI_IMPORT"`), recalculates customer balance, marks items `COMMITTED`, and records audit trail.
    - Import history tab: review past jobs, extraction mode, status, and records count.

- [x] **Navigation & Architectural Integration:**
  - Preserved the 5-tab bottom navigation shell (`Home`, `Inventory`, `Customers`, `Ledger`, `More`).
  - Added "Invoices & Billing" and "AI Statement Import" shortcuts in `MoreScreen` and wired "New Invoice" in `HomeScreen`.
  - Built debug APK: `app-debug.apk` (73,103,535 bytes, ~69.7 MB) generated at `app/build/outputs/apk/debug/app-debug.apk`.
  - Verified with 100% passing unit tests (`BUILD SUCCESSFUL in 47s`).
  - Strict compliance: physical device installation refrained as requested by user.

---

## 4. Previous Stage Details: Stage 3 (Customer Accounts Management — Fully Completed & Verified)

### Completed Deliverables (Stage 3 — Step 1 & Step 2)
- [x] **Step 1 — Customer Profile Foundation & Dark Mode:**
  - Full Room SQLite schema integration using existing `customers` table with `is_active` flag.
  - Creation and editing of customer records with name, phone, address, notes, and active status toggle.
  - Name is mandatory, trimmed, and validated against empty/blank strings.
  - Case-insensitive duplicate name detection with prompt confirmation.
  - Rapid double-click / duplicate submission protection (2000ms debounce guard).
  - Search customer list in real time by name, phone number, and address.
  - Filter chips for All, Active, and Inactive customer views.
  - Centralized Material 3 dark/light themes (`#242321` background, `#E5A93C` accent) persisted via DataStore.
- [x] **Step 2 — Customer Details Screen & Quick Actions:**
  - Dedicated `CustomerDetailsScreen` displaying initials avatar, customer name, status badge, active toggle switch, phone number, address, notes, and account record timestamps (Added date and Last updated date).
  - One-tap Quick Actions using standard Android intents with zero unnecessary permissions:
    - Phone dialer (`Intent.ACTION_DIAL`)
    - SMS messaging (`Intent.ACTION_SENDTO smsto:`)
    - WhatsApp conversation (`Intent.ACTION_VIEW` via `api.whatsapp.com` with fallback)
    - Full profile edit dialog with pre-populated fields
  - Copy phone number and copy customer address to clipboard via `LocalClipboardManager` with toast confirmation.
  - Contact action buttons gracefully disabled/dimmed when phone number or address is unavailable.
  - Improved Customer Notes: Dedicated notes card with "Edit Notes" action button, dedicated `EditNotesDialog`, and atomic notes updates via `CustomerRepository.updateCustomerNotes()`.
  - Preserves existing notes 100% when editing customer profile info or status.
  - Customer directory list improvements: Entire card/row is clickable to open details, includes compact address preview and phone number, with clean empty states.
  - Sub-screen navigation within the Customers tab with `BackHandler` integration preserving the five-tab bottom navigation bar.
- [x] **Testing & Hardware Verification:**
  - 56 local unit tests passing (100% pass rate).
  - 9 on-device instrumentation tests passing on physical Android 16 hardware (`A001`, `00209657B002424`).
  - Debug APK built and installed live on physical device with zero crashes or ANRs.
  - Strict scope boundary maintained: zero debit/credit transactions, running balances, payment history, or billing implemented in Step 2.

---

## 3. Current Stage Details: Stage 2 (Inventory Management System — Fully Completed & Integrated)

### Completed Deliverables (Step 1, Step 2 & Step 3)
- [x] **Step 1 — Categories & Product Management:**
  - Product catalog Room schema (v1 to v2 migration with `description` column).
  - Exact currency in 64-bit integer `Long` paise (no float/double).
  - Exact stock quantities in 64-bit integer `Long` milli-units (factor 1,000, 3 decimal places).
  - Full Compose product authoring, editing, profit margin calculation, and validation.
- [x] **Step 2 — Stock Management & Authoritative Ledger:**
  - Authoritative `stock_movements` table with 5 movement types (`OPENING_STOCK`, `STOCK_IN`, `STOCK_OUT`, `ADJUSTMENT_ADD`, `ADJUSTMENT_SUB`).
  - Atomic transaction commits (`withTransaction`) for movement insertion and cached `items.current_stock_qty` updates.
  - Negative stock prevention and rapid duplicate submission protection (within 2s).
  - Reverse-chronological movement history with before-and-after balance transitions.
  - Real-time stock ledger reconciliation engine ($\sum \text{quantity\_delta} == \text{items.current\_stock\_qty}$).
- [x] **Step 3 — Category Restriction & Final Integration:**
  - Standardized category catalog locked to exactly 14 approved mold component categories (`Ejector pin`, `Sprew bush`, `Spring green`, `Spring blue`, `Spring Red`, `D2 punch`, `Parting lock`, `Mould Short counter`, `Ball cage`, `Ball chacher`, `Date instart`, `Taper locketar`, `Sleev pin`, `Blade ejector`).
  - Automated non-destructive category sync (`syncApprovedCategories()`): provisions approved categories with `is_active = 1`, safely prunes empty unapproved categories, and sets `is_active = 0` on unapproved categories containing active products.
  - Normal application screens, category counts (`count()` and `getCategoriesCount()`), product category dropdown, and future Home Screen carousel display and select strictly the 14 approved mold categories.
  - Full data preservation: Preserves legacy category rows (`Groceries & Provisions`), product associations (`Basmati_Rice_5kg ni`), and stock history (`20,000 milli-units`) in Room SQLite.
  - Additional category creation strictly forbidden (`saveCategory` rejects `id == 0L`), and `saveItem` restricts new products to the 14 approved categories.
  - FAB and quick-add category buttons removed from UI.
  - 37 unit tests passing with 100% success (0 failures, 0 errors).
  - Built debug APK (18.6 MB), installed and verified live on physical device (Model `A001`, Android 16, Serial `00209657B002424`). Verified live in SQLite: exactly 14 active categories, 1 preserved legacy category (`is_active = 0`), product and stock ledger intact. Zero crash exceptions in Logcat.

---

## 4. Architectural Decisions Log (Android Native)

1. **ADR-A01: Native Android with Jetpack Compose & Material 3**
   - *Decision:* Build natively in Kotlin using Jetpack Compose and Material 3, utilizing single-activity architecture (`MainActivity`) with Navigation Compose.
   - *Rationale:* Delivers highest performance, native touch responsiveness, small memory footprint, and edge-to-edge system bar integration.

2. **ADR-A02: Clean Architecture + MVVM**
   - *Decision:* Organize codebase into strict `presentation`, `domain`, and `data` packages. ViewModels communicate through pure Kotlin Use Cases; Room DAOs emit reactive `Flow` streams.
   - *Rationale:* Ensures business calculations (subledger balances, stock deltas) are isolated, testable on JVM without emulators, and resilient to UI changes.

3. **ADR-A03: Embedded Room SQLite with Explicit Migrations**
   - *Decision:* Use Android Room with WAL mode and foreign key enforcement. Destructive migration fallbacks are strictly prohibited; all schema upgrades must use explicit `Migration(from, to)` classes and schema JSON exports.
   - *Rationale:* Guarantees offline-first data persistence and eliminates the risk of accidental merchant data loss during app updates.

4. **ADR-A04: INR Currency Precision via 64-bit Integer Paise**
   - *Decision:* All monetary values stored as `Long` paise in Room (₹100.50 = 10050 paise), converted to Kotlin `BigDecimal` for calculation and formatting. Never use `Float` or `Double`.
   - *Rationale:* Completely prevents binary floating-point roundoff errors across invoice totals and running ledger balances.

5. **ADR-A05: Direct Android Keystore AES-GCM & Non-Destructive Recovery**
   - *Decision:* Deprecated `security-crypto` is retired. Use direct `AndroidKeyStore` with 256-bit AES master key in GCM mode. Only the encrypted blob is stored in private storage and excluded from cloud Auto-Backup. On decryption failure, the payload is preserved/quarantined (never wiped automatically); user is prompted in Settings to re-enter the key. Core offline functions remain unaffected.
   - *Rationale:* Maximizes hardware-backed credential security while preventing accidental credential loss and protecting offline business resilience.

6. **ADR-A06: Digital PDF Extraction via PDFBox-Android**
   - *Decision:* Use `com.tom-roush:pdfbox-android` (Apache 2.0) to parse selectable text and coordinate positioning. Acknowledge real-world document irregularities; require mandatory human review on all extracted financial records.
   - *Rationale:* Android's native `PdfRenderer` cannot extract text (only images). PDFBox-Android extracts digital text streams page by page without making false guarantees of perfect reading order.

7. **ADR-A07: Scanned PDF OCR via On-Device Google ML Kit**
   - *Decision:* Rasterize image-only PDF pages using native `PdfRenderer` and extract text using Google ML Kit Text Recognition (`16.0.1`). When confidence is missing or $<0.85$, treat defensively as uncertain.
   - *Rationale:* Executes 100% offline with zero latency on the physical phone, never treating missing confidence as reliable.

8. **ADR-A08: Native Android PDF Invoice Generation**
   - *Decision:* Author customer invoice PDFs using the Android platform's native `android.graphics.pdf.PdfDocument`.
   - *Rationale:* Produces standard vector-quality A4 PDF invoices without introducing bulky external third-party PDF generators.

9. **ADR-A09: Customer Receivable Subledger & Non-Silent Reconciliation**
   - *Decision:* Enforce customer receivable accounting: Debit ($+$) increases debt, Credit ($-$) decreases debt. Stock movements and ledger transactions remain authoritative. Any discrepancies detected during audits are formally logged and flagged to the user—never silently overwritten.
   - *Rationale:* Maintains strict auditability and transparent accounting integrity.

10. **ADR-A10: Build Compatibility Matrix (Option A) & Physical Device Verification**
    - *Decision:* Adopt Option A: `compileSdk = 35`, `targetSdk = 35`, `minSdk = 26`, AGP `8.7.3`, Kotlin `2.0.21`, Gradle `8.9`. Verified on physical Android 16 (API 36) hardware (`00209657B002424`).
    - *Rationale:* Aligns with official Google and JetBrains compatibility tables while fully supporting modern Android 16 execution.
