import React from "react"
import {
  Home,
  Package,
  ShoppingBag,
  Receipt,
  Users,
  BookOpen,
  BarChart3,
  Settings,
  Database,
  Sliders,
  ShieldCheck,
  LogOut,
} from "lucide-react"
import { cn } from "../../lib/utils"
import { useAuth } from "../../features/auth/AuthContext"

export type NavSection =
  | "home"
  | "inventory"
  | "purchases"
  | "invoices"
  | "customers"
  | "ledger"
  | "reports"
  | "masters"
  | "users"
  | "more"

interface SidebarProps {
  currentSection: NavSection
  onSelectSection: (section: NavSection) => void
  isBackendHealthy: boolean
}

interface NavItem {
  id: NavSection
  label: string
  icon: React.ComponentType<{ className?: string }>
  superadminOnly?: boolean
  adminOnly?: boolean
}

const navItems: NavItem[] = [
  { id: "home", label: "Dashboard", icon: Home },
  { id: "inventory", label: "Stock Inventory", icon: Package },
  { id: "purchases", label: "Purchases", icon: ShoppingBag },
  { id: "invoices", label: "Invoices & Billing", icon: Receipt },
  { id: "customers", label: "Customers", icon: Users },
  { id: "ledger", label: "Subledger", icon: BookOpen },
  { id: "reports", label: "Reports & Records", icon: BarChart3 },
  { id: "masters", label: "Masters Hub", icon: Sliders },
  { id: "users", label: "User Management", icon: ShieldCheck, superadminOnly: true },
  { id: "more", label: "Settings", icon: Settings },
]

export const Sidebar: React.FC<SidebarProps> = ({
  currentSection,
  onSelectSection,
  isBackendHealthy,
}) => {
  const { user, logout, isSuperAdmin, isAdmin } = useAuth()

  const visibleNavItems = navItems.filter((item) => {
    if (item.superadminOnly && !isSuperAdmin) return false
    if (item.adminOnly && !isAdmin) return false
    return true
  })

  return (
    <aside className="w-60 h-screen bg-[#1F2421] text-[#E5E2DA] border-r border-[#35332E] flex flex-col justify-between shrink-0 select-none shadow-xl z-20">
      {/* Top Application Header */}
      <div>
        <div className="px-5 py-5 border-b border-[#35332E]">
          <div className="flex items-center gap-3">
            <div className="w-8 h-8 rounded-lg bg-[#2D5A43] border border-[#4A7C62] flex items-center justify-center text-white font-bold text-sm tracking-wider shadow-inner">
              IM
            </div>
            <div>
              <h1 className="text-sm font-semibold text-white leading-none tracking-tight">
                IMS Admin Portal
              </h1>
              <p className="text-[11px] text-[#A39E93] mt-1 font-normal flex items-center gap-1">
                <span className="w-1.5 h-1.5 rounded-full bg-emerald-400 inline-block" />
                PostgreSQL Engine
              </p>
            </div>
          </div>
        </div>

        {/* Navigation List */}
        <nav className="p-3 space-y-1">
          {visibleNavItems.map((item) => {
            const Icon = item.icon
            const isActive = currentSection === item.id
            return (
              <button
                key={item.id}
                onClick={() => onSelectSection(item.id)}
                className={cn(
                  "w-full flex items-center gap-3 px-3.5 py-2 rounded-lg text-xs font-medium transition-all text-left cursor-pointer",
                  isActive
                    ? "bg-[#2D5A43] text-white shadow-sm font-semibold"
                    : "text-[#C6C0B2] hover:text-white hover:bg-[#2C2A26]"
                )}
              >
                <Icon
                  className={cn(
                    "w-4 h-4 shrink-0 transition-colors",
                    isActive ? "text-emerald-300" : "text-[#A39E93]"
                  )}
                />
                <span>{item.label}</span>
                {isActive && (
                  <span className="ml-auto w-1.5 h-1.5 rounded-full bg-emerald-300" />
                )}
              </button>
            )
          })}
        </nav>
      </div>

      {/* Bottom User Info & Service Status */}
      <div className="p-3 border-t border-[#35332E] bg-[#1A1E1B] space-y-2.5">
        {/* User Card */}
        {user && (
          <div className="px-3 py-2 rounded-lg bg-[#242321] border border-[#3D3B35] flex items-center justify-between">
            <div className="flex items-center gap-2 overflow-hidden">
              <div className="w-7 h-7 rounded-full bg-[#2D5A43] text-emerald-300 font-bold text-xs flex items-center justify-center shrink-0 border border-[#4A7C62]">
                {user.name.charAt(0).toUpperCase()}
              </div>
              <div className="overflow-hidden">
                <span className="text-white text-xs font-semibold block truncate leading-tight">
                  {user.name}
                </span>
                <span
                  className={cn(
                    "text-[10px] font-bold uppercase tracking-wider block",
                    user.role === "SUPERADMIN"
                      ? "text-amber-400"
                      : user.role === "ADMIN"
                      ? "text-emerald-400"
                      : "text-sky-400"
                  )}
                >
                  {user.role}
                </span>
              </div>
            </div>

            <button
              onClick={logout}
              title="Sign Out"
              className="p-1.5 rounded hover:bg-[#35332E] text-[#A39E93] hover:text-rose-400 transition-colors cursor-pointer shrink-0"
            >
              <LogOut className="w-3.5 h-3.5" />
            </button>
          </div>
        )}

        {/* Database Health Pill */}
        <div className="px-3 py-2 rounded-lg bg-[#242321] border border-[#3D3B35] flex items-center justify-between text-[11px]">
          <div className="flex items-center gap-2">
            <Database className="w-3.5 h-3.5 text-emerald-400" />
            <div>
              <span className="text-white font-medium block leading-none">ims_db</span>
              <span className="text-[10px] text-[#A39E93] leading-none">Node + Express</span>
            </div>
          </div>
          <span
            className={cn(
              "flex items-center gap-1 text-[10px] font-medium",
              isBackendHealthy ? "text-emerald-400" : "text-amber-400"
            )}
          >
            <span
              className={cn(
                "w-2 h-2 rounded-full",
                isBackendHealthy ? "bg-emerald-400 animate-pulse" : "bg-amber-400"
              )}
            />
            {isBackendHealthy ? "Online" : "Connecting"}
          </span>
        </div>
      </div>
    </aside>
  )
}

