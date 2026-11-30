# Android Native System Architecture: Local Inventory & Customer Ledger

## 1. Architectural Overview & Platform Principles

The application is an **offline-first, native Android mobile application** written in **Kotlin** designed exclusively for personal business management on physical Android devices.

### 1.1 Core Architectural Principles
1. **Local-First & 100% Offline Resilience:**
   - All primary business operations (inventory catalog, stock movements, customer accounts, debtor subledger, billing, and native PDF invoice authoring) execute strictly on-device without internet access.
   - Cloud AI statement processing is strictly optional and isolated; network unavailability never impairs everyday business functions.
2. **Clean Architecture & MVVM:**
   - **Presentation Layer (Jetpack Compose + Material 3):** Declarative, reactive UI observing unidirectional data flow (`StateFlow`). ViewModels manage UI state and handle user intents without referencing Android framework context or raw database queries.
   - **Domain Layer (Pure Kotlin):** Isolated business logic containing Use Cases (e.g., `FinalizeBillUseCase`, `RecordBillPaymentUseCase`, `ReconcileBalancesUseCase`), domain models, and exact financial calculation engines.
   - **Data Layer (Room SQLite, DataStore, Android Keystore):** Single source of truth for persistent data. Exposes reactive streams (`Flow`) from Room DAOs.
3. **INR Currency Precision & Paise Arithmetic:**
   - Default currency is **INR (₹)**.
   - All monetary figures are stored as 64-bit integers (`Long`) representing the **minor unit: paise** (e.g., ₹100.50 = 10,050 paise; ₹1.00 = 100 paise).
   - Domain math uses `Long` integer arithmetic and Kotlin `BigDecimal` with explicit rounding (`RoundingMode.HALF_UP`). Binary floating-point types (`Float`, `Double`) are prohibited.
4. **Authoritative Subledger & Non-Silent Reconciliation:**
   - `stock_movements`, `ledger_transactions`, and `bill_payments` are the append-only authoritative records.
   - Cached totals (`items.current_stock_qty`, `customers.current_balance_paise`, `bills.paid_amount_paise`) are strictly read conveniences.
   - Discrepancies detected during audits are formally logged to `audit_logs` and reported on-screen to the merchant; accounting drift is **never silently concealed** or overwritten.
5. **Physical Device Deployment (SDK Targets):**
   - **Compile SDK:** `35` (Android 15)
   - **Target SDK:** `35` (Android 15)
   - **Minimum SDK:** `26` (Android 8.0)
   - **Physical Device:** Tested on connected Model A001 running Android 16 (API 36), Device ID `00209657B002424`. Standard backward compatibility ensures apps targeting SDK 35 run smoothly on Android 16.

---

## 2. High-Level System Architecture Diagram

```mermaid
flowchart TB
    subgraph UI_Layer ["Presentation Layer (Jetpack Compose + Material 3)"]
        direction TB
        ACT["MainActivity (Single Activity / Edge-to-Edge)"]
        NAV["Navigation Component (Scaffold + Bottom Navigation Bar)"]
        
        subgraph Screens ["Screens (5 Primary Sections)"]
            S1["HomeScreen (Dashboard, Alerts & FAB: New Invoice)"]
            S2["InventoryScreen (Categories, Catalog & Stock Adjustments)"]
            S3["CustomersScreen (Profiles & Debtor Account Statements)"]
            S4["LedgerScreen (Receivable Subledger & AI Staging)"]
            S5["MoreScreen (Invoices List, Settings, Keystore Vault, Backup)"]
        end

        subgraph ViewModels ["Hilt ViewModels (StateFlow / UI State)"]
            VM1["DashboardViewModel"]
            VM2["InventoryViewModel"]
            VM3["CustomerViewModel"]
            VM4["LedgerViewModel"]
            VM5["BillingViewModel"]
            VM6["AIImportViewModel"]
        end

        ACT --- NAV
        NAV --- Screens
        Screens --- ViewModels
    end

    subgraph Domain_Layer ["Domain Layer (Pure Kotlin Clean Architecture)"]
        direction TB
        UC1["Billing & Payment UseCases (Atomic Transitions)"]
        UC2["Stock Movement Ledger UseCases"]
        UC3["Customer Receivable Ledger UseCases"]
        UC4["Reconciliation & Audit UseCases (Discrepancy Reporting)"]
        UC5["4-Pillar AI Import Validation Engine"]
    end

    subgraph Data_Layer ["Data Access & Storage Layer"]
        direction TB
        REPO["Repository Implementations"]
        
        subgraph Local_Persistence ["Local-First Data Sources"]
            ROOM[("Room SQLite Database (ims_database.db)<br/>WAL Mode + Foreign Keys")]
            DATASTORE[("Preferences DataStore<br/>Business Profile & App Prefs")]
            KEYSTORE[("Android Keystore Direct AES-GCM<br/>Hardware-Backed Credential Vault")]
            STORAGE[("Scoped Storage (Context.getExternalFilesDir)<br/>PDF Invoices, Uploads, Backups")]
        end

        subgraph Subsystems ["Engine Subsystems"]
            PDF_GEN["Native Android PdfDocument (Invoice Generator)"]
            PDF_TEXT["PDFBox-Android (Digital PDF Text Stream Extractor)"]
            MLKIT_OCR["Google ML Kit Text Recognition (On-Device Scanned OCR)"]
            AI_PROVIDER["Pluggable AI Provider (Gemini Developer API)"]
            WORKER["Android WorkManager (Async Statement Extraction & Backups)"]
        end

        REPO --> ROOM
        REPO --> DATASTORE
        REPO --> KEYSTORE
        REPO --> STORAGE
        REPO --> Subsystems
    end

    ViewModels --> Domain_Layer
    Domain_Layer --> REPO
```

---

## 3. Gemini API Security, Keystore Encryption & Non-Destructive Recovery

### 3.1 Direct Android Keystore Architecture
- **No Hardcoded Keys:** Hardcoded credentials inside the APK are banned.
- **Direct Keystore Implementation:**
  - Uses `java.security.KeyStore` (`"AndroidKeyStore"`) directly (deprecated `security-crypto` excluded).
  - Generates a 256-bit AES master key via `KeyGenerator`:
    ```kotlin
    val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
    val keyGenSpec = KeyGenParameterSpec.Builder(
        "ims_gemini_credential_alias",
        KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
    )
        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
        .setKeySize(256)
        .setUserAuthenticationRequired(false)
        .build()
    keyGenerator.init(keyGenSpec)
    keyGenerator.generateKey()
    ```
  - **Cipher Scheme:** `Cipher.getInstance("AES/GCM/NoPadding")`.
  - **Storage:** Encrypted payload (12-byte GCM IV prepended to ciphertext with 128-bit authentication tag) stored in `context.filesDir / "vault" / "gemini.enc"`.
- **Auto-Backup Exclusion:**
  Excluded from Android Auto-Backup and Cloud Restore in `backup_rules.xml` and `data_extraction_rules.xml`:
  ```xml
  <exclude domain="file" path="vault/gemini.enc" />
  ```

### 3.2 Non-Destructive Credential Recovery Policy
- **No Automatic Deletion on Decryption Failure:** The application must **never** automatically delete or wipe the encrypted payload when an authentication or decryption error occurs.
- **Distinct Exception Categorization:**
  1. **Key Invalidation:** Keystore key invalidated or missing (`KeyPermanentlyInvalidatedException`, `UnrecoverableKeyException`).
  2. **Corrupted Ciphertext / Auth Tag Failure:** Payload altered or unreadable (`AEADBadTagException`, `BadPaddingException`). The file is preserved in quarantine (`vault/gemini.enc.corrupt`) for diagnostics.
  3. **Missing Payload:** Fresh setup without prior key.
- **User-Facing Recovery:** The Settings screen surfaces an explicit banner:
  *"Stored Gemini API Key could not be decrypted. Please re-enter your key to resume AI statement import."*
- **Explicit User Action for Deletion:** The old encrypted payload is replaced or removed **only** when the user explicitly saves a new key or taps "Clear Stored Key".
- **Offline Core Isolation:** Ordinary inventory, customer accounts, debtor subledger, and billing operations remain 100% operational and immune to credential issues.

---

## 4. PDF Processing Architecture: Two Distinct Processing Paths

```mermaid
flowchart TD
    INPUT["Uploaded Statement PDF Document"] --> INSPECT["Document Stream Inspection"]
    
    INSPECT --> DIGITAL_PATH["Path A: Digital PDF (Selectable Text Found)"]
    INSPECT --> SCANNED_PATH["Path B: Scanned PDF (Image-Only / Low Text Density)"]
    
    subgraph Path_A ["Digital PDF Extraction Pipeline"]
        PDFBOX["com.tom-roush:pdfbox-android (PDFTextStripper)"]
        STREAM["Extracted Stream: Page Numbers + Position-Sorted Text"]
        PDFBOX --> STREAM
    end
    
    subgraph Path_B ["Scanned PDF OCR Pipeline"]
        RENDERER["android.graphics.pdf.PdfRenderer (Rasterize to 300 DPI Bitmaps)"]
        MLKIT["Google ML Kit Text Recognition (On-Device)"]
        OCR_OUT["Text Blocks + Coordinate Bounding Boxes + Confidence (when present)"]
        RENDERER --> MLKIT
        MLKIT --> OCR_OUT
    end
    
    DIGITAL_PATH --> Path_A
    SCANNED_PATH --> Path_B
    
    STREAM --> PARSER["Defensive Statement Parser & 4-Pillar Validation"]
    OCR_OUT --> PARSER
    
    PARSER --> STAGING["Room Staging Table (ai_staged_transactions)"]
    STAGING --> UI["Jetpack Compose Verification & Correction Screen"]
    UI -- User Edits / Confirms --> ATOMIC["Atomic Commit to Room Ledger"]
```

### 4.1 Path A: Digital PDF Extraction via PDFBox-Android
- **Library:** `com.tom-roush:pdfbox-android:2.0.27.0` (Apache 2.0).
- **Extraction Limits & Defensive Parsing:**
  - Android native `PdfRenderer` does not extract text (it only renders Bitmaps). PDFBox-Android extracts text streams directly from PDF font dictionaries.
  - *No False Guarantees:* No assumptions of 100% character fidelity or perfect reading order.
  - The parser configures `PDFTextStripper` with `sortByPosition = true` and defensively handles multi-column layouts, irregular tables, wrapped rows, and malformed glyph encodings.
  - Every extracted transaction requires mandatory human verification in the Compose staging grid.

### 4.2 Path B: Scanned PDF On-Device OCR Pipeline
- **Page Rasterization:** `android.graphics.pdf.PdfRenderer` renders pages into 300 DPI `Bitmap` instances.
- **On-Device OCR Engine:** **Google ML Kit Text Recognition** (`com.google.mlkit:text-recognition:16.0.1`).
- **Defensive Confidence Handling:**
  - ML Kit confidence scores are not guaranteed across all blocks and can be null or `Float.NaN`.
  - **Rule:** Missing confidence is **never** interpreted as high confidence.
  - Any transaction with missing confidence, confidence $< 0.85$, or ambiguous date/amount formats is flagged in `uncertain_fields_json` and highlighted for mandatory human confirmation.

---

## 5. Financial Model: Customer Receivable Subledger

### 5.1 Accounting Rules & Sign Conventions
- **Debit ($+$):** Increases what the customer owes to the business (e.g. `INVOICE_DEBIT`, `ADJUSTMENT_DEBIT`).
- **Credit ($-$):** Decreases what the customer owes to the business (e.g. `PAYMENT_CREDIT`, `RETURN_CREDIT`, `ADJUSTMENT_CREDIT`).
- **Running Balance Equation:**
  $$\text{Running Balance}_t = \text{Running Balance}_{t-1} + \text{Debit}_t - \text{Credit}_t$$
- **Account State Interpretation:**
  - $\text{Balance} > 0$: **Receivable** (Customer owes money to merchant).
  - $\text{Balance} = 0$: **Settled** (Account is balanced; zero debt).
  - $\text{Balance} < 0$: **Advance / Customer Credit** (Merchant holds advance funds from customer).

### 5.2 Atomic Operations & Invariant Safeguards (@Transaction)
- **Bill Finalization:** In one Room `@Transaction`: transitions bill from `DRAFT` to `UNPAID`, records immutable `stock_movements` (`SALE`), posts `INVOICE_DEBIT` to `ledger_transactions`, and updates `customers.current_balance_paise`.
- **Payment Recording:** In one Room `@Transaction`: verifies `amount <= balanceDue` (preventing overpayment), inserts `bill_payments`, posts `PAYMENT_CREDIT` to `ledger_transactions`, increments `bills.paid_amount_paise`, transitions bill status (`PARTIALLY_PAID` or `PAID`), and decrements customer debt.
- **Bill Total Immutability:** `bills.total_amount_paise` is permanently immutable once finalized; payments increment `paid_amount_paise` without altering invoice totals.
- **Non-Silent Reconciliation:** When an audit executes, any detected drift between cached values and aggregate sums ($\sum \text{quantity\_delta}$, $\sum \text{debits} - \sum \text{credits}$) is logged in `audit_logs` and reported to the merchant on the Dashboard for explicit review before resynchronization.

---

## 6. Mobile UX Architecture

- **Visual Palette:**
  - `background`: `#F8F7F4` (Warm ivory / neutral off-white).
  - `surface`: `#FFFFFF` (Crisp white with `#E5E7EB` borders).
  - `primary`: `#2D5A43` (Muted forest green).
  - `onBackground` / `onSurface`: `#1F2421` (Charcoal typography).
- **Navigation (Bottom Navigation Bar):**
  1. **Home:** Executive overview, receivables counter, reorder alerts, and a **prominent Floating Action Button (FAB) for "New Invoice"**.
  2. **Inventory:** Category chip filter bar, product catalog, stock adjustment bottom sheets.
  3. **Customers:** Customer list, debtor balance badges (+ Receivable, - Advance), statement viewer.
  4. **Ledger:** Running transaction stream, payment entry sheet, AI statement import tool.
  5. **More:** Invoices list, Settings & Keystore credentials vault, Local SAF Backup & Restore.
- **Mobile Touch Invariants:** 48dp minimum touch targets, edge-to-edge system bars, and `Modifier.imePadding()` keyboard-aware scrolling.

---

## 7. Verified Android Dependency Compatibility Matrix (Option A)

Validated via minimal build execution with **JDK 21** and **Android SDK 35/36**:

- **Compile SDK:** `35`
- **Target SDK:** `35`
- **Min SDK:** `26`
- **Physical Test Device:** Android 16 (API 36)

| Component | Exact Version | Compatibility & Validation Notes |
|---|---|---|
| **Gradle** | `8.9` (or `8.10.2`) | Validated with JDK 21 Temurin. |
| **Android Gradle Plugin (AGP)** | `8.7.3` | Supports `compileSdk 35`, fully supported by Kotlin 2.0.21. |
| **Kotlin** | `2.0.21` | Compatible with AGP 8.7.3; built-in Compose compiler plugin. |
| **Compose Compiler Plugin** | `2.0.21` | `org.jetbrains.kotlin.plugin.compose` version-aligned with Kotlin. |
| **Compose BOM** | `2024.10.01` | Material 3 1.3.1, Foundation 1.7.5, UI 1.7.5. |
| **Room ORM** | `2.6.1` | Native SQLite persistence with explicit migrations (`room-testing` 2.6.1). |
| **Hilt DI** | `2.51.1` | Compatible with Kotlin 2.0.21 and AGP 8.7.3. |
| **DataStore** | `1.1.2` | Preferences DataStore for configuration. |
| **WorkManager** | `2.9.1` | Deferred background tasks and backups. |
| **PDFBox-Android** | `2.0.27.0` | `com.tom-roush:pdfbox-android` (Apache 2.0). |
| **ML Kit Text Recognition** | `16.0.1` | `com.google.mlkit:text-recognition` (Apache 2.0). |
| **Core KTX** | `1.15.0` | Android core extensions. |
| **Navigation Compose** | `2.8.3` | Type-safe Compose navigation. |
| **Activity Compose** | `1.9.3` | Component activity with Compose integration. |
