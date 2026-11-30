import React, { useState } from "react"
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query"
import {
  Package,
  Plus,
  Search,
  AlertTriangle,
  X,
} from "lucide-react"
import {
  api,
  formatPaise,
  formatQuantity,
  type Item,
  type ParentCategory,
  type Subcategory,
} from "../../lib/api"

export const InventoryScreen: React.FC = () => {
  const queryClient = useQueryClient()
  const [selectedParentId, setSelectedParentId] = useState<number | undefined>()
  const [selectedCategoryId, setSelectedCategoryId] = useState<number | undefined>()
  const [search, setSearch] = useState("")
  const [lowStockOnly, setLowStockOnly] = useState(false)

  // Modals state
  const [isAddModalOpen, setIsAddModalOpen] = useState(false)
  const [stockAdjustItem, setStockAdjustItem] = useState<Item | null>(null)
  const [adjustQtyInput, setAdjustQtyInput] = useState("")
  const [adjustType, setAdjustType] = useState<"STOCK_IN" | "STOCK_OUT">("STOCK_IN")
  const [adjustNotes, setAdjustNotes] = useState("")

  // New Item Form State
  const [newItem, setNewItem] = useState({
    parent_category_id: "",
    category_id: "",
    sku: "",
    name: "",
    description: "",
    unit: "PCS",
    hsn_code: "8480",
    gst_rate_percent: "18.0",
    cost_price_rupees: "",
    selling_price_rupees: "",
    initial_stock_units: "0",
    min_stock_alert_units: "10",
  })

  // Queries
  const { data: parentCategories = [] } = useQuery<ParentCategory[]>({
    queryKey: ["parent-categories"],
    queryFn: api.getParentCategories,
  })

  const { data: subcategories = [] } = useQuery<Subcategory[]>({
    queryKey: ["categories", selectedParentId],
    queryFn: () => api.getCategories(selectedParentId),
  })

  const { data: items = [], isFetching } = useQuery<Item[]>({
    queryKey: ["items", selectedParentId, selectedCategoryId, search, lowStockOnly],
    queryFn: () =>
      api.getItems({
        parent_id: selectedParentId,
        category_id: selectedCategoryId,
        search,
        low_stock: lowStockOnly,
      }),
  })

  // Mutations
  const createItemMutation = useMutation({
    mutationFn: (payload: any) => api.createItem(payload),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["items"] })
      queryClient.invalidateQueries({ queryKey: ["dashboard-metrics"] })
      setIsAddModalOpen(false)
      setNewItem({
        parent_category_id: "",
        category_id: "",
        sku: "",
        name: "",
        description: "",
        unit: "PCS",
        hsn_code: "8480",
        gst_rate_percent: "18.0",
        cost_price_rupees: "",
        selling_price_rupees: "",
        initial_stock_units: "0",
        min_stock_alert_units: "10",
      })
    },
  })

  const adjustStockMutation = useMutation({
    mutationFn: (params: { id: number; deltaMilli: number; type: string; notes?: string }) =>
      api.adjustStock(params.id, params.deltaMilli, params.type, params.notes),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["items"] })
      queryClient.invalidateQueries({ queryKey: ["dashboard-metrics"] })
      setStockAdjustItem(null)
      setAdjustQtyInput("")
      setAdjustNotes("")
    },
  })

  const handleCreateSubmit = (e: React.FormEvent) => {
    e.preventDefault()
    if (!newItem.parent_category_id || !newItem.category_id || !newItem.name) {
      alert("Please fill in parent category, subcategory and product name.")
      return
    }

    const costPaise = Math.round(parseFloat(newItem.cost_price_rupees || "0") * 100)
    const sellPaise = newItem.selling_price_rupees ? Math.round(parseFloat(newItem.selling_price_rupees) * 100) : null
    const stockMilli = Math.round(parseFloat(newItem.initial_stock_units || "0") * 1000)
    const minAlertMilli = Math.round(parseFloat(newItem.min_stock_alert_units || "0") * 1000)

    createItemMutation.mutate({
      parent_category_id: parseInt(newItem.parent_category_id, 10),
      category_id: parseInt(newItem.category_id, 10),
      sku: newItem.sku || undefined,
      name: newItem.name,
      description: newItem.description,
      unit: newItem.unit,
      hsn_code: newItem.hsn_code,
      gst_rate_percent: parseFloat(newItem.gst_rate_percent),
      cost_price_paise: costPaise,
      selling_price_paise: sellPaise,
      current_stock_qty: stockMilli,
      min_stock_alert: minAlertMilli,
    })
  }

  const handleAdjustSubmit = (e: React.FormEvent) => {
    e.preventDefault()
    if (!stockAdjustItem || !adjustQtyInput) return
    const units = parseFloat(adjustQtyInput)
    if (isNaN(units) || units <= 0) {
      alert("Please enter a valid positive quantity")
      return
    }

    const deltaMilli = Math.round(units * 1000) * (adjustType === "STOCK_OUT" ? -1 : 1)
    adjustStockMutation.mutate({
      id: stockAdjustItem.id,
      deltaMilli,
      type: adjustType,
      notes: adjustNotes || `Manual ${adjustType === "STOCK_IN" ? "Restock" : "Deduction"}`,
    })
  }

  return (
    <div className="space-y-6 max-w-6xl pb-12">
      {/* Action Bar */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        {/* Parent Category Filter Tabs */}
        <div className="flex items-center gap-1.5 overflow-x-auto pb-1 max-w-2xl">
          <button
            onClick={() => {
              setSelectedParentId(undefined)
              setSelectedCategoryId(undefined)
            }}
            className={`px-3.5 py-1.5 rounded-lg text-xs font-semibold whitespace-nowrap transition-colors ${
              selectedParentId === undefined
                ? "bg-[#2D5A43] text-white shadow-xs"
                : "bg-white border border-[#E5E2DA] text-[#5A655F] hover:bg-[#F8F7F4]"
            }`}
          >
            All Products
          </button>
          {parentCategories.map((p) => (
            <button
              key={p.id}
              onClick={() => {
                setSelectedParentId(p.id)
                setSelectedCategoryId(undefined)
              }}
              className={`px-3.5 py-1.5 rounded-lg text-xs font-semibold whitespace-nowrap transition-colors ${
                selectedParentId === p.id
                  ? "bg-[#2D5A43] text-white shadow-xs"
                  : "bg-white border border-[#E5E2DA] text-[#5A655F] hover:bg-[#F8F7F4]"
              }`}
            >
              {p.name}
            </button>
          ))}
        </div>

        {/* Right Action Buttons */}
        <div className="flex items-center gap-2.5 shrink-0">
          <button
            onClick={() => setLowStockOnly(!lowStockOnly)}
            className={`flex items-center gap-1.5 px-3 py-1.5 rounded-lg border text-xs font-medium transition-colors ${
              lowStockOnly
                ? "bg-amber-100 border-amber-300 text-amber-900 font-semibold"
                : "bg-white border-[#E5E2DA] text-[#5A655F] hover:bg-[#F8F7F4]"
            }`}
          >
            <AlertTriangle className="w-3.5 h-3.5 text-amber-600" />
            <span>Low Stock Alerts (&lt; 50 pcs)</span>
          </button>

          <button
            onClick={() => setIsAddModalOpen(true)}
            className="flex items-center gap-1.5 px-3.5 py-1.5 rounded-lg bg-[#2D5A43] text-white text-xs font-semibold hover:bg-[#1E3F2F] transition-colors shadow-xs"
          >
            <Plus className="w-4 h-4" />
            <span>Add Product</span>
          </button>
        </div>
      </div>

      {/* Subcategories Filter Chips (if parent selected) */}
      {subcategories.length > 0 && selectedParentId && (
        <div className="flex items-center gap-2 overflow-x-auto pb-1 text-xs">
          <span className="text-[#5A655F] font-medium text-[11px] shrink-0">Subcategories:</span>
          <button
            onClick={() => setSelectedCategoryId(undefined)}
            className={`px-2.5 py-1 rounded-md text-[11px] font-medium transition-colors ${
              selectedCategoryId === undefined
                ? "bg-[#1F2421] text-white"
                : "bg-[#F0EFEA] text-[#5A655F] hover:bg-[#E5E2DA]"
            }`}
          >
            All
          </button>
          {subcategories.map((s) => (
            <button
              key={s.id}
              onClick={() => setSelectedCategoryId(s.id)}
              className={`px-2.5 py-1 rounded-md text-[11px] font-medium transition-colors ${
                selectedCategoryId === s.id
                  ? "bg-[#1F2421] text-white"
                  : "bg-[#F0EFEA] text-[#5A655F] hover:bg-[#E5E2DA]"
              }`}
            >
              {s.name}
            </button>
          ))}
        </div>
      )}

      {/* Search Input Bar */}
      <div className="relative">
        <Search className="w-4 h-4 text-[#5A655F] absolute left-3.5 top-3" />
        <input
          type="text"
          value={search}
          onChange={(e) => setSearch(e.target.value)}
          placeholder="Search products by SKU, variant size, diameter, or category..."
          className="w-full pl-10 pr-4 py-2.5 rounded-xl bg-white border border-[#E5E2DA] text-xs text-[#1F2421] placeholder:text-[#5A655F] focus:outline-none focus:border-[#2D5A43] focus:ring-1 focus:ring-[#2D5A43]"
        />
        {search && (
          <button
            onClick={() => setSearch("")}
            className="absolute right-3.5 top-3 text-[#5A655F] hover:text-[#1F2421]"
          >
            <X className="w-4 h-4" />
          </button>
        )}
      </div>

      {/* Products Table */}
      <div className="p-5 rounded-xl bg-white border border-[#E5E2DA] shadow-xs">
        <div className="flex items-center justify-between pb-3 border-b border-[#E5E2DA]">
          <h3 className="text-sm font-semibold text-[#1F2421]">
            Catalogue Variants ({items.length})
          </h3>
          <span className="text-xs text-[#5A655F]">
            {isFetching ? "Syncing..." : "Live PostgreSQL inventory counts"}
          </span>
        </div>

        {items.length === 0 ? (
          <div className="text-center py-16">
            <Package className="w-10 h-10 text-[#5A655F]/40 mx-auto mb-2" />
            <h4 className="text-xs font-semibold text-[#1F2421]">No products matched your filters</h4>
            <p className="text-[11px] text-[#5A655F] mt-1">Try clearing the search or category filters.</p>
          </div>
        ) : (
          <div className="overflow-x-auto mt-2">
            <table className="w-full text-left text-xs">
              <thead>
                <tr className="border-b border-[#E5E2DA] text-[#5A655F]">
                  <th className="py-2.5 font-semibold">SKU</th>
                  <th className="py-2.5 font-semibold">Product Name</th>
                  <th className="py-2.5 font-semibold">Category Hierarchy</th>
                  <th className="py-2.5 font-semibold text-right">Available Stock</th>
                  <th className="py-2.5 font-semibold text-right">Selling Price</th>
                  <th className="py-2.5 font-semibold text-right">Cost Price</th>
                  <th className="py-2.5 font-semibold text-center">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[#E5E2DA]/60">
                {items.map((item) => {
                  const stockNum = item.current_stock_qty != null ? Number(item.current_stock_qty) : null
                  const minAlert = Number(item.min_stock_alert)
                  const isLow = stockNum == null || stockNum < 50000 || (minAlert > 0 && stockNum <= minAlert)

                  return (
                    <tr key={item.id} className="hover:bg-[#F8F7F4] transition-colors">
                      <td className="py-3 font-mono font-medium text-[#1F2421]">
                        {item.sku || "—"}
                      </td>
                      <td className="py-3">
                        <span className="font-semibold text-[#1F2421] block">{item.name}</span>
                        {item.hsn_code && (
                          <span className="text-[10px] text-[#5A655F] font-mono">HSN: {item.hsn_code}</span>
                        )}
                      </td>
                      <td className="py-3 text-[#5A655F]">
                        <span className="font-medium text-[#1F2421]">{item.parent_category_name}</span>
                        <span className="mx-1 text-[#E5E2DA]">/</span>
                        <span>{item.subcategory_name}</span>
                      </td>
                      <td className="py-3 text-right">
                        <span
                          className={`inline-flex items-center px-2 py-0.5 rounded text-[11px] font-mono font-semibold ${
                            stockNum == null
                              ? "bg-gray-100 text-gray-700"
                              : isLow
                              ? "bg-amber-100 text-amber-800"
                              : "bg-emerald-100 text-emerald-800"
                          }`}
                        >
                          {formatQuantity(item.current_stock_qty, item.unit)}
                        </span>
                      </td>
                      <td className="py-3 text-right font-mono font-semibold text-[#1F2421]">
                        {formatPaise(item.selling_price_paise)}
                      </td>
                      <td className="py-3 text-right font-mono text-[#5A655F]">
                        {formatPaise(item.cost_price_paise)}
                      </td>
                      <td className="py-3 text-center">
                        <button
                          onClick={() => setStockAdjustItem(item)}
                          className="px-2.5 py-1 rounded-md border border-[#E5E2DA] hover:border-[#2D5A43] hover:text-[#2D5A43] text-[11px] font-medium transition-colors"
                        >
                          Adjust Stock
                        </button>
                      </td>
                    </tr>
                  )
                })}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {/* Modal: Add Product */}
      {isAddModalOpen && (
        <div className="fixed inset-0 bg-black/40 backdrop-blur-xs flex items-center justify-center p-4 z-50">
          <div className="bg-white rounded-2xl border border-[#E5E2DA] shadow-2xl max-w-lg w-full p-6 space-y-4 max-h-[90vh] overflow-y-auto">
            <div className="flex items-center justify-between pb-3 border-b border-[#E5E2DA]">
              <h3 className="text-sm font-bold text-[#1F2421]">Add New Catalogue Product</h3>
              <button onClick={() => setIsAddModalOpen(false)} className="text-[#5A655F] hover:text-[#1F2421]">
                <X className="w-5 h-5" />
              </button>
            </div>

            <form onSubmit={handleCreateSubmit} className="space-y-3.5 text-xs">
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-[#5A655F] font-medium mb-1">Parent Category *</label>
                  <select
                    value={newItem.parent_category_id}
                    onChange={(e) => setNewItem({ ...newItem, parent_category_id: e.target.value, category_id: "" })}
                    className="w-full px-3 py-2 rounded-lg border border-[#E5E2DA] focus:border-[#2D5A43] text-xs"
                    required
                  >
                    <option value="">Select Parent...</option>
                    {parentCategories.map((p) => (
                      <option key={p.id} value={p.id}>{p.name}</option>
                    ))}
                  </select>
                </div>
                <div>
                  <label className="block text-[#5A655F] font-medium mb-1">Subcategory *</label>
                  <select
                    value={newItem.category_id}
                    onChange={(e) => setNewItem({ ...newItem, category_id: e.target.value })}
                    className="w-full px-3 py-2 rounded-lg border border-[#E5E2DA] focus:border-[#2D5A43] text-xs"
                    required
                    disabled={!newItem.parent_category_id}
                  >
                    <option value="">Select Subcategory...</option>
                    {subcategories
                      .filter((s) => s.parent_category_id === parseInt(newItem.parent_category_id, 10))
                      .map((s) => (
                        <option key={s.id} value={s.id}>{s.name}</option>
                      ))}
                  </select>
                </div>
              </div>

              <div>
                <label className="block text-[#5A655F] font-medium mb-1">Product Name & Size *</label>
                <input
                  type="text"
                  placeholder="e.g. Spring Blue 20x50, Sprew Bush 16x75"
                  value={newItem.name}
                  onChange={(e) => setNewItem({ ...newItem, name: e.target.value })}
                  className="w-full px-3 py-2 rounded-lg border border-[#E5E2DA] focus:border-[#2D5A43] text-xs"
                  required
                />
              </div>

              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-[#5A655F] font-medium mb-1">SKU (Optional)</label>
                  <input
                    type="text"
                    placeholder="e.g. SP-BL-20-50"
                    value={newItem.sku}
                    onChange={(e) => setNewItem({ ...newItem, sku: e.target.value })}
                    className="w-full px-3 py-2 rounded-lg border border-[#E5E2DA] focus:border-[#2D5A43] text-xs"
                  />
                </div>
                <div>
                  <label className="block text-[#5A655F] font-medium mb-1">Unit of Measure</label>
                  <input
                    type="text"
                    value={newItem.unit}
                    onChange={(e) => setNewItem({ ...newItem, unit: e.target.value })}
                    className="w-full px-3 py-2 rounded-lg border border-[#E5E2DA] focus:border-[#2D5A43] text-xs"
                    placeholder="PCS, SET, KG"
                  />
                </div>
              </div>

              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-[#5A655F] font-medium mb-1">Selling Price (₹)</label>
                  <input
                    type="number"
                    step="0.01"
                    placeholder="e.g. 150.00"
                    value={newItem.selling_price_rupees}
                    onChange={(e) => setNewItem({ ...newItem, selling_price_rupees: e.target.value })}
                    className="w-full px-3 py-2 rounded-lg border border-[#E5E2DA] focus:border-[#2D5A43] text-xs"
                  />
                </div>
                <div>
                  <label className="block text-[#5A655F] font-medium mb-1">Cost Price (₹)</label>
                  <input
                    type="number"
                    step="0.01"
                    placeholder="e.g. 95.00"
                    value={newItem.cost_price_rupees}
                    onChange={(e) => setNewItem({ ...newItem, cost_price_rupees: e.target.value })}
                    className="w-full px-3 py-2 rounded-lg border border-[#E5E2DA] focus:border-[#2D5A43] text-xs"
                  />
                </div>
              </div>

              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-[#5A655F] font-medium mb-1">Initial Opening Stock (Units)</label>
                  <input
                    type="number"
                    step="0.001"
                    value={newItem.initial_stock_units}
                    onChange={(e) => setNewItem({ ...newItem, initial_stock_units: e.target.value })}
                    className="w-full px-3 py-2 rounded-lg border border-[#E5E2DA] focus:border-[#2D5A43] text-xs"
                  />
                </div>
                <div>
                  <label className="block text-[#5A655F] font-medium mb-1">Min Alert Threshold</label>
                  <input
                    type="number"
                    step="0.001"
                    value={newItem.min_stock_alert_units}
                    onChange={(e) => setNewItem({ ...newItem, min_stock_alert_units: e.target.value })}
                    className="w-full px-3 py-2 rounded-lg border border-[#E5E2DA] focus:border-[#2D5A43] text-xs"
                  />
                </div>
              </div>

              <div className="flex items-center justify-end gap-2.5 pt-4 border-t border-[#E5E2DA]">
                <button
                  type="button"
                  onClick={() => setIsAddModalOpen(false)}
                  className="px-4 py-2 rounded-lg border border-[#E5E2DA] text-xs font-medium hover:bg-[#F8F7F4]"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={createItemMutation.isPending}
                  className="px-4 py-2 rounded-lg bg-[#2D5A43] text-white text-xs font-semibold hover:bg-[#1E3F2F] disabled:opacity-50"
                >
                  {createItemMutation.isPending ? "Saving..." : "Save Product"}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Modal: Adjust Stock */}
      {stockAdjustItem && (
        <div className="fixed inset-0 bg-black/40 backdrop-blur-xs flex items-center justify-center p-4 z-50">
          <div className="bg-white rounded-2xl border border-[#E5E2DA] shadow-2xl max-w-md w-full p-6 space-y-4">
            <div className="flex items-center justify-between pb-3 border-b border-[#E5E2DA]">
              <div>
                <h3 className="text-sm font-bold text-[#1F2421]">Adjust Inventory Stock</h3>
                <p className="text-[11px] text-[#5A655F]">{stockAdjustItem.name}</p>
              </div>
              <button onClick={() => setStockAdjustItem(null)} className="text-[#5A655F] hover:text-[#1F2421]">
                <X className="w-5 h-5" />
              </button>
            </div>

            <form onSubmit={handleAdjustSubmit} className="space-y-3.5 text-xs">
              <div className="p-3 rounded-lg bg-[#F8F7F4] flex items-center justify-between">
                <span className="text-[#5A655F]">Current Available Stock:</span>
                <span className="font-mono font-bold text-sm text-[#1F2421]">
                  {formatQuantity(stockAdjustItem.current_stock_qty, stockAdjustItem.unit)}
                </span>
              </div>

              <div>
                <label className="block text-[#5A655F] font-medium mb-1">Adjustment Type</label>
                <div className="grid grid-cols-2 gap-2">
                  <button
                    type="button"
                    onClick={() => setAdjustType("STOCK_IN")}
                    className={`py-2 rounded-lg font-semibold text-xs border transition-colors ${
                      adjustType === "STOCK_IN"
                        ? "bg-emerald-50 border-emerald-500 text-emerald-800"
                        : "bg-white border-[#E5E2DA] text-[#5A655F]"
                    }`}
                  >
                    + Stock In (Restock)
                  </button>
                  <button
                    type="button"
                    onClick={() => setAdjustType("STOCK_OUT")}
                    className={`py-2 rounded-lg font-semibold text-xs border transition-colors ${
                      adjustType === "STOCK_OUT"
                        ? "bg-red-50 border-red-500 text-red-800"
                        : "bg-white border-[#E5E2DA] text-[#5A655F]"
                    }`}
                  >
                    - Stock Out (Defect / Loss)
                  </button>
                </div>
              </div>

              <div>
                <label className="block text-[#5A655F] font-medium mb-1">
                  Quantity ({stockAdjustItem.unit}) *
                </label>
                <input
                  type="number"
                  step="0.001"
                  placeholder="e.g. 10"
                  value={adjustQtyInput}
                  onChange={(e) => setAdjustQtyInput(e.target.value)}
                  className="w-full px-3 py-2 rounded-lg border border-[#E5E2DA] focus:border-[#2D5A43] text-xs"
                  required
                />
              </div>

              <div>
                <label className="block text-[#5A655F] font-medium mb-1">Audit Reason / Notes</label>
                <input
                  type="text"
                  placeholder="e.g. Batch received from vendor, damaged piece replacement"
                  value={adjustNotes}
                  onChange={(e) => setAdjustNotes(e.target.value)}
                  className="w-full px-3 py-2 rounded-lg border border-[#E5E2DA] focus:border-[#2D5A43] text-xs"
                />
              </div>

              <div className="flex items-center justify-end gap-2.5 pt-3 border-t border-[#E5E2DA]">
                <button
                  type="button"
                  onClick={() => setStockAdjustItem(null)}
                  className="px-4 py-2 rounded-lg border border-[#E5E2DA] text-xs font-medium hover:bg-[#F8F7F4]"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={adjustStockMutation.isPending}
                  className="px-4 py-2 rounded-lg bg-[#2D5A43] text-white text-xs font-semibold hover:bg-[#1E3F2F] disabled:opacity-50"
                >
                  {adjustStockMutation.isPending ? "Recording Movement..." : "Confirm Movement"}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  )
}
