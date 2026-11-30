import React, { useState } from "react"
import { QueryClient, QueryClientProvider, useQuery } from "@tanstack/react-query"
import { Sidebar, type NavSection } from "./components/layout/Sidebar"
import { Header } from "./components/layout/Header"
import { HomeScreen } from "./features/dashboard/HomeScreen"
import { InventoryScreen } from "./features/inventory/InventoryScreen"
import { CustomersScreen } from "./features/customers/CustomersScreen"
import { LedgerScreen } from "./features/ledger/LedgerScreen"
import { InvoicesScreen } from "./features/billing/InvoicesScreen"
import { PurchasesScreen } from "./features/purchases/PurchasesScreen"
import { ReportsScreen } from "./features/reports/ReportsScreen"
import { MoreScreen } from "./features/settings/MoreScreen"
import { MastersHubScreen } from "./features/masters/MastersHubScreen"
import { UserManagementScreen } from "./features/users/UserManagementScreen"
import { AuthProvider, useAuth } from "./features/auth/AuthContext"
import { LoginScreen } from "./features/auth/LoginScreen"
import { api } from "./lib/api"

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      retry: 2,
      refetchOnWindowFocus: false,
    },
  },
})

const MainApp: React.FC = () => {
  const [currentSection, setCurrentSection] = useState<NavSection>("home")
  const { isAuthenticated, isLoading, isSuperAdmin } = useAuth()

  const {
    data: healthData,
    refetch: refetchHealth,
    isRefetching: isHealthRefetching,
  } = useQuery({
    queryKey: ["backend-health"],
    queryFn: () => api.getHealth(),
    refetchInterval: 15000, // Poll every 15 seconds
  })

  const isHealthy = healthData?.status === "online"

  const handleGlobalRefresh = () => {
    refetchHealth()
    queryClient.invalidateQueries()
  }

  // If loading session from storage
  if (isLoading) {
    return (
      <div className="h-screen w-screen flex items-center justify-center bg-[#151916] text-white">
        <div className="flex flex-col items-center gap-3">
          <div className="w-8 h-8 border-3 border-emerald-500 border-t-transparent rounded-full animate-spin" />
          <p className="text-xs text-[#A39E93]">Connecting to IMS Session...</p>
        </div>
      </div>
    )
  }

  // If unauthenticated, display Login Screen
  if (!isAuthenticated) {
    return <LoginScreen />
  }

  return (
    <div className="flex h-screen w-screen overflow-hidden bg-[#F8F7F4]">
      {/* Dark Forest Sidebar */}
      <Sidebar
        currentSection={currentSection}
        onSelectSection={setCurrentSection}
        isBackendHealthy={isHealthy}
      />

      {/* Main Workspace Area */}
      <div className="flex-1 flex flex-col min-w-0 overflow-hidden">
        {/* Top Header */}
        <Header
          currentSection={currentSection}
          healthData={healthData}
          onRefresh={handleGlobalRefresh}
          isRefreshing={isHealthRefetching}
        />

        {/* Scrollable View Content */}
        <main className="flex-1 overflow-y-auto p-8">
          {currentSection === "home" && <HomeScreen onNavigate={setCurrentSection} />}
          {currentSection === "inventory" && <InventoryScreen />}
          {currentSection === "purchases" && <PurchasesScreen />}
          {currentSection === "invoices" && <InvoicesScreen />}
          {currentSection === "customers" && <CustomersScreen />}
          {currentSection === "ledger" && <LedgerScreen />}
          {currentSection === "reports" && (
            <ReportsScreen onNavigateToPurchases={() => setCurrentSection("purchases")} />
          )}
          {currentSection === "masters" && <MastersHubScreen />}
          {currentSection === "users" && isSuperAdmin && <UserManagementScreen />}
          {currentSection === "more" && <MoreScreen />}
        </main>
      </div>
    </div>
  )
}

export default function App() {
  return (
    <QueryClientProvider client={queryClient}>
      <AuthProvider>
        <MainApp />
      </AuthProvider>
    </QueryClientProvider>
  )
}

