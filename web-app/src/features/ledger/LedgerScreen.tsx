import React, { useState } from "react"
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query"
import {
  BookOpen,
  Plus,
  Search,
  ArrowUpRight,
  ArrowDownLeft,
  AlertTriangle,
  RotateCcw,
  CheckCircle2,
  X,
  RefreshCw,
  Info,
} from "lucide-react"
import {
  api,
  formatPaise,
  type LedgerTransaction,
} from "../../lib/api"
import { cn } from "../../lib/utils"

export const LedgerScreen: React.FC = () => {
  const queryClient = useQueryClient()
  const [selectedCustomerId, setSelectedCustomerId] = useState<number | "">("")
  const [selectedType, setSelectedType] = useState<string>("")
  const [searchTerm, setSearchTerm] = useState("")

  // Modals state
  const [isPaymentModalOpen, setIsPaymentModalOpen] = useState(false)
  const [reversalTx, setReversalTx] = useState<LedgerTransaction | null>(null)
  const [reversalReason, setReversalReason] = useState("")
  const [reversalError, setReversalError] = useState<string | null>(null)

  // Payment form state
  const [paymentCustomerId, setPaymentCustomerId] = useState<number | "">("")
  const [paymentAmountRupees, setPaymentAmountRupees] = useState("")
  const [paymentMode, setPaymentMode] = useState("UPI")
  const [paymentRef, setPaymentRef] = useState("")
  const [paymentNotes, setPaymentNotes] = useState("")
  const [paymentError, setPaymentError] = useState<string | null>(null)

  // Fetch customers for filters and modal
  const { data: customers = [] } = useQuery({
    queryKey: ["customers-dropdown"],
    queryFn: () => api.getCustomers(),
  })

  // Fetch ledger transactions
  const {
    data: transactions = [],
    isLoading,
    refetch,
    isRefetching,
  } = useQuery({
    queryKey: ["ledger-transactions", selectedCustomerId, selectedType, searchTerm],
    queryFn: () =>
      api.getTransactions({
        customer_id: selectedCustomerId ? Number(selectedCustomerId) : undefined,
        type: selectedType || undefined,
        search: searchTerm || undefined,
      }),
  })

  // Mutation: Record Payment
  const paymentMutation = useMutation({
    mutationFn: (data: { customer_id: number; amount_paise: number; payment_mode: string; reference_number?: string; notes?: string }) =>
      api.recordPayment(data),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["ledger-transactions"] })
      queryClient.invalidateQueries({ queryKey: ["customers"] })
      queryClient.invalidateQueries({ queryKey: ["dashboard-metrics"] })
      setIsPaymentModalOpen(false)
      setPaymentCustomerId("")
      setPaymentAmountRupees("")
      setPaymentRef("")
      setPaymentNotes("")
      setPaymentError(null)
    },
    onError: (err: any) => {
      setPaymentError(err.message || "Failed to record payment")
    },
  })

  // Mutation: Reverse Transaction
  const reversalMutation = useMutation({
    mutationFn: ({ id, reason }: { id: number; reason: string }) =>
      api.reverseTransaction(id, reason),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["ledger-transactions"] })
      queryClient.invalidateQueries({ queryKey: ["customers"] })
      queryClient.invalidateQueries({ queryKey: ["dashboard-metrics"] })
      setReversalTx(null)
      setReversalReason("")
      setReversalError(null)
    },
    onError: (err: any) => {
      setReversalError(err.message || "Failed to reverse transaction")
    },
  })

  const handleRecordPayment = (e: React.FormEvent) => {
    e.preventDefault()
    if (!paymentCustomerId) {
      setPaymentError("Please select a customer")
      return
    }
    const amountFloat = parseFloat(paymentAmountRupees)
    if (isNaN(amountFloat) || amountFloat <= 0) {
      setPaymentError("Please enter a valid amount greater than ₹0")
      return
    }
    const amountPaise = Math.round(amountFloat * 100)

    paymentMutation.mutate({
      customer_id: Number(paymentCustomerId),
      amount_paise: amountPaise,
      payment_mode: paymentMode,
      reference_number: paymentRef.trim() || undefined,
      notes: paymentNotes.trim() || undefined,
    })
  }

  const handleReversal = (e: React.FormEvent) => {
    e.preventDefault()
    if (!reversalTx) return
    if (!reversalReason.trim()) {
      setReversalError("A valid cancellation / reversal reason is mandatory")
      return
    }

    reversalMutation.mutate({
      id: reversalTx.id,
      reason: reversalReason.trim(),
    })
  }

  // Summary statistics
  const totalDebits = transactions
    .filter((t) => t.transaction_type === "DEBIT")
    .reduce((acc, t) => acc + (typeof t.amount_paise === "string" ? parseInt(t.amount_paise, 10) : t.amount_paise), 0)

  const totalCredits = transactions
    .filter((t) => t.transaction_type === "CREDIT")
    .reduce((acc, t) => acc + (typeof t.amount_paise === "string" ? parseInt(t.amount_paise, 10) : t.amount_paise), 0)

  const selectedCustObj = customers.find((c) => c.id === Number(paymentCustomerId))

  return (
    <div className="space-y-6 max-w-7xl mx-auto">
      {/* Top Metric Cards */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <div className="p-4 rounded-xl bg-white border border-[#E5E2DA] shadow-sm flex items-center justify-between">
          <div>
            <p className="text-[11px] font-semibold tracking-wider text-[#66706B] uppercase">Subledger Entries</p>
            <p className="text-2xl font-bold text-[#1F2421] mt-1">{transactions.length}</p>
            <p className="text-[11px] text-[#66706B] mt-0.5">Authoritative audit log</p>
          </div>
          <div className="w-10 h-10 rounded-lg bg-[#2D5A43]/10 text-[#2D5A43] flex items-center justify-center">
            <BookOpen className="w-5 h-5" />
          </div>
        </div>

        <div className="p-4 rounded-xl bg-white border border-[#E5E2DA] shadow-sm flex items-center justify-between">
          <div>
            <p className="text-[11px] font-semibold tracking-wider text-[#A05E28] uppercase">Total Debits (+)</p>
            <p className="text-2xl font-bold text-[#A05E28] mt-1">{formatPaise(totalDebits)}</p>
            <p className="text-[11px] text-[#66706B] mt-0.5">Invoices & opening dues</p>
          </div>
          <div className="w-10 h-10 rounded-lg bg-[#FAF0E6] text-[#A05E28] flex items-center justify-center">
            <ArrowUpRight className="w-5 h-5" />
          </div>
        </div>

        <div className="p-4 rounded-xl bg-white border border-[#E5E2DA] shadow-sm flex items-center justify-between">
          <div>
            <p className="text-[11px] font-semibold tracking-wider text-[#2D5A43] uppercase">Total Credits (-)</p>
            <p className="text-2xl font-bold text-[#2D5A43] mt-1">{formatPaise(totalCredits)}</p>
            <p className="text-[11px] text-[#66706B] mt-0.5">Collections & adjustments</p>
          </div>
          <div className="w-10 h-10 rounded-lg bg-[#EBF3EE] text-[#2D5A43] flex items-center justify-center">
            <ArrowDownLeft className="w-5 h-5" />
          </div>
        </div>

        <div className="p-4 rounded-xl bg-white border border-[#E5E2DA] shadow-sm flex items-center justify-between">
          <div>
            <p className="text-[11px] font-semibold tracking-wider text-[#66706B] uppercase">Net Turnover Difference</p>
            <p className="text-2xl font-bold text-[#1F2421] mt-1">{formatPaise(totalDebits - totalCredits)}</p>
            <p className="text-[11px] text-[#66706B] mt-0.5">Debits minus Credits</p>
          </div>
          <div className="w-10 h-10 rounded-lg bg-gray-100 text-gray-700 flex items-center justify-center">
            <CheckCircle2 className="w-5 h-5" />
          </div>
        </div>
      </div>

      {/* Accounting Guidance Alert */}
      <div className="p-4 rounded-xl bg-[#F8F7F4] border border-[#E5E2DA] flex items-start gap-3">
        <Info className="w-4 h-4 text-[#2D5A43] shrink-0 mt-0.5" />
        <div className="text-xs text-[#66706B] space-y-0.5">
          <span className="font-semibold text-[#1F2421] block">Double-Entry Immutability & Reversals</span>
          <p>
            Ledger transactions in PostgreSQL are strictly append-only. To correct an erroneous transaction, use the <strong>Contra Reversal</strong> button, which writes an offsetting contra entry with an audit reason, preserving the complete financial audit trail.
          </p>
        </div>
      </div>

      {/* Action Bar & Filters */}
      <div className="flex flex-col md:flex-row items-stretch md:items-center justify-between gap-4 bg-white p-4 rounded-xl border border-[#E5E2DA] shadow-sm">
        {/* Left: Filter Controls */}
        <div className="flex flex-wrap items-center gap-2.5">
          {/* Customer Dropdown Filter */}
          <select
            value={selectedCustomerId}
            onChange={(e) => setSelectedCustomerId(e.target.value ? Number(e.target.value) : "")}
            className="px-3 py-1.5 bg-[#F8F7F4] border border-[#E5E2DA] rounded-lg text-xs font-medium text-[#1F2421] focus:bg-white focus:outline-none focus:border-[#2D5A43]"
          >
            <option value="">All Customer Accounts ({customers.length})</option>
            {customers.map((c) => (
              <option key={c.id} value={c.id}>
                {c.name} ({formatPaise(c.current_balance_paise)})
              </option>
            ))}
          </select>

          {/* Type Filter */}
          <select
            value={selectedType}
            onChange={(e) => setSelectedType(e.target.value)}
            className="px-3 py-1.5 bg-[#F8F7F4] border border-[#E5E2DA] rounded-lg text-xs font-medium text-[#1F2421] focus:bg-white focus:outline-none focus:border-[#2D5A43]"
          >
            <option value="">All Entry Types</option>
            <option value="DEBIT">Debits (Invoices / Dues)</option>
            <option value="CREDIT">Credits (Payments / Advances)</option>
          </select>

          {(selectedCustomerId || selectedType || searchTerm) && (
            <button
              onClick={() => {
                setSelectedCustomerId("")
                setSelectedType("")
                setSearchTerm("")
              }}
              className="text-xs text-[#A05E28] hover:underline font-medium px-2 py-1"
            >
              Reset Filters
            </button>
          )}
        </div>

        {/* Right: Search & Record Payment */}
        <div className="flex items-center gap-3">
          <div className="relative flex-1 md:w-60">
            <Search className="w-4 h-4 text-[#66706B] absolute left-3 top-2.5" />
            <input
              type="text"
              placeholder="Search description, customer, ref #..."
              value={searchTerm}
              onChange={(e) => setSearchTerm(e.target.value)}
              className="w-full pl-9 pr-3 py-1.5 bg-[#F8F7F4] border border-[#E5E2DA] rounded-lg text-xs placeholder:text-[#66706B] focus:outline-none focus:border-[#2D5A43] focus:bg-white transition-colors"
            />
          </div>

          <button
            onClick={() => refetch()}
            disabled={isRefetching}
            className="p-2 rounded-lg border border-[#E5E2DA] hover:bg-[#F8F7F4] text-[#66706B] transition-colors"
            title="Refresh transactions"
          >
            <RefreshCw className={cn("w-4 h-4", isRefetching && "animate-spin")} />
          </button>

          <button
            onClick={() => setIsPaymentModalOpen(true)}
            className="flex items-center gap-1.5 px-3.5 py-2 rounded-lg bg-[#2D5A43] text-white text-xs font-semibold hover:bg-[#244735] transition-colors shadow-sm shrink-0"
          >
            <Plus className="w-4 h-4" />
            <span>Record Payment</span>
          </button>
        </div>
      </div>

      {/* Subledger Transactions Table */}
      <div className="bg-white rounded-xl border border-[#E5E2DA] shadow-sm overflow-hidden">
        {isLoading ? (
          <div className="p-12 text-center text-xs text-[#66706B] flex flex-col items-center justify-center gap-2">
            <RefreshCw className="w-5 h-5 animate-spin text-[#2D5A43]" />
            <span>Loading subledger records from PostgreSQL...</span>
          </div>
        ) : transactions.length === 0 ? (
          <div className="p-12 text-center">
            <BookOpen className="w-10 h-10 text-[#66706B]/40 mx-auto mb-2" />
            <p className="text-sm font-semibold text-[#1F2421]">No transactions match criteria</p>
            <p className="text-xs text-[#66706B] mt-1">
              Select another customer or record a new payment
            </p>
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left border-collapse text-xs">
              <thead>
                <tr className="border-b border-[#E5E2DA] bg-[#F8F7F4] text-[#66706B] font-semibold uppercase tracking-wider text-[11px]">
                  <th className="py-3 px-4">Date & Time</th>
                  <th className="py-3 px-4">Customer Account</th>
                  <th className="py-3 px-4">Type & Reference</th>
                  <th className="py-3 px-4">Transaction Description</th>
                  <th className="py-3 px-4 text-right">Debit (+)</th>
                  <th className="py-3 px-4 text-right">Credit (-)</th>
                  <th className="py-3 px-4 text-right">Running Balance</th>
                  <th className="py-3 px-4 text-center">Action</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[#E5E2DA]">
                {transactions.map((t) => {
                  const isDebit = t.transaction_type === "DEBIT"
                  const isCredit = t.transaction_type === "CREDIT"
                  const bal = typeof t.running_balance_paise === "string" ? parseInt(t.running_balance_paise, 10) : t.running_balance_paise

                  return (
                    <tr key={t.id} className="hover:bg-[#F8F7F4]/60 transition-colors">
                      <td className="py-3 px-4 whitespace-nowrap text-[#66706B] text-[11px]">
                        {new Date(t.transaction_date).toLocaleString("en-IN", {
                          day: "2-digit",
                          month: "short",
                          year: "numeric",
                          hour: "2-digit",
                          minute: "2-digit",
                        })}
                      </td>

                      <td className="py-3 px-4">
                        <div className="font-semibold text-[#1F2421] text-xs">
                          {t.customer_name || `Customer #${t.customer_id}`}
                        </div>
                        {t.customer_phone && (
                          <div className="text-[11px] text-[#66706B] font-mono">
                            {t.customer_phone}
                          </div>
                        )}
                      </td>

                      <td className="py-3 px-4">
                        <span
                          className={cn(
                            "inline-flex items-center gap-1 px-2 py-0.5 rounded text-[10px] font-bold tracking-wider uppercase font-mono",
                            isDebit ? "bg-[#FAF0E6] text-[#A05E28]" : "bg-[#EBF3EE] text-[#2D5A43]"
                          )}
                        >
                          {isDebit ? <ArrowUpRight className="w-3 h-3" /> : <ArrowDownLeft className="w-3 h-3" />}
                          {t.transaction_type}
                        </span>
                        <div className="text-[10px] text-[#66706B] mt-0.5 uppercase tracking-wide">
                          {t.reference_type} {t.reference_id ? `#${t.reference_id}` : ""}
                        </div>
                      </td>

                      <td className="py-3 px-4 max-w-xs">
                        <div className="text-[#1F2421] font-medium leading-relaxed">
                          {t.description}
                        </div>
                        {t.notes && (
                          <div className="text-[11px] text-[#66706B] italic mt-0.5">
                            Note: {t.notes}
                          </div>
                        )}
                      </td>

                      <td className="py-3 px-4 text-right font-mono font-bold text-xs text-[#A05E28]">
                        {isDebit ? formatPaise(t.amount_paise) : "—"}
                      </td>

                      <td className="py-3 px-4 text-right font-mono font-bold text-xs text-[#2D5A43]">
                        {isCredit ? formatPaise(t.amount_paise) : "—"}
                      </td>

                      <td className="py-3 px-4 text-right font-mono font-bold text-xs text-[#1F2421]">
                        {formatPaise(bal)}
                      </td>

                      <td className="py-3 px-4 text-center">
                        <button
                          onClick={() => {
                            setReversalTx(t)
                            setReversalReason("")
                            setReversalError(null)
                          }}
                          className="p-1.5 rounded-lg hover:bg-gray-200 text-[#66706B] hover:text-rose-700 transition-colors"
                          title="Create contra reversal entry"
                        >
                          <RotateCcw className="w-3.5 h-3.5" />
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

      {/* Record Payment Modal */}
      {isPaymentModalOpen && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 backdrop-blur-sm p-4">
          <div className="bg-white rounded-2xl shadow-2xl max-w-md w-full overflow-hidden border border-[#E5E2DA] animate-scale-up">
            <div className="px-6 py-4 bg-[#F8F7F4] border-b border-[#E5E2DA] flex items-center justify-between">
              <div>
                <h3 className="text-sm font-bold text-[#1F2421]">Record Settlement Receipt</h3>
                <p className="text-xs text-[#66706B] mt-0.5">
                  Appends a verified CREDIT entry to the customer subledger
                </p>
              </div>
              <button
                onClick={() => {
                  setIsPaymentModalOpen(false)
                  setPaymentError(null)
                }}
                className="p-1 rounded-lg hover:bg-gray-200 text-[#66706B] transition-colors"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            <form onSubmit={handleRecordPayment} className="p-6 space-y-4">
              {paymentError && (
                <div className="p-3 rounded-lg bg-rose-50 border border-rose-200 text-xs text-rose-700 flex items-center gap-2">
                  <AlertTriangle className="w-4 h-4 shrink-0" />
                  <span>{paymentError}</span>
                </div>
              )}

              {/* Customer Selector */}
              <div>
                <label className="block text-xs font-semibold text-[#1F2421] mb-1">
                  Select Customer Account *
                </label>
                <select
                  required
                  value={paymentCustomerId}
                  onChange={(e) => setPaymentCustomerId(e.target.value ? Number(e.target.value) : "")}
                  className="w-full px-3 py-2 bg-[#F8F7F4] border border-[#E5E2DA] rounded-lg text-xs focus:bg-white focus:outline-none focus:border-[#2D5A43]"
                >
                  <option value="">-- Choose Customer --</option>
                  {customers.map((c) => (
                    <option key={c.id} value={c.id}>
                      {c.name} (Balance: {formatPaise(c.current_balance_paise)})
                    </option>
                  ))}
                </select>
              </div>

              {selectedCustObj && (
                <div className="p-3 rounded-lg bg-[#F8F7F4] border border-[#E5E2DA] flex items-center justify-between text-xs">
                  <span className="text-[#66706B]">Current Balance:</span>
                  <span className="font-mono font-bold text-sm text-[#1F2421]">
                    {formatPaise(selectedCustObj.current_balance_paise)}
                  </span>
                </div>
              )}

              {/* Amount */}
              <div>
                <label className="block text-xs font-semibold text-[#1F2421] mb-1">
                  Payment Amount Received (₹) *
                </label>
                <div className="relative">
                  <span className="absolute left-3 top-2.5 text-xs text-[#66706B] font-bold">₹</span>
                  <input
                    type="number"
                    step="0.01"
                    required
                    placeholder="0.00"
                    value={paymentAmountRupees}
                    onChange={(e) => setPaymentAmountRupees(e.target.value)}
                    className="w-full pl-7 pr-3 py-2 bg-[#F8F7F4] border border-[#E5E2DA] rounded-lg text-sm font-mono font-semibold focus:bg-white focus:outline-none focus:border-[#2D5A43]"
                  />
                </div>
              </div>

              {/* Mode & Ref */}
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-semibold text-[#1F2421] mb-1">
                    Payment Mode
                  </label>
                  <select
                    value={paymentMode}
                    onChange={(e) => setPaymentMode(e.target.value)}
                    className="w-full px-3 py-2 bg-[#F8F7F4] border border-[#E5E2DA] rounded-lg text-xs focus:bg-white focus:outline-none focus:border-[#2D5A43]"
                  >
                    <option value="UPI">UPI / QR Code</option>
                    <option value="NEFT">Bank Transfer (NEFT/RTGS)</option>
                    <option value="CHEQUE">Cheque</option>
                    <option value="CASH">Cash</option>
                  </select>
                </div>

                <div>
                  <label className="block text-xs font-semibold text-[#1F2421] mb-1">
                    UTR / Reference #
                  </label>
                  <input
                    type="text"
                    placeholder="e.g., UTR99882211"
                    value={paymentRef}
                    onChange={(e) => setPaymentRef(e.target.value)}
                    className="w-full px-3 py-2 bg-[#F8F7F4] border border-[#E5E2DA] rounded-lg text-xs font-mono focus:bg-white focus:outline-none focus:border-[#2D5A43]"
                  />
                </div>
              </div>

              {/* Notes */}
              <div>
                <label className="block text-xs font-semibold text-[#1F2421] mb-1">
                  Accounting Notes / Remark
                </label>
                <input
                  type="text"
                  placeholder="e.g., Advance for Spring moulds order"
                  value={paymentNotes}
                  onChange={(e) => setPaymentNotes(e.target.value)}
                  className="w-full px-3 py-2 bg-[#F8F7F4] border border-[#E5E2DA] rounded-lg text-xs focus:bg-white focus:outline-none focus:border-[#2D5A43]"
                />
              </div>

              <div className="pt-3 border-t border-[#E5E2DA] flex items-center justify-end gap-2">
                <button
                  type="button"
                  onClick={() => setIsPaymentModalOpen(false)}
                  className="px-4 py-2 rounded-lg border border-[#E5E2DA] hover:bg-[#F8F7F4] text-xs font-medium text-[#1F2421] transition-colors"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={paymentMutation.isPending}
                  className="px-4 py-2 rounded-lg bg-[#2D5A43] text-white text-xs font-semibold hover:bg-[#244735] transition-colors disabled:opacity-50 flex items-center gap-1.5"
                >
                  {paymentMutation.isPending && <RefreshCw className="w-3.5 h-3.5 animate-spin" />}
                  <span>Commit to Subledger</span>
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Contra Reversal Modal */}
      {reversalTx && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 backdrop-blur-sm p-4">
          <div className="bg-white rounded-2xl shadow-2xl max-w-md w-full overflow-hidden border border-[#E5E2DA] animate-scale-up">
            <div className="px-6 py-4 bg-rose-50 border-b border-rose-100 flex items-center justify-between">
              <div className="flex items-center gap-2 text-rose-800">
                <RotateCcw className="w-5 h-5 text-rose-700" />
                <h3 className="text-sm font-bold">Perform Contra Reversal</h3>
              </div>
              <button
                onClick={() => setReversalTx(null)}
                className="p-1 rounded-lg hover:bg-rose-100 text-rose-800 transition-colors"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            <form onSubmit={handleReversal} className="p-6 space-y-4">
              {reversalError && (
                <div className="p-3 rounded-lg bg-rose-50 border border-rose-200 text-xs text-rose-700 flex items-center gap-2">
                  <AlertTriangle className="w-4 h-4 shrink-0" />
                  <span>{reversalError}</span>
                </div>
              )}

              <div className="p-3.5 rounded-lg bg-[#F8F7F4] border border-[#E5E2DA] space-y-1.5 text-xs">
                <div className="flex justify-between">
                  <span className="text-[#66706B]">Transaction ID:</span>
                  <span className="font-mono font-bold text-[#1F2421]">#{reversalTx.id}</span>
                </div>
                <div className="flex justify-between">
                  <span className="text-[#66706B]">Customer:</span>
                  <span className="font-semibold text-[#1F2421]">{reversalTx.customer_name}</span>
                </div>
                <div className="flex justify-between">
                  <span className="text-[#66706B]">Original Type:</span>
                  <span className="font-mono font-bold text-[#1F2421]">{reversalTx.transaction_type}</span>
                </div>
                <div className="flex justify-between">
                  <span className="text-[#66706B]">Amount:</span>
                  <span className="font-mono font-bold text-[#1F2421]">
                    {formatPaise(reversalTx.amount_paise)}
                  </span>
                </div>
                <div className="flex justify-between">
                  <span className="text-[#66706B]">Original Description:</span>
                  <span className="text-[#1F2421]">{reversalTx.description}</span>
                </div>
              </div>

              <div className="text-xs text-[#66706B] leading-relaxed">
                This action creates an opposite contra entry ({reversalTx.transaction_type === "DEBIT" ? "CREDIT" : "DEBIT"}) of {formatPaise(reversalTx.amount_paise)} to restore the customer balance, without deleting historical records.
              </div>

              <div>
                <label className="block text-xs font-semibold text-[#1F2421] mb-1">
                  Reason for Reversal *
                </label>
                <textarea
                  required
                  rows={3}
                  placeholder="e.g., Accidental duplicate payment entry entered by cashier"
                  value={reversalReason}
                  onChange={(e) => setReversalReason(e.target.value)}
                  className="w-full px-3 py-2 bg-[#F8F7F4] border border-[#E5E2DA] rounded-lg text-xs focus:bg-white focus:outline-none focus:border-[#2D5A43]"
                />
              </div>

              <div className="pt-3 border-t border-[#E5E2DA] flex items-center justify-end gap-2">
                <button
                  type="button"
                  onClick={() => setReversalTx(null)}
                  className="px-4 py-2 rounded-lg border border-[#E5E2DA] hover:bg-[#F8F7F4] text-xs font-medium text-[#1F2421] transition-colors"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={reversalMutation.isPending}
                  className="px-4 py-2 rounded-lg bg-rose-700 text-white text-xs font-semibold hover:bg-rose-800 transition-colors disabled:opacity-50 flex items-center gap-1.5"
                >
                  {reversalMutation.isPending && <RefreshCw className="w-3.5 h-3.5 animate-spin" />}
                  <span>Execute Contra Reversal</span>
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  )
}
