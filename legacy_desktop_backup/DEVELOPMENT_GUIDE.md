# Development Guide: Local Inventory & Customer Ledger Application

This guide contains complete instructions for configuring the development environment, running the application components locally, and building the desktop application on Windows.

---

## 1. System Requirements & Environment Prerequisites

### 1.1 Verified Installed Tools
The following prerequisites have been detected and verified on this machine:
- **Operating System:** Windows 11 Build 26300+ (x64)
- **Node.js:** v22.23.2 (`node -v`)
- **npm:** 10.9.8 (`npm -v`)
- **Python:** 3.12.10 (`python --version`)
- **WebView2 Runtime:** Installed (157.0.4341.60)
- **FastAPI / Uvicorn:** Installed and running live on port 8000
- **SQLite:** 3.49.1 (WAL mode active at `%APPDATA%\IMS\data\ims.db`)

### 1.2 Desktop Scope Boundary
- Development in Stage 1 and throughout Phase 1 remains strictly focused on the **Windows desktop application**.
- **No Android SDK, NDK, or ADB tooling** is introduced in Stage 1 or Phase 1.
- All packaging and verification procedures target the Windows desktop shell.

### 1.3 Prerequisites for Tauri Native Binary Packaging
To compile and package the native Tauri v2 desktop application (`.exe` / `.msi`), the machine requires:

1. **Microsoft C++ Build Tools (MSVC):**
   ```powershell
   winget install Microsoft.VisualStudio.2022.BuildTools --override "--passive --config vs-config.json --add Microsoft.VisualStudio.Workload.VCTools --includeRecommended"
   ```
2. **Rust & Cargo:**
   Download and install `rustup-init.exe` from [rustup.rs](https://rustup.rs) or install Rustlang.Rustup.
   Verify in terminal:
   ```powershell
   rustc --version
   cargo --version
   ```

*(Note: During development of Stages 1 through 6, you can run and verify the React frontend and FastAPI backend directly using browser and localhost with live hot-reloading).*

---

## 2. Project Monorepo Structure

```
c:\Users\Admin\Desktop\IMS\
├── backend/                       # Python FastAPI Backend
│   ├── alembic/                   # Database migrations (Alembic)
│   │   ├── versions/              # Migration versions (e6d7737d4b28_initial_schema.py)
│   │   └── env.py
│   ├── app/                       # Application code
│   │   ├── api/                   # FastAPI route definitions
│   │   │   ├── deps.py            # DB session & session token injection
│   │   │   └── v1/                # API v1 routes (health, categories, ledger, etc.)
│   │   ├── core/                  # App configuration & security (X-IMS-Token)
│   │   ├── db/                    # SQLite engine (WAL mode) & DeclarativeBase
│   │   ├── models/                # SQLAlchemy ORM models (12 entity models)
│   │   ├── schemas/               # Pydantic v2 validation models
│   │   ├── services/              # Domain logic & reconciliation service
│   │   ├── document/              # PyMuPDF parser & ReportLab PDF generator
│   │   └── ai/                    # Pluggable AI providers (Gemini SDK via keyring)
│   ├── tests/                     # Unit and integration test suite (pytest)
│   ├── main.py                    # Server startup script
│   ├── requirements.txt           # Python dependencies
│   └── pyproject.toml             # Pytest configuration
│
├── frontend/                      # React 19 + TypeScript + Vite Frontend
│   ├── src/
│   │   ├── components/            # UI components
│   │   │   └── layout/            # Sidebar (compact, 220px), Header
│   │   ├── features/              # Feature domain views
│   │   │   ├── dashboard/         # HomeScreen (metrics, local diagnostics)
│   │   │   ├── inventory/         # InventoryScreen (catalog & movements)
│   │   │   ├── customers/         # CustomersScreen (profiles & statements)
│   │   │   ├── ledger/            # LedgerScreen (running balance & AI import)
│   │   │   └── settings/          # MoreScreen (Billing, Settings, Backup)
│   │   ├── lib/                   # API client (fetchApi, checkBackendHealth), utils
│   │   ├── App.tsx                # App root with TanStack Query provider
│   │   ├── index.css              # Custom Tailwind CSS palette
│   │   └── main.tsx
│   ├── package.json
│   ├── tsconfig.json
│   └── vite.config.ts             # Vite proxy (/api -> http://127.0.0.1:8000)
│
├── src-tauri/                     # Tauri v2 Windows Desktop Host Configuration
│   ├── src/
│   │   ├── lib.rs                 # Tauri runner & shell plugin
│   │   └── main.rs
│   ├── capabilities/              # Tauri v2 security capabilities
│   ├── Cargo.toml                 # Rust dependencies
│   └── tauri.conf.json            # Desktop window & sidecar configuration
│
├── package.json                   # Root monorepo script runner
├── ARCHITECTURE.md
├── CHANGELOG.md
├── DATABASE_SCHEMA.md
├── DEVELOPMENT_GUIDE.md
└── PROJECT_STATUS.md
```

---

## 3. How to Run the Application in Development

### 3.1 Start the Backend (FastAPI)
```powershell
cd c:\Users\Admin\Desktop\IMS\backend
.\.venv\Scripts\Activate.ps1
python main.py
```
- The backend starts on `http://127.0.0.1:8000`.
- Interactive API documentation: `http://127.0.0.1:8000/docs`.
- Diagnostic healthcheck: `http://127.0.0.1:8000/api/v1/health`.

### 3.2 Start the Frontend (Vite)
```powershell
cd c:\Users\Admin\Desktop\IMS\frontend
npm run dev
```
- The frontend runs at `http://localhost:5173`.
- Calls to `/api/v1/*` are automatically proxied to the FastAPI server at `http://127.0.0.1:8000`.

### 3.3 Run Automated Tests
```powershell
cd c:\Users\Admin\Desktop\IMS\backend
.\.venv\Scripts\pytest.exe -v
```
All 7 unit and integration tests verify:
- Root and healthcheck endpoints
- SQLite database connectivity and PRAGMA settings
- Stock movement and customer ledger reconciliation calculations
- Session authorization token verification (`X-IMS-Token`)

---

## 4. Local Data Storage Paths (Windows)

All user business data is isolated from the application code:
- **Database:** `%APPDATA%\IMS\data\ims.db` (SQLite in WAL mode)
- **Uploaded PDFs:** `%APPDATA%\IMS\uploads\`
- **Generated Invoices:** `%APPDATA%\IMS\invoices\`
- **Backups:** `%APPDATA%\IMS\backups\`
- **Rollback Snapshots:** `%APPDATA%\IMS\safety_backups\`
- **Session Auth Token:** `%LOCALAPPDATA%\IMS\.session`
- **Gemini API Key:** Windows Credential Manager (`service: IMS_Desktop_App`)
