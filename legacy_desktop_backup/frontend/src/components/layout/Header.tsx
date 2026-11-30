import React from "react"
import { ShieldCheck, HardDrive } from "lucide-react"
import type { NavSection } from "./Sidebar"
import type { HealthStatus } from "../../lib/api"

interface HeaderProps {
  currentSection: NavSection
  healthData?: HealthStatus
}

const sectionTitles: Record<NavSection, { title: string; subtitle: string }> = {
  home: {
    title: "Overview",
    subtitle: "Real-time business status, stock alerts, and recent accounts.",
  },
  inventory: {
    title: "Inventory Catalog",
    subtitle: "Manage categories, catalog items, and stock movement records.",
  },
  customers: {
    title: "Customer Directory",
    subtitle: "Customer accounts, debtor statements, and contact profiles.",
  },
  ledger: {
    title: "Customer Ledger",
    subtitle: "Running balances, double-entry credits/debits, and AI import.",
  },
  more: {
    title: "Management & Tools",
    subtitle: "Invoice authoring, application configuration, and verified backup.",
  },
}

export const Header: React.FC<HeaderProps> = ({ currentSection, healthData }) => {
  const info = sectionTitles[currentSection]

  return (
    <header className="h-16 px-8 bg-[#FFFFFF] border-b border-[#E5E7EB] flex items-center justify-between shrink-0">
      <div>
        <h2 className="text-base font-semibold text-[#1F2421] leading-tight">
          {info.title}
        </h2>
        <p className="text-xs text-[#66706B] leading-none mt-1">
          {info.subtitle}
        </p>
      </div>

      <div className="flex items-center gap-3">
        {healthData?.database_connected && (
          <div className="flex items-center gap-1.5 px-2.5 py-1 rounded bg-[#F8F7F4] border border-[#E5E7EB] text-[11px] text-[#66706B]">
            <HardDrive className="w-3.5 h-3.5 text-[#2D5A43]" />
            <span>SQLite WAL</span>
          </div>
        )}

        <div className="flex items-center gap-1.5 px-2.5 py-1 rounded bg-[#F8F7F4] border border-[#E5E7EB] text-[11px] text-[#66706B]">
          <ShieldCheck className="w-3.5 h-3.5 text-[#2D5A43]" />
          <span>Local-Only Session</span>
        </div>
      </div>
    </header>
  )
}
