# System Architecture: Local Inventory & Customer Ledger Application

## 1. Architectural Principles

1. **Local-First & Offline Resilience:** All primary business functions (inventory tracking, customer accounts, ledger calculations, and bill generation) execute 100% locally without requiring internet access. Outbound network access is restricted exclusively to optional cloud AI document parsing via the Google Gemini API.
2. **Clear Separation of Concerns:**
   - **Presentation Layer (Frontend):** Pure presentation, user input handling, and optimistic UI updates. Never calculates financial totals, balances, or stock deltas.
   - **API & Orchestration Layer (FastAPI):** Request routing, validation, error handling, session token authorization, and credential coordination.
   - **Business Logic Layer (Services):** Pure Python domain logic enforcing decimal precision, double-entry customer ledger conventions, bill payment state transitions, and inventory consistency.
   - **Data Access Layer (SQLAlchemy 2.0):** Transaction management, query optimization, and SQLite integrity constraints.
   - **Document & AI Subsystems:** Encapsulated modules for PDF generation (ReportLab), extraction (PyMuPDF), and pluggable AI providers.
3. **Decimal Safety:** Float math is strictly prohibited in the domain layer. All financial calculations use Python's standard `decimal.Decimal` with explicit rounding (`ROUND_HALF_UP`), and all persistent monetary values are stored as 64-bit integer minor units (cents/paise).
4. **Authoritative Sources of Truth:**
   - `stock_movements` is the sole authoritative record for inventory.
   - `ledger_transactions` is the sole authoritative record for customer balances.
   - `bill_payments` is the sole authoritative record for invoice settlements.
   - Cached totals are validated and reconciled by a domain `ReconciliationService`.
5. **Human-in-the-Loop AI with 4-Pillar Validation:** AI models never write directly to core ledger tables; they populate a staging buffer subject to duplicate detection, uncertain-field detection, customer matching, and opening/closing balance reconciliation before user confirmation.
6. **Zero Credential Exposure:** Gemini API keys are **never** stored in SQLite, plain text, or frontend code. They are stored securely in **Windows Credential Manager** and accessed exclusively by the local Python backend.

---

## 2. High-Level System Architecture Diagram

```mermaid
flowchart TB
    subgraph DesktopShell ["Tauri v2 Desktop Shell (Windows)"]
        direction TB
        WV["WebView2 Runtime"]
        FE["React + TypeScript + Vite<br/>(Tailwind CSS + shadcn/ui)"]
        WV --- FE
        TM["Tauri Core (Rust)<br/>Process Lifecycle & Window Manager"]
    end

    subgraph BackendProcess ["Local Backend Subprocess (FastAPI / Python 3.12)"]
        direction TB
        API["FastAPI HTTP Server<br/>(127.0.0.1:Ephemeral / Token Auth)"]
        
        subgraph Services ["Domain Services"]
            BS["Billing Service<br/>(Unpaid / Partial / Paid States)"]
            IS["Inventory Service<br/>(Stock Ledger & Reorder Alerts)"]
            LS["Ledger Service<br/>(Debits, Credits & Running Balances)"]
            RS["Reconciliation Service<br/>(Audit & Resync Cached Totals)"]
            DS["Dashboard Service"]
            AIS["AI Document Service<br/>(Staging & 4-Pillar Validation)"]
            BKS["Backup & Restore Service<br/>(Integrity Check & Pre-Restore Snapshot)"]
        end

        subgraph CoreSubsystems ["Core Subsystems"]
            RL["PDF Generator<br/>(ReportLab)"]
            PM["Document Parser<br/>(PyMuPDF + OCR Adapter)"]
            AIP["Pluggable AI Provider<br/>(Gemini SDK / Ollama)"]
            WCM["Credential Vault<br/>(Windows Credential Manager / keyring)"]
        end

        subgraph DataLayer ["Data Access & Storage"]
            ORM["SQLAlchemy 2.0 ORM<br/>(Alembic Migrations)"]
            SQLITE[("SQLite Database (ims.db)<br/>WAL Mode + Foreign Keys")]
            FILES[("Local Storage<br/>%APPDATA%/IMS<br/>(uploads, invoices, backups)")]
        end
    end

    FE -- "HTTP Requests + Auth Token" --> API
    TM -- "Spawns / Monitors" --> API
    API --> Services
    BS --> ORM
    BS --> RL
    IS --> ORM
    LS --> ORM
    RS --> ORM
    BKS --> SQLITE
    BKS --> FILES
    AIS --> PM
    AIS --> AIP
    AIS --> ORM
    AIP --> WCM
    ORM --> SQLITE
    RL --> FILES
    PM --> FILES
```

---

## 3. Desktop Shell & Process Lifecycle (Windows Desktop Focus)

### 3.1 Scope & Platform Boundaries
- Current development is strictly focused on the **Windows desktop application** (Windows 10/11 x64).
- No Android dependencies, mobile build configurations, or ADB tooling are introduced into Stage 1 or Phase 1.
- Native Tauri packaging into Windows executables (`.exe`) and installers (`.msi`) will be verified on Windows as soon as the build toolchain (MSVC and Rust) is prepared.

### 3.2 Process Management
- **Child Process Sidecar:** When launched, Tauri's Rust lifecycle manager spawns the Python backend (`ims-server.exe`) on localhost (`127.0.0.1`).
- **Dynamic Port & Session Token Handshake:**
  - The Python server selects an ephemeral port or binds to a local port.
  - Upon startup, the Python backend generates a cryptographically secure random session token (`X-IMS-Token`).
  - This token is delivered to the desktop shell via an IPC handshake file in `%LOCALAPPDATA%/IMS/.session` with restricted user-only permissions.
  - The React frontend attaches `X-IMS-Token` to every HTTP request header. Requests lacking this token return `401 Unauthorized`.
- **Healthcheck & Startup Screen:**
  - Tauri displays a warm ivory splash screen while polling `http://127.0.0.1:{port}/api/v1/health`.
  - Once healthy, the main application window renders immediately.
- **Graceful Teardown:**
  - On application window close, Tauri notifies the child process (`POST /api/v1/system/shutdown` or `SIGINT`/`SIGTERM` process tree termination).
  - The backend flushes the SQLite WAL log, closes database connection pools, and terminates cleanly without leaving orphaned background processes.

---

## 4. Credential Security Architecture (Windows Credential Manager)

```mermaid
sequenceDiagram
    autonumber
    actor User
    participant UI as Settings UI (Frontend)
    participant API as FastAPI Backend
    participant WCM as Windows Credential Manager (keyring)
    participant DB as SQLite (app_settings)
    participant GEM as Google Gemini API

    User->>UI: Enters Gemini API Key in Settings
    UI->>API: POST /api/v1/settings/credentials (key: "AIzaSy...")
    Note over API: Backend receives key over localhost loopback
    API->>WCM: SetPassword(service="IMS_Desktop", account="gemini_key", password=key)
    API->>DB: UPDATE app_settings SET value = '{"has_gemini_api_key": true, "model": "gemini-2.5-flash"}'
    Note over API: Key wiped from memory
    API-->>UI: 200 OK {"has_api_key": true, "key_preview": "••••••••abcd"}

    Note over UI: Frontend never stores or displays raw key

    User->>UI: Triggers AI PDF Statement Import
    UI->>API: POST /api/v1/ai-import/{job_id}/extract
    API->>WCM: GetPassword(service="IMS_Desktop", account="gemini_key")
    WCM-->>API: Returns raw key
    API->>GEM: Sends document payload + API Key over HTTPS
    GEM-->>API: Returns structured extraction
    API-->>UI: Returns staged transactions
```

1. **No Raw Keys in SQLite:** The SQLite database contains zero plaintext API keys or secrets.
2. **Operating System Vault:** The Python backend utilizes the standard `keyring` library targeting the native Windows Credential Manager (`Windows Vault / Credential Store`).
3. **Frontend Isolation:** The React frontend only ever receives masked previews (e.g. `••••••••abcd`) and a boolean status (`has_api_key: true`).

---

## 5. Domain Business Logic & Accounting Conventions

### 5.1 Decimal Safety Standard
All currency operations are processed using Python's standard `decimal.Decimal` module:
```python
from decimal import Decimal, ROUND_HALF_UP

CURRENCY_QUANTIZATION = Decimal('0.01')

def to_minor_units(amount: Decimal) -> int:
    """Converts a Decimal value (e.g. 19.99) to integer cents (1999)."""
    return int((amount.quantize(CURRENCY_QUANTIZATION, rounding=ROUND_HALF_UP)) * 100)

def from_minor_units(minor_units: int) -> Decimal:
    """Converts integer cents (1999) to Decimal (19.99)."""
    return (Decimal(minor_units) / Decimal(100)).quantize(CURRENCY_QUANTIZATION)
```
- In SQLite: Stored strictly as 64-bit integer minor units (`amount_cents`).
- In Python Services: All arithmetic operates on `Decimal`.
- In API Responses: Serialized as both minor units and formatted strings (e.g. `1999` and `"19.99"`).

### 5.2 Customer Ledger Accounting Convention
The customer ledger strictly enforces the single-party debtor model:
- **Debit ($+$):** Increases what the customer owes to the business (e.g., invoice issued, debit fee).
- **Credit ($-$):** Decreases what the customer owes to the business (e.g., payment received, return credit).
- **Running Balance Equation:**
  $$\text{Running Balance}_t = \text{Running Balance}_{t-1} + \text{Debit}_t - \text{Credit}_t$$
- **Interpretation of Balances:**
  - $\text{Balance} > 0$: **Receivable** (Customer owes money to merchant).
  - $\text{Balance} = 0$: **Settled** (Account cleared).
  - $\text{Balance} < 0$: **Advance / Customer Credit** (Customer has surplus credit with merchant).

### 5.3 Bill Payment Management & States
Bills transition through 5 strictly defined states:
- `DRAFT`: In authoring; items can be added, modified, or removed. No inventory or ledger effect.
- `UNPAID`: Finalized; inventory deducted, invoice total debited to customer's ledger, paid amount = 0.
- `PARTIALLY_PAID`: One or multiple partial payments recorded, but `paid_amount_cents < total_amount_cents`.
- `PAID`: Cumulative payments equal `total_amount_cents`.
- `VOID`: Cancelled invoice; inventory restored, compensating ledger credit issued.

**Multiple Partial Payments Rules:**
1. A customer can make multiple partial payments against an unpaid or partially paid invoice.
2. When a payment is recorded:
   - `bills.total_amount_cents` is **immutable** and NEVER changes.
   - A `bill_payments` record is created.
   - An associated `ledger_transactions` entry is created (`PAYMENT_CREDIT`), reducing the customer's overall outstanding balance.
   - `bills.paid_amount_cents` is incremented.
   - The bill status transitions to `PARTIALLY_PAID` or `PAID`.

### 5.4 Authoritative Sources of Truth & Reconciliation Engine
- **Inventory:** `stock_movements` is authoritative.
- **Customer Balances:** `ledger_transactions` is authoritative.
- **Bill Settlements:** `bill_payments` is authoritative.
- The `ReconciliationService` performs fast aggregate recalculations:
  $$\text{Verified Stock} = \sum \text{quantity\_delta}$$
  $$\text{Verified Balance} = \text{opening\_balance} + \sum \text{debits} - \sum \text{credits}$$
  $$\text{Verified Bill Paid} = \sum \text{payment\_amounts}$$
  If any cached column differs from the authoritative calculation, the service logs the discrepancy in `audit_logs` and resynchronizes the cached field.

---

## 6. AI Document Processing & 4-Pillar Validation

```mermaid
flowchart TD
    PDF[Uploaded Customer Statement PDF] --> STORE[Save Original PDF in %APPDATA%/IMS/uploads/]
    STORE --> HASH[Calculate SHA-256 Hash]
    HASH --> PYMUPDF[PyMuPDF Text Stream Analysis]
    
    PYMUPDF --> CHECK{Sufficient Text?}
    CHECK -- Yes --> PROMPT[Construct Structured AI Extraction Prompt]
    CHECK -- No (Scanned Image) --> OCR[Local OCR / Gemini Multimodal Vision]
    OCR --> PROMPT

    PROMPT --> AIPROVIDER[BaseAIProvider / Gemini SDK]
    AIPROVIDER --> WCM[(Windows Credential Manager<br/>Retrieve API Key)]
    WCM --> AIPROVIDER
    AIPROVIDER --> GEMINI[Google Gemini API]

    GEMINI --> PARSER[Pydantic Structured Validator]
    PARSER --> VALIDATE[4-Pillar Validation Engine]

    subgraph FourPillars ["4-Pillar Validation Engine"]
        direction TB
        P1["1. Duplicate Detection<br/>(File SHA-256 + Transaction Match)"]
        P2["2. Uncertain-Field Detection<br/>(Confidence < 0.85, Unparsed Dates)"]
        P3["3. Customer Matching<br/>(Exact + Fuzzy Match Score)"]
        P4["4. Balance Reconciliation<br/>(Closing - Opening == Debits - Credits)"]
    end

    VALIDATE --> FourPillars
    FourPillars --> STAGING[Save to ai_staged_transactions Table]
    
    STAGING --> UI[User Verification & Staging Screen]
    UI -- User Edits / Discards / Confirms --> USERCONFIRM{Human Approved?}
    USERCONFIRM -- No --> CANCEL[Discard or Re-extract]
    USERCONFIRM -- Yes --> COMMIT[Atomic Commit to Customer Ledger]
```

### The 4-Pillar Validation Rules
1. **Duplicate Detection:**
   - Detects if an identical file was already imported via SHA-256 hash.
   - For every extracted line, checks existing `ledger_transactions` for identical `(customer_id, date, amount, description)` and flags suspects with an amber warning badge.
2. **Uncertain-Field Detection:**
   - Low confidence extraction scores (< 0.85), unparseable dates, or ambiguous signs populate `uncertain_fields_json`.
   - The UI highlights uncertain fields in red/amber and requires the user to verify or edit the field before the row can be accepted.
3. **Customer Matching Validation:**
   - Matches extracted account names against customer master records using exact and fuzzy matching.
   - Unmatched rows require the user to choose an existing customer or click "Create New Customer". Unassigned rows cannot be committed.
4. **Opening & Closing Balance Reconciliation:**
   - If the statement provides opening and closing balances, the engine checks:
     $$\text{Statement Closing} - \text{Statement Opening} \stackrel{?}{=} \sum \text{Extracted Debits} - \sum \text{Extracted Credits}$$
   - Any mismatch is flagged with an explicit visual balance discrepancy warning to guide human verification.

### Zero Unverified Writes
No AI-generated transaction ever enters `ledger_transactions` without explicit human approval.

---

## 7. Backup & Restore Safety Architecture

```mermaid
flowchart TD
    subgraph BackupPipeline ["Backup Creation"]
        direction TB
        B1["1. SQLite Online Backup API / VACUUM INTO<br/>(Point-in-time consistent ims.db snapshot)"]
        B2["2. Collect Storage Assets<br/>(uploads/ and invoices/)"]
        B3["3. Generate manifest.json<br/>(App version, timestamp, checksums)"]
        B4["4. Package into Compressed Archive (.imsbackup)"]
        B1 --> B4
        B2 --> B4
        B3 --> B4
    end

    subgraph RestorePipeline ["Safe Restore Execution"]
        direction TB
        R1["1. Unpack Archive into Sandbox Directory"]
        R2["2. Run PRAGMA integrity_check;<br/>and PRAGMA foreign_key_check;"]
        R3{Integrity OK?}
        R4["3. Create Safety Backup of Active DB<br/>(ims_pre_restore_timestamp.db)"]
        R5["4. Replace Active Database File & Storage Assets"]
        R6["ABORT: Restore rejected with error"]

        R1 --> R2
        R2 --> R3
        R3 -- Yes --> R4
        R4 --> R5
        R3 -- No --> R6
    end
```

1. **Complete Data Bundle:** Backups are self-contained archives including the database snapshot, original uploaded statement PDFs, generated invoice PDFs, and a cryptographic manifest.
2. **Pre-flight Integrity Verification:** The restore engine executes `PRAGMA integrity_check;` and `PRAGMA foreign_key_check;` inside an isolated temporary sandbox before touching live data.
3. **Automatic Pre-Restore Safety Snapshot:** An automated backup of the current database (`ims_pre_restore_{timestamp}.db`) is guaranteed before applying any restore.

---

## 8. Frontend Design System & Screen Hierarchy

### Visual Palette
- **Background / Canvas:** `#F8F7F4` (Warm ivory / neutral off-white)
- **Surfaces / Cards:** `#FFFFFF` (Crisp pure white)
- **Primary Accent:** `#2D5A43` (Muted forest green)
- **Primary Accent Hover:** `#244735`
- **Text Primary:** `#1F2421` (Charcoal)
- **Text Secondary / Muted:** `#66706B` (Muted slate grey)
- **Borders & Dividers:** `#E5E7EB` (Subtle 1px border)
- **Status Badges:**
  - `PAID`: Forest green background (`#E6F4EA`, text `#137333`)
  - `PARTIALLY_PAID`: Soft amber (`#FEF7E0`, text `#B06000`)
  - `UNPAID`: Soft red/coral (`#FCE8E6`, text `#C5221F`)
  - `DRAFT`: Slate grey (`#F1F3F4`, text `#5F6368`)

### Navigation (Compact Left Sidebar, 220px)
1. **Home (`/`)**: Key metrics (Receivables, Stock Alerts), Quick actions, Recent activity.
2. **Inventory (`/inventory`)**: Category filter, inventory table, Add/Edit Item modal, Movement history audit.
3. **Customers (`/customers`)**: Directory table, Balance badges (+ Receivable / - Advance), Statement drawer.
4. **Ledger (`/ledger`)**: Master running ledger, Customer statement filter, Record Payment modal, AI Import tool.
   - *Staging Subview:* Side-by-side PDF preview and 4-pillar validation grid.
5. **More (`/more`)**: Billing / Invoices, Application Settings (Credentials, Profile), Backup & Restore.

---

## 9. Local Desktop Packaging Strategy

- **PyInstaller:** Bundles the Python FastAPI backend into a single executable `ims-server.exe`.
- **Tauri v2:** Embeds the Vite React static build and launches `ims-server.exe` as a managed sidecar.
- **Output:** Installable Windows package (`.msi` / `.exe`).
- **Data Directory:** All persistent business data is isolated in `%APPDATA%\IMS\` so application reinstalls or updates never touch business data.
