import React, { useState } from "react"
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query"
import {
  Users,
  UserPlus,
  Search,
  ArrowUpRight,
  ArrowDownLeft,
  DollarSign,
  Phone,
  Mail,
  MapPin,
  FileText,
  X,
  Clock,
  CheckCircle,
  AlertCircle,
  Eye,
  RefreshCw,
} from "lucide-react"
import {
  api,
  formatPaise,
  type Customer,
} from "../../lib/api"
import { cn } from "../../lib/utils"

export const CustomersScreen: React.FC = () => {
  const queryClient = useQueryClient()
  const [activeTab, setActiveTab] = useState<"all" | "debtors" | "advances" | "settled">("all")
  const [searchTerm, setSearchTerm] = useState("")
  const [isAddModalOpen, setIsAddModalOpen] = useState(false)
  const [selectedCustomerId, setSelectedCustomerId] = useState<number | null>(null)
  const [isPaymentModalOpen, setIsPaymentModalOpen] = useState(false)
  const [paymentCustomer, setPaymentCustomer] = useState<Customer | null>(null)

  // Fetch Customers
  const {
    data: customers = [],
    isLoading,
    refetch,
    isRefetching,
  } = useQuery({
    queryKey: ["customers", activeTab, searchTerm],
    queryFn: () =>
      api.getCustomers({
        filter: activeTab === "all" ? undefined : activeTab,
        search: searchTerm || undefined,
      }),
  })

  // Selected customer details for drawer
  const { data: customerDetails, isLoading: isLoadingDetails } = useQuery({
    queryKey: ["customer-details", selectedCustomerId],
    queryFn: () => (selectedCustomerId ? api.getCustomerById(selectedCustomerId) : null),
    enabled: !!selectedCustomerId,
  })

  // Add Customer Form State
  const [formData, setFormData] = useState({
    name: "",
    phone: "",
    email: "",
    address: "",
    state: "Maharashtra",
    state_code: "27",
    gstin: "",
    opening_balance_rupees: "0",
    credit_limit_rupees: "100000",
    notes: "",
  })
  const [formError, setFormError] = useState<string | null>(null)

  // Payment Form State
  const [paymentAmountRupees, setPaymentAmountRupees] = useState("")
  const [paymentMode, setPaymentMode] = useState("UPI")
  const [paymentRef, setPaymentRef] = useState("")
  const [paymentNotes, setPaymentNotes] = useState("")
  const [paymentError, setPaymentError] = useState<string | null>(null)

  // Mutation: Create Customer
  const createMutation = useMutation({
    mutationFn: (newCustomer: Partial<Customer>) => api.createCustomer(newCustomer),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["customers"] })
      queryClient.invalidateQueries({ queryKey: ["dashboard-metrics"] })
      setIsAddModalOpen(false)
      setFormData({
        name: "",
        phone: "",
        email: "",
        address: "",
        state: "Maharashtra",
        state_code: "27",
        gstin: "",
        opening_balance_rupees: "0",
        credit_limit_rupees: "100000",
        notes: "",
      })
      setFormError(null)
    },
    onError: (err: any) => {
      setFormError(err.message || "Failed to create customer")
    },
  })

  // Mutation: Record Payment
  const paymentMutation = useMutation({
    mutationFn: (data: { customer_id: number; amount_paise: number; payment_mode: string; reference_number?: string; notes?: string }) =>
      api.recordPayment(data),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["customers"] })
      queryClient.invalidateQueries({ queryKey: ["customer-details", selectedCustomerId] })
      queryClient.invalidateQueries({ queryKey: ["dashboard-metrics"] })
      queryClient.invalidateQueries({ queryKey: ["ledger-transactions"] })
      setIsPaymentModalOpen(false)
      setPaymentAmountRupees("")
      setPaymentRef("")
      setPaymentNotes("")
      setPaymentError(null)
    },
    onError: (err: any) => {
      setPaymentError(err.message || "Failed to record payment")
    },
  })

  const handleCreateCustomer = (e: React.FormEvent) => {
    e.preventDefault()
    if (!formData.name.trim()) {
      setFormError("Customer name is required")
      return
    }
    const openingPaise = Math.round(parseFloat(formData.opening_balance_rupees || "0") * 100)
    const limitPaise = Math.round(parseFloat(formData.credit_limit_rupees || "0") * 100)

    createMutation.mutate({
      name: formData.name.trim(),
      phone: formData.phone.trim() || null,
      email: formData.email.trim() || null,
      address: formData.address.trim() || null,
      state: formData.state.trim() || "Maharashtra",
      state_code: formData.state_code.trim() || "27",
      gstin: formData.gstin.trim() || null,
      opening_balance_paise: openingPaise,
      credit_limit_paise: limitPaise,
      notes: formData.notes.trim() || null,
    })
  }

  const handleRecordPayment = (e: React.FormEvent) => {
    e.preventDefault()
    if (!paymentCustomer) return
    const amountFloat = parseFloat(paymentAmountRupees)
    if (isNaN(amountFloat) || amountFloat <= 0) {
      setPaymentError("Please enter a valid payment amount greater than ₹0")
      return
    }
    const amountPaise = Math.round(amountFloat * 100)

    paymentMutation.mutate({
      customer_id: paymentCustomer.id,
      amount_paise: amountPaise,
      payment_mode: paymentMode,
      reference_number: paymentRef.trim() || undefined,
      notes: paymentNotes.trim() || undefined,
    })
  }

  // Summary counts
  const totalReceivables = customers.reduce((acc, c) => {
    const bal = typeof c.current_balance_paise === "string" ? parseInt(c.current_balance_paise, 10) : c.current_balance_paise
    return bal > 0 ? acc + bal : acc
  }, 0)

  const totalAdvances = customers.reduce((acc, c) => {
    const bal = typeof c.current_balance_paise === "string" ? parseInt(c.current_balance_paise, 10) : c.current_balance_paise
    return bal < 0 ? acc + Math.abs(bal) : acc
  }, 0)

  const debtorsCount = customers.filter(
    (c) => (typeof c.current_balance_paise === "string" ? parseInt(c.current_balance_paise, 10) : c.current_balance_paise) > 0
  ).length

  return (
    <div className="space-y-6 max-w-7xl mx-auto">
      {/* Top Metric Cards */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <div className="p-4 rounded-xl bg-white border border-[#E5E2DA] shadow-sm flex items-center justify-between">
          <div>
            <p className="text-[11px] font-semibold tracking-wider text-[#66706B] uppercase">Total Customers</p>
            <p className="text-2xl font-bold text-[#1F2421] mt-1">{customers.length}</p>
          </div>
          <div className="w-10 h-10 rounded-lg bg-[#2D5A43]/10 text-[#2D5A43] flex items-center justify-center">
            <Users className="w-5 h-5" />
          </div>
        </div>

        <div className="p-4 rounded-xl bg-white border border-[#E5E2DA] shadow-sm flex items-center justify-between">
          <div>
            <p className="text-[11px] font-semibold tracking-wider text-[#A05E28] uppercase">Receivables (Debtors)</p>
            <p className="text-2xl font-bold text-[#A05E28] mt-1">{formatPaise(totalReceivables)}</p>
            <p className="text-[11px] text-[#66706B] mt-0.5">{debtorsCount} outstanding accounts</p>
          </div>
          <div className="w-10 h-10 rounded-lg bg-[#FAF0E6] text-[#A05E28] flex items-center justify-center">
            <ArrowUpRight className="w-5 h-5" />
          </div>
        </div>

        <div className="p-4 rounded-xl bg-white border border-[#E5E2DA] shadow-sm flex items-center justify-between">
          <div>
            <p className="text-[11px] font-semibold tracking-wider text-[#2D5A43] uppercase">Customer Advances</p>
            <p className="text-2xl font-bold text-[#2D5A43] mt-1">{formatPaise(totalAdvances)}</p>
            <p className="text-[11px] text-[#66706B] mt-0.5">Surplus credit held</p>
          </div>
          <div className="w-10 h-10 rounded-lg bg-[#EBF3EE] text-[#2D5A43] flex items-center justify-center">
            <ArrowDownLeft className="w-5 h-5" />
          </div>
        </div>

        <div className="p-4 rounded-xl bg-white border border-[#E5E2DA] shadow-sm flex items-center justify-between">
          <div>
            <p className="text-[11px] font-semibold tracking-wider text-[#66706B] uppercase">Accounting Rule</p>
            <p className="text-xs text-[#1F2421] font-medium mt-1">Debits: Customer owes</p>
            <p className="text-[11px] text-[#66706B] mt-0.5">Credits: Customer paid</p>
          </div>
          <div className="w-10 h-10 rounded-lg bg-gray-100 text-gray-600 flex items-center justify-center">
            <CheckCircle className="w-5 h-5" />
          </div>
        </div>
      </div>

      {/* Action Bar & Filters */}
      <div className="flex flex-col sm:flex-row items-stretch sm:items-center justify-between gap-4 bg-white p-4 rounded-xl border border-[#E5E2DA] shadow-sm">
        {/* Left: Tabs */}
        <div className="flex items-center gap-1.5 p-1 bg-[#F8F7F4] rounded-lg border border-[#E5E2DA] overflow-x-auto">
          <button
            onClick={() => setActiveTab("all")}
            className={cn(
              "px-3 py-1.5 rounded-md text-xs font-medium transition-all shrink-0",
              activeTab === "all"
                ? "bg-white text-[#1F2421] shadow-sm"
                : "text-[#66706B] hover:text-[#1F2421]"
            )}
          >
            All Customers ({customers.length})
          </button>
          <button
            onClick={() => setActiveTab("debtors")}
            className={cn(
              "px-3 py-1.5 rounded-md text-xs font-medium transition-all shrink-0 flex items-center gap-1.5",
              activeTab === "debtors"
                ? "bg-white text-[#A05E28] shadow-sm font-semibold"
                : "text-[#66706B] hover:text-[#A05E28]"
            )}
          >
            <span className="w-2 h-2 rounded-full bg-[#A05E28]" />
            Debtors (Receivables)
          </button>
          <button
            onClick={() => setActiveTab("advances")}
            className={cn(
              "px-3 py-1.5 rounded-md text-xs font-medium transition-all shrink-0 flex items-center gap-1.5",
              activeTab === "advances"
                ? "bg-white text-[#2D5A43] shadow-sm font-semibold"
                : "text-[#66706B] hover:text-[#2D5A43]"
            )}
          >
            <span className="w-2 h-2 rounded-full bg-[#2D5A43]" />
            Advances (Credits)
          </button>
          <button
            onClick={() => setActiveTab("settled")}
            className={cn(
              "px-3 py-1.5 rounded-md text-xs font-medium transition-all shrink-0",
              activeTab === "settled"
                ? "bg-white text-[#1F2421] shadow-sm"
                : "text-[#66706B] hover:text-[#1F2421]"
            )}
          >
            Settled (₹0.00)
          </button>
        </div>

        {/* Right: Search & Create */}
        <div className="flex items-center gap-3">
          <div className="relative flex-1 sm:w-64">
            <Search className="w-4 h-4 text-[#66706B] absolute left-3 top-2.5" />
            <input
              type="text"
              placeholder="Search name, phone, GSTIN..."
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
            onClick={() => setIsAddModalOpen(true)}
            className="flex items-center gap-1.5 px-3.5 py-2 rounded-lg bg-[#2D5A43] text-white text-xs font-semibold hover:bg-[#244735] transition-colors shadow-sm shrink-0"
          >
            <UserPlus className="w-4 h-4" />
            <span>Add Customer</span>
          </button>
        </div>
      </div>

      {/* Customer Directory Table */}
      <div className="bg-white rounded-xl border border-[#E5E2DA] shadow-sm overflow-hidden">
        {isLoading ? (
          <div className="p-12 text-center text-xs text-[#66706B] flex flex-col items-center justify-center gap-2">
            <RefreshCw className="w-5 h-5 animate-spin text-[#2D5A43]" />
            <span>Loading customer accounts from PostgreSQL...</span>
          </div>
        ) : customers.length === 0 ? (
          <div className="p-12 text-center">
            <Users className="w-10 h-10 text-[#66706B]/40 mx-auto mb-2" />
            <p className="text-sm font-semibold text-[#1F2421]">No customers found</p>
            <p className="text-xs text-[#66706B] mt-1">
              {searchTerm ? "Try adjusting your search criteria" : "Click 'Add Customer' above to create your first client"}
            </p>
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left border-collapse text-xs">
              <thead>
                <tr className="border-b border-[#E5E2DA] bg-[#F8F7F4] text-[#66706B] font-semibold uppercase tracking-wider text-[11px]">
                  <th className="py-3 px-4">Customer Details</th>
                  <th className="py-3 px-4">Contact</th>
                  <th className="py-3 px-4">GSTIN & State</th>
                  <th className="py-3 px-4">Invoices</th>
                  <th className="py-3 px-4 text-right">Current Balance</th>
                  <th className="py-3 px-4 text-center">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[#E5E2DA]">
                {customers.map((c) => {
                  const balancePaise =
                    typeof c.current_balance_paise === "string"
                      ? parseInt(c.current_balance_paise, 10)
                      : c.current_balance_paise

                  const isDebtor = balancePaise > 0
                  const isAdvance = balancePaise < 0
                  const isZero = balancePaise === 0

                  return (
                    <tr key={c.id} className="hover:bg-[#F8F7F4]/60 transition-colors">
                      <td className="py-3 px-4">
                        <div className="font-semibold text-[#1F2421] text-sm">{c.name}</div>
                        {c.address && (
                          <div className="text-[11px] text-[#66706B] flex items-center gap-1 mt-0.5 truncate max-w-xs">
                            <MapPin className="w-3 h-3 shrink-0" />
                            <span className="truncate">{c.address}</span>
                          </div>
                        )}
                      </td>

                      <td className="py-3 px-4">
                        {c.phone ? (
                          <div className="text-[#1F2421] flex items-center gap-1 font-mono text-[11px]">
                            <Phone className="w-3 h-3 text-[#66706B]" />
                            {c.phone}
                          </div>
                        ) : (
                          <span className="text-[#66706B] italic">—</span>
                        )}
                        {c.email && (
                          <div className="text-[#66706B] text-[11px] flex items-center gap-1 mt-0.5">
                            <Mail className="w-3 h-3" />
                            {c.email}
                          </div>
                        )}
                      </td>

                      <td className="py-3 px-4">
                        <div className="font-mono text-[11px] font-medium text-[#1F2421]">
                          {c.gstin || <span className="text-[#66706B] font-sans italic">Unregistered</span>}
                        </div>
                        <div className="text-[11px] text-[#66706B] mt-0.5">
                          {c.state || "Maharashtra"} ({c.state_code || "27"})
                        </div>
                      </td>

                      <td className="py-3 px-4">
                        <div className="inline-flex items-center gap-1 px-2 py-0.5 rounded bg-gray-100 text-[#1F2421] font-medium text-[11px]">
                          <FileText className="w-3 h-3 text-[#66706B]" />
                          <span>{c.invoices_count || 0} Bills</span>
                        </div>
                      </td>

                      <td className="py-3 px-4 text-right">
                        <div
                          className={cn(
                            "inline-block font-mono font-bold text-sm px-2.5 py-1 rounded-md",
                            isDebtor && "bg-[#FAF0E6] text-[#A05E28]",
                            isAdvance && "bg-[#EBF3EE] text-[#2D5A43]",
                            isZero && "bg-gray-100 text-[#66706B]"
                          )}
                        >
                          {formatPaise(Math.abs(balancePaise))}
                        </div>
                        <div className="text-[10px] uppercase font-semibold tracking-wider mt-0.5">
                          {isDebtor && <span className="text-[#A05E28]">Receivable (Due)</span>}
                          {isAdvance && <span className="text-[#2D5A43]">Advance (Credit)</span>}
                          {isZero && <span className="text-[#66706B]">Settled</span>}
                        </div>
                      </td>

                      <td className="py-3 px-4 text-center">
                        <div className="flex items-center justify-center gap-1.5">
                          <button
                            onClick={() => setSelectedCustomerId(c.id)}
                            className="flex items-center gap-1 px-2.5 py-1.5 rounded-lg border border-[#E5E2DA] hover:bg-[#F8F7F4] text-[#1F2421] font-medium text-xs transition-colors"
                            title="View statement & ledger drawer"
                          >
                            <Eye className="w-3.5 h-3.5 text-[#2D5A43]" />
                            <span>Ledger</span>
                          </button>

                          <button
                            onClick={() => {
                              setPaymentCustomer(c)
                              setIsPaymentModalOpen(true)
                            }}
                            className="flex items-center gap-1 px-2.5 py-1.5 rounded-lg bg-[#2D5A43]/10 hover:bg-[#2D5A43]/20 text-[#2D5A43] font-semibold text-xs transition-colors"
                            title="Record receipt / settlement payment"
                          >
                            <DollarSign className="w-3.5 h-3.5" />
                            <span>Payment</span>
                          </button>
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

      {/* Customer Details & Ledger Drawer */}
      {selectedCustomerId && (
        <div className="fixed inset-0 z-50 flex justify-end bg-black/40 backdrop-blur-sm animate-fade-in">
          <div className="w-full max-w-2xl bg-white h-full shadow-2xl flex flex-col animate-slide-left border-l border-[#E5E2DA]">
            {/* Drawer Header */}
            <div className="p-5 border-b border-[#E5E2DA] flex items-center justify-between bg-[#F8F7F4]">
              <div className="flex items-center gap-3">
                <div className="w-10 h-10 rounded-xl bg-[#2D5A43] text-white flex items-center justify-center font-bold text-base shadow-sm">
                  {customerDetails?.customer.name?.charAt(0) || "C"}
                </div>
                <div>
                  <h3 className="text-base font-bold text-[#1F2421]">
                    {customerDetails?.customer.name}
                  </h3>
                  <p className="text-xs text-[#66706B] flex items-center gap-2 mt-0.5">
                    {customerDetails?.customer.phone && (
                      <span className="flex items-center gap-1">
                        <Phone className="w-3 h-3" />
                        {customerDetails.customer.phone}
                      </span>
                    )}
                    {customerDetails?.customer.gstin && (
                      <span className="font-mono bg-white px-1.5 py-0.5 rounded border border-[#E5E2DA]">
                        {customerDetails.customer.gstin}
                      </span>
                    )}
                  </p>
                </div>
              </div>

              <div className="flex items-center gap-2">
                <button
                  onClick={() => {
                    if (customerDetails?.customer) {
                      setPaymentCustomer(customerDetails.customer)
                      setIsPaymentModalOpen(true)
                    }
                  }}
                  className="px-3 py-1.5 rounded-lg bg-[#2D5A43] text-white text-xs font-semibold hover:bg-[#244735] transition-colors shadow-sm flex items-center gap-1.5"
                >
                  <DollarSign className="w-3.5 h-3.5" />
                  <span>Receive Payment</span>
                </button>
                <button
                  onClick={() => setSelectedCustomerId(null)}
                  className="p-2 rounded-lg hover:bg-gray-200 text-[#66706B] transition-colors"
                >
                  <X className="w-5 h-5" />
                </button>
              </div>
            </div>

            {/* Drawer Content */}
            <div className="flex-1 overflow-y-auto p-6 space-y-6">
              {isLoadingDetails ? (
                <div className="py-12 text-center text-xs text-[#66706B] flex flex-col items-center justify-center gap-2">
                  <RefreshCw className="w-5 h-5 animate-spin text-[#2D5A43]" />
                  <span>Loading ledger records from database...</span>
                </div>
              ) : customerDetails ? (
                <>
                  {/* Balance Summary Card */}
                  <div className="p-4 rounded-xl bg-[#F8F7F4] border border-[#E5E2DA] flex items-center justify-between">
                    <div>
                      <p className="text-xs text-[#66706B] font-medium">Authoritative Balance</p>
                      <p className="text-2xl font-bold font-mono text-[#1F2421] mt-1">
                        {formatPaise(customerDetails.customer.current_balance_paise)}
                      </p>
                      <p className="text-[11px] text-[#66706B] mt-0.5">
                        Credit Limit: {formatPaise(customerDetails.customer.credit_limit_paise)}
                      </p>
                    </div>

                    <div className="text-right">
                      <span
                        className={cn(
                          "px-3 py-1.5 rounded-full text-xs font-bold font-mono inline-block",
                          Number(customerDetails.customer.current_balance_paise) > 0
                            ? "bg-[#FAF0E6] text-[#A05E28]"
                            : Number(customerDetails.customer.current_balance_paise) < 0
                            ? "bg-[#EBF3EE] text-[#2D5A43]"
                            : "bg-gray-100 text-gray-700"
                        )}
                      >
                        {Number(customerDetails.customer.current_balance_paise) > 0
                          ? "DEBTOR / DUE"
                          : Number(customerDetails.customer.current_balance_paise) < 0
                          ? "CREDIT / ADVANCE"
                          : "SETTLED"}
                      </span>
                    </div>
                  </div>

                  {/* Customer Info Grid */}
                  <div className="grid grid-cols-2 gap-3 text-xs bg-white p-4 rounded-xl border border-[#E5E2DA]">
                    <div>
                      <span className="text-[#66706B] block">Billing Address</span>
                      <span className="text-[#1F2421] font-medium mt-0.5 block">
                        {customerDetails.customer.address || "None specified"}
                      </span>
                    </div>
                    <div>
                      <span className="text-[#66706B] block">Place of Supply</span>
                      <span className="text-[#1F2421] font-medium mt-0.5 block">
                        {customerDetails.customer.state} ({customerDetails.customer.state_code})
                      </span>
                    </div>
                  </div>

                  {/* Ledger Transactions History */}
                  <div>
                    <h4 className="text-xs font-bold uppercase tracking-wider text-[#1F2421] mb-3 flex items-center gap-1.5">
                      <Clock className="w-3.5 h-3.5 text-[#2D5A43]" />
                      <span>Ledger Transactions (Double-Entry Statement)</span>
                    </h4>

                    {customerDetails.transactions.length === 0 ? (
                      <p className="text-xs text-[#66706B] italic py-4 text-center bg-[#F8F7F4] rounded-lg">
                        No transactions recorded for this account.
                      </p>
                    ) : (
                      <div className="border border-[#E5E2DA] rounded-xl overflow-hidden">
                        <table className="w-full text-left text-xs">
                          <thead>
                            <tr className="bg-[#F8F7F4] border-b border-[#E5E2DA] text-[#66706B] font-semibold text-[11px]">
                              <th className="py-2.5 px-3">Date</th>
                              <th className="py-2.5 px-3">Description & Type</th>
                              <th className="py-2.5 px-3 text-right">Debit (+)</th>
                              <th className="py-2.5 px-3 text-right">Credit (-)</th>
                              <th className="py-2.5 px-3 text-right">Balance</th>
                            </tr>
                          </thead>
                          <tbody className="divide-y divide-[#E5E2DA]">
                            {customerDetails.transactions.map((tx) => (
                              <tr key={tx.id} className="hover:bg-gray-50/50">
                                <td className="py-2.5 px-3 text-[11px] text-[#66706B]">
                                  {new Date(tx.transaction_date).toLocaleDateString("en-IN", {
                                    day: "2-digit",
                                    month: "short",
                                    year: "numeric",
                                  })}
                                </td>
                                <td className="py-2.5 px-3">
                                  <div className="font-medium text-[#1F2421]">{tx.description}</div>
                                  <span className="text-[10px] text-[#66706B] uppercase font-mono">
                                    {tx.reference_type} {tx.reference_id ? `#${tx.reference_id}` : ""}
                                  </span>
                                </td>
                                <td className="py-2.5 px-3 text-right font-mono font-medium text-[#A05E28]">
                                  {tx.transaction_type === "DEBIT" ? formatPaise(tx.amount_paise) : "—"}
                                </td>
                                <td className="py-2.5 px-3 text-right font-mono font-medium text-[#2D5A43]">
                                  {tx.transaction_type === "CREDIT" ? formatPaise(tx.amount_paise) : "—"}
                                </td>
                                <td className="py-2.5 px-3 text-right font-mono font-semibold text-[#1F2421]">
                                  {formatPaise(tx.running_balance_paise)}
                                </td>
                              </tr>
                            ))}
                          </tbody>
                        </table>
                      </div>
                    )}
                  </div>

                  {/* Invoices List */}
                  <div>
                    <h4 className="text-xs font-bold uppercase tracking-wider text-[#1F2421] mb-3 flex items-center gap-1.5">
                      <FileText className="w-3.5 h-3.5 text-[#2D5A43]" />
                      <span>Issued Invoices ({customerDetails.invoices.length})</span>
                    </h4>

                    {customerDetails.invoices.length === 0 ? (
                      <p className="text-xs text-[#66706B] italic py-4 text-center bg-[#F8F7F4] rounded-lg">
                        No invoices generated for this client yet.
                      </p>
                    ) : (
                      <div className="border border-[#E5E2DA] rounded-xl overflow-hidden divide-y divide-[#E5E2DA]">
                        {customerDetails.invoices.map((inv) => (
                          <div key={inv.id} className="p-3 flex items-center justify-between hover:bg-gray-50/50">
                            <div>
                              <div className="font-semibold text-xs text-[#1F2421]">
                                {inv.invoice_number}
                              </div>
                              <div className="text-[11px] text-[#66706B]">
                                {new Date(inv.invoice_date).toLocaleDateString("en-IN", {
                                  day: "2-digit",
                                  month: "short",
                                  year: "numeric",
                                })}
                              </div>
                            </div>

                            <div className="text-right">
                              <div className="font-mono font-semibold text-xs text-[#1F2421]">
                                {formatPaise(inv.total_amount_paise)}
                              </div>
                              <span
                                className={cn(
                                  "text-[10px] font-semibold px-2 py-0.5 rounded-full inline-block mt-0.5",
                                  inv.status === "PAID" && "bg-emerald-100 text-emerald-800",
                                  inv.status === "PARTIAL" && "bg-amber-100 text-amber-800",
                                  inv.status === "ISSUED" && "bg-blue-100 text-blue-800",
                                  inv.status === "CANCELLED" && "bg-rose-100 text-rose-800"
                                )}
                              >
                                {inv.status}
                              </span>
                            </div>
                          </div>
                        ))}
                      </div>
                    )}
                  </div>
                </>
              ) : null}
            </div>
          </div>
        </div>
      )}

      {/* Add Customer Modal */}
      {isAddModalOpen && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 backdrop-blur-sm p-4">
          <div className="bg-white rounded-2xl shadow-2xl max-w-lg w-full overflow-hidden border border-[#E5E2DA] animate-scale-up">
            <div className="px-6 py-4 bg-[#F8F7F4] border-b border-[#E5E2DA] flex items-center justify-between">
              <div className="flex items-center gap-2">
                <UserPlus className="w-5 h-5 text-[#2D5A43]" />
                <h3 className="text-sm font-bold text-[#1F2421]">Register New Customer</h3>
              </div>
              <button
                onClick={() => {
                  setIsAddModalOpen(false)
                  setFormError(null)
                }}
                className="p-1 rounded-lg hover:bg-gray-200 text-[#66706B] transition-colors"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            <form onSubmit={handleCreateCustomer} className="p-6 space-y-4">
              {formError && (
                <div className="p-3 rounded-lg bg-rose-50 border border-rose-200 text-xs text-rose-700 flex items-center gap-2">
                  <AlertCircle className="w-4 h-4 shrink-0" />
                  <span>{formError}</span>
                </div>
              )}

              <div>
                <label className="block text-xs font-semibold text-[#1F2421] mb-1">
                  Customer / Business Legal Name *
                </label>
                <input
                  type="text"
                  required
                  placeholder="e.g., Precision Molds & Dies Pvt Ltd"
                  value={formData.name}
                  onChange={(e) => setFormData({ ...formData, name: e.target.value })}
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
                    placeholder="e.g., 9820011223"
                    value={formData.phone}
                    onChange={(e) => setFormData({ ...formData, phone: e.target.value })}
                    className="w-full px-3 py-2 bg-[#F8F7F4] border border-[#E5E2DA] rounded-lg text-xs focus:bg-white focus:outline-none focus:border-[#2D5A43]"
                  />
                </div>
                <div>
                  <label className="block text-xs font-semibold text-[#1F2421] mb-1">
                    Email Address
                  </label>
                  <input
                    type="email"
                    placeholder="accounts@example.com"
                    value={formData.email}
                    onChange={(e) => setFormData({ ...formData, email: e.target.value })}
                    className="w-full px-3 py-2 bg-[#F8F7F4] border border-[#E5E2DA] rounded-lg text-xs focus:bg-white focus:outline-none focus:border-[#2D5A43]"
                  />
                </div>
              </div>

              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-semibold text-[#1F2421] mb-1">
                    GSTIN (15 Digits)
                  </label>
                  <input
                    type="text"
                    maxLength={15}
                    placeholder="27ABCDE1234F1Z5"
                    value={formData.gstin}
                    onChange={(e) => setFormData({ ...formData, gstin: e.target.value.toUpperCase() })}
                    className="w-full px-3 py-2 bg-[#F8F7F4] border border-[#E5E2DA] rounded-lg text-xs font-mono uppercase focus:bg-white focus:outline-none focus:border-[#2D5A43]"
                  />
                </div>
                <div>
                  <label className="block text-xs font-semibold text-[#1F2421] mb-1">
                    State & Code
                  </label>
                  <input
                    type="text"
                    placeholder="Maharashtra (27)"
                    value={formData.state}
                    onChange={(e) => setFormData({ ...formData, state: e.target.value })}
                    className="w-full px-3 py-2 bg-[#F8F7F4] border border-[#E5E2DA] rounded-lg text-xs focus:bg-white focus:outline-none focus:border-[#2D5A43]"
                  />
                </div>
              </div>

              <div>
                <label className="block text-xs font-semibold text-[#1F2421] mb-1">
                  Billing & Delivery Address
                </label>
                <textarea
                  rows={2}
                  placeholder="Plot 42, MIDC Bhosari, Pune - 411026"
                  value={formData.address}
                  onChange={(e) => setFormData({ ...formData, address: e.target.value })}
                  className="w-full px-3 py-2 bg-[#F8F7F4] border border-[#E5E2DA] rounded-lg text-xs focus:bg-white focus:outline-none focus:border-[#2D5A43]"
                />
              </div>

              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-semibold text-[#1F2421] mb-1">
                    Opening Balance (₹)
                  </label>
                  <input
                    type="number"
                    step="0.01"
                    placeholder="0.00 (+ for Due, - for Advance)"
                    value={formData.opening_balance_rupees}
                    onChange={(e) => setFormData({ ...formData, opening_balance_rupees: e.target.value })}
                    className="w-full px-3 py-2 bg-[#F8F7F4] border border-[#E5E2DA] rounded-lg text-xs font-mono focus:bg-white focus:outline-none focus:border-[#2D5A43]"
                  />
                  <p className="text-[10px] text-[#66706B] mt-1">
                    Positive = Customer owes; Negative = Advance
                  </p>
                </div>
                <div>
                  <label className="block text-xs font-semibold text-[#1F2421] mb-1">
                    Credit Limit (₹)
                  </label>
                  <input
                    type="number"
                    step="1"
                    placeholder="100000"
                    value={formData.credit_limit_rupees}
                    onChange={(e) => setFormData({ ...formData, credit_limit_rupees: e.target.value })}
                    className="w-full px-3 py-2 bg-[#F8F7F4] border border-[#E5E2DA] rounded-lg text-xs font-mono focus:bg-white focus:outline-none focus:border-[#2D5A43]"
                  />
                </div>
              </div>

              <div className="pt-3 border-t border-[#E5E2DA] flex items-center justify-end gap-2">
                <button
                  type="button"
                  onClick={() => setIsAddModalOpen(false)}
                  className="px-4 py-2 rounded-lg border border-[#E5E2DA] hover:bg-[#F8F7F4] text-xs font-medium text-[#1F2421] transition-colors"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={createMutation.isPending}
                  className="px-4 py-2 rounded-lg bg-[#2D5A43] text-white text-xs font-semibold hover:bg-[#244735] transition-colors disabled:opacity-50 flex items-center gap-1.5"
                >
                  {createMutation.isPending && <RefreshCw className="w-3.5 h-3.5 animate-spin" />}
                  <span>Save to PostgreSQL</span>
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Quick Record Payment Modal */}
      {isPaymentModalOpen && paymentCustomer && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 backdrop-blur-sm p-4">
          <div className="bg-white rounded-2xl shadow-2xl max-w-md w-full overflow-hidden border border-[#E5E2DA] animate-scale-up">
            <div className="px-6 py-4 bg-[#F8F7F4] border-b border-[#E5E2DA] flex items-center justify-between">
              <div>
                <h3 className="text-sm font-bold text-[#1F2421]">Record Customer Payment</h3>
                <p className="text-xs text-[#66706B] mt-0.5">
                  Crediting account of <strong>{paymentCustomer.name}</strong>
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
                  <AlertCircle className="w-4 h-4 shrink-0" />
                  <span>{paymentError}</span>
                </div>
              )}

              {/* Current balance indicator */}
              <div className="p-3 rounded-lg bg-[#F8F7F4] border border-[#E5E2DA] flex items-center justify-between text-xs">
                <span className="text-[#66706B]">Current Balance:</span>
                <span className="font-mono font-bold text-sm text-[#1F2421]">
                  {formatPaise(paymentCustomer.current_balance_paise)}
                </span>
              </div>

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
                    <option value="UPI">UPI / GPay / PhonePe</option>
                    <option value="NEFT">Bank Transfer (NEFT/RTGS)</option>
                    <option value="CHEQUE">Cheque</option>
                    <option value="CASH">Cash</option>
                  </select>
                </div>

                <div>
                  <label className="block text-xs font-semibold text-[#1F2421] mb-1">
                    UTR / Cheque / Ref #
                  </label>
                  <input
                    type="text"
                    placeholder="e.g., UTR19827364"
                    value={paymentRef}
                    onChange={(e) => setPaymentRef(e.target.value)}
                    className="w-full px-3 py-2 bg-[#F8F7F4] border border-[#E5E2DA] rounded-lg text-xs font-mono focus:bg-white focus:outline-none focus:border-[#2D5A43]"
                  />
                </div>
              </div>

              <div>
                <label className="block text-xs font-semibold text-[#1F2421] mb-1">
                  Accounting Notes / Remark
                </label>
                <input
                  type="text"
                  placeholder="e.g., Part payment against inv #IMS-2024-001"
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
    </div>
  )
}
