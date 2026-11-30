import React, { useState } from "react"
import { 
  FileText, 
  Settings as SettingsIcon, 
  Database, 
  Key, 
  ShieldCheck,
  CheckCircle2,
  HardDrive
} from "lucide-react"
import { cn } from "../../lib/utils"

type SubTab = "billing" | "settings" | "backup"

export const MoreScreen: React.FC = () => {
  const [activeTab, setActiveTab] = useState<SubTab>("billing")

  return (
    <div className="space-y-6 max-w-5xl">
      {/* Sub-navigation tabs */}
      <div className="flex border-b border-[#E5E7EB] gap-6 text-xs">
        <button
          onClick={() => setActiveTab("billing")}
          className={cn(
            "pb-2.5 font-medium flex items-center gap-1.5 transition-colors border-b-2 -mb-px",
            activeTab === "billing"
              ? "text-[#2D5A43] border-[#2D5A43]"
              : "text-[#66706B] border-transparent hover:text-[#1F2421]"
          )}
        >
          <FileText className="w-3.5 h-3.5" />
          Billing & Invoices
        </button>

        <button
          onClick={() => setActiveTab("settings")}
          className={cn(
            "pb-2.5 font-medium flex items-center gap-1.5 transition-colors border-b-2 -mb-px",
            activeTab === "settings"
              ? "text-[#2D5A43] border-[#2D5A43]"
              : "text-[#66706B] border-transparent hover:text-[#1F2421]"
          )}
        >
          <SettingsIcon className="w-3.5 h-3.5" />
          Settings & Credentials
        </button>

        <button
          onClick={() => setActiveTab("backup")}
          className={cn(
            "pb-2.5 font-medium flex items-center gap-1.5 transition-colors border-b-2 -mb-px",
            activeTab === "backup"
              ? "text-[#2D5A43] border-[#2D5A43]"
              : "text-[#66706B] border-transparent hover:text-[#1F2421]"
          )}
        >
          <Database className="w-3.5 h-3.5" />
          Backup & Restore
        </button>
      </div>

      {/* Tab Content */}
      {activeTab === "billing" && (
        <div className="space-y-4">
          <div className="p-8 text-center rounded-lg bg-[#FFFFFF] border border-[#E5E7EB] shadow-[0_1px_2px_rgba(0,0,0,0.03)]">
            <div className="w-10 h-10 rounded-full bg-[#2D5A43]/10 text-[#2D5A43] flex items-center justify-center mx-auto mb-3">
              <FileText className="w-5 h-5" />
            </div>
            <h3 className="text-sm font-semibold text-[#1F2421]">Invoicing Engine</h3>
            <p className="text-xs text-[#66706B] max-w-md mx-auto mt-1 leading-relaxed">
              Multi-item billing, state transitions (Unpaid, Partially Paid, Paid, Void), multiple partial payments, and ReportLab PDF invoice generation will be implemented in Stage 4.
            </p>
          </div>
        </div>
      )}

      {activeTab === "settings" && (
        <div className="space-y-4">
          <div className="p-5 rounded-lg bg-[#FFFFFF] border border-[#E5E7EB] shadow-[0_1px_2px_rgba(0,0,0,0.03)] space-y-4">
            <div className="flex items-center gap-2 pb-3 border-b border-[#E5E7EB]">
              <Key className="w-4 h-4 text-[#2D5A43]" />
              <h3 className="text-sm font-semibold text-[#1F2421]">
                Gemini AI Credentials Vault
              </h3>
            </div>

            <div className="p-3.5 rounded bg-[#F8F7F4] border border-[#E5E7EB] flex items-start gap-2.5 text-xs text-[#66706B]">
              <ShieldCheck className="w-4 h-4 text-[#2D5A43] shrink-0 mt-0.5" />
              <div>
                <span className="font-semibold text-[#1F2421] block">
                  Windows Credential Manager Protected
                </span>
                <p className="mt-0.5 leading-relaxed">
                  The Google Gemini API key is stored securely in the native Windows Credential Manager (<code className="text-[#1F2421]">keyring</code>). It is never saved to the SQLite database or exposed to frontend code.
                </p>
              </div>
            </div>

            <div className="space-y-2">
              <label className="text-xs font-medium text-[#1F2421] block">
                Gemini Developer API Key
              </label>
              <div className="flex gap-2">
                <input
                  type="password"
                  placeholder="AIzaSy... (Configured in Stage 6)"
                  disabled
                  className="w-full max-w-md px-3 py-1.5 bg-[#F8F7F4] border border-[#E5E7EB] rounded-md text-xs placeholder:text-[#66706B] disabled:opacity-60"
                />
                <button
                  disabled
                  className="px-3 py-1.5 rounded-md bg-[#2D5A43] text-white text-xs font-medium opacity-50 cursor-not-allowed"
                >
                  Save Key
                </button>
              </div>
            </div>
          </div>
        </div>
      )}

      {activeTab === "backup" && (
        <div className="space-y-4">
          <div className="p-5 rounded-lg bg-[#FFFFFF] border border-[#E5E7EB] shadow-[0_1px_2px_rgba(0,0,0,0.03)] space-y-4">
            <div className="flex items-center gap-2 pb-3 border-b border-[#E5E7EB]">
              <HardDrive className="w-4 h-4 text-[#2D5A43]" />
              <h3 className="text-sm font-semibold text-[#1F2421]">
                Local Backup & Restore Safety
              </h3>
            </div>

            <div className="grid grid-cols-1 md:grid-cols-2 gap-4 text-xs">
              <div className="p-4 rounded bg-[#F8F7F4] border border-[#E5E7EB] space-y-2">
                <span className="font-semibold text-[#1F2421] block flex items-center gap-1.5">
                  <CheckCircle2 className="w-3.5 h-3.5 text-[#2D5A43]" />
                  Point-in-Time SQLite Vacuum
                </span>
                <p className="text-[#66706B] leading-relaxed">
                  Backups utilize the SQLite Online Backup API (<code className="text-[#1F2421]">VACUUM INTO</code>), archiving the database and associated PDF documents without locking out active reads.
                </p>
              </div>

              <div className="p-4 rounded bg-[#F8F7F4] border border-[#E5E7EB] space-y-2">
                <span className="font-semibold text-[#1F2421] block flex items-center gap-1.5">
                  <ShieldCheck className="w-3.5 h-3.5 text-[#2D5A43]" />
                  Pre-Restore Rollback Snapshot
                </span>
                <p className="text-[#66706B] leading-relaxed">
                  The restore engine verifies database integrity (<code className="text-[#1F2421]">PRAGMA integrity_check</code>) and creates a safety snapshot before any file is replaced.
                </p>
              </div>
            </div>
          </div>
        </div>
      )}
    </div>
  )
}
