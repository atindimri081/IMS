import React from "react"
import { 
  Home, 
  Package, 
  Users, 
  BookOpen, 
  MoreHorizontal, 
  CircleDot
} from "lucide-react"
import { cn } from "../../lib/utils"

export type NavSection = "home" | "inventory" | "customers" | "ledger" | "more"

interface SidebarProps {
  currentSection: NavSection
  onSelectSection: (section: NavSection) => void
  isBackendHealthy: boolean
}

interface NavItem {
  id: NavSection
  label: string
  icon: React.ComponentType<{ className?: string }>
}

const navItems: NavItem[] = [
  { id: "home", label: "Home", icon: Home },
  { id: "inventory", label: "Inventory", icon: Package },
  { id: "customers", label: "Customers", icon: Users },
  { id: "ledger", label: "Ledger", icon: BookOpen },
  { id: "more", label: "More", icon: MoreHorizontal },
]

export const Sidebar: React.FC<SidebarProps> = ({
  currentSection,
  onSelectSection,
  isBackendHealthy,
}) => {
  return (
    <aside className="w-56 h-screen bg-[#FFFFFF] border-r border-[#E5E7EB] flex flex-col justify-between shrink-0 select-none">
      {/* Top Application Header */}
      <div>
        <div className="px-5 py-5 border-b border-[#E5E7EB]/60">
          <div className="flex items-center gap-2.5">
            <div className="w-7 h-7 rounded-md bg-[#2D5A43] flex items-center justify-center text-white font-semibold text-xs tracking-wider">
              IM
            </div>
            <div>
              <h1 className="text-sm font-semibold text-[#1F2421] leading-none tracking-tight">
                Business IMS
              </h1>
              <p className="text-[11px] text-[#66706B] mt-0.5 font-normal">
                Local Ledger v0.1
              </p>
            </div>
          </div>
        </div>

        {/* Navigation List */}
        <nav className="p-3 space-y-1">
          {navItems.map((item) => {
            const Icon = item.icon
            const isActive = currentSection === item.id
            return (
              <button
                key={item.id}
                onClick={() => onSelectSection(item.id)}
                className={cn(
                  "w-full flex items-center gap-3 px-3 py-2 rounded-md text-xs font-medium transition-colors text-left",
                  isActive
                    ? "bg-[#2D5A43]/10 text-[#2D5A43]"
                    : "text-[#66706B] hover:text-[#1F2421] hover:bg-[#F8F7F4]"
                )}
              >
                <Icon
                  className={cn(
                    "w-4 h-4 shrink-0 transition-colors",
                    isActive ? "text-[#2D5A43]" : "text-[#66706B]"
                  )}
                />
                <span>{item.label}</span>
                {isActive && (
                  <span className="ml-auto w-1.5 h-1.5 rounded-full bg-[#2D5A43]" />
                )}
              </button>
            )
          })}
        </nav>
      </div>

      {/* Bottom Service Status Indicator */}
      <div className="p-3 border-t border-[#E5E7EB]/60">
        <div className="px-3 py-2 rounded-md bg-[#F8F7F4] flex items-center justify-between text-[11px]">
          <span className="text-[#66706B] flex items-center gap-1.5">
            <CircleDot
              className={cn(
                "w-3 h-3 animate-pulse",
                isBackendHealthy ? "text-[#2D5A43]" : "text-amber-500"
              )}
            />
            FastAPI Engine
          </span>
          <span
            className={cn(
              "font-medium",
              isBackendHealthy ? "text-[#2D5A43]" : "text-amber-600"
            )}
          >
            {isBackendHealthy ? "Connected" : "Offline"}
          </span>
        </div>
      </div>
    </aside>
  )
}
