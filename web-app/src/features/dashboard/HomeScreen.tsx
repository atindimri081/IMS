import React from "react"
import { useQuery } from "@tanstack/react-query"
import {
  TrendingUp,
  Package,
  AlertTriangle,
  Receipt,
  Users,
  Plus,
  ArrowRight,
  CheckCircle,
  FileText,
  CreditCard,
} from "lucide-react"
import { api, formatPaise, type DashboardMetrics } from "../../lib/api"
import type { NavSection } from "../../components/layout/Sidebar"

interface HomeScreenProps {
  onNavigate: (section: NavSection) => void
}

export const HomeScreen: React.FC<HomeScreenProps> = ({
  onNavigate,
}) => {
  const { data: metrics, isLoading, isError, refetch } = useQuery<DashboardMetrics>({
    queryKey: ["dashboard-metrics"],
    queryFn: api.getMetrics,
    refetchInterval: 15000,
  })

  if (isLoading) {
    return (
      <div className="flex items-center justify-center min-h-[400px]">
        <div className="flex flex-col items-center gap-3 text-sm text-[#5A655F]">
          <div className="w-8 h-8 border-2 border-[#2D5A43] border-t-transparent rounded-full animate-spin" />
          <span>Loading live business ledger from PostgreSQL...</span>
        </div>
      </div>
    )
  }

  if (isError || !metrics) {
    return (
      <div className="p-8 max-w-xl mx-auto text-center rounded-xl bg-white border border-red-200 shadow-sm mt-8">
        <AlertTriangle className="w-10 h-10 text-red-500 mx-auto mb-3" />
        <h3 className="text-base font-semibold text-[#1F2421]">Unable to connect to Node/PostgreSQL Backend</h3>
        <p className="text-xs text-[#5A655F] mt-1 mb-4">
          Ensure the Node Express server is running on port 5001 and connected to ims_db.
        </p>
        <button
          onClick={() => refetch()}
          className="px-4 py-2 bg-[#2D5A43] text-white text-xs font-medium rounded-lg hover:bg-[#1E3F2F] transition-colors"
        >
          Retry Connection
        </button>
      </div>
    )
  }

  return (
    <div className="space-y-6 max-w-6xl pb-12">
      {/* Top Banner: Low Stock Alert if any */}
      {metrics.lowStockCount > 0 && (
        <div className="p-4 rounded-xl bg-amber-50 border border-amber-200/80 flex items-center justify-between shadow-xs">
          <div className="flex items-center gap-3">
            <div className="w-9 h-9 rounded-lg bg-amber-100 flex items-center justify-center text-amber-800">
              <AlertTriangle className="w-5 h-5" />
            </div>
            <div>
              <h4 className="text-xs font-semibold text-amber-900">
                {metrics.lowStockCount} product{metrics.lowStockCount > 1 ? "s" : ""} below minimum stock threshold
              </h4>
              <p className="text-[11px] text-amber-700 mt-0.5">
                Certain variants require immediate restocking to satisfy active orders.
              </p>
            </div>
          </div>
          <button
            onClick={() => onNavigate("inventory")}
            className="flex items-center gap-1 text-xs font-semibold text-amber-900 hover:text-amber-950 px-3 py-1.5 rounded-lg bg-amber-100/70 hover:bg-amber-100 transition-colors"
          >
            <span>Review Items</span>
            <ArrowRight className="w-3.5 h-3.5" />
          </button>
        </div>
      )}

      {/* Primary KPI Grid */}
      <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-4">
        {/* Receivables Card */}
        <div
          onClick={() => onNavigate("customers")}
          className="p-5 rounded-xl bg-white border border-[#E5E2DA] hover:border-[#2D5A43]/50 transition-all cursor-pointer shadow-xs hover:shadow-md group"
        >
          <div className="flex items-center justify-between">
            <span className="text-xs font-semibold uppercase tracking-wider text-[#5A655F]">
              Total Receivables
            </span>
            <div className="w-8 h-8 rounded-lg bg-[#2D5A43]/10 text-[#2D5A43] flex items-center justify-center group-hover:scale-105 transition-transform">
              <TrendingUp className="w-4 h-4" />
            </div>
          </div>
          <div className="mt-3">
            <div className="text-2xl font-bold text-[#1F2421]">
              {formatPaise(metrics.totalReceivablesPaise)}
            </div>
            <p className="text-[11px] text-[#5A655F] mt-1 flex items-center justify-between">
              <span>Customer Debtor Balances</span>
              {metrics.totalAdvancesPaise > 0 && (
                <span className="text-emerald-700 font-medium">
                  {formatPaise(metrics.totalAdvancesPaise)} Adv
                </span>
              )}
            </p>
          </div>
        </div>

        {/* Active Customers */}
        <div
          onClick={() => onNavigate("customers")}
          className="p-5 rounded-xl bg-white border border-[#E5E2DA] hover:border-[#2D5A43]/50 transition-all cursor-pointer shadow-xs hover:shadow-md group"
        >
          <div className="flex items-center justify-between">
            <span className="text-xs font-semibold uppercase tracking-wider text-[#5A655F]">
              Customer Accounts
            </span>
            <div className="w-8 h-8 rounded-lg bg-[#2D5A43]/10 text-[#2D5A43] flex items-center justify-center group-hover:scale-105 transition-transform">
              <Users className="w-4 h-4" />
            </div>
          </div>
          <div className="mt-3">
            <div className="text-2xl font-bold text-[#1F2421]">
              {metrics.customersCount}
            </div>
            <p className="text-[11px] text-[#5A655F] mt-1">
              Active ledger client directories
            </p>
          </div>
        </div>

        {/* Inventory Items Card */}
        <div
          onClick={() => onNavigate("inventory")}
          className="p-5 rounded-xl bg-white border border-[#E5E2DA] hover:border-[#2D5A43]/50 transition-all cursor-pointer shadow-xs hover:shadow-md group"
        >
          <div className="flex items-center justify-between">
            <span className="text-xs font-semibold uppercase tracking-wider text-[#5A655F]">
              Catalog Variants
            </span>
            <div className="w-8 h-8 rounded-lg bg-[#2D5A43]/10 text-[#2D5A43] flex items-center justify-center group-hover:scale-105 transition-transform">
              <Package className="w-4 h-4" />
            </div>
          </div>
          <div className="mt-3">
            <div className="text-2xl font-bold text-[#1F2421]">
              {metrics.itemsCount}
            </div>
            <p className="text-[11px] text-[#5A655F] mt-1 flex items-center gap-1.5">
              <span>Mould & Die Parts</span>
              {metrics.lowStockCount > 0 && (
                <span className="text-amber-700 bg-amber-100 px-1.5 py-0.2 rounded text-[10px] font-semibold">
                  {metrics.lowStockCount} Low
                </span>
              )}
            </p>
          </div>
        </div>

        {/* Total Invoiced */}
        <div
          onClick={() => onNavigate("invoices")}
          className="p-5 rounded-xl bg-white border border-[#E5E2DA] hover:border-[#2D5A43]/50 transition-all cursor-pointer shadow-xs hover:shadow-md group"
        >
          <div className="flex items-center justify-between">
            <span className="text-xs font-semibold uppercase tracking-wider text-[#5A655F]">
              Invoiced Total
            </span>
            <div className="w-8 h-8 rounded-lg bg-[#2D5A43]/10 text-[#2D5A43] flex items-center justify-center group-hover:scale-105 transition-transform">
              <Receipt className="w-4 h-4" />
            </div>
          </div>
          <div className="mt-3">
            <div className="text-2xl font-bold text-[#1F2421]">
              {formatPaise(metrics.totalInvoicedPaise)}
            </div>
            <p className="text-[11px] text-[#5A655F] mt-1">
              {metrics.invoicesCount} billed transactions
            </p>
          </div>
        </div>
      </div>

      {/* Quick Action Tiles */}
      <div className="p-6 rounded-xl bg-white border border-[#E5E2DA] shadow-xs">
        <h3 className="text-xs font-semibold uppercase tracking-wider text-[#5A655F] mb-4">
          Quick Business Operations
        </h3>
        <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
          <button
            onClick={() => onNavigate("invoices")}
            className="flex flex-col items-center text-center p-4 rounded-xl border border-[#E5E2DA] bg-[#F8F7F4] hover:bg-[#EBF3EE] hover:border-[#2D5A43] transition-all group"
          >
            <div className="w-10 h-10 rounded-lg bg-white border border-[#E5E2DA] flex items-center justify-center text-[#2D5A43] shadow-xs group-hover:scale-105 transition-transform mb-2">
              <FileText className="w-5 h-5" />
            </div>
            <span className="text-xs font-semibold text-[#1F2421]">New Tax Invoice</span>
            <span className="text-[10px] text-[#5A655F] mt-0.5">Author bill & deduct stock</span>
          </button>

          <button
            onClick={() => onNavigate("ledger")}
            className="flex flex-col items-center text-center p-4 rounded-xl border border-[#E5E2DA] bg-[#F8F7F4] hover:bg-[#EBF3EE] hover:border-[#2D5A43] transition-all group"
          >
            <div className="w-10 h-10 rounded-lg bg-white border border-[#E5E2DA] flex items-center justify-center text-[#2D5A43] shadow-xs group-hover:scale-105 transition-transform mb-2">
              <CreditCard className="w-5 h-5" />
            </div>
            <span className="text-xs font-semibold text-[#1F2421]">Record Payment</span>
            <span className="text-[10px] text-[#5A655F] mt-0.5">Credit customer subledger</span>
          </button>

          <button
            onClick={() => onNavigate("inventory")}
            className="flex flex-col items-center text-center p-4 rounded-xl border border-[#E5E2DA] bg-[#F8F7F4] hover:bg-[#EBF3EE] hover:border-[#2D5A43] transition-all group"
          >
            <div className="w-10 h-10 rounded-lg bg-white border border-[#E5E2DA] flex items-center justify-center text-[#2D5A43] shadow-xs group-hover:scale-105 transition-transform mb-2">
              <Plus className="w-5 h-5" />
            </div>
            <span className="text-xs font-semibold text-[#1F2421]">Add Product</span>
            <span className="text-[10px] text-[#5A655F] mt-0.5">Catalogue variant & prices</span>
          </button>

          <button
            onClick={() => onNavigate("customers")}
            className="flex flex-col items-center text-center p-4 rounded-xl border border-[#E5E2DA] bg-[#F8F7F4] hover:bg-[#EBF3EE] hover:border-[#2D5A43] transition-all group"
          >
            <div className="w-10 h-10 rounded-lg bg-white border border-[#E5E2DA] flex items-center justify-center text-[#2D5A43] shadow-xs group-hover:scale-105 transition-transform mb-2">
              <Users className="w-5 h-5" />
            </div>
            <span className="text-xs font-semibold text-[#1F2421]">Add Customer</span>
            <span className="text-[10px] text-[#5A655F] mt-0.5">Account & opening balance</span>
          </button>
        </div>
      </div>

      {/* Recent Ledger Transactions Table */}
      <div className="p-6 rounded-xl bg-white border border-[#E5E2DA] shadow-xs">
        <div className="flex items-center justify-between pb-4 border-b border-[#E5E2DA]">
          <div>
            <h3 className="text-sm font-semibold text-[#1F2421]">
              Recent Financial Transactions
            </h3>
            <p className="text-xs text-[#5A655F] mt-0.5">
              Live double-entry audit trail from PostgreSQL customer subledger
            </p>
          </div>
          <button
            onClick={() => onNavigate("ledger")}
            className="flex items-center gap-1.5 text-xs font-semibold text-[#2D5A43] hover:text-[#1E3F2F] transition-colors"
          >
            <span>View Full Subledger</span>
            <ArrowRight className="w-3.5 h-3.5" />
          </button>
        </div>

        {metrics.recentTransactions.length === 0 ? (
          <div className="text-center py-12">
            <CheckCircle className="w-10 h-10 text-[#5A655F]/40 mx-auto mb-2" />
            <p className="text-xs text-[#5A655F]">No recent ledger transactions recorded.</p>
          </div>
        ) : (
          <div className="overflow-x-auto mt-2">
            <table className="w-full text-left text-xs">
              <thead>
                <tr className="border-b border-[#E5E2DA] text-[#5A655F]">
                  <th className="py-2.5 font-semibold">Date</th>
                  <th className="py-2.5 font-semibold">Customer</th>
                  <th className="py-2.5 font-semibold">Description</th>
                  <th className="py-2.5 font-semibold">Reference</th>
                  <th className="py-2.5 font-semibold text-right">Amount</th>
                  <th className="py-2.5 font-semibold text-right">Running Balance</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[#E5E2DA]/60">
                {metrics.recentTransactions.map((tx) => {
                  const isCredit = tx.transaction_type === "CREDIT"
                  const dateStr = new Date(Number(tx.transaction_date)).toLocaleDateString("en-IN", {
                    day: "2-digit",
                    month: "short",
                    year: "numeric",
                  })

                  return (
                    <tr key={tx.id} className="hover:bg-[#F8F7F4] transition-colors">
                      <td className="py-3 font-mono text-[#5A655F]">{dateStr}</td>
                      <td className="py-3 font-medium text-[#1F2421]">{tx.customer_name}</td>
                      <td className="py-3 text-[#5A655F]">{tx.description}</td>
                      <td className="py-3">
                        <span className="px-2 py-0.5 rounded text-[10px] font-semibold bg-[#F0EFEA] text-[#5A655F]">
                          {tx.reference_type}
                        </span>
                      </td>
                      <td className={`py-3 text-right font-semibold font-mono ${isCredit ? "text-emerald-700" : "text-[#1F2421]"}`}>
                        {isCredit ? "- " : "+ "}
                        {formatPaise(tx.amount_paise)}
                      </td>
                      <td className="py-3 text-right font-mono font-medium text-[#5A655F]">
                        {formatPaise(tx.running_balance_paise)}
                      </td>
                    </tr>
                  )
                })}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  )
}
