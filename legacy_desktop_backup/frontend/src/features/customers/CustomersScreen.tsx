import React from "react"
import { Users, UserPlus, Search, Info } from "lucide-react"

export const CustomersScreen: React.FC = () => {
  return (
    <div className="space-y-6 max-w-5xl">
      {/* Action Bar */}
      <div className="flex items-center justify-between">
        <div className="flex items-center gap-2">
          <button className="flex items-center gap-1.5 px-3 py-1.5 rounded-md bg-[#2D5A43] text-white text-xs font-medium hover:bg-[#244735] transition-colors shadow-sm">
            <UserPlus className="w-3.5 h-3.5" />
            New Customer
          </button>
        </div>

        <div className="flex items-center gap-2">
          <div className="relative">
            <Search className="w-3.5 h-3.5 text-[#66706B] absolute left-2.5 top-2.5" />
            <input
              type="text"
              placeholder="Search by name or phone..."
              disabled
              className="pl-8 pr-3 py-1.5 bg-[#FFFFFF] border border-[#E5E7EB] rounded-md text-xs placeholder:text-[#66706B] focus:outline-none focus:border-[#2D5A43] w-56 disabled:opacity-60"
            />
          </div>
        </div>
      </div>

      {/* Accounting Convention Guidance Box */}
      <div className="p-4 rounded-lg bg-[#F8F7F4] border border-[#E5E7EB] flex items-start gap-3">
        <Info className="w-4 h-4 text-[#2D5A43] shrink-0 mt-0.5" />
        <div className="text-xs text-[#66706B] space-y-1">
          <span className="font-semibold text-[#1F2421] block">
            Customer Ledger Debtor Convention
          </span>
          <p>
            • <strong>Positive Balance (&gt; ₹0):</strong> Receivable (customer owes business money).
          </p>
          <p>
            • <strong>Negative Balance (&lt; ₹0):</strong> Advance / Customer Credit (merchant holds surplus customer funds).
          </p>
        </div>
      </div>

      {/* Empty State */}
      <div className="p-12 text-center rounded-lg bg-[#FFFFFF] border border-[#E5E7EB] shadow-[0_1px_2px_rgba(0,0,0,0.03)]">
        <div className="w-12 h-12 rounded-full bg-[#2D5A43]/10 text-[#2D5A43] flex items-center justify-center mx-auto mb-3">
          <Users className="w-6 h-6" />
        </div>
        <h3 className="text-sm font-semibold text-[#1F2421]">Customer Accounts Module</h3>
        <p className="text-xs text-[#66706B] max-w-md mx-auto mt-1 leading-relaxed">
          Customer master records and individual debtor statement views will be implemented in Stage 3.
        </p>
      </div>
    </div>
  )
}
