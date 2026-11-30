# Changelog: Local Inventory & Customer Ledger Application

All notable changes and milestones for this project will be documented in this file.

---

## [Stage 1: Project Scaffolding & Desktop Shell] - 2026-11-21

### Added
- **FastAPI Modular Backend Structure:**
  - Initialized Python 3.12 virtual environment with FastAPI 0.165, SQLAlchemy 2.1, Pydantic 2.14, Alembic 1.20, and keyring 25.7.
  - Implemented application configuration detecting Windows `%APPDATA%\IMS` data directory and ensuring subdirectories exist (`data/`, `uploads/`, `invoices/`, `backups/`, `safety_backups/`, `logs/`).
  - Configured SQLite engine with connection event listeners enforcing `PRAGMA foreign_keys = ON;`, `PRAGMA journal_mode = WAL;`, and `PRAGMA busy_timeout = 5000;`.
  - Defined 12 SQLAlchemy ORM models across categories, items, stock movements, customers, ledger transactions, bills, bill items, bill payments, AI import jobs, staged transactions, settings, and audit logs.
  - Initialized Alembic migration pipeline and generated initial migration `e6d7737d4b28_initial_schema.py`, successfully creating all 13 tables.
  - Created diagnostic health endpoint `GET /api/v1/health` reporting database connectivity, PRAGMA flags, and storage paths.
  - Implemented local loopback session security token handshake (`X-IMS-Token`) to reject unauthorized local requests.
  - Implemented `ReconciliationService` for verifying and resynchronizing cached stock counts, customer balances, and bill payments against authoritative transaction ledgers.
  - Added automated test suite (`pytest`) with 7 tests covering health endpoints, database initialization, security token enforcement, and ledger reconciliation math.
- **React 19 + TypeScript + Vite Frontend:**
  - Scaffolding initialized with Vite 6, React 19, TypeScript, and Tailwind CSS.
  - Implemented minimalist UI design system: Warm ivory background (`#F8F7F4`), pure white content surfaces (`#FFFFFF`), muted forest green primary accent (`#2D5A43`), and charcoal text (`#1F2421`).
  - Built compact left sidebar (`w-56`) with 5 primary sections: Home, Inventory, Customers, Ledger, More.
  - Added live backend engine connectivity indicator dot (Connected/Offline).
  - Configured TanStack Query client with periodic health polling.
  - Created functional placeholder screens for all 5 navigation sections.
  - Verified frontend build (`npm run build`) and live proxied communication (`http://localhost:5173/api/v1/health` -> `127.0.0.1:8000`).
- **Tauri v2 Desktop Shell Preparation:**
  - Configured `src-tauri/tauri.conf.json` with 1240x820 desktop window, sidecar hooks, and security capabilities.
  - Created `src-tauri/Cargo.toml`, `src-tauri/src/main.rs`, `src-tauri/src/lib.rs`, and `src-tauri/capabilities/default.json`.
- **Status:** **STAGE 1 COMPLETE & VERIFIED**. Ready for Stage 2.

---

## [Stage 0: Architecture and Foundation Planning — Approved with Refinements] - 2026-11-21

### Completed
- System architecture, database schema, and project foundation specifications established and approved with 7 core refinements.
