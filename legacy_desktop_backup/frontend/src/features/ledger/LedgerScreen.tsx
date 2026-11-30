import React from "react"
import { BookOpen, Plus, FileUp, Sparkles, CheckCircle2 } from "lucide-react"

export const LedgerScreen: React.FC = () => {
  return (
    <div className="space-y-6 max-w-5xl">
      {/* Action Bar */}
      <div className="flex items-center justify-between">
        <div className="flex items-center gap-2">
          <button className="flex items-center gap-1.5 px-3 py-1.5 rounded-md bg-[#2D5A43] text-white text-xs font-medium hover:bg-[#244735] transition-colors shadow-sm">
            <Plus className="w-3.5 h-3.5" />
            Record Payment
          </button>
          <button className="flex items-center gap-1.5 px-3 py-1.5 rounded-md bg-[#FFFFFF] border border-[#E5E7EB] text-[#1F2421] text-xs font-medium hover:bg-[#F8F7F4] transition-colors">
            <FileUp className="w-3.5 h-3.5 text-[#66706B]" />
            Import PDF Statement
          </button>
        </div>

        <div className="flex items-center gap-1.5 text-xs text-[#2D5A43] font-medium bg-[#2D5A43]/10 px-2.5 py-1 rounded">
          <Sparkles className="w-3.5 h-3.5" />
          4-Pillar AI Validation Staging
        </div>
      </div>

      {/* Rules Overview */}
      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        <div className="p-4 rounded-lg bg-[#FFFFFF] border border-[#E5E7EB] text-xs space-y-2">
          <span className="font-semibold text-[#1F2421] block">
            Authoritative Ledger Accounting
          </span>
          <p className="text-[#66706B] leading-relaxed">
            Every customer balance update is backed by an append-only <code className="bg-[#F8F7F4] px-1 py-0.5 rounded text-[#1F2421]">ledger_transactions</code> record. Debits increase receivables; Credits decrease receivables.
          </p>
        </div>

        <div className="p-4 rounded-lg bg-[#FFFFFF] border border-[#E5E7EB] text-xs space-y-2">
          <span className="font-semibold text-[#1F2421] block flex items-center gap-1.5">
            <CheckCircle2 className="w-4 h-4 text-[#2D5A43]" />
            Zero Unverified Writes
          </span>
          <p className="text-[#66706B] leading-relaxed">
            AI-extracted statement records are held in a separate staging area for human review before any financial transaction is committed to the ledger.
          </p>
        </div>
      </div>

      {/* Empty State */}
      <div className="p-12 text-center rounded-lg bg-[#FFFFFF] border border-[#E5E7EB] shadow-[0_1px_2px_rgba(0,0,0,0.03)]">
        <div className="w-12 h-12 rounded-full bg-[#2D5A43]/10 text-[#2D5A43] flex items-center justify-center mx-auto mb-3">
          <BookOpen className="w-6 h-6" />
        </div>
        <h3 className="text-sm font-semibold text-[#1F2421]">Customer Ledger Engine</h3>
        <p className="text-xs text-[#66706B] max-w-md mx-auto mt-1 leading-relaxed">
          Master ledger views, manual entry modals, and the AI-assisted statement verification workflow will be implemented in Stages 3 and 5.
        </p>
      </div>
    </div>
  )
}
