import React from "react"
import { Package, Plus, Filter, ArrowUpDown } from "lucide-react"

export const InventoryScreen: React.FC = () => {
  return (
    <div className="space-y-6 max-w-5xl">
      {/* Action Bar */}
      <div className="flex items-center justify-between">
        <div className="flex items-center gap-2">
          <button className="flex items-center gap-1.5 px-3 py-1.5 rounded-md bg-[#2D5A43] text-white text-xs font-medium hover:bg-[#244735] transition-colors shadow-sm">
            <Plus className="w-3.5 h-3.5" />
            Add Item
          </button>
          <button className="flex items-center gap-1.5 px-3 py-1.5 rounded-md bg-[#FFFFFF] border border-[#E5E7EB] text-[#1F2421] text-xs font-medium hover:bg-[#F8F7F4] transition-colors">
            <Filter className="w-3.5 h-3.5 text-[#66706B]" />
            Filter Category
          </button>
        </div>

        <div className="text-xs text-[#66706B] flex items-center gap-1">
          <ArrowUpDown className="w-3.5 h-3.5" />
          Showing 0 items across 0 categories
        </div>
      </div>

      {/* Empty State / Stage 2 Placeholder */}
      <div className="p-12 text-center rounded-lg bg-[#FFFFFF] border border-[#E5E7EB] shadow-[0_1px_2px_rgba(0,0,0,0.03)]">
        <div className="w-12 h-12 rounded-full bg-[#2D5A43]/10 text-[#2D5A43] flex items-center justify-center mx-auto mb-3">
          <Package className="w-6 h-6" />
        </div>
        <h3 className="text-sm font-semibold text-[#1F2421]">Inventory Catalog Module</h3>
        <p className="text-xs text-[#66706B] max-w-md mx-auto mt-1 leading-relaxed">
          The database schema and stock movement ledger are configured. Item catalog authoring, configurable categories, and append-only stock audit tracking will be implemented in Stage 2.
        </p>
      </div>
    </div>
  )
}
