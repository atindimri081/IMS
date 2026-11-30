import React from "react"
import { Database, RefreshCw, UserCheck } from "lucide-react"
import type { NavSection } from "./Sidebar"
import type { HealthStatus } from "../../lib/api"
import { useAuth } from "../../features/auth/AuthContext"

interface HeaderProps {
  currentSection: NavSection
  healthData?: HealthStatus
  onRefresh?: () => void
  isRefreshing?: boolean
}

const sectionTitles: Record<NavSection, { title: string; subtitle: string }> = {
  home: {
    title: "Executive Dashboard",
    subtitle: "Real-time receivables overview, live inventory alerts, and recent transactions.",
  },
  inventory: {
    title: "Stock Management & Low Stock Alerts",
    subtitle: "Real-time stock quantities, pricing, category hierarchy, and < 50 pcs restock alerts.",
  },
  purchases: {
    title: "Purchase Management & Supplier Inward",
    subtitle: "Supplier directory, purchase orders, inward rates, and atomic stock replenishment.",
  },
  invoices: {
    title: "GST & Non-GST Billing System",
    subtitle: "Generate GST tax invoices, non-GST bills of supply, and browse month-wise bill records.",
  },
  customers: {
    title: "Customer Directory & Balances",
    subtitle: "Receivable debtor accounts, credit advances, and customer profiles.",
  },
  ledger: {
    title: "Customer Receivable Subledger",
    subtitle: "Double-entry debits, credits, settlement receipts, and contra reversals.",
  },
  reports: {
    title: "Business Reports & Records",
    subtitle: "Monthly sales, purchase records, inventory valuation, and business overview.",
  },
  masters: {
    title: "Masters Hub & Hierarchy Administration",
    subtitle: "Manage product catalogs, category taxonomy (diameters & types), customers, vendors, and business profile.",
  },
  users: {
    title: "User Management & Role Permissions",
    subtitle: "Superadmin administration: create user accounts, set credentials, and control mobile app permissions.",
  },
  more: {
    title: "System Settings & Database",
    subtitle: "PostgreSQL diagnostics, business GST profile, and invoice sequences.",
  },
}

export const Header: React.FC<HeaderProps> = ({
  currentSection,
  healthData,
  onRefresh,
  isRefreshing,
}) => {
  const { user } = useAuth()
  const info = sectionTitles[currentSection] || sectionTitles.home

  return (
    <header className="h-16 px-8 bg-white border-b border-[#E5E2DA] flex items-center justify-between shrink-0 shadow-sm z-10">
      <div>
        <h2 className="text-base font-semibold text-[#1F2421] leading-tight">
          {info.title}
        </h2>
        <p className="text-xs text-[#5A655F] leading-none mt-1">
          {info.subtitle}
        </p>
      </div>

      <div className="flex items-center gap-3">
        {onRefresh && (
          <button
            onClick={onRefresh}
            disabled={isRefreshing}
            className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg border border-[#E5E2DA] hover:bg-[#F8F7F4] text-xs font-medium text-[#1F2421] transition-colors disabled:opacity-50 cursor-pointer"
            title="Refresh Data"
          >
            <RefreshCw className={`w-3.5 h-3.5 text-[#5A655F] ${isRefreshing ? "animate-spin" : ""}`} />
            <span>Sync</span>
          </button>
        )}

        <div className="flex items-center gap-2 px-3 py-1.5 rounded-lg bg-[#EBF3EE] border border-[#2D5A43]/20 text-[11px] font-medium text-[#1E3F2F]">
          <Database className="w-3.5 h-3.5 text-[#2D5A43]" />
          <span>PostgreSQL ({healthData?.database?.database || "ims_db"})</span>
        </div>

        {user && (
          <div className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-[#FAF9F5] border border-[#E5E2DA] text-[11px] text-[#4A4742]">
            <UserCheck className="w-3.5 h-3.5 text-[#2D5A43]" />
            <span className="font-semibold text-[#1F2421]">{user.name}</span>
            <span className="text-[10px] font-bold text-[#8C887E]">({user.role})</span>
          </div>
        )}
      </div>
    </header>
  )
}

