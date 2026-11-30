# Project Status: Local Inventory & Customer Ledger Application

## 1. Project Overview
A local-first, single-user desktop application designed for business owners to manage inventory, customer ledgers, and billing, with AI-assisted PDF statement extraction.

- **Target OS:** Windows 10/11 (Offline-capable desktop)
- **Frontend:** React 19, TypeScript, Vite, Tailwind CSS, shadcn/ui, Lucide Icons, TanStack Query
- **Desktop Shell:** Tauri v2
- **Backend:** Python 3.12+, FastAPI, SQLAlchemy 2.0, Pydantic v2
- **Database:** SQLite (WAL mode, foreign key enforcement, %APPDATA%/IMS/data/ims.db)
- **Documents & AI:** PyMuPDF, ReportLab, Google Gemini API (pluggable architecture ready for Ollama)
- **Credential Storage:** Windows Credential Manager (`keyring`)

---

## 2. Project Lifecycle & Stages Roadmap

| Stage | Name | Description | Status |
|---|---|---|---|
| **Stage 0** | **Architecture & Foundation Planning** | Environment audit, system architecture, database schema, API design, project structure, and documentation. | **COMPLETED & APPROVED** |
| **Stage 1** | **Project Scaffolding & Desktop Shell** | React 19 + Tailwind setup, FastAPI backend, SQLite WAL initialization, Alembic migrations, healthcheck, local session token handshake, 5-section navigation layout, and automated tests. | **COMPLETED & VERIFIED** |
| **Stage 2** | **Inventory Management System** | Category management (up to 20 configurable), item catalog, stock movement ledger (authoritative source of truth), low-stock alerts, and backend decimal safety. | **READY TO START** |
| **Stage 3** | **Customer Accounts & Ledger Engine** | Customer profiles, opening balance handling, debtor accounting conventions, running balance ledger transactions, void/adjustment mechanisms, and audit logging. | PENDING |
| **Stage 4** | **Billing Engine & PDF Invoicing** | Multi-item billing, state transitions (Unpaid, Partially Paid, Paid, Void), multiple partial payments, ledger & stock integration, and ReportLab PDF invoice generation. | PENDING |
| **Stage 5** | **AI-Powered PDF Ledger Import** | PyMuPDF text parser, scanned PDF OCR fallback, Gemini API structured extractor, 4-pillar validation engine (duplicates, uncertain fields, customer matching, balance check), and human staging verification. | PENDING |
| **Stage 6** | **Dashboard, Settings & Local Backup** | Executive business overview (stock alerts, receivables, recent activity), business profile configuration, Windows Credential Manager integration, safe backup & pre-restore verified restore. | PENDING |
| **Stage 7** | **End-to-End Hardening & Packaging** | End-to-end integration testing, installer build verification (`.msi` / `.exe`), clean machine installation test, and release documentation. | PENDING |

---

## 3. Stage 1 Verification & Deliverables Summary

### Completed Deliverables
- [x] **FastAPI Backend Initialized:** Modular layout with `app/api/v1`, `app/core`, `app/db`, `app/models`, `app/schemas`, `app/services`.
- [x] **SQLite Database & WAL Mode Configured:** Connection pragma enforcing `PRAGMA foreign_keys = ON;`, `PRAGMA journal_mode = WAL;`, and `PRAGMA busy_timeout = 5000;`. Located at `%APPDATA%\IMS\data\ims.db`.
- [x] **Alembic Migration Pipeline Created:** Migration script `e6d7737d4b28_initial_schema.py` generated and applied successfully; created 13 tables and their indexes.
- [x] **Health & Diagnostics Endpoint:** `GET /api/v1/health` returning live connection status, journal mode, foreign key status, storage paths, and session token state.
- [x] **Security Token Handshake:** `X-IMS-Token` verification protecting localhost routes from unauthorized local processes.
- [x] **React 19 + TypeScript + Vite Frontend:** Configured with Tailwind CSS custom palette:
  - Background: `#F8F7F4` (Warm ivory)
  - Surfaces: `#FFFFFF` (White)
  - Primary Accent: `#2D5A43` (Muted forest green)
  - Typography: `#1F2421` (Charcoal)
- [x] **Compact Left Sidebar & 5 Navigation Sections:**
  1. Home (`/` - System overview, metrics, diagnostics)
  2. Inventory (`/inventory` - Catalog & movement ledger placeholder)
  3. Customers (`/customers` - Directory & debtor balance rules)
  4. Ledger (`/ledger` - Running ledger & 4-pillar AI import rules)
  5. More (`/more` - Sub-tabs for Billing, Settings & Windows Credential Manager, Backup & Restore)
- [x] **TanStack Query & API Client:** Query provider polling `/api/v1/health` every 10s with live connection status dot.
- [x] **Tauri v2 Desktop Configuration:** `src-tauri/tauri.conf.json`, `Cargo.toml`, `capabilities/default.json`, `src/main.rs`, `src/lib.rs` configured for desktop window and sidecar integration.
- [x] **Automated Tests:** 7 unit and integration tests passing (`pytest`):
  - Root endpoint response
  - Database connectivity and PRAGMA settings verification
  - Stock movement ledger reconciliation calculation
  - Customer ledger debtor balance calculation
  - Security token authentication enforcement (missing, valid, invalid tokens)

---

## 4. Environment & Dependency Status

| Dependency | Required | Current System Status | Action / Notes |
|---|---|---|---|
| **Operating System** | Windows 10/11 x64 | Windows 11 Build 26300 | Verified & Supported |
| **Node.js** | v18+ | **v22.23.2** | Verified |
| **npm** | v9+ | **10.9.8** | Verified |
| **Python** | 3.11+ | **3.12.10** | Verified |
| **FastAPI / Uvicorn** | Latest | **0.165.0 / 0.54.0** | Running live on `127.0.0.1:8000` |
| **SQLite** | 3.35+ | **3.49.1** | WAL Mode & Foreign Keys Active |
| **WebView2** | Evergreen Runtime | **Installed** (157.0.4341.60) | Ready |
| **Rust & Cargo** | 1.77+ | **Installing / Pending Toolchain** | Required for compiling Tauri desktop binary |
| **MSVC C++ Build Tools** | VS 2022 C++ Tools | **Pending Toolchain** | Required for Windows native compilation |

---

## 5. Architectural Decisions Log (ADR)

*(Preserved from Stage 0 with Stage 1 implementation alignment)*
- **ADR-001:** Local Python FastAPI backend with Tauri v2 shell and localhost loopback security token (`X-IMS-Token`).
- **ADR-002:** Decimal-safe arithmetic using Python `Decimal` and 64-bit integer minor unit storage (`amount_cents`).
- **ADR-003:** Authoritative sources of truth: `stock_movements`, `ledger_transactions`, `bill_payments`.
- **ADR-004:** Customer debtor accounting convention: Debit ($+$) increases debt/receivable, Credit ($-$) decreases debt.
- **ADR-005:** Windows Credential Manager (`keyring`) for Gemini API key security; zero raw secrets in SQLite or frontend.
- **ADR-006:** Invoices support 5 states (`DRAFT`, `UNPAID`, `PARTIALLY_PAID`, `PAID`, `VOID`); multiple partial payments supported; invoice total immutable.
- **ADR-007:** 4-Pillar AI statement validation staging (duplicates, uncertain fields, customer matching, balance reconciliation).
- **ADR-008:** Safe backup with point-in-time SQLite vacuum and pre-restore rollback snapshot.
- **ADR-009:** Windows desktop exclusive focus; no Android/ADB complexity in Stage 1 or Phase 1.
