import React, { useState, useEffect } from "react"
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query"
import {
  Database,
  Building,
  FileText,
  ShieldCheck,
  CheckCircle2,
  Save,
  RefreshCw,
  AlertCircle,
  Key,
  Server,
} from "lucide-react"
import { api } from "../../lib/api"
import { cn } from "../../lib/utils"

type SubTab = "profile" | "invoicing" | "database"

export const MoreScreen: React.FC = () => {
  const queryClient = useQueryClient()
  const [activeTab, setActiveTab] = useState<SubTab>("profile")
  const [saveSuccess, setSaveSuccess] = useState(false)
  const [saveError, setSaveError] = useState<string | null>(null)

  // Fetch Settings
  const { data: settings = {} } = useQuery({
    queryKey: ["app-settings"],
    queryFn: () => api.getSettings(),
  })

  // Fetch DB Health
  const { data: health, refetch: refetchHealth, isRefetching: isRefetchingHealth } = useQuery({
    queryKey: ["backend-health"],
    queryFn: () => api.getHealth(),
  })

  // Form State
  const [formValues, setFormValues] = useState<Record<string, string>>({})

  useEffect(() => {
    if (settings && Object.keys(settings).length > 0) {
      setFormValues(settings)
    }
  }, [settings])

  const handleInputChange = (key: string, value: string) => {
    setFormValues((prev) => ({ ...prev, [key]: value }))
    setSaveSuccess(false)
  }

  // Mutation: Save Settings
  const saveMutation = useMutation({
    mutationFn: (data: Record<string, string>) => api.updateSettings(data),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["app-settings"] })
      setSaveSuccess(true)
      setSaveError(null)
      setTimeout(() => setSaveSuccess(false), 3000)
    },
    onError: (err: any) => {
      setSaveError(err.message || "Failed to update settings")
    },
  })

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault()
    saveMutation.mutate(formValues)
  }

  return (
    <div className="space-y-6 max-w-5xl mx-auto">
      {/* Sub-navigation tabs */}
      <div className="flex border-b border-[#E5E2DA] gap-6 text-xs">
        <button
          onClick={() => setActiveTab("profile")}
          className={cn(
            "pb-2.5 font-medium flex items-center gap-1.5 transition-colors border-b-2 -mb-px",
            activeTab === "profile"
              ? "text-[#2D5A43] border-[#2D5A43] font-semibold"
              : "text-[#66706B] border-transparent hover:text-[#1F2421]"
          )}
        >
          <Building className="w-3.5 h-3.5" />
          <span>Business & GST Profile</span>
        </button>

        <button
          onClick={() => setActiveTab("invoicing")}
          className={cn(
            "pb-2.5 font-medium flex items-center gap-1.5 transition-colors border-b-2 -mb-px",
            activeTab === "invoicing"
              ? "text-[#2D5A43] border-[#2D5A43] font-semibold"
              : "text-[#66706B] border-transparent hover:text-[#1F2421]"
          )}
        >
          <FileText className="w-3.5 h-3.5" />
          <span>Invoicing & Sequence Rules</span>
        </button>

        <button
          onClick={() => setActiveTab("database")}
          className={cn(
            "pb-2.5 font-medium flex items-center gap-1.5 transition-colors border-b-2 -mb-px",
            activeTab === "database"
              ? "text-[#2D5A43] border-[#2D5A43] font-semibold"
              : "text-[#66706B] border-transparent hover:text-[#1F2421]"
          )}
        >
          <Database className="w-3.5 h-3.5" />
          <span>PostgreSQL & Environment (.env)</span>
        </button>
      </div>

      {saveSuccess && (
        <div className="p-3.5 rounded-xl bg-emerald-50 border border-emerald-200 text-xs text-emerald-800 flex items-center gap-2">
          <CheckCircle2 className="w-4 h-4 shrink-0 text-emerald-600" />
          <span>Settings successfully committed to PostgreSQL database!</span>
        </div>
      )}

      {saveError && (
        <div className="p-3.5 rounded-xl bg-rose-50 border border-rose-200 text-xs text-rose-700 flex items-center gap-2">
          <AlertCircle className="w-4 h-4 shrink-0" />
          <span>{saveError}</span>
        </div>
      )}

      {/* Profile Tab */}
      {activeTab === "profile" && (
        <form onSubmit={handleSubmit} className="space-y-6">
          <div className="bg-white rounded-xl border border-[#E5E2DA] p-6 shadow-sm space-y-4">
            <div className="flex items-center gap-2 pb-3 border-b border-[#E5E2DA]">
              <Building className="w-4 h-4 text-[#2D5A43]" />
              <h3 className="text-sm font-bold text-[#1F2421]">Supplier Business Legal Profile</h3>
            </div>

            <p className="text-xs text-[#66706B] leading-relaxed">
              These details are stamped on generated GST Tax Invoices and define your Place of Supply for automatic CGST/SGST vs IGST determination.
            </p>

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
              <div>
                <label className="block text-xs font-semibold text-[#1F2421] mb-1">
                  Legal Enterprise Name *
                </label>
                <input
                  type="text"
                  required
                  value={formValues.business_name || ""}
                  onChange={(e) => handleInputChange("business_name", e.target.value)}
                  placeholder="e.g., Industrial Mould Supplies"
                  className="w-full px-3 py-2 bg-[#F8F7F4] border border-[#E5E2DA] rounded-lg text-xs focus:bg-white focus:outline-none focus:border-[#2D5A43]"
                />
              </div>

              <div>
                <label className="block text-xs font-semibold text-[#1F2421] mb-1">
                  GSTIN (15 Digits) *
                </label>
                <input
                  type="text"
                  required
                  maxLength={15}
                  value={formValues.gstin || ""}
                  onChange={(e) => handleInputChange("gstin", e.target.value.toUpperCase())}
                  placeholder="e.g., 27AABCI1234F1Z9"
                  className="w-full px-3 py-2 bg-[#F8F7F4] border border-[#E5E2DA] rounded-lg text-xs font-mono uppercase focus:bg-white focus:outline-none focus:border-[#2D5A43]"
                />
              </div>

              <div>
                <label className="block text-xs font-semibold text-[#1F2421] mb-1">
                  State / Union Territory *
                </label>
                <input
                  type="text"
                  required
                  value={formValues.state_name || ""}
                  onChange={(e) => handleInputChange("state_name", e.target.value)}
                  placeholder="e.g., Maharashtra"
                  className="w-full px-3 py-2 bg-[#F8F7F4] border border-[#E5E2DA] rounded-lg text-xs focus:bg-white focus:outline-none focus:border-[#2D5A43]"
                />
              </div>

              <div>
                <label className="block text-xs font-semibold text-[#1F2421] mb-1">
                  GST State Code (2 Digits) *
                </label>
                <input
                  type="text"
                  required
                  maxLength={2}
                  value={formValues.state_code || ""}
                  onChange={(e) => handleInputChange("state_code", e.target.value)}
                  placeholder="e.g., 27"
                  className="w-full px-3 py-2 bg-[#F8F7F4] border border-[#E5E2DA] rounded-lg text-xs font-mono focus:bg-white focus:outline-none focus:border-[#2D5A43]"
                />
              </div>

              <div className="sm:col-span-2">
                <label className="block text-xs font-semibold text-[#1F2421] mb-1">
                  Registered Works / Factory Address
                </label>
                <textarea
                  rows={2}
                  value={formValues.business_address || ""}
                  onChange={(e) => handleInputChange("business_address", e.target.value)}
                  placeholder="e.g., Plot 12, Industrial Area, MIDC Bhosari, Pune - 411026"
                  className="w-full px-3 py-2 bg-[#F8F7F4] border border-[#E5E2DA] rounded-lg text-xs focus:bg-white focus:outline-none focus:border-[#2D5A43]"
                />
              </div>

              <div>
                <label className="block text-xs font-semibold text-[#1F2421] mb-1">
                  Phone / Helpline
                </label>
                <input
                  type="tel"
                  value={formValues.business_phone || ""}
                  onChange={(e) => handleInputChange("business_phone", e.target.value)}
                  placeholder="+91 98200 12345"
                  className="w-full px-3 py-2 bg-[#F8F7F4] border border-[#E5E2DA] rounded-lg text-xs font-mono focus:bg-white focus:outline-none focus:border-[#2D5A43]"
                />
              </div>

              <div>
                <label className="block text-xs font-semibold text-[#1F2421] mb-1">
                  Official Email
                </label>
                <input
                  type="email"
                  value={formValues.business_email || ""}
                  onChange={(e) => handleInputChange("business_email", e.target.value)}
                  placeholder="accounts@mouldsupplies.com"
                  className="w-full px-3 py-2 bg-[#F8F7F4] border border-[#E5E2DA] rounded-lg text-xs focus:bg-white focus:outline-none focus:border-[#2D5A43]"
                />
              </div>
            </div>

            <div className="pt-4 border-t border-[#E5E2DA] flex justify-end">
              <button
                type="submit"
                disabled={saveMutation.isPending}
                className="px-4 py-2 rounded-lg bg-[#2D5A43] text-white text-xs font-semibold hover:bg-[#244735] transition-colors disabled:opacity-50 flex items-center gap-1.5 shadow-sm"
              >
                {saveMutation.isPending ? (
                  <RefreshCw className="w-3.5 h-3.5 animate-spin" />
                ) : (
                  <Save className="w-3.5 h-3.5" />
                )}
                <span>Save Profile Changes</span>
              </button>
            </div>
          </div>
        </form>
      )}

      {/* Invoicing Tab */}
      {activeTab === "invoicing" && (
        <form onSubmit={handleSubmit} className="space-y-6">
          <div className="bg-white rounded-xl border border-[#E5E2DA] p-6 shadow-sm space-y-4">
            <div className="flex items-center gap-2 pb-3 border-b border-[#E5E2DA]">
              <FileText className="w-4 h-4 text-[#2D5A43]" />
              <h3 className="text-sm font-bold text-[#1F2421]">Sequential Numbering & Tax Rules</h3>
            </div>

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
              <div>
                <label className="block text-xs font-semibold text-[#1F2421] mb-1">
                  Invoice Number Prefix *
                </label>
                <input
                  type="text"
                  required
                  value={formValues.invoice_prefix || ""}
                  onChange={(e) => handleInputChange("invoice_prefix", e.target.value)}
                  placeholder="e.g., IMS-2024-"
                  className="w-full px-3 py-2 bg-[#F8F7F4] border border-[#E5E2DA] rounded-lg text-xs font-mono focus:bg-white focus:outline-none focus:border-[#2D5A43]"
                />
                <p className="text-[11px] text-[#66706B] mt-1">
                  Combined with atomic sequences to form: <code>{formValues.invoice_prefix || "IMS-2024-"}0001</code>
                </p>
              </div>

              <div>
                <label className="block text-xs font-semibold text-[#1F2421] mb-1">
                  Standard Payment Grace Period (Days)
                </label>
                <input
                  type="number"
                  min="0"
                  value={formValues.payment_terms_days || "30"}
                  onChange={(e) => handleInputChange("payment_terms_days", e.target.value)}
                  className="w-full px-3 py-2 bg-[#F8F7F4] border border-[#E5E2DA] rounded-lg text-xs font-mono focus:bg-white focus:outline-none focus:border-[#2D5A43]"
                />
              </div>

              <div className="sm:col-span-2">
                <label className="block text-xs font-semibold text-[#1F2421] mb-1">
                  Standard Invoice Terms & Declarations
                </label>
                <textarea
                  rows={4}
                  value={formValues.invoice_terms || ""}
                  onChange={(e) => handleInputChange("invoice_terms", e.target.value)}
                  placeholder="1. Goods once sold will not be taken back.&#10;2. Interest @ 18% p.a. will be charged after due date.&#10;3. Subject to Pune jurisdiction."
                  className="w-full px-3 py-2 bg-[#F8F7F4] border border-[#E5E2DA] rounded-lg text-xs focus:bg-white focus:outline-none focus:border-[#2D5A43]"
                />
              </div>
            </div>

            <div className="pt-4 border-t border-[#E5E2DA] flex justify-end">
              <button
                type="submit"
                disabled={saveMutation.isPending}
                className="px-4 py-2 rounded-lg bg-[#2D5A43] text-white text-xs font-semibold hover:bg-[#244735] transition-colors disabled:opacity-50 flex items-center gap-1.5 shadow-sm"
              >
                {saveMutation.isPending ? (
                  <RefreshCw className="w-3.5 h-3.5 animate-spin" />
                ) : (
                  <Save className="w-3.5 h-3.5" />
                )}
                <span>Save Invoicing Rules</span>
              </button>
            </div>
          </div>
        </form>
      )}

      {/* Database & Environment Tab */}
      {activeTab === "database" && (
        <div className="space-y-6">
          {/* Health Diagnostics Card */}
          <div className="bg-white rounded-xl border border-[#E5E2DA] p-6 shadow-sm space-y-4">
            <div className="flex items-center justify-between pb-3 border-b border-[#E5E2DA]">
              <div className="flex items-center gap-2">
                <Database className="w-4 h-4 text-[#2D5A43]" />
                <h3 className="text-sm font-bold text-[#1F2421]">PostgreSQL 18 Connection Diagnostics</h3>
              </div>

              <button
                onClick={() => refetchHealth()}
                disabled={isRefetchingHealth}
                className="flex items-center gap-1 px-3 py-1.5 rounded-lg border border-[#E5E2DA] hover:bg-[#F8F7F4] text-xs font-medium text-[#1F2421] transition-colors"
              >
                <RefreshCw className={cn("w-3.5 h-3.5", isRefetchingHealth && "animate-spin")} />
                <span>Test Connection</span>
              </button>
            </div>

            <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
              <div className="p-3.5 rounded-xl bg-[#F8F7F4] border border-[#E5E2DA] space-y-1">
                <span className="text-[11px] font-semibold text-[#66706B] uppercase">Status</span>
                <div className="flex items-center gap-2">
                  <span className="w-2.5 h-2.5 rounded-full bg-emerald-500 animate-pulse" />
                  <span className="font-bold text-sm text-[#1F2421]">
                    {health?.status === "online" ? "Active & Healthy" : "Degraded"}
                  </span>
                </div>
              </div>

              <div className="p-3.5 rounded-xl bg-[#F8F7F4] border border-[#E5E2DA] space-y-1">
                <span className="text-[11px] font-semibold text-[#66706B] uppercase">Connected Database</span>
                <div className="font-mono font-bold text-sm text-[#2D5A43]">
                  {health?.database.database || "ims_db"}
                </div>
              </div>

              <div className="p-3.5 rounded-xl bg-[#F8F7F4] border border-[#E5E2DA] space-y-1">
                <span className="text-[11px] font-semibold text-[#66706B] uppercase">Database Role</span>
                <div className="font-mono font-bold text-sm text-[#1F2421]">
                  {health?.database.user || "amanhiranwal"}
                </div>
              </div>
            </div>

            {health?.database.serverTime && (
              <div className="text-xs text-[#66706B] flex items-center gap-1.5">
                <Server className="w-3.5 h-3.5 text-[#2D5A43]" />
                <span>PostgreSQL Server Clock: <strong>{new Date(health.database.serverTime).toLocaleString("en-IN")}</strong></span>
              </div>
            )}
          </div>

          {/* .env Environment Secrets Configuration Card */}
          <div className="bg-white rounded-xl border border-[#E5E2DA] p-6 shadow-sm space-y-4">
            <div className="flex items-center gap-2 pb-3 border-b border-[#E5E2DA]">
              <Key className="w-4 h-4 text-[#2D5A43]" />
              <h3 className="text-sm font-bold text-[#1F2421]">
                Environment Credentials Vault (.env)
              </h3>
            </div>

            <div className="p-4 rounded-xl bg-[#F8F7F4] border border-[#E5E2DA] flex items-start gap-3">
              <ShieldCheck className="w-5 h-5 text-[#2D5A43] shrink-0 mt-0.5" />
              <div className="text-xs text-[#66706B] space-y-1">
                <span className="font-semibold text-[#1F2421] block">
                  Strict Separation of Code and Secrets
                </span>
                <p>
                  PostgreSQL database credentials are never hardcoded in source code or sent to client-side bundles. They are loaded exclusively by the Node.js Express service from the protected <code>.env</code> file.
                </p>
              </div>
            </div>

            <div className="space-y-2">
              <label className="text-xs font-semibold text-[#1F2421] block">
                Active Environment Variables (Redacted View)
              </label>
              <div className="bg-[#1F2421] text-[#E5E2DA] p-4 rounded-xl font-mono text-xs space-y-1.5 select-all overflow-x-auto">
                <div><span className="text-emerald-400">PORT</span>=5001</div>
                <div><span className="text-emerald-400">DB_HOST</span>=localhost</div>
                <div><span className="text-emerald-400">DB_PORT</span>=5432</div>
                <div><span className="text-emerald-400">DB_NAME</span>=ims_db</div>
                <div><span className="text-emerald-400">DB_USER</span>=amanhiranwal</div>
                <div><span className="text-emerald-400">DB_PASSWORD</span>=••••••••••••</div>
                <div><span className="text-emerald-400">NODE_ENV</span>=development</div>
              </div>
            </div>
          </div>
        </div>
      )}
    </div>
  )
}
