import React, { useState } from "react"
import { useQuery } from "@tanstack/react-query"
import {
  TrendingUp,
  ShoppingBag,
  Package,
  AlertTriangle,
  Printer,
  RefreshCw,
  ArrowRight,
  CheckCircle2,
  Download,
} from "lucide-react"
import { api, formatPaise, formatQuantity } from "../../lib/api"
import { cn } from "../../lib/utils"
import {
  exportMonthlySalesToCsv,
  exportPurchasesToCsv,
  exportLowStockAlertsToCsv,
} from "../../lib/exportCsv"

interface ReportsScreenProps {
  onNavigateToPurchases?: () => void
}

export const ReportsScreen: React.FC<ReportsScreenProps> = ({ onNavigateToPurchases }) => {
  const [activeReportTab, setActiveReportTab] = useState<"sales" | "purchases" | "stock" | "alerts">("sales")

  const { data: reportData, isLoading, refetch, isRefetching } = useQuery({
    queryKey: ["reports-summary"],
    queryFn: () => api.getReports(),
  })

  const summary = reportData?.summary
  const monthlySales = reportData?.monthlySales || []
  const monthlyPurchases = reportData?.monthlyPurchases || []
  const lowStockAlerts = reportData?.lowStockAlerts || []

  const grossProfitPaise = (summary?.totalSalesPaise || 0) - (summary?.totalPurchasesPaise || 0)

  return (
    <div className="space-y-6 max-w-7xl mx-auto">
      {/* Top Metric Cards */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <div className="p-4 rounded-xl bg-white border border-[#E5E2DA] shadow-sm flex items-center justify-between">
          <div>
            <p className="text-[11px] font-semibold tracking-wider text-[#2D5A43] uppercase">Total Sales Billed</p>
            <p className="text-2xl font-bold text-[#2D5A43] mt-1">{formatPaise(summary?.totalSalesPaise)}</p>
            <p className="text-[11px] text-[#66706B] mt-0.5">
              GST: {formatPaise(summary?.totalGstSalesPaise)} | Non-GST: {formatPaise(summary?.totalNonGstSalesPaise)}
            </p>
          </div>
          <div className="w-10 h-10 rounded-lg bg-[#EBF3EE] text-[#2D5A43] flex items-center justify-center">
            <TrendingUp className="w-5 h-5" />
          </div>
        </div>

        <div className="p-4 rounded-xl bg-white border border-[#E5E2DA] shadow-sm flex items-center justify-between">
          <div>
            <p className="text-[11px] font-semibold tracking-wider text-[#1F2421] uppercase">Total Procurement</p>
            <p className="text-2xl font-bold text-[#1F2421] mt-1">{formatPaise(summary?.totalPurchasesPaise)}</p>
            <p className="text-[11px] text-[#66706B] mt-0.5">Net Margin: {formatPaise(grossProfitPaise)}</p>
          </div>
          <div className="w-10 h-10 rounded-lg bg-gray-100 text-[#1F2421] flex items-center justify-center">
            <ShoppingBag className="w-5 h-5" />
          </div>
        </div>

        <div className="p-4 rounded-xl bg-white border border-[#E5E2DA] shadow-sm flex items-center justify-between">
          <div>
            <p className="text-[11px] font-semibold tracking-wider text-emerald-800 uppercase">Stock Valuation (Cost)</p>
            <p className="text-2xl font-bold text-emerald-800 mt-1">{formatPaise(summary?.stockValuationCostPaise)}</p>
            <p className="text-[11px] text-[#66706B] mt-0.5">Retail: {formatPaise(summary?.stockValuationRetailPaise)}</p>
          </div>
          <div className="w-10 h-10 rounded-lg bg-emerald-50 text-emerald-800 flex items-center justify-center">
            <Package className="w-5 h-5" />
          </div>
        </div>

        <div className="p-4 rounded-xl bg-white border border-[#E5E2DA] shadow-sm flex items-center justify-between">
          <div>
            <p className="text-[11px] font-semibold tracking-wider text-[#A05E28] uppercase">Low Stock Alerts (&lt; 50 pcs)</p>
            <p className="text-2xl font-bold text-[#A05E28] mt-1">{summary?.lowStockAlertsCount || 0}</p>
            <p className="text-[11px] text-[#66706B] mt-0.5">Variants require restock</p>
          </div>
          <div className="w-10 h-10 rounded-lg bg-[#FAF0E6] text-[#A05E28] flex items-center justify-center">
            <AlertTriangle className="w-5 h-5" />
          </div>
        </div>
      </div>

      {/* Action Header & Tabs */}
      <div className="flex flex-col sm:flex-row items-stretch sm:items-center justify-between gap-4 bg-white p-4 rounded-xl border border-[#E5E2DA] shadow-sm">
        <div className="flex items-center gap-1.5 p-1 bg-[#F8F7F4] rounded-lg border border-[#E5E2DA] overflow-x-auto">
          <button
            onClick={() => setActiveReportTab("sales")}
            className={cn(
              "px-3 py-1.5 rounded-md text-xs font-medium transition-all shrink-0",
              activeReportTab === "sales"
                ? "bg-white text-[#1F2421] shadow-sm font-semibold"
                : "text-[#66706B] hover:text-[#1F2421]"
            )}
          >
            Monthly Sales (GST & Non-GST)
          </button>
          <button
            onClick={() => setActiveReportTab("purchases")}
            className={cn(
              "px-3 py-1.5 rounded-md text-xs font-medium transition-all shrink-0",
              activeReportTab === "purchases"
                ? "bg-white text-[#1F2421] shadow-sm font-semibold"
                : "text-[#66706B] hover:text-[#1F2421]"
            )}
          >
            Monthly Purchases Records
          </button>
          <button
            onClick={() => setActiveReportTab("stock")}
            className={cn(
              "px-3 py-1.5 rounded-md text-xs font-medium transition-all shrink-0",
              activeReportTab === "stock"
                ? "bg-white text-[#1F2421] shadow-sm font-semibold"
                : "text-[#66706B] hover:text-[#1F2421]"
            )}
          >
            Stock Valuation Summary
          </button>
          <button
            onClick={() => setActiveReportTab("alerts")}
            className={cn(
              "px-3 py-1.5 rounded-md text-xs font-medium transition-all shrink-0 flex items-center gap-1.5",
              activeReportTab === "alerts"
                ? "bg-white text-[#A05E28] shadow-sm font-semibold"
                : "text-[#66706B] hover:text-[#A05E28]"
            )}
          >
            <span className="w-2 h-2 rounded-full bg-[#A05E28]" />
            <span>Low Stock Restock Alerts ({lowStockAlerts.length})</span>
          </button>
        </div>

        <div className="flex items-center gap-2">
          <button
            onClick={() => refetch()}
            disabled={isRefetching}
            className="p-2 rounded-lg border border-[#E5E2DA] hover:bg-[#F8F7F4] text-[#66706B] transition-colors"
            title="Refresh reports"
          >
            <RefreshCw className={cn("w-4 h-4", isRefetching && "animate-spin")} />
          </button>

          <button
            onClick={() => {
              if (activeReportTab === "sales") exportMonthlySalesToCsv(monthlySales)
              else if (activeReportTab === "purchases") exportPurchasesToCsv(monthlyPurchases)
              else if (activeReportTab === "alerts") exportLowStockAlertsToCsv(lowStockAlerts)
            }}
            className="px-3.5 py-2 rounded-lg border border-[#E5E2DA] bg-white hover:bg-[#F8F7F4] text-xs font-semibold text-[#1F2421] transition-colors shadow-xs flex items-center gap-1.5"
            title="Export current view to CSV for accounting"
          >
            <Download className="w-3.5 h-3.5 text-[#2D5A43]" />
            <span>Export CSV</span>
          </button>

          <button
            onClick={() => window.print()}
            className="px-3.5 py-2 rounded-lg border border-[#E5E2DA] hover:bg-[#F8F7F4] text-xs font-semibold text-[#1F2421] transition-colors shadow-sm flex items-center gap-1.5"
          >
            <Printer className="w-3.5 h-3.5 text-[#2D5A43]" />
            <span>Print Report</span>
          </button>
        </div>
      </div>

      {/* Tab 1: Monthly Sales Records */}
      {activeReportTab === "sales" && (
        <div className="bg-white rounded-xl border border-[#E5E2DA] shadow-sm overflow-hidden space-y-4 p-6">
          <div className="flex items-center justify-between">
            <div>
              <h3 className="text-sm font-bold text-[#1F2421]">Monthly Sales Records & Tax Breakdown</h3>
              <p className="text-xs text-[#66706B] mt-0.5">
                Organized month-wise showing GST invoices vs Non-GST cash bills
              </p>
            </div>
            <span className="text-xs font-mono font-bold text-[#2D5A43] bg-[#EBF3EE] px-3 py-1 rounded-lg">
              Total Billed: {formatPaise(summary?.totalSalesPaise)}
            </span>
          </div>

          {isLoading ? (
            <div className="py-12 text-center text-xs text-[#66706B]">Loading monthly records...</div>
          ) : monthlySales.length === 0 ? (
            <div className="py-8 text-center text-xs text-[#66706B]">No sales invoices issued yet.</div>
          ) : (
            <div className="border border-[#E5E2DA] rounded-xl overflow-hidden">
              <table className="w-full text-left text-xs">
                <thead>
                  <tr className="bg-[#F8F7F4] border-b border-[#E5E2DA] text-[#66706B] font-semibold text-[11px]">
                    <th className="py-3 px-4">Billing Month</th>
                    <th className="py-3 px-4 text-center">Total Bills</th>
                    <th className="py-3 px-4 text-center">GST Invoices</th>
                    <th className="py-3 px-4 text-center">Non-GST Bills</th>
                    <th className="py-3 px-4 text-right">GST Sales (₹)</th>
                    <th className="py-3 px-4 text-right">Non-GST Sales (₹)</th>
                    <th className="py-3 px-4 text-right">Total Revenue (₹)</th>
                    <th className="py-3 px-4 text-right">Collected (₹)</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-[#E5E2DA]">
                  {monthlySales.map((m) => (
                    <tr key={m.month_bucket} className="hover:bg-gray-50/50">
                      <td className="py-3 px-4 font-bold text-[#1F2421] font-mono">
                        {m.month_bucket}
                      </td>
                      <td className="py-3 px-4 text-center font-medium">
                        {m.total_bills}
                      </td>
                      <td className="py-3 px-4 text-center">
                        <span className="px-2 py-0.5 rounded bg-blue-50 text-blue-800 font-semibold text-[11px]">
                          {m.gst_bills_count}
                        </span>
                      </td>
                      <td className="py-3 px-4 text-center">
                        <span className="px-2 py-0.5 rounded bg-gray-100 text-gray-800 font-semibold text-[11px]">
                          {m.non_gst_bills_count}
                        </span>
                      </td>
                      <td className="py-3 px-4 text-right font-mono font-medium text-[#1F2421]">
                        {formatPaise(m.gst_billed_paise)}
                      </td>
                      <td className="py-3 px-4 text-right font-mono font-medium text-[#66706B]">
                        {formatPaise(m.non_gst_billed_paise)}
                      </td>
                      <td className="py-3 px-4 text-right font-mono font-bold text-[#2D5A43]">
                        {formatPaise(m.total_billed_paise)}
                      </td>
                      <td className="py-3 px-4 text-right font-mono font-semibold text-emerald-800">
                        {formatPaise(m.total_collected_paise)}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      )}

      {/* Tab 2: Monthly Purchase Records */}
      {activeReportTab === "purchases" && (
        <div className="bg-white rounded-xl border border-[#E5E2DA] shadow-sm overflow-hidden space-y-4 p-6">
          <div className="flex items-center justify-between">
            <div>
              <h3 className="text-sm font-bold text-[#1F2421]">Monthly Procurement & Inward Records</h3>
              <p className="text-xs text-[#66706B] mt-0.5">
                Complete purchase history organized month-wise with supplier spend
              </p>
            </div>
            <span className="text-xs font-mono font-bold text-[#1F2421] bg-gray-100 px-3 py-1 rounded-lg">
              Total Spend: {formatPaise(summary?.totalPurchasesPaise)}
            </span>
          </div>

          {isLoading ? (
            <div className="py-12 text-center text-xs text-[#66706B]">Loading purchase records...</div>
          ) : monthlyPurchases.length === 0 ? (
            <div className="py-8 text-center text-xs text-[#66706B]">No purchase records logged yet.</div>
          ) : (
            <div className="border border-[#E5E2DA] rounded-xl overflow-hidden">
              <table className="w-full text-left text-xs">
                <thead>
                  <tr className="bg-[#F8F7F4] border-b border-[#E5E2DA] text-[#66706B] font-semibold text-[11px]">
                    <th className="py-3 px-4">Purchase Month</th>
                    <th className="py-3 px-4 text-center">Inward Deliveries Count</th>
                    <th className="py-3 px-4 text-right">Tax Paid (₹)</th>
                    <th className="py-3 px-4 text-right">Total Procurement Value (₹)</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-[#E5E2DA]">
                  {monthlyPurchases.map((mp) => (
                    <tr key={mp.month_bucket} className="hover:bg-gray-50/50">
                      <td className="py-3 px-4 font-bold text-[#1F2421] font-mono">
                        {mp.month_bucket}
                      </td>
                      <td className="py-3 px-4 text-center font-medium">
                        {mp.purchases_count} POs
                      </td>
                      <td className="py-3 px-4 text-right font-mono text-[#66706B]">
                        {formatPaise(mp.total_tax_paid_paise)}
                      </td>
                      <td className="py-3 px-4 text-right font-mono font-bold text-[#2D5A43]">
                        {formatPaise(mp.total_purchase_paise)}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      )}

      {/* Tab 3: Stock Valuation Summary */}
      {activeReportTab === "stock" && (
        <div className="bg-white rounded-xl border border-[#E5E2DA] shadow-sm p-6 space-y-6">
          <div>
            <h3 className="text-sm font-bold text-[#1F2421]">Inventory Valuation & Asset Summary</h3>
            <p className="text-xs text-[#66706B] mt-0.5">
              Live valuation of all available catalogue stock in physical warehouse
            </p>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
            <div className="p-4 rounded-xl bg-[#F8F7F4] border border-[#E5E2DA] space-y-1">
              <span className="text-xs text-[#66706B]">Total Active Products</span>
              <p className="text-xl font-bold text-[#1F2421]">{summary?.totalProductsCount || 0} items</p>
              <p className="text-[11px] text-[#66706B]">{summary?.totalStockUnits || 0} total physical units</p>
            </div>

            <div className="p-4 rounded-xl bg-[#F8F7F4] border border-[#E5E2DA] space-y-1">
              <span className="text-xs text-[#66706B]">Valuation at Cost (Inward Rate)</span>
              <p className="text-xl font-bold font-mono text-[#2D5A43]">{formatPaise(summary?.stockValuationCostPaise)}</p>
              <p className="text-[11px] text-[#66706B]">Cost of inventory held</p>
            </div>

            <div className="p-4 rounded-xl bg-[#F8F7F4] border border-[#E5E2DA] space-y-1">
              <span className="text-xs text-[#66706B]">Valuation at Selling Price</span>
              <p className="text-xl font-bold font-mono text-emerald-800">{formatPaise(summary?.stockValuationRetailPaise)}</p>
              <p className="text-[11px] text-emerald-700">Estimated sales realization</p>
            </div>
          </div>
        </div>
      )}

      {/* Tab 4: Low Stock Restock Alerts (< 50 pcs) */}
      {activeReportTab === "alerts" && (
        <div className="bg-white rounded-xl border border-[#E5E2DA] shadow-sm p-6 space-y-4">
          <div className="flex items-center justify-between">
            <div>
              <h3 className="text-sm font-bold text-[#1F2421] flex items-center gap-2">
                <AlertTriangle className="w-4 h-4 text-[#A05E28]" />
                <span>Critical Low Stock Restock Alerts (&lt; 50 pieces)</span>
              </h3>
              <p className="text-xs text-[#66706B] mt-0.5">
                Products whose physical stock has fallen below the 50 pieces threshold
              </p>
            </div>

            {onNavigateToPurchases && (
              <button
                onClick={onNavigateToPurchases}
                className="px-3.5 py-1.5 rounded-lg bg-[#2D5A43] text-white text-xs font-semibold hover:bg-[#244735] transition-colors flex items-center gap-1.5 shadow-sm"
              >
                <span>Record Inward Restock</span>
                <ArrowRight className="w-3.5 h-3.5" />
              </button>
            )}
          </div>

          {lowStockAlerts.length === 0 ? (
            <div className="p-8 text-center rounded-xl bg-emerald-50 border border-emerald-200 text-xs text-emerald-800">
              <CheckCircle2 className="w-6 h-6 mx-auto mb-2 text-emerald-600" />
              <p className="font-semibold text-sm">All Inventory Levels Adequate!</p>
              <p className="text-[11px] text-emerald-700 mt-0.5">
                No products are currently below the 50 pieces threshold.
              </p>
            </div>
          ) : (
            <div className="border border-[#E5E2DA] rounded-xl overflow-hidden">
              <table className="w-full text-left text-xs">
                <thead>
                  <tr className="bg-[#FAF0E6] border-b border-[#E5E2DA] text-[#A05E28] font-semibold text-[11px]">
                    <th className="py-3 px-4">Product Variant</th>
                    <th className="py-3 px-4">Category</th>
                    <th className="py-3 px-4 text-right">Available Stock</th>
                    <th className="py-3 px-4 text-right">Required Deficit to Restock</th>
                    <th className="py-3 px-4 text-center">Alert Status</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-[#E5E2DA]">
                  {lowStockAlerts.map((item) => (
                    <tr key={item.id} className="hover:bg-amber-50/40">
                      <td className="py-3 px-4">
                        <div className="font-semibold text-[#1F2421]">{item.name}</div>
                        {item.sku && (
                          <div className="text-[10px] text-[#66706B] font-mono">SKU: {item.sku}</div>
                        )}
                      </td>
                      <td className="py-3 px-4 text-[#66706B]">
                        {item.parent_category_name} / {item.subcategory_name}
                      </td>
                      <td className="py-3 px-4 text-right font-mono font-bold text-sm text-[#A05E28]">
                        {formatQuantity(item.current_stock_qty, item.unit)}
                      </td>
                      <td className="py-3 px-4 text-right font-mono font-bold text-rose-700">
                        +{formatQuantity(item.deficit_milli, item.unit)} needed
                      </td>
                      <td className="py-3 px-4 text-center">
                        <span className="px-2.5 py-0.5 rounded-full text-[10px] font-bold uppercase bg-rose-100 text-rose-800">
                          CRITICAL RESTOCK
                        </span>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      )}
    </div>
  )
}
