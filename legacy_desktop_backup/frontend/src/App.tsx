import React, { useState } from "react"
import { QueryClient, QueryClientProvider, useQuery } from "@tanstack/react-query"
import { Sidebar, type NavSection } from "./components/layout/Sidebar"
import { Header } from "./components/layout/Header"
import { HomeScreen } from "./features/dashboard/HomeScreen"
import { InventoryScreen } from "./features/inventory/InventoryScreen"
import { CustomersScreen } from "./features/customers/CustomersScreen"
import { LedgerScreen } from "./features/ledger/LedgerScreen"
import { MoreScreen } from "./features/settings/MoreScreen"
import { checkBackendHealth } from "./lib/api"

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

  const { data: healthData, isLoading, refetch } = useQuery({
    queryKey: ["backend-health"],
    queryFn: checkBackendHealth,
    refetchInterval: 10000, // Poll every 10 seconds
  })

  const isHealthy = healthData?.status === "healthy"

  return (
    <div className="flex h-screen w-screen overflow-hidden bg-[#F8F7F4]">
      {/* Compact Left Sidebar */}
      <Sidebar
        currentSection={currentSection}
        onSelectSection={setCurrentSection}
        isBackendHealthy={isHealthy}
      />

      {/* Main Workspace Area */}
      <div className="flex-1 flex flex-col min-w-0 overflow-hidden">
        {/* Top Header */}
        <Header currentSection={currentSection} healthData={healthData} />

        {/* Scrollable View Content */}
        <main className="flex-1 overflow-y-auto p-8">
          {currentSection === "home" && (
            <HomeScreen
              healthData={healthData}
              isLoading={isLoading}
              onRefreshHealth={() => refetch()}
            />
          )}
          {currentSection === "inventory" && <InventoryScreen />}
          {currentSection === "customers" && <CustomersScreen />}
          {currentSection === "ledger" && <LedgerScreen />}
          {currentSection === "more" && <MoreScreen />}
        </main>
      </div>
    </div>
  )
}

export default function App() {
  return (
    <QueryClientProvider client={queryClient}>
      <MainApp />
    </QueryClientProvider>
  )
}
