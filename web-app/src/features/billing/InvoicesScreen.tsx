import React, { useState } from "react"
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query"
import {
  Receipt,
  Plus,
  Search,
  Printer,
  Trash2,
  AlertTriangle,
  CheckCircle2,
  X,
  RefreshCw,
  Eye,
  Calendar,
  DollarSign,
  RotateCcw,
  FileCheck2,
  Download,
} from "lucide-react"
import {
  api,
  formatPaise,
  formatQuantity,
  type Item,
} from "../../lib/api"
import { cn } from "../../lib/utils"
import { StandardInvoiceView } from "./StandardInvoiceView"
import { exportInvoicesToCsv } from "../../lib/exportCsv"

interface LineItemDraft {
  item_id: number
  item_name: string
  unit: string
  gst_rate: number
  quantity: string
  unit_price_rupees: string
}

export const InvoicesScreen: React.FC = () => {
  const queryClient = useQueryClient()
  const [statusFilter, setStatusFilter] = useState<string>("ALL")
  const [typeFilter, setTypeFilter] = useState<"ALL" | "GST" | "NON_GST">("ALL")
  const [monthFilter, setMonthFilter] = useState<string>("")
  const [searchTerm, setSearchTerm] = useState("")
  const [selectedInvoiceId, setSelectedInvoiceId] = useState<number | null>(null)

  // Modals state
  const [isCreateModalOpen, setIsCreateModalOpen] = useState(false)
  const [cancelInvoiceId, setCancelInvoiceId] = useState<number | null>(null)
  const [cancelReason, setCancelReason] = useState("")
  const [cancelError, setCancelError] = useState<string | null>(null)

  // Fetch Invoices
  const {
    data: invoices = [],
    isLoading,
    refetch,
    isRefetching,
  } = useQuery({
    queryKey: ["invoices", statusFilter, typeFilter, monthFilter, searchTerm],
    queryFn: () =>
      api.getInvoices({
        status: statusFilter === "ALL" ? undefined : statusFilter,
        type: typeFilter,
        month: monthFilter || undefined,
        search: searchTerm || undefined,
      }),
  })

  // Fetch Customers for creation
  const { data: customers = [] } = useQuery({
    queryKey: ["customers-invoice-list"],
    queryFn: () => api.getCustomers(),
    enabled: isCreateModalOpen,
  })

  // Fetch Items for creation
  const { data: inventoryItems = [] } = useQuery({
    queryKey: ["inventory-invoice-items"],
    queryFn: () => api.getItems(),
    enabled: isCreateModalOpen,
  })

  // Selected Invoice Details for Drawer
  const { data: invoiceDetails, isLoading: isLoadingDetails } = useQuery({
    queryKey: ["invoice-details", selectedInvoiceId],
    queryFn: () => (selectedInvoiceId ? api.getInvoiceById(selectedInvoiceId) : null),
    enabled: !!selectedInvoiceId,
  })

  // Create Invoice Form State
  const [createInvoiceType, setCreateInvoiceType] = useState<"GST" | "NON_GST">("GST")
  const [selectedCustomerId, setSelectedCustomerId] = useState<number | "">("")
  const [draftLines, setDraftLines] = useState<LineItemDraft[]>([])
  const [notes, setNotes] = useState("")
  const [immediatePaymentRupees, setImmediatePaymentRupees] = useState("")
  const [createError, setCreateError] = useState<string | null>(null)
  const [itemCategoryFilter, setItemCategoryFilter] = useState<string>("")
  const [itemSearchFilter, setItemSearchFilter] = useState<string>("")

  // Mutation: Create Invoice
  const createMutation = useMutation({
    mutationFn: (data: any) => api.createInvoice(data),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["invoices"] })
      queryClient.invalidateQueries({ queryKey: ["customers"] })
      queryClient.invalidateQueries({ queryKey: ["dashboard-metrics"] })
      queryClient.invalidateQueries({ queryKey: ["inventory-items"] })
      queryClient.invalidateQueries({ queryKey: ["reports-summary"] })
      setIsCreateModalOpen(false)
      setSelectedCustomerId("")
      setDraftLines([])
      setNotes("")
      setImmediatePaymentRupees("")
      setCreateError(null)
    },
    onError: (err: any) => {
      setCreateError(err.message || "Failed to create invoice")
    },
  })

  // Mutation: Cancel Invoice
  const cancelMutation = useMutation({
    mutationFn: ({ id, reason }: { id: number; reason: string }) =>
      api.cancelInvoice(id, reason),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["invoices"] })
      queryClient.invalidateQueries({ queryKey: ["invoice-details", selectedInvoiceId] })
      queryClient.invalidateQueries({ queryKey: ["customers"] })
      queryClient.invalidateQueries({ queryKey: ["dashboard-metrics"] })
      queryClient.invalidateQueries({ queryKey: ["inventory-items"] })
      queryClient.invalidateQueries({ queryKey: ["reports-summary"] })
      setCancelInvoiceId(null)
      setCancelReason("")
      setCancelError(null)
    },
    onError: (err: any) => {
      setCancelError(err.message || "Failed to cancel invoice")
    },
  })

  // Line item helpers
  const handleAddItemToDraft = (item: Item) => {
    const existingIndex = draftLines.findIndex((l) => l.item_id === item.id)
    if (existingIndex >= 0) {
      setDraftLines((prev) =>
        prev.map((l, idx) =>
          idx === existingIndex
            ? { ...l, quantity: (Number(l.quantity || 0) + 1).toString() }
            : l
        )
      )
      return
    }
    const defaultPriceRupees = item.selling_price_paise
      ? (Number(item.selling_price_paise) / 100).toFixed(2)
      : "100.00"

    setDraftLines([
      ...draftLines,
      {
        item_id: item.id,
        item_name: item.name,
        unit: item.unit || "PCS",
        gst_rate: createInvoiceType === "NON_GST" ? 0 : Number(item.gst_rate_percent) || 18,
        quantity: "1",
        unit_price_rupees: defaultPriceRupees,
      },
    ])
  }

  const handleUpdateDraftLine = (index: number, field: keyof LineItemDraft, value: string) => {
    setDraftLines((prev) => {
      const updated = [...prev]
      updated[index] = { ...updated[index], [field]: value }
      return updated
    })
  }

  const handleRemoveDraftLine = (index: number) => {
    setDraftLines((prev) => prev.filter((_, i) => i !== index))
  }

  // Invoice calculations for draft
  const draftSubtotalRupees = draftLines.reduce((acc, line) => {
    const qty = parseFloat(line.quantity) || 0
    const price = parseFloat(line.unit_price_rupees) || 0
    return acc + qty * price
  }, 0)

  const draftGstRupees = createInvoiceType === "NON_GST"
    ? 0
    : draftLines.reduce((acc, line) => {
        const qty = parseFloat(line.quantity) || 0
        const price = parseFloat(line.unit_price_rupees) || 0
        const taxable = qty * price
        return acc + taxable * (line.gst_rate / 100)
      }, 0)

  const draftTotalRupees = draftSubtotalRupees + draftGstRupees

  const handleCreateSubmit = (e: React.FormEvent) => {
    e.preventDefault()
    if (!selectedCustomerId) {
      setCreateError("Please select a customer")
      return
    }
    if (draftLines.length === 0) {
      setCreateError("Please add at least one line item to the bill")
      return
    }

    try {
      const itemsPayload = draftLines.map((line) => {
        const qtyFloat = parseFloat(line.quantity)
        if (isNaN(qtyFloat) || qtyFloat <= 0) throw new Error(`Invalid quantity for ${line.item_name}`)
        const priceFloat = parseFloat(line.unit_price_rupees)
        if (isNaN(priceFloat) || priceFloat < 0) throw new Error(`Invalid price for ${line.item_name}`)

        return {
          item_id: line.item_id,
          quantity_milli: Math.round(qtyFloat * 1000),
          unit_price_paise: Math.round(priceFloat * 100),
          discount_paise: 0,
        }
      })

      const immPayFloat = parseFloat(immediatePaymentRupees)
      const immediatePaise = !isNaN(immPayFloat) && immPayFloat > 0 ? Math.round(immPayFloat * 100) : 0

      createMutation.mutate({
        customer_id: Number(selectedCustomerId),
        invoice_type: createInvoiceType,
        items: itemsPayload,
        immediate_payment_paise: immediatePaise,
        notes: notes.trim() || undefined,
      })
    } catch (err: any) {
      setCreateError(err.message)
    }
  }

  const handleCancelSubmit = (e: React.FormEvent) => {
    e.preventDefault()
    if (!cancelInvoiceId) return
    if (!cancelReason.trim()) {
      setCancelError("A reason for cancelling this bill is required")
      return
    }
    cancelMutation.mutate({ id: cancelInvoiceId, reason: cancelReason.trim() })
  }

  // Summary counts
  const totalInvoicedPaise = invoices.reduce((acc, inv) => {
    if (inv.status === "CANCELLED") return acc
    const total = typeof inv.total_amount_paise === "string" ? parseInt(inv.total_amount_paise, 10) : inv.total_amount_paise
    return acc + total
  }, 0)

  const totalCollectedPaise = invoices.reduce((acc, inv) => {
    if (inv.status === "CANCELLED") return acc
    const paid = typeof inv.paid_amount_paise === "string" ? parseInt(inv.paid_amount_paise, 10) : inv.paid_amount_paise
    return acc + paid
  }, 0)

  const pendingDuePaise = totalInvoicedPaise - totalCollectedPaise

  return (
    <div className="space-y-6 max-w-7xl mx-auto">
      {/* Top Metric Cards */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <div className="p-4 rounded-xl bg-white border border-[#E5E2DA] shadow-sm flex items-center justify-between">
          <div>
            <p className="text-[11px] font-semibold tracking-wider text-[#66706B] uppercase">Total Bills</p>
            <p className="text-2xl font-bold text-[#1F2421] mt-1">{invoices.length}</p>
            <p className="text-[11px] text-[#66706B] mt-0.5">GST & Non-GST saved records</p>
          </div>
          <div className="w-10 h-10 rounded-lg bg-[#2D5A43]/10 text-[#2D5A43] flex items-center justify-center">
            <Receipt className="w-5 h-5" />
          </div>
        </div>

        <div className="p-4 rounded-xl bg-white border border-[#E5E2DA] shadow-sm flex items-center justify-between">
          <div>
            <p className="text-[11px] font-semibold tracking-wider text-[#2D5A43] uppercase">Gross Billed Value</p>
            <p className="text-2xl font-bold text-[#2D5A43] mt-1">{formatPaise(totalInvoicedPaise)}</p>
            <p className="text-[11px] text-[#66706B] mt-0.5">Total billing turnover</p>
          </div>
          <div className="w-10 h-10 rounded-lg bg-[#EBF3EE] text-[#2D5A43] flex items-center justify-center">
            <DollarSign className="w-5 h-5" />
          </div>
        </div>

        <div className="p-4 rounded-xl bg-white border border-[#E5E2DA] shadow-sm flex items-center justify-between">
          <div>
            <p className="text-[11px] font-semibold tracking-wider text-emerald-800 uppercase">Paid / Realized</p>
            <p className="text-2xl font-bold text-emerald-800 mt-1">{formatPaise(totalCollectedPaise)}</p>
            <p className="text-[11px] text-[#66706B] mt-0.5">Collected payments</p>
          </div>
          <div className="w-10 h-10 rounded-lg bg-emerald-50 text-emerald-700 flex items-center justify-center">
            <CheckCircle2 className="w-5 h-5" />
          </div>
        </div>

        <div className="p-4 rounded-xl bg-white border border-[#E5E2DA] shadow-sm flex items-center justify-between">
          <div>
            <p className="text-[11px] font-semibold tracking-wider text-[#A05E28] uppercase">Outstanding Due</p>
            <p className="text-2xl font-bold text-[#A05E28] mt-1">{formatPaise(pendingDuePaise)}</p>
            <p className="text-[11px] text-[#66706B] mt-0.5">Receivable unpaid amount</p>
          </div>
          <div className="w-10 h-10 rounded-lg bg-[#FAF0E6] text-[#A05E28] flex items-center justify-center">
            <AlertTriangle className="w-5 h-5" />
          </div>
        </div>
      </div>

      {/* Action Bar & Filters */}
      <div className="flex flex-col md:flex-row items-stretch md:items-center justify-between gap-4 bg-white p-4 rounded-xl border border-[#E5E2DA] shadow-sm">
        {/* Left: Filters */}
        <div className="flex flex-wrap items-center gap-2">
          {/* Invoice Type Selector */}
          <div className="flex items-center p-1 bg-[#F8F7F4] rounded-lg border border-[#E5E2DA]">
            <button
              onClick={() => setTypeFilter("ALL")}
              className={cn(
                "px-2.5 py-1.5 rounded-md text-xs font-medium transition-all",
                typeFilter === "ALL" ? "bg-white text-[#1F2421] shadow-sm font-semibold" : "text-[#66706B]"
              )}
            >
              All Types
            </button>
            <button
              onClick={() => setTypeFilter("GST")}
              className={cn(
                "px-2.5 py-1.5 rounded-md text-xs font-medium transition-all flex items-center gap-1",
                typeFilter === "GST" ? "bg-white text-blue-700 shadow-sm font-semibold" : "text-[#66706B]"
              )}
            >
              <span className="w-1.5 h-1.5 rounded-full bg-blue-600" />
              GST Invoices
            </button>
            <button
              onClick={() => setTypeFilter("NON_GST")}
              className={cn(
                "px-2.5 py-1.5 rounded-md text-xs font-medium transition-all flex items-center gap-1",
                typeFilter === "NON_GST" ? "bg-white text-purple-700 shadow-sm font-semibold" : "text-[#66706B]"
              )}
            >
              <span className="w-1.5 h-1.5 rounded-full bg-purple-600" />
              Non-GST Bills
            </button>
          </div>

          {/* Month Selector */}
          <select
            value={monthFilter}
            onChange={(e) => setMonthFilter(e.target.value)}
            className="px-3 py-1.5 bg-[#F8F7F4] border border-[#E5E2DA] rounded-lg text-xs font-medium text-[#1F2421] focus:bg-white focus:outline-none focus:border-[#2D5A43]"
          >
            <option value="">All Months</option>
            <option value="2026-11">November 2026</option>
            <option value="2026-10">October 2026</option>
            <option value="2026-09">September 2026</option>
          </select>

          {/* Status Filter */}
          <select
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value)}
            className="px-3 py-1.5 bg-[#F8F7F4] border border-[#E5E2DA] rounded-lg text-xs font-medium text-[#1F2421] focus:bg-white focus:outline-none focus:border-[#2D5A43]"
          >
            <option value="ALL">All Statuses</option>
            <option value="ISSUED">Issued (Unpaid)</option>
            <option value="PARTIAL">Partially Paid</option>
            <option value="PAID">Paid</option>
            <option value="CANCELLED">Cancelled</option>
          </select>
        </div>

        {/* Right: Search & Create */}
        <div className="flex items-center gap-3">
          <div className="relative flex-1 md:w-56">
            <Search className="w-4 h-4 text-[#66706B] absolute left-3 top-2.5" />
            <input
              type="text"
              placeholder="Search bill # or customer..."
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
            <RefreshCw className={cn("w-4 h-4", isRefetching && "animate-spin")} />
          </button>

          <button
            onClick={() => exportInvoicesToCsv(invoices)}
            disabled={invoices.length === 0}
            className="flex items-center gap-1.5 px-3 py-2 rounded-lg border border-[#E5E2DA] bg-white text-[#1F2421] text-xs font-semibold hover:bg-[#F8F7F4] transition-colors shadow-xs disabled:opacity-50 shrink-0"
            title="Export filtered bills to CSV for accounting"
          >
            <Download className="w-3.5 h-3.5 text-[#2D5A43]" />
            <span>Export CSV</span>
          </button>

          <button
            onClick={() => setIsCreateModalOpen(true)}
            className="flex items-center gap-1.5 px-3.5 py-2 rounded-lg bg-[#2D5A43] text-white text-xs font-semibold hover:bg-[#244735] transition-colors shadow-sm shrink-0"
          >
            <Plus className="w-4 h-4" />
            <span>Generate Bill</span>
          </button>
        </div>
      </div>

      {/* Invoices Table */}
      <div className="bg-white rounded-xl border border-[#E5E2DA] shadow-sm overflow-hidden">
        {isLoading ? (
          <div className="p-12 text-center text-xs text-[#66706B] flex flex-col items-center justify-center gap-2">
            <RefreshCw className="w-5 h-5 animate-spin text-[#2D5A43]" />
            <span>Loading invoice records from PostgreSQL...</span>
          </div>
        ) : invoices.length === 0 ? (
          <div className="p-12 text-center">
            <Receipt className="w-10 h-10 text-[#66706B]/40 mx-auto mb-2" />
            <p className="text-sm font-semibold text-[#1F2421]">No billing records found</p>
            <p className="text-xs text-[#66706B] mt-1">
              Click &lsquo;Generate Bill&rsquo; to create a professional GST or Non-GST invoice
            </p>
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left border-collapse text-xs">
              <thead>
                <tr className="border-b border-[#E5E2DA] bg-[#F8F7F4] text-[#66706B] font-semibold uppercase tracking-wider text-[11px]">
                  <th className="py-3 px-4">Invoice # & Format</th>
                  <th className="py-3 px-4">Customer Account</th>
                  <th className="py-3 px-4">Date & Month</th>
                  <th className="py-3 px-4 text-right">Taxable</th>
                  <th className="py-3 px-4 text-right">Total Amount</th>
                  <th className="py-3 px-4 text-right">Collected</th>
                  <th className="py-3 px-4 text-center">Status</th>
                  <th className="py-3 px-4 text-center">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[#E5E2DA]">
                {invoices.map((inv) => {
                  const total = typeof inv.total_amount_paise === "string" ? parseInt(inv.total_amount_paise, 10) : inv.total_amount_paise
                  const paid = typeof inv.paid_amount_paise === "string" ? parseInt(inv.paid_amount_paise, 10) : inv.paid_amount_paise
                  const taxable = typeof inv.taxable_amount_paise === "string" ? parseInt(inv.taxable_amount_paise, 10) : inv.taxable_amount_paise
                  const isNonGst = inv.invoice_type === "NON_GST"

                  return (
                    <tr key={inv.id} className="hover:bg-[#F8F7F4]/60 transition-colors">
                      <td className="py-3 px-4">
                        <div className="font-mono font-bold text-xs text-[#1F2421]">
                          {inv.invoice_number}
                        </div>
                        <span
                          className={cn(
                            "inline-block px-1.5 py-0.5 rounded text-[9px] font-bold uppercase tracking-wider mt-0.5",
                            isNonGst ? "bg-purple-100 text-purple-800" : "bg-blue-100 text-blue-800"
                          )}
                        >
                          {isNonGst ? "NON-GST BILL" : "GST TAX INVOICE"}
                        </span>
                      </td>

                      <td className="py-3 px-4">
                        <div className="font-semibold text-[#1F2421] text-xs">
                          {inv.customer_name}
                        </div>
                        <div className="text-[10px] text-[#66706B] font-mono mt-0.5">
                          {inv.customer_gstin || "Unregistered"}
                        </div>
                      </td>

                      <td className="py-3 px-4">
                        <div className="text-[#1F2421] font-medium text-[11px] flex items-center gap-1">
                          <Calendar className="w-3 h-3 text-[#66706B]" />
                          {new Date(inv.invoice_date).toLocaleDateString("en-IN", {
                            day: "2-digit",
                            month: "short",
                            year: "numeric",
                          })}
                        </div>
                        {inv.month_bucket && (
                          <span className="text-[10px] text-[#66706B] font-mono">
                            Record: {inv.month_bucket}
                          </span>
                        )}
                      </td>

                      <td className="py-3 px-4 text-right font-mono font-medium text-xs text-[#66706B]">
                        {formatPaise(taxable)}
                      </td>

                      <td className="py-3 px-4 text-right font-mono font-bold text-sm text-[#1F2421]">
                        {formatPaise(total)}
                      </td>

                      <td className="py-3 px-4 text-right font-mono font-medium text-xs text-emerald-800">
                        {formatPaise(paid)}
                      </td>

                      <td className="py-3 px-4 text-center">
                        <span
                          className={cn(
                            "px-2.5 py-0.5 rounded-full text-[10px] font-bold tracking-wider uppercase font-mono inline-block",
                            inv.status === "PAID" && "bg-emerald-100 text-emerald-800",
                            inv.status === "PARTIAL" && "bg-amber-100 text-amber-800",
                            inv.status === "ISSUED" && "bg-blue-100 text-blue-800",
                            inv.status === "CANCELLED" && "bg-rose-100 text-rose-800"
                          )}
                        >
                          {inv.status}
                        </span>
                      </td>

                      <td className="py-3 px-4 text-center">
                        <div className="flex items-center justify-center gap-1.5">
                          <button
                            onClick={() => setSelectedInvoiceId(inv.id)}
                            className="flex items-center gap-1 px-2.5 py-1.5 rounded-lg border border-[#E5E2DA] hover:bg-[#F8F7F4] text-[#1F2421] font-medium text-xs transition-colors"
                            title="View invoice preview & print"
                          >
                            <Eye className="w-3.5 h-3.5 text-[#2D5A43]" />
                            <span>View</span>
                          </button>

                          {inv.status !== "CANCELLED" && (
                            <button
                              onClick={() => {
                                setCancelInvoiceId(inv.id)
                                setCancelReason("")
                                setCancelError(null)
                              }}
                              className="p-1.5 rounded-lg hover:bg-rose-100 text-[#66706B] hover:text-rose-700 transition-colors"
                              title="Cancel invoice & restore stock"
                            >
                              <RotateCcw className="w-3.5 h-3.5" />
                            </button>
                          )}
                        </div>
                      </td>
                    </tr>
                  )
                })}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {/* Invoice Details / Printable Drawer */}
      {selectedInvoiceId && (
        <div className="fixed inset-0 z-50 flex justify-end bg-black/40 backdrop-blur-sm animate-fade-in">
          <div className="w-full max-w-3xl bg-white h-full shadow-2xl flex flex-col animate-slide-left border-l border-[#E5E2DA]">
            {/* Header */}
            <div className="p-5 border-b border-[#E5E2DA] flex items-center justify-between bg-[#F8F7F4]">
              <div className="flex items-center gap-3">
                <div className="w-10 h-10 rounded-xl bg-[#2D5A43] text-white flex items-center justify-center font-bold text-base shadow-sm">
                  <Receipt className="w-5 h-5" />
                </div>
                <div>
                  <div className="flex items-center gap-2">
                    <h3 className="text-base font-bold text-[#1F2421]">
                      {invoiceDetails?.invoice.invoice_number}
                    </h3>
                    <span
                      className={cn(
                        "px-2 py-0.5 rounded text-[10px] font-bold uppercase",
                        invoiceDetails?.invoice.invoice_type === "NON_GST"
                          ? "bg-purple-100 text-purple-800"
                          : "bg-blue-100 text-blue-800"
                      )}
                    >
                      {invoiceDetails?.invoice.invoice_type === "NON_GST"
                        ? "NON-GST BILL OF SUPPLY"
                        : "GST TAX INVOICE"}
                    </span>
                  </div>
                  <p className="text-xs text-[#66706B] mt-0.5">
                    Issued:{" "}
                    {invoiceDetails?.invoice.invoice_date &&
                      new Date(invoiceDetails.invoice.invoice_date).toLocaleDateString("en-IN")}
                  </p>
                </div>
              </div>

              <div className="flex items-center gap-2">
                <button
                  onClick={() => window.print()}
                  className="px-3 py-1.5 rounded-lg bg-white border border-[#E5E2DA] hover:bg-[#F8F7F4] text-xs font-semibold text-[#1F2421] transition-colors shadow-sm flex items-center gap-1.5"
                >
                  <Printer className="w-3.5 h-3.5 text-[#2D5A43]" />
                  <span>Print Bill</span>
                </button>
                <button
                  onClick={() => setSelectedInvoiceId(null)}
                  className="p-2 rounded-lg hover:bg-gray-200 text-[#66706B] transition-colors"
                >
                  <X className="w-5 h-5" />
                </button>
              </div>
            </div>

            {/* Content */}
            <div className="flex-1 overflow-y-auto p-6 space-y-6">
              {isLoadingDetails ? (
                <div className="py-12 text-center text-xs text-[#66706B] flex flex-col items-center justify-center gap-2">
                  <RefreshCw className="w-5 h-5 animate-spin text-[#2D5A43]" />
                  <span>Loading invoice details...</span>
                </div>
              ) : invoiceDetails ? (
                <div className="py-2">
                  <StandardInvoiceView data={invoiceDetails} />
                </div>
              ) : null}
            </div>
          </div>
        </div>
      )}

      {/* Create Invoice Modal (GST or Non-GST) */}
      {isCreateModalOpen && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 backdrop-blur-sm p-4">
          <div className="bg-white rounded-2xl shadow-2xl max-w-4xl w-full max-h-[90vh] overflow-hidden border border-[#E5E2DA] flex flex-col animate-scale-up">
            {/* Header */}
            <div className="px-6 py-4 bg-[#F8F7F4] border-b border-[#E5E2DA] flex items-center justify-between">
              <div>
                <h3 className="text-sm font-bold text-[#1F2421]">Generate New Customer Invoice</h3>
                <p className="text-xs text-[#66706B] mt-0.5">
                  Select GST or Non-GST format, add items, and update customer subledger
                </p>
              </div>
              <button
                onClick={() => {
                  setIsCreateModalOpen(false)
                  setCreateError(null)
                }}
                className="p-1 rounded-lg hover:bg-gray-200 text-[#66706B] transition-colors"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            {/* Body */}
            <form onSubmit={handleCreateSubmit} className="flex-1 overflow-y-auto p-6 space-y-5">
              {createError && (
                <div className="p-3 rounded-lg bg-rose-50 border border-rose-200 text-xs text-rose-700 flex items-center gap-2">
                  <AlertTriangle className="w-4 h-4 shrink-0" />
                  <span>{createError}</span>
                </div>
              )}

              {/* Format Switcher: GST vs Non-GST */}
              <div className="p-3 rounded-xl bg-[#F8F7F4] border border-[#E5E2DA] flex items-center justify-between">
                <div>
                  <span className="text-xs font-bold text-[#1F2421] block">Invoice Billing Format:</span>
                  <p className="text-[11px] text-[#66706B]">
                    {createInvoiceType === "GST"
                      ? "Professional GST Tax Invoice with HSN code & tax breakdown"
                      : "Bill of Supply / Cash Memo without GST tax"}
                  </p>
                </div>

                <div className="flex items-center gap-2 bg-white p-1 rounded-lg border border-[#E5E2DA]">
                  <button
                    type="button"
                    onClick={() => {
                      setCreateInvoiceType("GST")
                      // update lines with standard GST
                      setDraftLines((prev) =>
                        prev.map((l) => ({ ...l, gst_rate: 18 }))
                      )
                    }}
                    className={cn(
                      "px-3 py-1.5 rounded-md text-xs font-semibold transition-all flex items-center gap-1.5",
                      createInvoiceType === "GST"
                        ? "bg-[#2D5A43] text-white shadow-sm"
                        : "text-[#66706B] hover:text-[#1F2421]"
                    )}
                  >
                    <FileCheck2 className="w-3.5 h-3.5" />
                    <span>GST Tax Invoice</span>
                  </button>

                  <button
                    type="button"
                    onClick={() => {
                      setCreateInvoiceType("NON_GST")
                      setDraftLines((prev) => prev.map((l) => ({ ...l, gst_rate: 0 })))
                    }}
                    className={cn(
                      "px-3 py-1.5 rounded-md text-xs font-semibold transition-all flex items-center gap-1.5",
                      createInvoiceType === "NON_GST"
                        ? "bg-purple-700 text-white shadow-sm"
                        : "text-[#66706B] hover:text-[#1F2421]"
                    )}
                  >
                    <Receipt className="w-3.5 h-3.5" />
                    <span>Non-GST Bill</span>
                  </button>
                </div>
              </div>

              {/* Customer Selection */}
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <div>
                  <label className="block text-xs font-semibold text-[#1F2421] mb-1">
                    Customer Account *
                  </label>
                  <select
                    required
                    value={selectedCustomerId}
                    onChange={(e) => setSelectedCustomerId(e.target.value ? Number(e.target.value) : "")}
                    className="w-full px-3 py-2 bg-[#F8F7F4] border border-[#E5E2DA] rounded-lg text-xs focus:bg-white focus:outline-none focus:border-[#2D5A43]"
                  >
                    <option value="">-- Choose Customer --</option>
                    {customers.map((c) => (
                      <option key={c.id} value={c.id}>
                        {c.name} ({c.gstin || "Unregistered"}) - Bal: {formatPaise(c.current_balance_paise)}
                      </option>
                    ))}
                  </select>
                </div>

                <div>
                  <label className="block text-xs font-semibold text-[#1F2421] mb-1">
                    Delivery / Billing Remarks
                  </label>
                  <input
                    type="text"
                    placeholder="e.g., Deliver to factory premises"
                    value={notes}
                    onChange={(e) => setNotes(e.target.value)}
                    className="w-full px-3 py-2 bg-[#F8F7F4] border border-[#E5E2DA] rounded-lg text-xs focus:bg-white focus:outline-none focus:border-[#2D5A43]"
                  />
                </div>
              </div>

              {/* Hierarchical & Searchable Product Selector */}
              {(() => {
                const parentCategoriesList = Array.from(
                  new Set(inventoryItems.map((i) => i.parent_category_name).filter(Boolean))
                ) as string[]

                const filteredInventoryItems = inventoryItems.filter((item) => {
                  if (itemCategoryFilter && item.parent_category_name !== itemCategoryFilter) return false
                  if (itemSearchFilter.trim()) {
                    const q = itemSearchFilter.toLowerCase()
                    return (
                      item.name.toLowerCase().includes(q) ||
                      (item.sku && item.sku.toLowerCase().includes(q)) ||
                      (item.subcategory_name && item.subcategory_name.toLowerCase().includes(q))
                    )
                  }
                  return true
                })

                return (
                  <div className="p-4 rounded-xl bg-[#F8F7F4] border border-[#E5E2DA] space-y-3">
                    <div className="flex flex-col sm:flex-row items-stretch sm:items-center justify-between gap-2.5">
                      <div>
                        <label className="block text-xs font-bold uppercase tracking-wider text-[#1F2421]">
                          Add Products from Catalogue:
                        </label>
                        <span className="text-[11px] text-[#66706B]">Filter by tooling category or search by dimension/SKU</span>
                      </div>

                      <div className="flex items-center gap-2">
                        <select
                          value={itemCategoryFilter}
                          onChange={(e) => setItemCategoryFilter(e.target.value)}
                          className="px-2.5 py-1.5 bg-white border border-[#E5E2DA] rounded-lg text-xs font-medium focus:outline-none focus:border-[#2D5A43]"
                        >
                          <option value="">All Categories ({inventoryItems.length})</option>
                          {parentCategoriesList.map((cat) => (
                            <option key={cat} value={cat}>
                              {cat}
                            </option>
                          ))}
                        </select>

                        <div className="relative">
                          <Search className="w-3.5 h-3.5 absolute left-2.5 top-1/2 -translate-y-1/2 text-[#A39E93]" />
                          <input
                            type="text"
                            placeholder="Filter size or SKU..."
                            value={itemSearchFilter}
                            onChange={(e) => setItemSearchFilter(e.target.value)}
                            className="pl-8 pr-2.5 py-1.5 bg-white border border-[#E5E2DA] rounded-lg text-xs placeholder:text-[#A39E93] focus:outline-none focus:border-[#2D5A43] w-44"
                          />
                        </div>
                      </div>
                    </div>

                    <div className="flex flex-wrap gap-2 max-h-40 overflow-y-auto p-2 border border-[#E5E2DA]/60 bg-white rounded-lg">
                      {filteredInventoryItems.length === 0 ? (
                        <div className="w-full py-4 text-center text-xs text-[#A39E93]">
                          No products match current category or search query.
                        </div>
                      ) : (
                        filteredInventoryItems.map((item) => {
                          const draftItem = draftLines.find((l) => l.item_id === item.id)
                          const isAdded = !!draftItem
                          return (
                            <button
                              key={item.id}
                              type="button"
                              onClick={() => handleAddItemToDraft(item)}
                              className={cn(
                                "px-2.5 py-1.5 rounded-lg border text-xs font-medium transition-all flex items-center gap-1.5 shadow-xs cursor-pointer",
                                isAdded
                                  ? "bg-[#2D5A43]/10 border-[#2D5A43] text-[#2D5A43] font-semibold"
                                  : "bg-white border-[#E5E2DA] hover:border-[#2D5A43] hover:text-[#2D5A43] text-[#1F2421]"
                              )}
                            >
                              <Plus className="w-3 h-3 text-[#2D5A43]" />
                              <span>{item.name}</span>
                              {isAdded && (
                                <span className="bg-[#2D5A43] text-white text-[10px] px-1.5 py-0.2 rounded-full font-bold">
                                  {draftItem.quantity}
                                </span>
                              )}
                              <span className="text-[10px] text-[#66706B] font-mono">
                                ({formatQuantity(item.current_stock_qty, item.unit)})
                              </span>
                            </button>
                          )
                        })
                      )}
                    </div>
                  </div>
                )
              })()}

              {/* Draft Line Items */}
              <div>
                <label className="block text-xs font-bold uppercase tracking-wider text-[#1F2421] mb-2">
                  Invoice Line Items ({draftLines.length})
                </label>

                {draftLines.length === 0 ? (
                  <div className="p-8 text-center rounded-xl border border-dashed border-[#E5E2DA] text-xs text-[#66706B]">
                    No items added yet. Click on products above to include them in this bill.
                  </div>
                ) : (
                  <div className="border border-[#E5E2DA] rounded-xl overflow-hidden">
                    <table className="w-full text-left text-xs">
                      <thead>
                        <tr className="bg-[#F8F7F4] border-b border-[#E5E2DA] text-[#66706B] font-semibold text-[11px]">
                          <th className="py-2 px-3">Item Name</th>
                          <th className="py-2 px-3 w-28">Quantity</th>
                          <th className="py-2 px-3 w-32">Unit Price (₹)</th>
                          {createInvoiceType === "GST" && (
                            <th className="py-2 px-3 w-24">GST %</th>
                          )}
                          <th className="py-2 px-3 text-right">Line Total (₹)</th>
                          <th className="py-2 px-3 text-center w-12">Action</th>
                        </tr>
                      </thead>
                      <tbody className="divide-y divide-[#E5E2DA]">
                        {draftLines.map((line, idx) => {
                          const qty = parseFloat(line.quantity) || 0
                          const price = parseFloat(line.unit_price_rupees) || 0
                          const lineTot = createInvoiceType === "NON_GST"
                            ? qty * price
                            : qty * price * (1 + line.gst_rate / 100)

                          return (
                            <tr key={line.item_id}>
                              <td className="py-2 px-3 font-semibold text-[#1F2421]">
                                {line.item_name}
                              </td>
                              <td className="py-2 px-3">
                                <input
                                  type="number"
                                  step="0.01"
                                  min="0.01"
                                  value={line.quantity}
                                  onChange={(e) =>
                                    handleUpdateDraftLine(idx, "quantity", e.target.value)
                                  }
                                  className="w-full px-2 py-1 bg-[#F8F7F4] border border-[#E5E2DA] rounded text-xs font-mono focus:bg-white focus:outline-none focus:border-[#2D5A43]"
                                />
                              </td>
                              <td className="py-2 px-3">
                                <input
                                  type="number"
                                  step="0.01"
                                  min="0"
                                  value={line.unit_price_rupees}
                                  onChange={(e) =>
                                    handleUpdateDraftLine(idx, "unit_price_rupees", e.target.value)
                                  }
                                  className="w-full px-2 py-1 bg-[#F8F7F4] border border-[#E5E2DA] rounded text-xs font-mono focus:bg-white focus:outline-none focus:border-[#2D5A43]"
                                />
                              </td>
                              {createInvoiceType === "GST" && (
                                <td className="py-2 px-3 text-[#66706B] font-mono">
                                  {line.gst_rate}%
                                </td>
                              )}
                              <td className="py-2 px-3 text-right font-mono font-bold text-[#1F2421]">
                                ₹{lineTot.toFixed(2)}
                              </td>
                              <td className="py-2 px-3 text-center">
                                <button
                                  type="button"
                                  onClick={() => handleRemoveDraftLine(idx)}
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

              {/* Bottom Summary */}
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 pt-3 border-t border-[#E5E2DA]">
                <div>
                  <label className="block text-xs font-semibold text-[#1F2421] mb-1">
                    Immediate Upfront Payment (Optional ₹)
                  </label>
                  <input
                    type="number"
                    step="0.01"
                    placeholder="0.00"
                    value={immediatePaymentRupees}
                    onChange={(e) => setImmediatePaymentRupees(e.target.value)}
                    className="w-full px-3 py-2 bg-[#F8F7F4] border border-[#E5E2DA] rounded-lg text-xs font-mono focus:bg-white focus:outline-none focus:border-[#2D5A43]"
                  />
                </div>

                <div className="p-4 rounded-xl bg-[#F8F7F4] border border-[#E5E2DA] space-y-1.5 text-xs text-right">
                  <div className="flex justify-between text-[#66706B]">
                    <span>Subtotal:</span>
                    <span className="font-mono">₹{draftSubtotalRupees.toFixed(2)}</span>
                  </div>
                  {createInvoiceType === "GST" && (
                    <div className="flex justify-between text-[#66706B]">
                      <span>Estimated GST:</span>
                      <span className="font-mono">₹{draftGstRupees.toFixed(2)}</span>
                    </div>
                  )}
                  <div className="border-t border-[#E5E2DA] pt-1.5 flex justify-between font-bold text-sm text-[#1F2421]">
                    <span>Invoice Total:</span>
                    <span className="font-mono text-[#2D5A43]">
                      ₹{draftTotalRupees.toFixed(2)}
                    </span>
                  </div>
                </div>
              </div>

              {/* Modal Footer */}
              <div className="pt-4 border-t border-[#E5E2DA] flex items-center justify-end gap-2">
                <button
                  type="button"
                  onClick={() => setIsCreateModalOpen(false)}
                  className="px-4 py-2 rounded-lg border border-[#E5E2DA] hover:bg-[#F8F7F4] text-xs font-medium text-[#1F2421] transition-colors"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={createMutation.isPending}
                  className={cn(
                    "px-4 py-2 rounded-lg text-white text-xs font-semibold transition-colors disabled:opacity-50 flex items-center gap-1.5",
                    createInvoiceType === "NON_GST"
                      ? "bg-purple-700 hover:bg-purple-800"
                      : "bg-[#2D5A43] hover:bg-[#244735]"
                  )}
                >
                  {createMutation.isPending && <RefreshCw className="w-3.5 h-3.5 animate-spin" />}
                  <span>{createInvoiceType === "NON_GST" ? "Issue Non-GST Bill" : "Issue GST Tax Invoice"}</span>
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Cancel Invoice Modal */}
      {cancelInvoiceId && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 backdrop-blur-sm p-4">
          <div className="bg-white rounded-2xl shadow-2xl max-w-md w-full overflow-hidden border border-[#E5E2DA] animate-scale-up">
            <div className="px-6 py-4 bg-rose-50 border-b border-rose-100 flex items-center justify-between">
              <div className="flex items-center gap-2 text-rose-800">
                <RotateCcw className="w-5 h-5 text-rose-700" />
                <h3 className="text-sm font-bold">Cancel & Void Bill</h3>
              </div>
              <button
                onClick={() => setCancelInvoiceId(null)}
                className="p-1 rounded-lg hover:bg-rose-100 text-rose-800 transition-colors"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            <form onSubmit={handleCancelSubmit} className="p-6 space-y-4">
              {cancelError && (
                <div className="p-3 rounded-lg bg-rose-50 border border-rose-200 text-xs text-rose-700 flex items-center gap-2">
                  <AlertTriangle className="w-4 h-4 shrink-0" />
                  <span>{cancelError}</span>
                </div>
              )}

              <p className="text-xs text-[#66706B] leading-relaxed">
                Cancelling this bill will restore invoiced quantities back to physical stock and credit the customer account.
              </p>

              <div>
                <label className="block text-xs font-semibold text-[#1F2421] mb-1">
                  Cancellation Reason *
                </label>
                <textarea
                  required
                  rows={3}
                  placeholder="e.g., Customer requested order cancellation"
                  value={cancelReason}
                  onChange={(e) => setCancelReason(e.target.value)}
                  className="w-full px-3 py-2 bg-[#F8F7F4] border border-[#E5E2DA] rounded-lg text-xs focus:bg-white focus:outline-none focus:border-[#2D5A43]"
                />
              </div>

              <div className="pt-3 border-t border-[#E5E2DA] flex items-center justify-end gap-2">
                <button
                  type="button"
                  onClick={() => setCancelInvoiceId(null)}
                  className="px-4 py-2 rounded-lg border border-[#E5E2DA] hover:bg-[#F8F7F4] text-xs font-medium text-[#1F2421] transition-colors"
                >
                  Back
                </button>
                <button
                  type="submit"
                  disabled={cancelMutation.isPending}
                  className="px-4 py-2 rounded-lg bg-rose-700 text-white text-xs font-semibold hover:bg-rose-800 transition-colors disabled:opacity-50 flex items-center gap-1.5"
                >
                  {cancelMutation.isPending && <RefreshCw className="w-3.5 h-3.5 animate-spin" />}
                  <span>Confirm Void</span>
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  )
}
