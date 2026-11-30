/**
 * Industrial Mould Supplies (IMS) - Frontend API Client
 * Connects to the Node.js + Express backend powered by PostgreSQL.
 */

export interface User {
  id: number
  username: string
  name: string
  email: string | null
  phone: string | null
  role: "SUPERADMIN" | "ADMIN" | "USER"
  is_active: boolean
  created_at: string | number
  updated_at?: string | number
}

export interface HealthStatus {
  success: boolean
  service: string
  version: string
  status: "online" | "degraded" | "offline"
  database: {
    engine: string
    connected: boolean
    database: string
    user: string
    serverTime?: string
    error?: string
  }
  uptime: number
  memory?: Record<string, number>
}

export interface DashboardMetrics {
  totalReceivablesPaise: number
  totalAdvancesPaise: number
  customersCount: number
  itemsCount: number
  lowStockCount: number
  reviewRequiredCount: number
  invoicesCount: number
  totalInvoicedPaise: number
  totalCollectedPaise: number
  recentTransactions: Array<{
    id: number
    transaction_date: string | number
    transaction_type: "DEBIT" | "CREDIT"
    amount_paise: string | number
    running_balance_paise: string | number
    reference_type: string
    description: string
    customer_id: number
    customer_name: string
  }>
  database: {
    engine: string
    status: string
  }
}

export interface ParentCategory {
  id: number
  name: string
  description?: string
  display_order: number
  subcategory_count?: number
  item_count?: number
}

export interface Subcategory {
  id: number
  parent_category_id: number
  parent_name?: string
  name: string
  description?: string
  display_order: number
  item_count?: number
}

export interface Item {
  id: number
  parent_category_id: number
  category_id: number
  sku: string | null
  name: string
  description: string | null
  unit: string
  hsn_code: string | null
  gst_rate_percent: number | string
  cost_price_paise: number | string
  selling_price_paise: number | string | null
  current_stock_qty: number | string | null
  min_stock_alert: number | string
  is_active: boolean
  is_review_required: boolean
  source_notes: string | null
  parent_category_name?: string
  subcategory_name?: string
}

export interface Customer {
  id: number
  name: string
  phone: string | null
  email: string | null
  address: string | null
  state: string
  state_code: string
  gstin: string | null
  opening_balance_paise: number | string
  current_balance_paise: number | string
  credit_limit_paise: number | string
  is_active: boolean
  notes: string | null
  invoices_count?: number
  last_activity_date?: string | number | null
}

export interface LedgerTransaction {
  id: number
  customer_id: number
  customer_name?: string
  customer_phone?: string
  transaction_date: string | number
  transaction_type: "DEBIT" | "CREDIT"
  amount_paise: string | number
  running_balance_paise: string | number
  reference_type: string
  reference_id: number | null
  description: string
  notes?: string | null
}

export interface Invoice {
  id: number
  invoice_number: string
  invoice_type?: "GST" | "NON_GST"
  month_bucket?: string
  customer_id: number
  customer_name: string
  customer_phone?: string
  customer_gstin?: string
  invoice_date: string | number
  due_date?: string | number | null
  status: "ISSUED" | "PARTIAL" | "PAID" | "CANCELLED"
  subtotal_paise: string | number
  discount_paise: string | number
  taxable_amount_paise: string | number
  cgst_paise: string | number
  sgst_paise: string | number
  igst_paise: string | number
  round_off_paise: string | number
  tax_paise: string | number
  total_amount_paise: string | number
  paid_amount_paise: string | number
  items_count?: number
}

export interface Supplier {
  id: number
  name: string
  phone: string | null
  email: string | null
  address: string | null
  state: string
  state_code: string
  gstin: string | null
  is_active: boolean
  notes: string | null
}

export interface Purchase {
  id: number
  purchase_number: string
  supplier_id: number
  supplier_name: string
  supplier_phone?: string
  supplier_gstin?: string
  purchase_date: string | number
  month_bucket: string
  supplier_invoice_number?: string
  total_amount_paise: string | number
  tax_amount_paise: string | number
  notes?: string
  items_count?: number
}

export interface PurchaseDetails {
  purchase: Purchase & {
    supplier_email?: string
    supplier_address?: string
    supplier_state?: string
  }
  items: Array<{
    id: number
    purchase_id: number
    item_id: number
    item_name_snapshot: string
    quantity: string | number
    unit_cost_paise: string | number
    total_cost_paise: string | number
    sku?: string
    unit?: string
  }>
}

export interface MonthlyInvoiceRecord {
  month_bucket: string
  total_bills: string | number
  gst_bills: string | number
  non_gst_bills: string | number
  total_amount_paise: string | number
  gst_amount_paise: string | number
  non_gst_amount_paise: string | number
  total_paid_paise: string | number
}

export interface LowStockAlert {
  id: number
  sku: string | null
  name: string
  unit: string
  current_stock_qty: string | number | null
  min_stock_alert: string | number
  parent_category_name?: string
  subcategory_name?: string
  deficit_milli: string | number
}

export interface ReportsSummary {
  summary: {
    totalSalesPaise: number
    totalPurchasesPaise: number
    totalGstSalesPaise: number
    totalNonGstSalesPaise: number
    stockValuationCostPaise: number
    stockValuationRetailPaise: number
    totalProductsCount: number
    totalStockUnits: number
    lowStockAlertsCount: number
  }
  monthlySales: Array<{
    month_bucket: string
    total_bills: string | number
    gst_bills_count: string | number
    non_gst_bills_count: string | number
    total_taxable_paise: string | number
    total_tax_collected_paise: string | number
    total_billed_paise: string | number
    gst_billed_paise: string | number
    non_gst_billed_paise: string | number
    total_collected_paise: string | number
  }>
  monthlyPurchases: Array<{
    month_bucket: string
    purchases_count: string | number
    total_purchase_paise: string | number
    total_tax_paid_paise: string | number
  }>
  lowStockAlerts: LowStockAlert[]
}

export interface InvoiceDetails {
  invoice: Invoice & {
    customer_email?: string
    customer_address?: string
    customer_state?: string
    payment_terms?: string
    delivery_terms?: string
    notes?: string
  }
  items: Array<{
    id: number
    bill_id: number
    item_id: number
    sku?: string
    item_name_snapshot: string
    unit_snapshot: string
    hsn_snapshot?: string
    gst_rate_percent: number
    quantity: string | number
    unit_price_paise: string | number
    discount_paise: string | number
    taxable_amount_paise: string | number
    cgst_paise: string | number
    sgst_paise: string | number
    igst_paise: string | number
    line_total_paise: string | number
  }>
  payments: Array<{
    id: number
    amount_paise: string | number
    payment_date: string | number
    payment_mode: string
    reference_number?: string
    notes?: string
  }>
}

/**
 * Currency Utility: Formats integer paise into standard Indian Rupee (₹)
 * e.g., 10050 -> "₹100.50"
 */
export function formatPaise(paise: number | string | null | undefined): string {
  if (paise == null) return "₹0.00"
  const num = typeof paise === "string" ? parseInt(paise, 10) : paise
  if (isNaN(num)) return "₹0.00"
  const rupees = num / 100
  return new Intl.NumberFormat("en-IN", {
    style: "currency",
    currency: "INR",
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  }).format(rupees)
}

/**
 * Quantity Utility: Formats signed milli-units
 * e.g., 5000 -> "5" or "5.0"
 */
export function formatQuantity(milliUnits: number | string | null | undefined, unit?: string): string {
  if (milliUnits == null) return "Unknown"
  const num = typeof milliUnits === "string" ? parseInt(milliUnits, 10) : milliUnits
  if (isNaN(num)) return "Unknown"
  const val = num / 1000
  const formatted = Number.isInteger(val) ? val.toString() : val.toFixed(2)
  return unit ? `${formatted} ${unit}` : formatted
}

export async function fetchApi<T>(endpoint: string, options: RequestInit = {}): Promise<T> {
  const headers = new Headers(options.headers || {})
  headers.set("Content-Type", "application/json")

  const token = localStorage.getItem("ims_auth_token")
  if (token) {
    headers.set("Authorization", `Bearer ${token}`)
  }

  const cleanEndpoint = endpoint.startsWith("/") ? endpoint : `/${endpoint}`
  const url = cleanEndpoint.startsWith("/api") ? cleanEndpoint : `/api${cleanEndpoint}`

  const response = await fetch(url, {
    ...options,
    headers,
  })

  if (response.status === 401) {
    // If unauthorized, notify listeners
    window.dispatchEvent(new CustomEvent("ims:unauthorized"))
  }

  if (!response.ok) {
    let errorDetail = `HTTP ${response.status} ${response.statusText}`
    try {
      const errJson = await response.json()
      if (errJson.error) {
        errorDetail = errJson.error
      } else if (errJson.detail) {
        errorDetail = errJson.detail
      }
    } catch {
      // Ignore JSON parse errors
    }
    throw new Error(errorDetail)
  }

  const json = await response.json()
  return (json.data !== undefined ? json.data : json) as T
}

// API Methods
export const api = {
  getHealth: () => fetchApi<HealthStatus>("/health"),
  getMetrics: () => fetchApi<DashboardMetrics>("/dashboard/metrics"),

  // Authentication & Users
  login: (credentials: { username: string; password: string }) =>
    fetchApi<{ token: string; user: User }>("/auth/login", {
      method: "POST",
      body: JSON.stringify(credentials),
    }),
  getMe: () => fetchApi<{ user: User }>("/auth/me"),
  changePassword: (data: { currentPassword: string; newPassword: string }) =>
    fetchApi<any>("/auth/change-password", { method: "POST", body: JSON.stringify(data) }),

  getUsers: () => fetchApi<User[]>("/users"),
  createUser: (data: { username: string; name: string; email?: string; phone?: string; password: string; role?: string }) =>
    fetchApi<User>("/users", { method: "POST", body: JSON.stringify(data) }),
  updateUser: (id: number, data: Partial<User>) =>
    fetchApi<User>(`/users/${id}`, { method: "PUT", body: JSON.stringify(data) }),
  resetUserPassword: (id: number, newPassword: string) =>
    fetchApi<any>(`/users/${id}/reset-password`, { method: "POST", body: JSON.stringify({ newPassword }) }),
  deleteUser: (id: number) => fetchApi<any>(`/users/${id}`, { method: "DELETE" }),

  // Masters: Parent Categories & Subcategories
  getParentCategories: () => fetchApi<ParentCategory[]>("/inventory/parent-categories"),
  createParentCategory: (data: { name: string; description?: string; display_order?: number }) =>
    fetchApi<ParentCategory>("/inventory/parent-categories", { method: "POST", body: JSON.stringify(data) }),
  updateParentCategory: (id: number, data: Partial<ParentCategory>) =>
    fetchApi<ParentCategory>(`/inventory/parent-categories/${id}`, { method: "PUT", body: JSON.stringify(data) }),
  deleteParentCategory: (id: number) => fetchApi<any>(`/inventory/parent-categories/${id}`, { method: "DELETE" }),

  getCategories: (parentId?: number) =>
    fetchApi<Subcategory[]>(`/inventory/categories${parentId ? `?parent_id=${parentId}` : ""}`),
  createCategory: (data: { parent_category_id: number; name: string; description?: string; display_order?: number }) =>
    fetchApi<Subcategory>("/inventory/categories", { method: "POST", body: JSON.stringify(data) }),
  updateCategory: (id: number, data: Partial<Subcategory>) =>
    fetchApi<Subcategory>(`/inventory/categories/${id}`, { method: "PUT", body: JSON.stringify(data) }),
  deleteCategory: (id: number) => fetchApi<any>(`/inventory/categories/${id}`, { method: "DELETE" }),
  getItems: (params: { parent_id?: number; category_id?: number; search?: string; low_stock?: boolean; review_required?: boolean } = {}) => {
    const q = new URLSearchParams()
    if (params.parent_id) q.set("parent_id", String(params.parent_id))
    if (params.category_id) q.set("category_id", String(params.category_id))
    if (params.search) q.set("search", params.search)
    if (params.low_stock) q.set("low_stock", "true")
    if (params.review_required) q.set("review_required", "true")
    const queryStr = q.toString() ? `?${q.toString()}` : ""
    return fetchApi<Item[]>(`/inventory/items${queryStr}`)
  },
  getItemById: (id: number) => fetchApi<{ item: Item; movements: any[] }>(`/inventory/items/${id}`),
  createItem: (data: Partial<Item>) =>
    fetchApi<Item>("/inventory/items", { method: "POST", body: JSON.stringify(data) }),
  updateItem: (id: number, data: Partial<Item>) =>
    fetchApi<Item>(`/inventory/items/${id}`, { method: "PUT", body: JSON.stringify(data) }),
  adjustStock: (id: number, deltaMilli: number, movementType: string, notes?: string) =>
    fetchApi<any>(`/inventory/items/${id}/adjust-stock`, {
      method: "POST",
      body: JSON.stringify({ quantity_delta: deltaMilli, movement_type: movementType, notes }),
    }),

  // Customers
  getCustomers: (params: { search?: string; filter?: "debtors" | "advances" | "settled" } = {}) => {
    const q = new URLSearchParams()
    if (params.search) q.set("search", params.search)
    if (params.filter) q.set("filter", params.filter)
    const queryStr = q.toString() ? `?${q.toString()}` : ""
    return fetchApi<Customer[]>(`/customers${queryStr}`)
  },
  getCustomerById: (id: number) =>
    fetchApi<{ customer: Customer; transactions: LedgerTransaction[]; invoices: Invoice[] }>(`/customers/${id}`),
  createCustomer: (data: Partial<Customer>) =>
    fetchApi<Customer>("/customers", { method: "POST", body: JSON.stringify(data) }),
  updateCustomer: (id: number, data: Partial<Customer>) =>
    fetchApi<Customer>(`/customers/${id}`, { method: "PUT", body: JSON.stringify(data) }),
  deleteCustomer: (id: number) => fetchApi<any>(`/customers/${id}`, { method: "DELETE" }),

  // Ledger & Payments
  getTransactions: (params: { customer_id?: number; type?: string; search?: string } = {}) => {
    const q = new URLSearchParams()
    if (params.customer_id) q.set("customer_id", String(params.customer_id))
    if (params.type) q.set("type", params.type)
    if (params.search) q.set("search", params.search)
    const queryStr = q.toString() ? `?${q.toString()}` : ""
    return fetchApi<LedgerTransaction[]>(`/ledger/transactions${queryStr}`)
  },
  recordPayment: (data: {
    customer_id: number
    amount_paise: number
    payment_mode: string
    bill_id?: number
    reference_number?: string
    notes?: string
  }) => fetchApi<any>("/ledger/payments", { method: "POST", body: JSON.stringify(data) }),
  reverseTransaction: (transaction_id: number, reason: string) =>
    fetchApi<any>("/ledger/transactions/reverse", {
      method: "POST",
      body: JSON.stringify({ transaction_id, reason }),
    }),

  // Invoices & Billing (GST & Non-GST)
  getInvoices: (params: { status?: string; type?: "GST" | "NON_GST" | "ALL"; month?: string; customer_id?: number; search?: string } = {}) => {
    const q = new URLSearchParams()
    if (params.status) q.set("status", params.status)
    if (params.type && params.type !== "ALL") q.set("type", params.type)
    if (params.month) q.set("month", params.month)
    if (params.customer_id) q.set("customer_id", String(params.customer_id))
    if (params.search) q.set("search", params.search)
    const queryStr = q.toString() ? `?${q.toString()}` : ""
    return fetchApi<Invoice[]>(`/invoices${queryStr}`)
  },
  getInvoiceById: (id: number) => fetchApi<InvoiceDetails>(`/invoices/${id}`),
  getMonthlyInvoiceRecords: () => fetchApi<MonthlyInvoiceRecord[]>("/invoices/monthly-records"),
  createInvoice: (data: any) =>
    fetchApi<Invoice>("/invoices", { method: "POST", body: JSON.stringify(data) }),
  cancelInvoice: (id: number, reason: string) =>
    fetchApi<any>(`/invoices/${id}/cancel`, { method: "POST", body: JSON.stringify({ reason }) }),

  // Purchase Management & Suppliers
  getSuppliers: (search?: string) =>
    fetchApi<Supplier[]>(`/suppliers${search ? `?search=${encodeURIComponent(search)}` : ""}`),
  createSupplier: (data: Partial<Supplier>) =>
    fetchApi<Supplier>("/suppliers", { method: "POST", body: JSON.stringify(data) }),
  updateSupplier: (id: number, data: Partial<Supplier>) =>
    fetchApi<Supplier>(`/suppliers/${id}`, { method: "PUT", body: JSON.stringify(data) }),
  deleteSupplier: (id: number) => fetchApi<any>(`/suppliers/${id}`, { method: "DELETE" }),
  getPurchases: (params: { supplier_id?: number; month?: string; search?: string } = {}) => {
    const q = new URLSearchParams()
    if (params.supplier_id) q.set("supplier_id", String(params.supplier_id))
    if (params.month) q.set("month", params.month)
    if (params.search) q.set("search", params.search)
    const queryStr = q.toString() ? `?${q.toString()}` : ""
    return fetchApi<Purchase[]>(`/purchases${queryStr}`)
  },
  getPurchaseById: (id: number) => fetchApi<PurchaseDetails>(`/purchases/${id}`),
  createPurchase: (data: {
    supplier_id: number
    supplier_invoice_number?: string
    purchase_date?: number
    items: Array<{ item_id: number; quantity_milli: number; unit_cost_paise: number }>
    tax_amount_paise?: number
    notes?: string
  }) => fetchApi<Purchase>("/purchases", { method: "POST", body: JSON.stringify(data) }),

  // Low Stock Alerts (< 50 pcs)
  getLowStockAlerts: () =>
    fetchApi<{ thresholdPieces: number; count: number; items: LowStockAlert[] }>("/inventory/low-stock-alerts"),

  // Reports & Analytics
  getReports: () => fetchApi<ReportsSummary>("/reports/summary"),

  // Settings
  getSettings: () => fetchApi<Record<string, string>>("/settings"),
  updateSettings: (data: Record<string, string>) =>
    fetchApi<any>("/settings", { method: "PUT", body: JSON.stringify(data) }),
}
