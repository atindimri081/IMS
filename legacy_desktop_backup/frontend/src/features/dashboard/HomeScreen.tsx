import React from "react"
import { 
  TrendingUp, 
  Package, 
  AlertTriangle, 
  Database, 
  RefreshCw,
  FolderOpen
} from "lucide-react"
import type { HealthStatus } from "../../lib/api"

interface HomeScreenProps {
  healthData?: HealthStatus
  isLoading: boolean
  onRefreshHealth: () => void
}

export const HomeScreen: React.FC<HomeScreenProps> = ({
  healthData,
  isLoading,
  onRefreshHealth,
}) => {
  return (
    <div className="space-y-6 max-w-5xl">
      {/* Top Metric Cards */}
      <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
        {/* Receivables Card */}
        <div className="p-5 rounded-lg bg-[#FFFFFF] border border-[#E5E7EB] shadow-[0_1px_2px_rgba(0,0,0,0.03)]">
          <div className="flex items-center justify-between">
            <span className="text-xs font-medium text-[#66706B]">Total Receivables</span>
            <span className="p-1.5 rounded-md bg-[#2D5A43]/10 text-[#2D5A43]">
              <TrendingUp className="w-4 h-4" />
            </span>
          </div>
          <div className="mt-3">
            <span className="text-2xl font-semibold text-[#1F2421]">₹0.00</span>
            <p className="text-[11px] text-[#66706B] mt-1">
              Outstanding debtor balances
            </p>
          </div>
        </div>

        {/* Inventory Items Card */}
        <div className="p-5 rounded-lg bg-[#FFFFFF] border border-[#E5E7EB] shadow-[0_1px_2px_rgba(0,0,0,0.03)]">
          <div className="flex items-center justify-between">
            <span className="text-xs font-medium text-[#66706B]">Catalog Items</span>
            <span className="p-1.5 rounded-md bg-[#2D5A43]/10 text-[#2D5A43]">
              <Package className="w-4 h-4" />
            </span>
          </div>
          <div className="mt-3">
            <span className="text-2xl font-semibold text-[#1F2421]">0</span>
            <p className="text-[11px] text-[#66706B] mt-1">
              Active stock catalog entries
            </p>
          </div>
        </div>

        {/* Stock Alerts Card */}
        <div className="p-5 rounded-lg bg-[#FFFFFF] border border-[#E5E7EB] shadow-[0_1px_2px_rgba(0,0,0,0.03)]">
          <div className="flex items-center justify-between">
            <span className="text-xs font-medium text-[#66706B]">Reorder Alerts</span>
            <span className="p-1.5 rounded-md bg-amber-50 text-amber-700">
              <AlertTriangle className="w-4 h-4" />
            </span>
          </div>
          <div className="mt-3">
            <span className="text-2xl font-semibold text-[#1F2421]">0</span>
            <p className="text-[11px] text-[#66706B] mt-1">
              Items at or below min threshold
            </p>
          </div>
        </div>
      </div>

      {/* Backend & Local Storage Diagnostics Card */}
      <div className="p-6 rounded-lg bg-[#FFFFFF] border border-[#E5E7EB] shadow-[0_1px_2px_rgba(0,0,0,0.03)] space-y-4">
        <div className="flex items-center justify-between pb-3 border-b border-[#E5E7EB]">
          <div className="flex items-center gap-2">
            <Database className="w-4 h-4 text-[#2D5A43]" />
            <h3 className="text-sm font-semibold text-[#1F2421]">
              Local Runtime & Database Status
            </h3>
          </div>
          <button
            onClick={onRefreshHealth}
            disabled={isLoading}
            className="flex items-center gap-1.5 px-2.5 py-1 text-xs font-medium text-[#2D5A43] hover:bg-[#2D5A43]/10 rounded transition-colors disabled:opacity-50"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${isLoading ? "animate-spin" : ""}`} />
            Refresh
          </button>
        </div>

        <div className="grid grid-cols-1 md:grid-cols-2 gap-4 text-xs">
          <div>
            <span className="text-[#66706B] block">Application Core:</span>
            <span className="font-mono text-[#1F2421] font-medium">
              {healthData?.app_name || "Business IMS"} (v{healthData?.app_version || "0.1.0"})
            </span>
          </div>

          <div>
            <span className="text-[#66706B] block">Database State:</span>
            <span className="font-medium text-[#2D5A43]">
              {healthData?.database_connected ? "Connected (WAL Mode Active)" : "Connecting..."}
            </span>
          </div>

          <div className="md:col-span-2">
            <span className="text-[#66706B] block flex items-center gap-1">
              <FolderOpen className="w-3.5 h-3.5" />
              SQLite Database Location:
            </span>
            <span className="font-mono text-[11px] text-[#1F2421] bg-[#F8F7F4] px-2 py-1 rounded block mt-0.5 break-all border border-[#E5E7EB]">
              {healthData?.database_path || "Scanning %APPDATA%/IMS/data/ims.db..."}
            </span>
          </div>

          <div className="md:col-span-2">
            <span className="text-[#66706B] block">Windows AppData Root:</span>
            <span className="font-mono text-[11px] text-[#66706B] bg-[#F8F7F4] px-2 py-1 rounded block mt-0.5 break-all border border-[#E5E7EB]">
              {healthData?.data_root || "%APPDATA%/IMS"}
            </span>
          </div>
        </div>
      </div>
    </div>
  )
}
