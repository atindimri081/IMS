import React, { useState } from "react"
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query"
import {
  ShoppingBag,
  Plus,
  Search,
  Building2,
  Calendar,
  DollarSign,
  PackageCheck,
  Eye,
  RefreshCw,
  X,
  AlertCircle,
  Trash2,
} from "lucide-react"
import {
  api,
  formatPaise,
  formatQuantity,
  type Supplier,
  type Item,
} from "../../lib/api"

interface PurchaseDraftLine {
  item_id: number
  item_name: string
  unit: string
  quantity_pieces: string
  unit_cost_rupees: string
}

export const PurchasesScreen: React.FC = () => {
  const queryClient = useQueryClient()
  const [selectedMonth, setSelectedMonth] = useState<string>("")
  const [selectedSupplierId, setSelectedSupplierId] = useState<number | "">("")
  const [searchTerm, setSearchTerm] = useState("")
  const [selectedPurchaseId, setSelectedPurchaseId] = useState<number | null>(null)

  // Modals state
  const [isPurchaseModalOpen, setIsPurchaseModalOpen] = useState(false)
  const [isSupplierModalOpen, setIsSupplierModalOpen] = useState(false)

  // Fetch Purchases
  const {
    data: purchases = [],
    isLoading,
    refetch,
    isRefetching,
  } = useQuery({
    queryKey: ["purchases", selectedMonth, selectedSupplierId, searchTerm],
    queryFn: () =>
      api.getPurchases({
        month: selectedMonth || undefined,
        supplier_id: selectedSupplierId ? Number(selectedSupplierId) : undefined,
        search: searchTerm || undefined,
      }),
  })

  // Fetch Suppliers
  const { data: suppliers = [] } = useQuery({
    queryKey: ["suppliers-list"],
    queryFn: () => api.getSuppliers(),
  })

  // Fetch Items for purchase form
  const { data: inventoryItems = [] } = useQuery({
    queryKey: ["inventory-items-purchase"],
    queryFn: () => api.getItems(),
    enabled: isPurchaseModalOpen,
  })

  // Selected Purchase Details for Drawer
  const { data: purchaseDetails, isLoading: isLoadingDetails } = useQuery({
    queryKey: ["purchase-details", selectedPurchaseId],
    queryFn: () => (selectedPurchaseId ? api.getPurchaseById(selectedPurchaseId) : null),
    enabled: !!selectedPurchaseId,
  })

  // Purchase Form State
  const [formSupplierId, setFormSupplierId] = useState<number | "">("")
  const [supplierBillNo, setSupplierBillNo] = useState("")
  const [purchaseNotes, setPurchaseNotes] = useState("")
  const [draftLines, setDraftLines] = useState<PurchaseDraftLine[]>([])
  const [purchaseError, setPurchaseError] = useState<string | null>(null)

  // Supplier Form State
  const [supplierForm, setSupplierForm] = useState({
    name: "",
    phone: "",
    email: "",
    address: "",
    gstin: "",
    state: "Maharashtra",
    state_code: "27",
  })
  const [supplierError, setSupplierError] = useState<string | null>(null)

  // Mutation: Record Purchase
  const purchaseMutation = useMutation({
    mutationFn: (data: any) => api.createPurchase(data),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["purchases"] })
      queryClient.invalidateQueries({ queryKey: ["inventory-items"] })
      queryClient.invalidateQueries({ queryKey: ["dashboard-metrics"] })
      queryClient.invalidateQueries({ queryKey: ["low-stock-alerts"] })
      queryClient.invalidateQueries({ queryKey: ["reports-summary"] })
      setIsPurchaseModalOpen(false)
      setFormSupplierId("")
      setSupplierBillNo("")
      setPurchaseNotes("")
      setDraftLines([])
      setPurchaseError(null)
    },
    onError: (err: any) => {
      setPurchaseError(err.message || "Failed to record purchase")
    },
  })

  // Mutation: Create Supplier
  const supplierMutation = useMutation({
    mutationFn: (data: Partial<Supplier>) => api.createSupplier(data),
    onSuccess: (newSup) => {
      queryClient.invalidateQueries({ queryKey: ["suppliers-list"] })
      setIsSupplierModalOpen(false)
      setFormSupplierId(newSup.id)
      setSupplierForm({
        name: "",
        phone: "",
        email: "",
        address: "",
        gstin: "",
        state: "Maharashtra",
        state_code: "27",
      })
      setSupplierError(null)
    },
    onError: (err: any) => {
      setSupplierError(err.message || "Failed to create supplier")
    },
  })

  // Helpers for adding product to purchase draft
  const handleAddItemToDraft = (item: Item) => {
    if (draftLines.some((l) => l.item_id === item.id)) return
    const defaultCostRupees = item.cost_price_paise
      ? (Number(item.cost_price_paise) / 100).toFixed(2)
      : "50.00"

    setDraftLines([
      ...draftLines,
      {
        item_id: item.id,
        item_name: item.name,
        unit: item.unit || "PCS",
        quantity_pieces: "50", // Default to 50 pieces for convenient restock
        unit_cost_rupees: defaultCostRupees,
      },
    ])
  }

  const handleUpdateDraft = (index: number, field: keyof PurchaseDraftLine, val: string) => {
    setDraftLines((prev) => {
      const copy = [...prev]
      copy[index] = { ...copy[index], [field]: val }
      return copy
    })
  }

  const handleRemoveDraft = (index: number) => {
    setDraftLines((prev) => prev.filter((_, i) => i !== index))
  }

  const draftTotalRupees = draftLines.reduce((sum, line) => {
    const q = parseFloat(line.quantity_pieces) || 0
    const c = parseFloat(line.unit_cost_rupees) || 0
    return sum + q * c
  }, 0)

  const handlePurchaseSubmit = (e: React.FormEvent) => {
    e.preventDefault()
    if (!formSupplierId) {
      setPurchaseError("Please select a supplier")
      return
    }
    if (draftLines.length === 0) {
      setPurchaseError("Please add at least one product to the purchase inward")
      return
    }

    try {
      const itemsPayload = draftLines.map((line) => {
        const qty = parseFloat(line.quantity_pieces)
        if (isNaN(qty) || qty <= 0) throw new Error(`Invalid quantity for ${line.item_name}`)
        const cost = parseFloat(line.unit_cost_rupees)
        if (isNaN(cost) || cost < 0) throw new Error(`Invalid cost for ${line.item_name}`)

        return {
          item_id: line.item_id,
          quantity_milli: Math.round(qty * 1000),
          unit_cost_paise: Math.round(cost * 100),
        }
      })

      purchaseMutation.mutate({
        supplier_id: Number(formSupplierId),
        supplier_invoice_number: supplierBillNo.trim() || undefined,
        items: itemsPayload,
        notes: purchaseNotes.trim() || undefined,
      })
    } catch (err: any) {
      setPurchaseError(err.message)
    }
  }

  const handleSupplierSubmit = (e: React.FormEvent) => {
    e.preventDefault()
    if (!supplierForm.name.trim()) {
      setSupplierError("Supplier name is required")
      return
    }
    supplierMutation.mutate(supplierForm)
  }

  // Summary counts
  const totalPurchaseSpendPaise = purchases.reduce((sum, p) => {
    const val = typeof p.total_amount_paise === "string" ? parseInt(p.total_amount_paise, 10) : p.total_amount_paise
    return sum + val
  }, 0)

  return (
    <div className="space-y-6 max-w-7xl mx-auto">
      {/* Top Metric Cards */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <div className="p-4 rounded-xl bg-white border border-[#E5E2DA] shadow-sm flex items-center justify-between">
          <div>
            <p className="text-[11px] font-semibold tracking-wider text-[#66706B] uppercase">Total Purchases</p>
            <p className="text-2xl font-bold text-[#1F2421] mt-1">{purchases.length}</p>
            <p className="text-[11px] text-[#66706B] mt-0.5">Supplier inward invoices</p>
          </div>
          <div className="w-10 h-10 rounded-lg bg-[#2D5A43]/10 text-[#2D5A43] flex items-center justify-center">
            <ShoppingBag className="w-5 h-5" />
          </div>
        </div>

        <div className="p-4 rounded-xl bg-white border border-[#E5E2DA] shadow-sm flex items-center justify-between">
          <div>
            <p className="text-[11px] font-semibold tracking-wider text-[#2D5A43] uppercase">Total Inward Spend</p>
            <p className="text-2xl font-bold text-[#2D5A43] mt-1">{formatPaise(totalPurchaseSpendPaise)}</p>
            <p className="text-[11px] text-[#66706B] mt-0.5">Gross procurement cost</p>
          </div>
          <div className="w-10 h-10 rounded-lg bg-[#EBF3EE] text-[#2D5A43] flex items-center justify-center">
            <DollarSign className="w-5 h-5" />
          </div>
        </div>

        <div className="p-4 rounded-xl bg-white border border-[#E5E2DA] shadow-sm flex items-center justify-between">
          <div>
            <p className="text-[11px] font-semibold tracking-wider text-[#1F2421] uppercase">Active Suppliers</p>
            <p className="text-2xl font-bold text-[#1F2421] mt-1">{suppliers.length}</p>
            <p className="text-[11px] text-[#66706B] mt-0.5">Approved vendors</p>
          </div>
          <div className="w-10 h-10 rounded-lg bg-gray-100 text-[#1F2421] flex items-center justify-center">
            <Building2 className="w-5 h-5" />
          </div>
        </div>

        <div className="p-4 rounded-xl bg-white border border-[#E5E2DA] shadow-sm flex items-center justify-between">
          <div>
            <p className="text-[11px] font-semibold tracking-wider text-emerald-800 uppercase">Stock Replenishment</p>
            <p className="text-xs text-[#1F2421] font-semibold mt-1">Automatic Inward Sync</p>
            <p className="text-[11px] text-[#66706B] mt-0.5">Instantly increments stock</p>
          </div>
          <div className="w-10 h-10 rounded-lg bg-emerald-50 text-emerald-800 flex items-center justify-center">
            <PackageCheck className="w-5 h-5" />
          </div>
        </div>
      </div>

      {/* Action Bar & Filters */}
      <div className="flex flex-col md:flex-row items-stretch md:items-center justify-between gap-4 bg-white p-4 rounded-xl border border-[#E5E2DA] shadow-sm">
        {/* Filters */}
        <div className="flex flex-wrap items-center gap-2.5">
          <select
            value={selectedMonth}
            onChange={(e) => setSelectedMonth(e.target.value)}
            className="px-3 py-1.5 bg-[#F8F7F4] border border-[#E5E2DA] rounded-lg text-xs font-medium text-[#1F2421] focus:bg-white focus:outline-none focus:border-[#2D5A43]"
          >
            <option value="">All Months</option>
            <option value="2026-11">November 2026</option>
            <option value="2026-10">October 2026</option>
            <option value="2026-09">September 2026</option>
          </select>

          <select
            value={selectedSupplierId}
            onChange={(e) => setSelectedSupplierId(e.target.value ? Number(e.target.value) : "")}
            className="px-3 py-1.5 bg-[#F8F7F4] border border-[#E5E2DA] rounded-lg text-xs font-medium text-[#1F2421] focus:bg-white focus:outline-none focus:border-[#2D5A43]"
          >
            <option value="">All Suppliers ({suppliers.length})</option>
            {suppliers.map((s) => (
              <option key={s.id} value={s.id}>
                {s.name}
              </option>
            ))}
          </select>

          {(selectedMonth || selectedSupplierId || searchTerm) && (
            <button
              onClick={() => {
                setSelectedMonth("")
                setSelectedSupplierId("")
                setSearchTerm("")
              }}
              className="text-xs text-[#A05E28] hover:underline font-medium px-2 py-1"
            >
              Reset Filters
            </button>
          )}
        </div>

        {/* Right Search & Action Buttons */}
        <div className="flex items-center gap-2.5">
          <div className="relative flex-1 md:w-56">
            <Search className="w-4 h-4 text-[#66706B] absolute left-3 top-2.5" />
            <input
              type="text"
              placeholder="Search PO #, supplier, bill..."
              value={searchTerm}
              onChange={(e) => setSearchTerm(e.target.value)}
              className="w-full pl-9 pr-3 py-1.5 bg-[#F8F7F4] border border-[#E5E2DA] rounded-lg text-xs placeholder:text-[#66706B] focus:outline-none focus:border-[#2D5A43] focus:bg-white transition-colors"
            />
          </div>

          <button
            onClick={() => refetch()}
            disabled={isRefetching}
            className="p-2 rounded-lg border border-[#E5E2DA] hover:bg-[#F8F7F4] text-[#66706B] transition-colors"
            title="Refresh list"
          >
            <RefreshCw className={`w-4 h-4 ${isRefetching ? "animate-spin" : ""}`} />
          </button>

          <button
            onClick={() => setIsSupplierModalOpen(true)}
            className="px-3 py-2 rounded-lg border border-[#E5E2DA] hover:bg-[#F8F7F4] text-xs font-semibold text-[#1F2421] transition-colors shadow-sm shrink-0 flex items-center gap-1.5"
          >
            <Building2 className="w-3.5 h-3.5 text-[#2D5A43]" />
            <span>Add Supplier</span>
          </button>

          <button
            onClick={() => setIsPurchaseModalOpen(true)}
            className="flex items-center gap-1.5 px-3.5 py-2 rounded-lg bg-[#2D5A43] text-white text-xs font-semibold hover:bg-[#244735] transition-colors shadow-sm shrink-0"
          >
            <Plus className="w-4 h-4" />
            <span>Record Purchase</span>
          </button>
        </div>
      </div>

      {/* Purchases Table */}
      <div className="bg-white rounded-xl border border-[#E5E2DA] shadow-sm overflow-hidden">
        {isLoading ? (
          <div className="p-12 text-center text-xs text-[#66706B] flex flex-col items-center justify-center gap-2">
            <RefreshCw className="w-5 h-5 animate-spin text-[#2D5A43]" />
            <span>Loading purchases from PostgreSQL...</span>
          </div>
        ) : purchases.length === 0 ? (
          <div className="p-12 text-center">
            <ShoppingBag className="w-10 h-10 text-[#66706B]/40 mx-auto mb-2" />
            <p className="text-sm font-semibold text-[#1F2421]">No purchase records found</p>
            <p className="text-xs text-[#66706B] mt-1">
              Click &lsquo;Record Purchase&rsquo; to log supplier inward goods and replenish stock
            </p>
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left border-collapse text-xs">
              <thead>
                <tr className="border-b border-[#E5E2DA] bg-[#F8F7F4] text-[#66706B] font-semibold uppercase tracking-wider text-[11px]">
                  <th className="py-3 px-4">PO # & Date</th>
                  <th className="py-3 px-4">Supplier</th>
                  <th className="py-3 px-4">Supplier Bill #</th>
                  <th className="py-3 px-4">Items Received</th>
                  <th className="py-3 px-4 text-right">Total Amount (₹)</th>
                  <th className="py-3 px-4 text-center">Action</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[#E5E2DA]">
                {purchases.map((p) => (
                  <tr key={p.id} className="hover:bg-[#F8F7F4]/60 transition-colors">
                    <td className="py-3 px-4">
                      <div className="font-mono font-bold text-xs text-[#1F2421]">
                        {p.purchase_number}
                      </div>
                      <div className="text-[11px] text-[#66706B] flex items-center gap-1 mt-0.5">
                        <Calendar className="w-3 h-3" />
                        {new Date(p.purchase_date).toLocaleDateString("en-IN", {
                          day: "2-digit",
                          month: "short",
                          year: "numeric",
                        })}
                      </div>
                    </td>

                    <td className="py-3 px-4">
                      <div className="font-semibold text-[#1F2421] text-xs">
                        {p.supplier_name}
                      </div>
                      {p.supplier_gstin && (
                        <div className="text-[10px] text-[#66706B] font-mono mt-0.5">
                          GSTIN: {p.supplier_gstin}
                        </div>
                      )}
                    </td>

                    <td className="py-3 px-4 font-mono text-[11px] text-[#1F2421]">
                      {p.supplier_invoice_number || <span className="text-[#66706B] italic">—</span>}
                    </td>

                    <td className="py-3 px-4">
                      <span className="px-2 py-0.5 rounded bg-emerald-50 text-emerald-800 font-medium text-[11px]">
                        {p.items_count || 1} variants inward
                      </span>
                    </td>

                    <td className="py-3 px-4 text-right font-mono font-bold text-sm text-[#2D5A43]">
                      {formatPaise(p.total_amount_paise)}
                    </td>

                    <td className="py-3 px-4 text-center">
                      <button
                        onClick={() => setSelectedPurchaseId(p.id)}
                        className="flex items-center gap-1 px-2.5 py-1.5 rounded-lg border border-[#E5E2DA] hover:bg-[#F8F7F4] text-[#1F2421] font-medium text-xs transition-colors mx-auto"
                      >
                        <Eye className="w-3.5 h-3.5 text-[#2D5A43]" />
                        <span>View</span>
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {/* Record Purchase Modal */}
      {isPurchaseModalOpen && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 backdrop-blur-sm p-4">
          <div className="bg-white rounded-2xl shadow-2xl max-w-4xl w-full max-h-[90vh] overflow-hidden border border-[#E5E2DA] flex flex-col animate-scale-up">
            <div className="px-6 py-4 bg-[#F8F7F4] border-b border-[#E5E2DA] flex items-center justify-between">
              <div>
                <h3 className="text-sm font-bold text-[#1F2421]">Record Purchase Inward</h3>
                <p className="text-xs text-[#66706B] mt-0.5">
                  Replenishes inventory stock and writes purchase history
                </p>
              </div>
              <button
                onClick={() => {
                  setIsPurchaseModalOpen(false)
                  setPurchaseError(null)
                }}
                className="p-1 rounded-lg hover:bg-gray-200 text-[#66706B] transition-colors"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            <form onSubmit={handlePurchaseSubmit} className="flex-1 overflow-y-auto p-6 space-y-5">
              {purchaseError && (
                <div className="p-3 rounded-lg bg-rose-50 border border-rose-200 text-xs text-rose-700 flex items-center gap-2">
                  <AlertCircle className="w-4 h-4 shrink-0" />
                  <span>{purchaseError}</span>
                </div>
              )}

              <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
                <div>
                  <label className="block text-xs font-semibold text-[#1F2421] mb-1">
                    Select Supplier *
                  </label>
                  <select
                    required
                    value={formSupplierId}
                    onChange={(e) => setFormSupplierId(e.target.value ? Number(e.target.value) : "")}
                    className="w-full px-3 py-2 bg-[#F8F7F4] border border-[#E5E2DA] rounded-lg text-xs focus:bg-white focus:outline-none focus:border-[#2D5A43]"
                  >
                    <option value="">-- Choose Supplier --</option>
                    {suppliers.map((s) => (
                      <option key={s.id} value={s.id}>
                        {s.name} ({s.state})
                      </option>
                    ))}
                  </select>
                </div>

                <div>
                  <label className="block text-xs font-semibold text-[#1F2421] mb-1">
                    Supplier Invoice / Bill #
                  </label>
                  <input
                    type="text"
                    placeholder="e.g., MB/2026/8891"
                    value={supplierBillNo}
                    onChange={(e) => setSupplierBillNo(e.target.value)}
                    className="w-full px-3 py-2 bg-[#F8F7F4] border border-[#E5E2DA] rounded-lg text-xs font-mono focus:bg-white focus:outline-none focus:border-[#2D5A43]"
                  />
                </div>

                <div>
                  <label className="block text-xs font-semibold text-[#1F2421] mb-1">
                    Notes / Remarks
                  </label>
                  <input
                    type="text"
                    placeholder="e.g., Restock delivery for die springs"
                    value={purchaseNotes}
                    onChange={(e) => setPurchaseNotes(e.target.value)}
                    className="w-full px-3 py-2 bg-[#F8F7F4] border border-[#E5E2DA] rounded-lg text-xs focus:bg-white focus:outline-none focus:border-[#2D5A43]"
                  />
                </div>
              </div>

              {/* Product selector to add */}
              <div className="p-4 rounded-xl bg-[#F8F7F4] border border-[#E5E2DA] space-y-2">
                <label className="block text-xs font-bold uppercase tracking-wider text-[#1F2421]">
                  Add Products to Inward Delivery:
                </label>
                <div className="flex flex-wrap gap-2 max-h-36 overflow-y-auto p-1">
                  {inventoryItems.map((item) => (
                    <button
                      key={item.id}
                      type="button"
                      onClick={() => handleAddItemToDraft(item)}
                      className="px-2.5 py-1.5 rounded-lg bg-white border border-[#E5E2DA] hover:border-[#2D5A43] hover:text-[#2D5A43] text-xs font-medium text-[#1F2421] transition-all flex items-center gap-1.5 shadow-sm"
                    >
                      <Plus className="w-3 h-3 text-[#2D5A43]" />
                      <span>{item.name}</span>
                      <span className="text-[10px] text-[#66706B] font-mono">
                        (Stock: {formatQuantity(item.current_stock_qty, item.unit)})
                      </span>
                    </button>
                  ))}
                </div>
              </div>

              {/* Draft Line Items */}
              <div>
                <label className="block text-xs font-bold uppercase tracking-wider text-[#1F2421] mb-2">
                  Inward Items to Replenish ({draftLines.length})
                </label>

                {draftLines.length === 0 ? (
                  <div className="p-8 text-center rounded-xl border border-dashed border-[#E5E2DA] text-xs text-[#66706B]">
                    No items selected. Click on products above to add them to this purchase order.
                  </div>
                ) : (
                  <div className="border border-[#E5E2DA] rounded-xl overflow-hidden">
                    <table className="w-full text-left text-xs">
                      <thead>
                        <tr className="bg-[#F8F7F4] border-b border-[#E5E2DA] text-[#66706B] font-semibold text-[11px]">
                          <th className="py-2 px-3">Item Name</th>
                          <th className="py-2 px-3 w-32">Quantity (Pieces)</th>
                          <th className="py-2 px-3 w-36">Purchase Rate (₹/pc)</th>
                          <th className="py-2 px-3 text-right">Line Total (₹)</th>
                          <th className="py-2 px-3 text-center w-12">Action</th>
                        </tr>
                      </thead>
                      <tbody className="divide-y divide-[#E5E2DA]">
                        {draftLines.map((line, idx) => {
                          const q = parseFloat(line.quantity_pieces) || 0
                          const c = parseFloat(line.unit_cost_rupees) || 0
                          const tot = q * c
                          return (
                            <tr key={line.item_id}>
                              <td className="py-2 px-3 font-semibold text-[#1F2421]">
                                {line.item_name}
                              </td>
                              <td className="py-2 px-3">
                                <input
                                  type="number"
                                  min="1"
                                  step="1"
                                  value={line.quantity_pieces}
                                  onChange={(e) =>
                                    handleUpdateDraft(idx, "quantity_pieces", e.target.value)
                                  }
                                  className="w-full px-2 py-1 bg-[#F8F7F4] border border-[#E5E2DA] rounded text-xs font-mono focus:bg-white focus:outline-none focus:border-[#2D5A43]"
                                />
                              </td>
                              <td className="py-2 px-3">
                                <input
                                  type="number"
                                  step="0.01"
                                  min="0"
                                  value={line.unit_cost_rupees}
                                  onChange={(e) =>
                                    handleUpdateDraft(idx, "unit_cost_rupees", e.target.value)
                                  }
                                  className="w-full px-2 py-1 bg-[#F8F7F4] border border-[#E5E2DA] rounded text-xs font-mono focus:bg-white focus:outline-none focus:border-[#2D5A43]"
                                />
                              </td>
                              <td className="py-2 px-3 text-right font-mono font-bold text-[#2D5A43]">
                                ₹{tot.toFixed(2)}
                              </td>
                              <td className="py-2 px-3 text-center">
                                <button
                                  type="button"
                                  onClick={() => handleRemoveDraft(idx)}
                                  className="p-1 text-[#66706B] hover:text-rose-700 transition-colors"
                                >
                                  <Trash2 className="w-3.5 h-3.5" />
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

              {/* Total Card */}
              <div className="p-4 rounded-xl bg-[#F8F7F4] border border-[#E5E2DA] flex items-center justify-between">
                <div>
                  <span className="text-xs text-[#66706B]">Immediate Stock Replenishment:</span>
                  <p className="text-xs text-[#1F2421] font-semibold mt-0.5">
                    Quantities will be directly credited to physical stock.
                  </p>
                </div>
                <div className="text-right">
                  <span className="text-xs text-[#66706B] block">Total Purchase Value</span>
                  <span className="text-xl font-bold font-mono text-[#2D5A43]">
                    ₹{draftTotalRupees.toFixed(2)}
                  </span>
                </div>
              </div>

              {/* Modal Footer */}
              <div className="pt-3 border-t border-[#E5E2DA] flex items-center justify-end gap-2">
                <button
                  type="button"
                  onClick={() => setIsPurchaseModalOpen(false)}
                  className="px-4 py-2 rounded-lg border border-[#E5E2DA] hover:bg-[#F8F7F4] text-xs font-medium text-[#1F2421] transition-colors"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={purchaseMutation.isPending}
                  className="px-4 py-2 rounded-lg bg-[#2D5A43] text-white text-xs font-semibold hover:bg-[#244735] transition-colors disabled:opacity-50 flex items-center gap-1.5"
                >
                  {purchaseMutation.isPending && <RefreshCw className="w-3.5 h-3.5 animate-spin" />}
                  <span>Record & Replenish Stock</span>
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Add Supplier Modal */}
      {isSupplierModalOpen && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 backdrop-blur-sm p-4">
          <div className="bg-white rounded-2xl shadow-2xl max-w-md w-full overflow-hidden border border-[#E5E2DA] animate-scale-up">
            <div className="px-6 py-4 bg-[#F8F7F4] border-b border-[#E5E2DA] flex items-center justify-between">
              <div className="flex items-center gap-2">
                <Building2 className="w-5 h-5 text-[#2D5A43]" />
                <h3 className="text-sm font-bold text-[#1F2421]">Register New Supplier</h3>
              </div>
              <button
                onClick={() => {
                  setIsSupplierModalOpen(false)
                  setSupplierError(null)
                }}
                className="p-1 rounded-lg hover:bg-gray-200 text-[#66706B] transition-colors"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            <form onSubmit={handleSupplierSubmit} className="p-6 space-y-4">
              {supplierError && (
                <div className="p-3 rounded-lg bg-rose-50 border border-rose-200 text-xs text-rose-700 flex items-center gap-2">
                  <AlertCircle className="w-4 h-4 shrink-0" />
                  <span>{supplierError}</span>
                </div>
              )}

              <div>
                <label className="block text-xs font-semibold text-[#1F2421] mb-1">
                  Supplier / Vendor Legal Name *
                </label>
                <input
                  type="text"
                  required
                  placeholder="e.g., MouldBase Steels India Ltd"
                  value={supplierForm.name}
                  onChange={(e) => setSupplierForm({ ...supplierForm, name: e.target.value })}
                  className="w-full px-3 py-2 bg-[#F8F7F4] border border-[#E5E2DA] rounded-lg text-xs focus:bg-white focus:outline-none focus:border-[#2D5A43]"
                />
              </div>

              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-semibold text-[#1F2421] mb-1">
                    Phone Number
                  </label>
                  <input
                    type="tel"
                    placeholder="9822011223"
                    value={supplierForm.phone}
                    onChange={(e) => setSupplierForm({ ...supplierForm, phone: e.target.value })}
                    className="w-full px-3 py-2 bg-[#F8F7F4] border border-[#E5E2DA] rounded-lg text-xs focus:bg-white focus:outline-none focus:border-[#2D5A43]"
                  />
                </div>
                <div>
                  <label className="block text-xs font-semibold text-[#1F2421] mb-1">
                    GSTIN (15 Digits)
                  </label>
                  <input
                    type="text"
                    maxLength={15}
                    placeholder="27AAACM1234F1Z8"
                    value={supplierForm.gstin}
                    onChange={(e) => setSupplierForm({ ...supplierForm, gstin: e.target.value.toUpperCase() })}
                    className="w-full px-3 py-2 bg-[#F8F7F4] border border-[#E5E2DA] rounded-lg text-xs font-mono uppercase focus:bg-white focus:outline-none focus:border-[#2D5A43]"
                  />
                </div>
              </div>

              <div>
                <label className="block text-xs font-semibold text-[#1F2421] mb-1">
                  Supplier Address
                </label>
                <textarea
                  rows={2}
                  placeholder="Plot 55, Bhosari MIDC, Pune - 411026"
                  value={supplierForm.address}
                  onChange={(e) => setSupplierForm({ ...supplierForm, address: e.target.value })}
                  className="w-full px-3 py-2 bg-[#F8F7F4] border border-[#E5E2DA] rounded-lg text-xs focus:bg-white focus:outline-none focus:border-[#2D5A43]"
                />
              </div>

              <div className="pt-3 border-t border-[#E5E2DA] flex items-center justify-end gap-2">
                <button
                  type="button"
                  onClick={() => setIsSupplierModalOpen(false)}
                  className="px-4 py-2 rounded-lg border border-[#E5E2DA] hover:bg-[#F8F7F4] text-xs font-medium text-[#1F2421] transition-colors"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={supplierMutation.isPending}
                  className="px-4 py-2 rounded-lg bg-[#2D5A43] text-white text-xs font-semibold hover:bg-[#244735] transition-colors disabled:opacity-50 flex items-center gap-1.5"
                >
                  {supplierMutation.isPending && <RefreshCw className="w-3.5 h-3.5 animate-spin" />}
                  <span>Save Supplier</span>
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Purchase Details Drawer */}
      {selectedPurchaseId && (
        <div className="fixed inset-0 z-50 flex justify-end bg-black/40 backdrop-blur-sm animate-fade-in">
          <div className="w-full max-w-2xl bg-white h-full shadow-2xl flex flex-col animate-slide-left border-l border-[#E5E2DA]">
            <div className="p-5 border-b border-[#E5E2DA] flex items-center justify-between bg-[#F8F7F4]">
              <div>
                <h3 className="text-base font-bold text-[#1F2421]">
                  Purchase Order {purchaseDetails?.purchase.purchase_number}
                </h3>
                <p className="text-xs text-[#66706B] mt-0.5">
                  Supplier: <strong>{purchaseDetails?.purchase.supplier_name}</strong>
                </p>
              </div>
              <button
                onClick={() => setSelectedPurchaseId(null)}
                className="p-2 rounded-lg hover:bg-gray-200 text-[#66706B] transition-colors"
              >
                <X className="w-5 h-5" />
              </button>
            </div>

            <div className="flex-1 overflow-y-auto p-6 space-y-5">
              {isLoadingDetails ? (
                <div className="py-12 text-center text-xs text-[#66706B] flex flex-col items-center justify-center gap-2">
                  <RefreshCw className="w-5 h-5 animate-spin text-[#2D5A43]" />
                  <span>Loading purchase inward records...</span>
                </div>
              ) : purchaseDetails ? (
                <>
                  <div className="p-4 rounded-xl bg-[#F8F7F4] border border-[#E5E2DA] flex items-center justify-between">
                    <div>
                      <span className="text-xs text-[#66706B]">Total Procurement Cost</span>
                      <p className="text-2xl font-bold font-mono text-[#2D5A43] mt-0.5">
                        {formatPaise(purchaseDetails.purchase.total_amount_paise)}
                      </p>
                      {purchaseDetails.purchase.supplier_invoice_number && (
                        <p className="text-[11px] text-[#66706B] mt-1 font-mono">
                          Supplier Bill #: {purchaseDetails.purchase.supplier_invoice_number}
                        </p>
                      )}
                    </div>
                    <span className="px-3 py-1 rounded-full text-xs font-bold bg-emerald-100 text-emerald-800">
                      INWARD COMPLETED
                    </span>
                  </div>

                  <div>
                    <h4 className="text-xs font-bold uppercase tracking-wider text-[#1F2421] mb-2">
                      Inward Line Items
                    </h4>
                    <div className="border border-[#E5E2DA] rounded-xl overflow-hidden">
                      <table className="w-full text-left text-xs">
                        <thead>
                          <tr className="bg-[#F8F7F4] border-b border-[#E5E2DA] text-[#66706B] font-semibold text-[11px]">
                            <th className="py-2.5 px-3">Item</th>
                            <th className="py-2.5 px-3 text-right">Quantity</th>
                            <th className="py-2.5 px-3 text-right">Unit Rate</th>
                            <th className="py-2.5 px-3 text-right">Total Cost</th>
                          </tr>
                        </thead>
                        <tbody className="divide-y divide-[#E5E2DA]">
                          {purchaseDetails.items.map((it) => (
                            <tr key={it.id}>
                              <td className="py-2.5 px-3 font-semibold text-[#1F2421]">
                                {it.item_name_snapshot}
                              </td>
                              <td className="py-2.5 px-3 text-right font-mono font-medium">
                                {formatQuantity(it.quantity, it.unit)}
                              </td>
                              <td className="py-2.5 px-3 text-right font-mono font-medium">
                                {formatPaise(it.unit_cost_paise)}
                              </td>
                              <td className="py-2.5 px-3 text-right font-mono font-bold text-[#2D5A43]">
                                {formatPaise(it.total_cost_paise)}
                              </td>
                            </tr>
                          ))}
                        </tbody>
                      </table>
                    </div>
                  </div>
                </>
              ) : null}
            </div>
          </div>
        </div>
      )}
    </div>
  )
}
