import React, { useState } from "react"
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query"
import {
  Package,
  Layers,
  Users,
  ShoppingBag,
  Building,
  Plus,
  Search,
  Edit2,
  Trash2,
  X,
  CheckCircle2,
  Sliders,
  DollarSign,
} from "lucide-react"
import {
  api,
  formatPaise,
  formatQuantity,
  type Item,
  type ParentCategory,
  type Subcategory,
  type Customer,
  type Supplier,
} from "../../lib/api"
import { cn } from "../../lib/utils"
import { useAuth } from "../auth/AuthContext"

type MasterTab = "items" | "categories" | "customers" | "suppliers" | "company"

export const MastersHubScreen: React.FC = () => {
  const queryClient = useQueryClient()
  const { isSuperAdmin, isAdmin } = useAuth()
  const [activeTab, setActiveTab] = useState<MasterTab>("categories")
  const [search, setSearch] = useState("")

  // =========================================================================
  // 1. CATEGORY MASTERS STATE
  // =========================================================================
  const [selectedParentId, setSelectedParentId] = useState<number | null>(null)
  const [isAddParentModal, setIsAddParentModal] = useState(false)
  const [isEditParentModal, setIsEditParentModal] = useState<ParentCategory | null>(null)
  const [isAddSubModal, setIsAddSubModal] = useState(false)
  const [isEditSubModal, setIsEditSubModal] = useState<Subcategory | null>(null)

  const [parentForm, setParentForm] = useState({ name: "", description: "", display_order: "0" })
  const [subForm, setSubForm] = useState({ name: "", description: "", display_order: "0" })

  // =========================================================================
  // 2. PRODUCT MASTER STATE
  // =========================================================================
  const [productFilterParent, setProductFilterParent] = useState<number | undefined>()
  const [productFilterCategory, setProductFilterCategory] = useState<number | undefined>()
  const [isAddProductModal, setIsAddProductModal] = useState(false)
  const [editingProduct, setEditingProduct] = useState<Item | null>(null)
  const [productForm, setProductForm] = useState({
    parent_category_id: "",
    category_id: "",
    sku: "",
    name: "",
    description: "",
    unit: "PCS",
    hsn_code: "8480",
    gst_rate_percent: "18.0",
    cost_price_rupees: "",
    selling_price_rupees: "",
    initial_stock_units: "0",
    min_stock_alert_units: "10",
  })

  // =========================================================================
  // 3. CUSTOMER MASTER STATE
  // =========================================================================
  const [isAddCustomerModal, setIsAddCustomerModal] = useState(false)
  const [customerForm, setCustomerForm] = useState({
    name: "",
    phone: "",
    email: "",
    address: "",
    state: "Uttar Pradesh",
    state_code: "09",
    gstin: "",
    opening_balance_rupees: "0",
    credit_limit_rupees: "0",
  })

  // =========================================================================
  // 4. SUPPLIER MASTER STATE
  // =========================================================================
  const [isAddSupplierModal, setIsAddSupplierModal] = useState(false)
  const [supplierForm, setSupplierForm] = useState({
    name: "",
    phone: "",
    email: "",
    address: "",
    state: "Maharashtra",
    state_code: "27",
    gstin: "",
    notes: "",
  })

  // =========================================================================
  // 5. COMPANY PROFILE STATE
  // =========================================================================
  const [companySettings, setCompanySettings] = useState<Record<string, string>>({})
  const [companySaveSuccess, setCompanySaveSuccess] = useState(false)

  // =========================================================================
  // QUERIES
  // =========================================================================
  const { data: parentCategories = [] } = useQuery<ParentCategory[]>({
    queryKey: ["parent-categories"],
    queryFn: api.getParentCategories,
  })

  React.useEffect(() => {
    if (!selectedParentId && parentCategories.length > 0) {
      setSelectedParentId(parentCategories[0].id)
    }
  }, [parentCategories, selectedParentId])

  const { data: subcategories = [] } = useQuery<Subcategory[]>({
    queryKey: ["categories", selectedParentId],
    queryFn: () => (selectedParentId ? api.getCategories(selectedParentId) : Promise.resolve([])),
    enabled: !!selectedParentId,
  })

  const { data: items = [] } = useQuery<Item[]>({
    queryKey: ["items", productFilterParent, productFilterCategory, search],
    queryFn: () =>
      api.getItems({
        parent_id: productFilterParent,
        category_id: productFilterCategory,
        search,
      }),
    enabled: activeTab === "items",
  })

  const { data: customers = [], refetch: refetchCustomers } = useQuery<Customer[]>({
    queryKey: ["customers", search],
    queryFn: () => api.getCustomers({ search }),
    enabled: activeTab === "customers",
  })

  const { data: suppliers = [], refetch: refetchSuppliers } = useQuery<Supplier[]>({
    queryKey: ["suppliers", search],
    queryFn: () => api.getSuppliers(search),
    enabled: activeTab === "suppliers",
  })

  const { data: settings = {} } = useQuery({
    queryKey: ["app-settings"],
    queryFn: () => api.getSettings(),
    enabled: activeTab === "company",
  })

  React.useEffect(() => {
    if (settings && Object.keys(settings).length > 0) {
      setCompanySettings(settings)
    }
  }, [settings])

  // Subcategories for product form
  const productFormParentId = productForm.parent_category_id ? parseInt(productForm.parent_category_id, 10) : undefined
  const { data: formSubcategories = [] } = useQuery<Subcategory[]>({
    queryKey: ["categories", productFormParentId],
    queryFn: () => (productFormParentId ? api.getCategories(productFormParentId) : Promise.resolve([])),
    enabled: !!productFormParentId,
  })

  // =========================================================================
  // MUTATIONS: CATEGORIES
  // =========================================================================
  const createParentMutation = useMutation({
    mutationFn: (data: typeof parentForm) =>
      api.createParentCategory({
        name: data.name,
        description: data.description,
        display_order: parseInt(data.display_order, 10) || 0,
      }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["parent-categories"] })
      setIsAddParentModal(false)
      setParentForm({ name: "", description: "", display_order: "0" })
    },
    onError: (err: any) => alert(err.message || "Failed to create parent category"),
  })

  const updateParentMutation = useMutation({
    mutationFn: ({ id, data }: { id: number; data: Partial<ParentCategory> }) =>
      api.updateParentCategory(id, data),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["parent-categories"] })
      setIsEditParentModal(null)
    },
    onError: (err: any) => alert(err.message || "Failed to update parent category"),
  })

  const deleteParentMutation = useMutation({
    mutationFn: (id: number) => api.deleteParentCategory(id),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["parent-categories"] })
      if (selectedParentId) setSelectedParentId(null)
    },
    onError: (err: any) => alert(err.message || "Failed to delete parent category"),
  })

  const createSubMutation = useMutation({
    mutationFn: (data: typeof subForm) =>
      api.createCategory({
        parent_category_id: selectedParentId!,
        name: data.name,
        description: data.description,
        display_order: parseInt(data.display_order, 10) || 0,
      }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["categories", selectedParentId] })
      setIsAddSubModal(false)
      setSubForm({ name: "", description: "", display_order: "0" })
    },
    onError: (err: any) => alert(err.message || "Failed to create subcategory"),
  })

  const updateSubMutation = useMutation({
    mutationFn: ({ id, data }: { id: number; data: Partial<Subcategory> }) =>
      api.updateCategory(id, data),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["categories", selectedParentId] })
      setIsEditSubModal(null)
    },
    onError: (err: any) => alert(err.message || "Failed to update subcategory"),
  })

  const deleteSubMutation = useMutation({
    mutationFn: (id: number) => api.deleteCategory(id),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["categories", selectedParentId] })
    },
    onError: (err: any) => alert(err.message || "Failed to delete subcategory"),
  })

  // =========================================================================
  // MUTATIONS: PRODUCTS
  // =========================================================================
  const createProductMutation = useMutation({
    mutationFn: (payload: any) => api.createItem(payload),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["items"] })
      setIsAddProductModal(false)
      setProductForm({
        parent_category_id: "",
        category_id: "",
        sku: "",
        name: "",
        description: "",
        unit: "PCS",
        hsn_code: "8480",
        gst_rate_percent: "18.0",
        cost_price_rupees: "",
        selling_price_rupees: "",
        initial_stock_units: "0",
        min_stock_alert_units: "10",
      })
    },
    onError: (err: any) => alert(err.message || "Failed to create product"),
  })

  const updateProductMutation = useMutation({
    mutationFn: ({ id, data }: { id: number; data: Partial<Item> }) => api.updateItem(id, data),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["items"] })
      setEditingProduct(null)
    },
    onError: (err: any) => alert(err.message || "Failed to update product"),
  })

  // =========================================================================
  // MUTATIONS: CUSTOMERS & SUPPLIERS & COMPANY
  // =========================================================================
  const createCustomerMutation = useMutation({
    mutationFn: (data: typeof customerForm) =>
      api.createCustomer({
        name: data.name,
        phone: data.phone,
        email: data.email,
        address: data.address,
        state: data.state,
        state_code: data.state_code,
        gstin: data.gstin,
        opening_balance_paise: Math.round(parseFloat(data.opening_balance_rupees || "0") * 100),
        credit_limit_paise: Math.round(parseFloat(data.credit_limit_rupees || "0") * 100),
      }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["customers"] })
      setIsAddCustomerModal(false)
      setCustomerForm({
        name: "",
        phone: "",
        email: "",
        address: "",
        state: "Uttar Pradesh",
        state_code: "09",
        gstin: "",
        opening_balance_rupees: "0",
        credit_limit_rupees: "0",
      })
    },
    onError: (err: any) => alert(err.message || "Failed to create customer"),
  })

  const createSupplierMutation = useMutation({
    mutationFn: (data: typeof supplierForm) => api.createSupplier(data),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["suppliers"] })
      setIsAddSupplierModal(false)
      setSupplierForm({
        name: "",
        phone: "",
        email: "",
        address: "",
        state: "Maharashtra",
        state_code: "27",
        gstin: "",
        notes: "",
      })
    },
    onError: (err: any) => alert(err.message || "Failed to create supplier"),
  })

  const saveCompanySettingsMutation = useMutation({
    mutationFn: (data: Record<string, string>) => api.updateSettings(data),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["app-settings"] })
      setCompanySaveSuccess(true)
      setTimeout(() => setCompanySaveSuccess(false), 3000)
    },
    onError: (err: any) => alert(err.message || "Failed to update business profile"),
  })

  const selectedParent = parentCategories.find((p) => p.id === selectedParentId)

  return (
    <div className="space-y-6 max-w-7xl mx-auto">
      {/* Page Title */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h2 className="text-xl font-bold text-[#1F2421] tracking-tight flex items-center gap-2">
            <Sliders className="w-5 h-5 text-[#2D5A43]" />
            <span>Enterprise Masters & Hierarchy Administration</span>
          </h2>
          <p className="text-xs text-[#66706B] mt-0.5">
            Centralized data registry: manage products, category taxonomy, customer ledger accounts, vendors, and business profile.
          </p>
        </div>
      </div>

      {/* Masters Navigation Tabs */}
      <div className="flex border-b border-[#E5E2DA] gap-6 text-xs font-medium">
        <button
          onClick={() => {
            setActiveTab("categories")
            setSearch("")
          }}
          className={cn(
            "pb-3 flex items-center gap-2 border-b-2 transition-all cursor-pointer",
            activeTab === "categories"
              ? "text-[#2D5A43] border-[#2D5A43] font-bold"
              : "text-[#66706B] border-transparent hover:text-[#1F2421]"
          )}
        >
          <Layers className="w-4 h-4" />
          <span>Category &amp; Taxonomy Master</span>
        </button>

        <button
          onClick={() => {
            setActiveTab("items")
            setSearch("")
          }}
          className={cn(
            "pb-3 flex items-center gap-2 border-b-2 transition-all cursor-pointer",
            activeTab === "items"
              ? "text-[#2D5A43] border-[#2D5A43] font-bold"
              : "text-[#66706B] border-transparent hover:text-[#1F2421]"
          )}
        >
          <Package className="w-4 h-4" />
          <span>Product / Item Master</span>
        </button>

        <button
          onClick={() => {
            setActiveTab("customers")
            setSearch("")
          }}
          className={cn(
            "pb-3 flex items-center gap-2 border-b-2 transition-all cursor-pointer",
            activeTab === "customers"
              ? "text-[#2D5A43] border-[#2D5A43] font-bold"
              : "text-[#66706B] border-transparent hover:text-[#1F2421]"
          )}
        >
          <Users className="w-4 h-4" />
          <span>Customer Accounts Master</span>
        </button>

        <button
          onClick={() => {
            setActiveTab("suppliers")
            setSearch("")
          }}
          className={cn(
            "pb-3 flex items-center gap-2 border-b-2 transition-all cursor-pointer",
            activeTab === "suppliers"
              ? "text-[#2D5A43] border-[#2D5A43] font-bold"
              : "text-[#66706B] border-transparent hover:text-[#1F2421]"
          )}
        >
          <ShoppingBag className="w-4 h-4" />
          <span>Supplier Master</span>
        </button>

        <button
          onClick={() => {
            setActiveTab("company")
            setSearch("")
          }}
          className={cn(
            "pb-3 flex items-center gap-2 border-b-2 transition-all cursor-pointer",
            activeTab === "company"
              ? "text-[#2D5A43] border-[#2D5A43] font-bold"
              : "text-[#66706B] border-transparent hover:text-[#1F2421]"
          )}
        >
          <Building className="w-4 h-4" />
          <span>Company &amp; Bank Profile Master</span>
        </button>
      </div>

      {/* ========================================================================= */}
      {/* TAB 1: CATEGORY & TAXONOMY MASTER */}
      {/* ========================================================================= */}
      {activeTab === "categories" && (
        <div className="grid grid-cols-1 md:grid-cols-12 gap-6">
          {/* Left Column: Parent Categories */}
          <div className="md:col-span-5 space-y-4">
            <div className="flex items-center justify-between">
              <div>
                <h3 className="font-bold text-sm text-[#1F2421] flex items-center gap-1.5">
                  <Layers className="w-4 h-4 text-[#2D5A43]" />
                  <span>Parent Categories (Folder Level)</span>
                </h3>
                <p className="text-[11px] text-[#66706B]">Root tooling lines (e.g., Ejector Pin, Spring)</p>
              </div>

              {isAdmin && (
                <button
                  onClick={() => {
                    setParentForm({ name: "", description: "", display_order: String(parentCategories.length + 1) })
                    setIsAddParentModal(true)
                  }}
                  className="px-2.5 py-1.5 rounded-lg bg-[#2D5A43] hover:bg-[#234735] text-white text-[11px] font-semibold flex items-center gap-1 cursor-pointer"
                >
                  <Plus className="w-3.5 h-3.5" />
                  <span>Add Parent</span>
                </button>
              )}
            </div>

            <div className="space-y-2">
              {parentCategories.map((p) => {
                const isSelected = selectedParentId === p.id
                return (
                  <div
                    key={p.id}
                    onClick={() => setSelectedParentId(p.id)}
                    className={cn(
                      "p-3.5 rounded-xl border transition-all cursor-pointer flex items-center justify-between",
                      isSelected
                        ? "bg-[#2D5A43]/10 border-[#2D5A43] shadow-xs"
                        : "bg-white border-[#E5E2DA] hover:border-[#C5C2BA]"
                    )}
                  >
                    <div>
                      <div className="flex items-center gap-2">
                        <span className="font-semibold text-xs text-[#1F2421]">{p.name}</span>
                        <span className="text-[10px] px-1.5 py-0.2 rounded bg-[#EAE8E3] text-[#66706B]">
                          Order #{p.display_order}
                        </span>
                      </div>
                      <p className="text-[11px] text-[#8C887E] mt-0.5 line-clamp-1">
                        {p.description || "No description provided"}
                      </p>
                    </div>

                    <div className="flex items-center gap-2">
                      <span className="text-[11px] font-bold text-[#2D5A43]">
                        {p.subcategory_count || 0} Types
                      </span>

                      {isSuperAdmin && (
                        <div className="inline-flex items-center gap-1" onClick={(e) => e.stopPropagation()}>
                          <button
                            onClick={() => {
                              setIsEditParentModal(p)
                              setParentForm({
                                name: p.name,
                                description: p.description || "",
                                display_order: String(p.display_order),
                              })
                            }}
                            className="p-1 text-[#8C887E] hover:text-[#1F2421] cursor-pointer"
                          >
                            <Edit2 className="w-3 h-3" />
                          </button>
                          <button
                            onClick={() => {
                              if (window.confirm(`Delete parent category '${p.name}'?`)) {
                                deleteParentMutation.mutate(p.id)
                              }
                            }}
                            className="p-1 text-rose-500 hover:text-rose-700 cursor-pointer"
                          >
                            <Trash2 className="w-3 h-3" />
                          </button>
                        </div>
                      )}
                    </div>
                  </div>
                )
              })}
            </div>
          </div>

          {/* Right Column: Subcategories under selected parent */}
          <div className="md:col-span-7 space-y-4">
            <div className="flex items-center justify-between">
              <div>
                <h3 className="font-bold text-sm text-[#1F2421] flex items-center gap-1.5">
                  <Sliders className="w-4 h-4 text-[#2D5A43]" />
                  <span>Subcategories &amp; Types for: {selectedParent?.name || "Select Category"}</span>
                </h3>
                <p className="text-[11px] text-[#66706B]">
                  Diameters &amp; specifications (e.g., 1 mm, 1.5 mm, 2 mm, 25 mm)
                </p>
              </div>

              {isAdmin && selectedParentId && (
                <button
                  onClick={() => {
                    setSubForm({ name: "", description: "", display_order: String(subcategories.length + 1) })
                    setIsAddSubModal(true)
                  }}
                  className="px-2.5 py-1.5 rounded-lg bg-[#2D5A43] hover:bg-[#234735] text-white text-[11px] font-semibold flex items-center gap-1 cursor-pointer"
                >
                  <Plus className="w-3.5 h-3.5" />
                  <span>Add Type/Diameter</span>
                </button>
              )}
            </div>

            <div className="bg-white rounded-xl border border-[#E5E2DA] shadow-xs overflow-hidden">
              <table className="w-full text-left text-xs border-collapse">
                <thead>
                  <tr className="bg-[#FAF9F5] border-b border-[#E5E2DA] text-[#66706B] font-medium uppercase tracking-wider text-[11px]">
                    <th className="py-2.5 px-4">Type / Diameter</th>
                    <th className="py-2.5 px-4">Order</th>
                    <th className="py-2.5 px-4">Products Linked</th>
                    <th className="py-2.5 px-4 text-right">Actions</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-[#E5E2DA]">
                  {subcategories.length === 0 ? (
                    <tr>
                      <td colSpan={4} className="py-8 text-center text-[#A39E93]">
                        No subcategories defined for this parent category.
                      </td>
                    </tr>
                  ) : (
                    subcategories.map((s) => (
                      <tr key={s.id} className="hover:bg-[#FAF9F5]/60 transition-colors">
                        <td className="py-2.5 px-4 font-semibold text-[#1F2421]">{s.name}</td>
                        <td className="py-2.5 px-4 text-[#66706B]">#{s.display_order}</td>
                        <td className="py-2.5 px-4 text-[#2D5A43] font-bold">
                          {s.item_count || 0} Items
                        </td>
                        <td className="py-2.5 px-4 text-right">
                          {isSuperAdmin && (
                            <div className="inline-flex items-center gap-1.5">
                              <button
                                onClick={() => {
                                  setIsEditSubModal(s)
                                  setSubForm({
                                    name: s.name,
                                    description: s.description || "",
                                    display_order: String(s.display_order),
                                  })
                                }}
                                className="p-1 text-[#8C887E] hover:text-[#1F2421] cursor-pointer"
                              >
                                <Edit2 className="w-3 h-3" />
                              </button>
                              <button
                                onClick={() => {
                                  if (window.confirm(`Delete subcategory '${s.name}'?`)) {
                                    deleteSubMutation.mutate(s.id)
                                  }
                                }}
                                className="p-1 text-rose-500 hover:text-rose-700 cursor-pointer"
                              >
                                <Trash2 className="w-3 h-3" />
                              </button>
                            </div>
                          )}
                        </td>
                      </tr>
                    ))
                  )}
                </tbody>
              </table>
            </div>
          </div>
        </div>
      )}

      {/* ========================================================================= */}
      {/* TAB 2: PRODUCT / ITEM MASTER */}
      {/* ========================================================================= */}
      {activeTab === "items" && (
        <div className="space-y-4">
          <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
            <div className="flex flex-wrap items-center gap-3 flex-1">
              <div className="bg-white p-2.5 rounded-lg border border-[#E5E2DA] flex items-center gap-2 flex-1 min-w-[200px]">
                <Search className="w-4 h-4 text-[#A39E93]" />
                <input
                  type="text"
                  value={search}
                  onChange={(e) => setSearch(e.target.value)}
                  placeholder="Search products by SKU, name, or HSN..."
                  className="w-full text-xs bg-transparent focus:outline-none"
                />
              </div>

              <select
                value={productFilterParent || ""}
                onChange={(e) => {
                  const val = e.target.value ? parseInt(e.target.value, 10) : undefined
                  setProductFilterParent(val)
                  setProductFilterCategory(undefined)
                }}
                className="bg-white p-2.5 rounded-lg border border-[#E5E2DA] text-xs font-medium focus:outline-none"
              >
                <option value="">All Parent Categories</option>
                {parentCategories.map((p) => (
                  <option key={p.id} value={p.id}>
                    {p.name}
                  </option>
                ))}
              </select>
            </div>

            {isAdmin && (
              <button
                onClick={() => {
                  setProductForm({
                    parent_category_id: parentCategories[0]?.id ? String(parentCategories[0].id) : "",
                    category_id: "",
                    sku: "",
                    name: "",
                    description: "",
                    unit: "PCS",
                    hsn_code: "8480",
                    gst_rate_percent: "18.0",
                    cost_price_rupees: "",
                    selling_price_rupees: "",
                    initial_stock_units: "0",
                    min_stock_alert_units: "10",
                  })
                  setIsAddProductModal(true)
                }}
                className="inline-flex items-center gap-2 px-3.5 py-2.5 rounded-lg bg-[#2D5A43] hover:bg-[#234735] text-white text-xs font-semibold cursor-pointer shrink-0"
              >
                <Plus className="w-4 h-4" />
                <span>Add Product Master</span>
              </button>
            )}
          </div>

          <div className="bg-white rounded-xl border border-[#E5E2DA] shadow-xs overflow-hidden">
            <div className="overflow-x-auto">
              <table className="w-full text-left text-xs border-collapse">
                <thead>
                  <tr className="bg-[#FAF9F5] border-b border-[#E5E2DA] text-[#66706B] font-medium uppercase tracking-wider text-[11px]">
                    <th className="py-2.5 px-4">SKU / Code</th>
                    <th className="py-2.5 px-4">Product Name</th>
                    <th className="py-2.5 px-4">Category &amp; Type</th>
                    <th className="py-2.5 px-4">HSN &amp; GST</th>
                    <th className="py-2.5 px-4">Cost Price</th>
                    <th className="py-2.5 px-4">Selling Price</th>
                    <th className="py-2.5 px-4">Stock</th>
                    <th className="py-2.5 px-4 text-right">Actions</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-[#E5E2DA]">
                  {items.map((item) => (
                    <tr key={item.id} className="hover:bg-[#FAF9F5]/60 transition-colors">
                      <td className="py-2.5 px-4 font-mono font-medium text-[#4A4742]">
                        {item.sku || "—"}
                      </td>
                      <td className="py-2.5 px-4 font-semibold text-[#1F2421]">{item.name}</td>
                      <td className="py-2.5 px-4 text-[11px] text-[#66706B]">
                        <span className="font-medium text-[#1F2421]">{item.parent_category_name}</span> &bull;{" "}
                        {item.subcategory_name}
                      </td>
                      <td className="py-2.5 px-4 text-[11px]">
                        <span className="font-mono text-[#4A4742]">{item.hsn_code || "8480"}</span>{" "}
                        <span className="text-[#8C887E]">({item.gst_rate_percent}%)</span>
                      </td>
                      <td className="py-2.5 px-4 font-mono text-[#66706B]">
                        {formatPaise(item.cost_price_paise)}
                      </td>
                      <td className="py-2.5 px-4 font-mono font-bold text-[#1F2421]">
                        {formatPaise(item.selling_price_paise)}
                      </td>
                      <td className="py-2.5 px-4">
                        <span
                          className={cn(
                            "font-bold text-xs",
                            Number(item.current_stock_qty || 0) < 50000 ? "text-amber-700" : "text-emerald-700"
                          )}
                        >
                          {formatQuantity(item.current_stock_qty, item.unit)}
                        </span>
                      </td>
                      <td className="py-2.5 px-4 text-right">
                        {isAdmin && (
                          <button
                            onClick={() => setEditingProduct(item)}
                            className="p-1 text-[#8C887E] hover:text-[#1F2421] cursor-pointer"
                          >
                            <Edit2 className="w-3.5 h-3.5" />
                          </button>
                        )}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>
        </div>
      )}

      {/* ========================================================================= */}
      {/* TAB 3: CUSTOMER ACCOUNTS MASTER */}
      {/* ========================================================================= */}
      {activeTab === "customers" && (
        <div className="space-y-4">
          <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
            <div className="bg-white p-2.5 rounded-lg border border-[#E5E2DA] flex items-center gap-2 flex-1 max-w-md">
              <Search className="w-4 h-4 text-[#A39E93]" />
              <input
                type="text"
                value={search}
                onChange={(e) => setSearch(e.target.value)}
                placeholder="Search customers by name, phone or GSTIN..."
                className="w-full text-xs bg-transparent focus:outline-none"
              />
            </div>

            {isAdmin && (
              <button
                onClick={() => setIsAddCustomerModal(true)}
                className="inline-flex items-center gap-2 px-3.5 py-2.5 rounded-lg bg-[#2D5A43] hover:bg-[#234735] text-white text-xs font-semibold cursor-pointer shrink-0"
              >
                <Plus className="w-4 h-4" />
                <span>Add Customer Account</span>
              </button>
            )}
          </div>

          <div className="bg-white rounded-xl border border-[#E5E2DA] shadow-xs overflow-hidden">
            <table className="w-full text-left text-xs border-collapse">
              <thead>
                <tr className="bg-[#FAF9F5] border-b border-[#E5E2DA] text-[#66706B] font-medium uppercase tracking-wider text-[11px]">
                  <th className="py-2.5 px-4">Customer Name</th>
                  <th className="py-2.5 px-4">Phone / Email</th>
                  <th className="py-2.5 px-4">State &amp; Code</th>
                  <th className="py-2.5 px-4">GSTIN</th>
                  <th className="py-2.5 px-4">Ledger Balance</th>
                  <th className="py-2.5 px-4 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[#E5E2DA]">
                {customers.map((c) => (
                  <tr key={c.id} className="hover:bg-[#FAF9F5]/60 transition-colors">
                    <td className="py-2.5 px-4 font-semibold text-[#1F2421]">{c.name}</td>
                    <td className="py-2.5 px-4 text-[11px] text-[#66706B]">
                      <div>{c.phone || "—"}</div>
                      <div className="text-[10px] text-[#8C887E]">{c.email}</div>
                    </td>
                    <td className="py-2.5 px-4 text-[11px]">
                      {c.state} ({c.state_code})
                    </td>
                    <td className="py-2.5 px-4 font-mono text-[11px] text-[#4A4742]">
                      {c.gstin || <span className="text-[#A39E93] italic">Unregistered</span>}
                    </td>
                    <td className="py-2.5 px-4 font-bold text-xs">
                      {formatPaise(c.current_balance_paise)}
                    </td>
                    <td className="py-2.5 px-4 text-right">
                      {isSuperAdmin && (
                        <button
                          onClick={() => {
                            if (window.confirm(`Deactivate customer '${c.name}'?`)) {
                              api.deleteCustomer(c.id).then(() => refetchCustomers())
                            }
                          }}
                          className="p-1 text-rose-500 hover:text-rose-700 cursor-pointer"
                        >
                          <Trash2 className="w-3.5 h-3.5" />
                        </button>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {/* ========================================================================= */}
      {/* TAB 4: SUPPLIER MASTER */}
      {/* ========================================================================= */}
      {activeTab === "suppliers" && (
        <div className="space-y-4">
          <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
            <div className="bg-white p-2.5 rounded-lg border border-[#E5E2DA] flex items-center gap-2 flex-1 max-w-md">
              <Search className="w-4 h-4 text-[#A39E93]" />
              <input
                type="text"
                value={search}
                onChange={(e) => setSearch(e.target.value)}
                placeholder="Search suppliers by name, phone or GSTIN..."
                className="w-full text-xs bg-transparent focus:outline-none"
              />
            </div>

            {isAdmin && (
              <button
                onClick={() => setIsAddSupplierModal(true)}
                className="inline-flex items-center gap-2 px-3.5 py-2.5 rounded-lg bg-[#2D5A43] hover:bg-[#234735] text-white text-xs font-semibold cursor-pointer shrink-0"
              >
                <Plus className="w-4 h-4" />
                <span>Add Vendor / Supplier</span>
              </button>
            )}
          </div>

          <div className="bg-white rounded-xl border border-[#E5E2DA] shadow-xs overflow-hidden">
            <table className="w-full text-left text-xs border-collapse">
              <thead>
                <tr className="bg-[#FAF9F5] border-b border-[#E5E2DA] text-[#66706B] font-medium uppercase tracking-wider text-[11px]">
                  <th className="py-2.5 px-4">Supplier / Vendor</th>
                  <th className="py-2.5 px-4">Phone / Contact</th>
                  <th className="py-2.5 px-4">Location</th>
                  <th className="py-2.5 px-4">GSTIN</th>
                  <th className="py-2.5 px-4 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[#E5E2DA]">
                {suppliers.map((s) => (
                  <tr key={s.id} className="hover:bg-[#FAF9F5]/60 transition-colors">
                    <td className="py-2.5 px-4 font-semibold text-[#1F2421]">{s.name}</td>
                    <td className="py-2.5 px-4 text-[11px] text-[#66706B]">
                      <div>{s.phone || "—"}</div>
                      <div className="text-[10px] text-[#8C887E]">{s.email}</div>
                    </td>
                    <td className="py-2.5 px-4 text-[11px]">
                      {s.address ? `${s.address}, ` : ""}
                      {s.state} ({s.state_code})
                    </td>
                    <td className="py-2.5 px-4 font-mono text-[11px] text-[#4A4742]">
                      {s.gstin || "—"}
                    </td>
                    <td className="py-2.5 px-4 text-right">
                      {isSuperAdmin && (
                        <button
                          onClick={() => {
                            if (window.confirm(`Deactivate supplier '${s.name}'?`)) {
                              api.deleteSupplier(s.id).then(() => refetchSuppliers())
                            }
                          }}
                          className="p-1 text-rose-500 hover:text-rose-700 cursor-pointer"
                        >
                          <Trash2 className="w-3.5 h-3.5" />
                        </button>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {/* ========================================================================= */}
      {/* TAB 5: COMPANY PROFILE & BANK MASTER */}
      {/* ========================================================================= */}
      {activeTab === "company" && (
        <form
          onSubmit={(e) => {
            e.preventDefault()
            saveCompanySettingsMutation.mutate(companySettings)
          }}
          className="space-y-6 max-w-4xl"
        >
          {companySaveSuccess && (
            <div className="p-3 rounded-lg bg-emerald-50 border border-emerald-200 text-emerald-800 text-xs flex items-center gap-2">
              <CheckCircle2 className="w-4 h-4 text-emerald-600 shrink-0" />
              <span>Business Profile Master updated successfully.</span>
            </div>
          )}

          <div className="p-6 bg-white rounded-xl border border-[#E5E2DA] shadow-xs space-y-4">
            <h3 className="font-bold text-sm text-[#1F2421] flex items-center gap-2 pb-2 border-b border-[#E5E2DA]">
              <Building className="w-4 h-4 text-[#2D5A43]" />
              <span>Company Legal Entity Details</span>
            </h3>

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 text-xs">
              <div>
                <label className="block font-medium text-[#4A4742] mb-1">Company Trade Name</label>
                <input
                  type="text"
                  value={companySettings.business_name || ""}
                  onChange={(e) => setCompanySettings({ ...companySettings, business_name: e.target.value })}
                  className="w-full p-2.5 rounded-lg border border-[#D5D2C9] focus:outline-none focus:border-[#2D5A43]"
                />
              </div>

              <div>
                <label className="block font-medium text-[#4A4742] mb-1">GSTIN</label>
                <input
                  type="text"
                  value={companySettings.business_gstin || ""}
                  onChange={(e) => setCompanySettings({ ...companySettings, business_gstin: e.target.value })}
                  className="w-full p-2.5 rounded-lg border border-[#D5D2C9] font-mono focus:outline-none focus:border-[#2D5A43]"
                />
              </div>

              <div className="sm:col-span-2">
                <label className="block font-medium text-[#4A4742] mb-1">Registered Address</label>
                <input
                  type="text"
                  value={companySettings.business_address || ""}
                  onChange={(e) => setCompanySettings({ ...companySettings, business_address: e.target.value })}
                  className="w-full p-2.5 rounded-lg border border-[#D5D2C9] focus:outline-none focus:border-[#2D5A43]"
                />
              </div>

              <div>
                <label className="block font-medium text-[#4A4742] mb-1">Contact Phone</label>
                <input
                  type="text"
                  value={companySettings.business_phone || ""}
                  onChange={(e) => setCompanySettings({ ...companySettings, business_phone: e.target.value })}
                  className="w-full p-2.5 rounded-lg border border-[#D5D2C9] focus:outline-none focus:border-[#2D5A43]"
                />
              </div>

              <div>
                <label className="block font-medium text-[#4A4742] mb-1">Contact Email</label>
                <input
                  type="email"
                  value={companySettings.business_email || ""}
                  onChange={(e) => setCompanySettings({ ...companySettings, business_email: e.target.value })}
                  className="w-full p-2.5 rounded-lg border border-[#D5D2C9] focus:outline-none focus:border-[#2D5A43]"
                />
              </div>
            </div>
          </div>

          <div className="p-6 bg-white rounded-xl border border-[#E5E2DA] shadow-xs space-y-4">
            <h3 className="font-bold text-sm text-[#1F2421] flex items-center gap-2 pb-2 border-b border-[#E5E2DA]">
              <DollarSign className="w-4 h-4 text-[#2D5A43]" />
              <span>Commercial Bank Account Master (Printed on Invoices)</span>
            </h3>

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 text-xs">
              <div>
                <label className="block font-medium text-[#4A4742] mb-1">Bank Name</label>
                <input
                  type="text"
                  value={companySettings.bank_name || "HDFC Bank"}
                  onChange={(e) => setCompanySettings({ ...companySettings, bank_name: e.target.value })}
                  placeholder="e.g. HDFC Bank Ltd"
                  className="w-full p-2.5 rounded-lg border border-[#D5D2C9] focus:outline-none focus:border-[#2D5A43]"
                />
              </div>

              <div>
                <label className="block font-medium text-[#4A4742] mb-1">Account Number</label>
                <input
                  type="text"
                  value={companySettings.bank_account_number || "50200012345678"}
                  onChange={(e) => setCompanySettings({ ...companySettings, bank_account_number: e.target.value })}
                  className="w-full p-2.5 rounded-lg border border-[#D5D2C9] font-mono focus:outline-none focus:border-[#2D5A43]"
                />
              </div>

              <div>
                <label className="block font-medium text-[#4A4742] mb-1">IFSC Code</label>
                <input
                  type="text"
                  value={companySettings.bank_ifsc || "HDFC0001234"}
                  onChange={(e) => setCompanySettings({ ...companySettings, bank_ifsc: e.target.value.toUpperCase() })}
                  className="w-full p-2.5 rounded-lg border border-[#D5D2C9] font-mono uppercase focus:outline-none focus:border-[#2D5A43]"
                />
              </div>

              <div>
                <label className="block font-medium text-[#4A4742] mb-1">Branch</label>
                <input
                  type="text"
                  value={companySettings.bank_branch || "Industrial Area Branch"}
                  onChange={(e) => setCompanySettings({ ...companySettings, bank_branch: e.target.value })}
                  className="w-full p-2.5 rounded-lg border border-[#D5D2C9] focus:outline-none focus:border-[#2D5A43]"
                />
              </div>
            </div>
          </div>

          {isAdmin && (
            <button
              type="submit"
              disabled={saveCompanySettingsMutation.isPending}
              className="px-6 py-2.5 rounded-lg bg-[#2D5A43] hover:bg-[#234735] text-white text-xs font-semibold cursor-pointer shadow-sm disabled:opacity-50"
            >
              {saveCompanySettingsMutation.isPending ? "Saving..." : "Save Business Profile"}
            </button>
          )}
        </form>
      )}

      {/* ========================================================================= */}
      {/* MODALS */}
      {/* ========================================================================= */}

      {/* Modal: Add Parent Category */}
      {isAddParentModal && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4 backdrop-blur-xs">
          <div className="bg-white rounded-2xl border border-[#E5E2DA] shadow-xl w-full max-w-md p-6">
            <div className="flex items-center justify-between pb-3 border-b border-[#E5E2DA]">
              <h3 className="font-bold text-sm text-[#1F2421]">Add Root Parent Category</h3>
              <button onClick={() => setIsAddParentModal(false)} className="text-[#A39E93] hover:text-[#1F2421]">
                <X className="w-4 h-4" />
              </button>
            </div>
            <form
              onSubmit={(e) => {
                e.preventDefault()
                createParentMutation.mutate(parentForm)
              }}
              className="space-y-3.5 mt-4 text-xs"
            >
              <div>
                <label className="block font-medium text-[#4A4742] mb-1">
                  Category Name <span className="text-red-500">*</span>
                </label>
                <input
                  type="text"
                  required
                  value={parentForm.name}
                  onChange={(e) => setParentForm({ ...parentForm, name: e.target.value })}
                  placeholder="e.g. Ejector Pin, Spring, Parting Lock"
                  className="w-full p-2.5 rounded-lg border border-[#D5D2C9] focus:outline-none focus:border-[#2D5A43]"
                />
              </div>
              <div>
                <label className="block font-medium text-[#4A4742] mb-1">Description</label>
                <input
                  type="text"
                  value={parentForm.description}
                  onChange={(e) => setParentForm({ ...parentForm, description: e.target.value })}
                  placeholder="Tooling line overview"
                  className="w-full p-2.5 rounded-lg border border-[#D5D2C9] focus:outline-none focus:border-[#2D5A43]"
                />
              </div>
              <div>
                <label className="block font-medium text-[#4A4742] mb-1">Display Sort Order</label>
                <input
                  type="number"
                  value={parentForm.display_order}
                  onChange={(e) => setParentForm({ ...parentForm, display_order: e.target.value })}
                  className="w-full p-2.5 rounded-lg border border-[#D5D2C9] focus:outline-none focus:border-[#2D5A43]"
                />
              </div>
              <div className="flex items-center justify-end gap-2.5 pt-3 border-t border-[#E5E2DA]">
                <button
                  type="button"
                  onClick={() => setIsAddParentModal(false)}
                  className="px-3.5 py-2 rounded-lg border border-[#D5D2C9] text-[#4A4742]"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={createParentMutation.isPending}
                  className="px-4 py-2 rounded-lg bg-[#2D5A43] text-white font-semibold"
                >
                  Save Parent Category
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Modal: Edit Parent Category */}
      {isEditParentModal && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4 backdrop-blur-xs">
          <div className="bg-white rounded-2xl border border-[#E5E2DA] shadow-xl w-full max-w-md p-6">
            <div className="flex items-center justify-between pb-3 border-b border-[#E5E2DA]">
              <h3 className="font-bold text-sm text-[#1F2421]">Edit Parent Category</h3>
              <button onClick={() => setIsEditParentModal(null)} className="text-[#A39E93] hover:text-[#1F2421]">
                <X className="w-4 h-4" />
              </button>
            </div>
            <form
              onSubmit={(e) => {
                e.preventDefault()
                updateParentMutation.mutate({
                  id: isEditParentModal.id,
                  data: {
                    name: parentForm.name,
                    description: parentForm.description,
                    display_order: parseInt(parentForm.display_order, 10) || 0,
                  },
                })
              }}
              className="space-y-3.5 mt-4 text-xs"
            >
              <div>
                <label className="block font-medium text-[#4A4742] mb-1">
                  Category Name <span className="text-red-500">*</span>
                </label>
                <input
                  type="text"
                  required
                  value={parentForm.name}
                  onChange={(e) => setParentForm({ ...parentForm, name: e.target.value })}
                  className="w-full p-2.5 rounded-lg border border-[#D5D2C9] focus:outline-none focus:border-[#2D5A43]"
                />
              </div>
              <div>
                <label className="block font-medium text-[#4A4742] mb-1">Description</label>
                <input
                  type="text"
                  value={parentForm.description}
                  onChange={(e) => setParentForm({ ...parentForm, description: e.target.value })}
                  className="w-full p-2.5 rounded-lg border border-[#D5D2C9] focus:outline-none focus:border-[#2D5A43]"
                />
              </div>
              <div>
                <label className="block font-medium text-[#4A4742] mb-1">Display Sort Order</label>
                <input
                  type="number"
                  value={parentForm.display_order}
                  onChange={(e) => setParentForm({ ...parentForm, display_order: e.target.value })}
                  className="w-full p-2.5 rounded-lg border border-[#D5D2C9] focus:outline-none focus:border-[#2D5A43]"
                />
              </div>
              <div className="flex items-center justify-end gap-2.5 pt-3 border-t border-[#E5E2DA]">
                <button
                  type="button"
                  onClick={() => setIsEditParentModal(null)}
                  className="px-3.5 py-2 rounded-lg border border-[#D5D2C9] text-[#4A4742]"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={updateParentMutation.isPending}
                  className="px-4 py-2 rounded-lg bg-[#2D5A43] text-white font-semibold"
                >
                  Update Category
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Modal: Add Subcategory */}
      {isAddSubModal && selectedParent && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4 backdrop-blur-xs">
          <div className="bg-white rounded-2xl border border-[#E5E2DA] shadow-xl w-full max-w-md p-6">
            <div className="flex items-center justify-between pb-3 border-b border-[#E5E2DA]">
              <h3 className="font-bold text-sm text-[#1F2421]">
                Add Type / Diameter under {selectedParent.name}
              </h3>
              <button onClick={() => setIsAddSubModal(false)} className="text-[#A39E93] hover:text-[#1F2421]">
                <X className="w-4 h-4" />
              </button>
            </div>
            <form
              onSubmit={(e) => {
                e.preventDefault()
                createSubMutation.mutate(subForm)
              }}
              className="space-y-3.5 mt-4 text-xs"
            >
              <div>
                <label className="block font-medium text-[#4A4742] mb-1">
                  Type / Diameter Name <span className="text-red-500">*</span>
                </label>
                <input
                  type="text"
                  required
                  value={subForm.name}
                  onChange={(e) => setSubForm({ ...subForm, name: e.target.value })}
                  placeholder="e.g. 1.8 mm, 25 mm, Heavy Load Blue"
                  className="w-full p-2.5 rounded-lg border border-[#D5D2C9] focus:outline-none focus:border-[#2D5A43]"
                />
              </div>
              <div>
                <label className="block font-medium text-[#4A4742] mb-1">Display Sort Order</label>
                <input
                  type="number"
                  value={subForm.display_order}
                  onChange={(e) => setSubForm({ ...subForm, display_order: e.target.value })}
                  className="w-full p-2.5 rounded-lg border border-[#D5D2C9] focus:outline-none focus:border-[#2D5A43]"
                />
              </div>
              <div className="flex items-center justify-end gap-2.5 pt-3 border-t border-[#E5E2DA]">
                <button
                  type="button"
                  onClick={() => setIsAddSubModal(false)}
                  className="px-3.5 py-2 rounded-lg border border-[#D5D2C9] text-[#4A4742]"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={createSubMutation.isPending}
                  className="px-4 py-2 rounded-lg bg-[#2D5A43] text-white font-semibold"
                >
                  Save Subcategory
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Modal: Edit Subcategory */}
      {isEditSubModal && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4 backdrop-blur-xs">
          <div className="bg-white rounded-2xl border border-[#E5E2DA] shadow-xl w-full max-w-md p-6">
            <div className="flex items-center justify-between pb-3 border-b border-[#E5E2DA]">
              <h3 className="font-bold text-sm text-[#1F2421]">Edit Subcategory / Type</h3>
              <button onClick={() => setIsEditSubModal(null)} className="text-[#A39E93] hover:text-[#1F2421]">
                <X className="w-4 h-4" />
              </button>
            </div>
            <form
              onSubmit={(e) => {
                e.preventDefault()
                updateSubMutation.mutate({
                  id: isEditSubModal.id,
                  data: {
                    name: subForm.name,
                    display_order: parseInt(subForm.display_order, 10) || 0,
                  },
                })
              }}
              className="space-y-3.5 mt-4 text-xs"
            >
              <div>
                <label className="block font-medium text-[#4A4742] mb-1">
                  Type / Diameter Name <span className="text-red-500">*</span>
                </label>
                <input
                  type="text"
                  required
                  value={subForm.name}
                  onChange={(e) => setSubForm({ ...subForm, name: e.target.value })}
                  className="w-full p-2.5 rounded-lg border border-[#D5D2C9] focus:outline-none focus:border-[#2D5A43]"
                />
              </div>
              <div>
                <label className="block font-medium text-[#4A4742] mb-1">Display Sort Order</label>
                <input
                  type="number"
                  value={subForm.display_order}
                  onChange={(e) => setSubForm({ ...subForm, display_order: e.target.value })}
                  className="w-full p-2.5 rounded-lg border border-[#D5D2C9] focus:outline-none focus:border-[#2D5A43]"
                />
              </div>
              <div className="flex items-center justify-end gap-2.5 pt-3 border-t border-[#E5E2DA]">
                <button
                  type="button"
                  onClick={() => setIsEditSubModal(null)}
                  className="px-3.5 py-2 rounded-lg border border-[#D5D2C9] text-[#4A4742]"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={updateSubMutation.isPending}
                  className="px-4 py-2 rounded-lg bg-[#2D5A43] text-white font-semibold"
                >
                  Update Type
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Modal: Add Product */}
      {isAddProductModal && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4 backdrop-blur-xs">
          <div className="bg-white rounded-2xl border border-[#E5E2DA] shadow-xl w-full max-w-lg p-6 max-h-[90vh] overflow-y-auto">
            <div className="flex items-center justify-between pb-3 border-b border-[#E5E2DA]">
              <h3 className="font-bold text-sm text-[#1F2421]">Add New Product Master</h3>
              <button onClick={() => setIsAddProductModal(false)} className="text-[#A39E93] hover:text-[#1F2421]">
                <X className="w-4 h-4" />
              </button>
            </div>
            <form
              onSubmit={(e) => {
                e.preventDefault()
                createProductMutation.mutate({
                  parent_category_id: parseInt(productForm.parent_category_id, 10),
                  category_id: parseInt(productForm.category_id, 10),
                  sku: productForm.sku || null,
                  name: productForm.name,
                  description: productForm.description,
                  unit: productForm.unit,
                  hsn_code: productForm.hsn_code,
                  gst_rate_percent: parseFloat(productForm.gst_rate_percent),
                  cost_price_paise: Math.round(parseFloat(productForm.cost_price_rupees || "0") * 100),
                  selling_price_paise: productForm.selling_price_rupees
                    ? Math.round(parseFloat(productForm.selling_price_rupees) * 100)
                    : null,
                  current_stock_qty: Math.round(parseFloat(productForm.initial_stock_units || "0") * 1000),
                  min_stock_alert: Math.round(parseFloat(productForm.min_stock_alert_units || "0") * 1000),
                })
              }}
              className="space-y-3.5 mt-4 text-xs"
            >
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block font-medium text-[#4A4742] mb-1">Parent Category *</label>
                  <select
                    required
                    value={productForm.parent_category_id}
                    onChange={(e) => setProductForm({ ...productForm, parent_category_id: e.target.value, category_id: "" })}
                    className="w-full p-2.5 rounded-lg border border-[#D5D2C9] bg-white focus:outline-none focus:border-[#2D5A43]"
                  >
                    <option value="">Select Parent</option>
                    {parentCategories.map((p) => (
                      <option key={p.id} value={p.id}>
                        {p.name}
                      </option>
                    ))}
                  </select>
                </div>

                <div>
                  <label className="block font-medium text-[#4A4742] mb-1">Subcategory / Type *</label>
                  <select
                    required
                    value={productForm.category_id}
                    onChange={(e) => setProductForm({ ...productForm, category_id: e.target.value })}
                    className="w-full p-2.5 rounded-lg border border-[#D5D2C9] bg-white focus:outline-none focus:border-[#2D5A43]"
                  >
                    <option value="">Select Subcategory</option>
                    {formSubcategories.map((s) => (
                      <option key={s.id} value={s.id}>
                        {s.name}
                      </option>
                    ))}
                  </select>
                </div>
              </div>

              <div>
                <label className="block font-medium text-[#4A4742] mb-1">Product Name *</label>
                <input
                  type="text"
                  required
                  value={productForm.name}
                  onChange={(e) => setProductForm({ ...productForm, name: e.target.value })}
                  placeholder="e.g. Ejector Pin 1.5x100"
                  className="w-full p-2.5 rounded-lg border border-[#D5D2C9] focus:outline-none focus:border-[#2D5A43]"
                />
              </div>

              <div className="grid grid-cols-3 gap-3">
                <div>
                  <label className="block font-medium text-[#4A4742] mb-1">SKU Code</label>
                  <input
                    type="text"
                    value={productForm.sku}
                    onChange={(e) => setProductForm({ ...productForm, sku: e.target.value })}
                    placeholder="EP-1.5-100"
                    className="w-full p-2.5 rounded-lg border border-[#D5D2C9] font-mono focus:outline-none focus:border-[#2D5A43]"
                  />
                </div>
                <div>
                  <label className="block font-medium text-[#4A4742] mb-1">HSN Code</label>
                  <input
                    type="text"
                    value={productForm.hsn_code}
                    onChange={(e) => setProductForm({ ...productForm, hsn_code: e.target.value })}
                    className="w-full p-2.5 rounded-lg border border-[#D5D2C9] font-mono focus:outline-none focus:border-[#2D5A43]"
                  />
                </div>
                <div>
                  <label className="block font-medium text-[#4A4742] mb-1">GST Rate (%)</label>
                  <select
                    value={productForm.gst_rate_percent}
                    onChange={(e) => setProductForm({ ...productForm, gst_rate_percent: e.target.value })}
                    className="w-full p-2.5 rounded-lg border border-[#D5D2C9] bg-white focus:outline-none focus:border-[#2D5A43]"
                  >
                    <option value="18.0">18%</option>
                    <option value="12.0">12%</option>
                    <option value="5.0">5%</option>
                    <option value="0.0">0% (Nil)</option>
                  </select>
                </div>
              </div>

              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block font-medium text-[#4A4742] mb-1">Cost Price (₹)</label>
                  <input
                    type="number"
                    step="0.01"
                    value={productForm.cost_price_rupees}
                    onChange={(e) => setProductForm({ ...productForm, cost_price_rupees: e.target.value })}
                    placeholder="20.00"
                    className="w-full p-2.5 rounded-lg border border-[#D5D2C9] focus:outline-none focus:border-[#2D5A43]"
                  />
                </div>
                <div>
                  <label className="block font-medium text-[#4A4742] mb-1">Selling Price (₹)</label>
                  <input
                    type="number"
                    step="0.01"
                    value={productForm.selling_price_rupees}
                    onChange={(e) => setProductForm({ ...productForm, selling_price_rupees: e.target.value })}
                    placeholder="26.00"
                    className="w-full p-2.5 rounded-lg border border-[#D5D2C9] focus:outline-none focus:border-[#2D5A43]"
                  />
                </div>
              </div>

              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block font-medium text-[#4A4742] mb-1">Initial Stock (Units)</label>
                  <input
                    type="number"
                    value={productForm.initial_stock_units}
                    onChange={(e) => setProductForm({ ...productForm, initial_stock_units: e.target.value })}
                    className="w-full p-2.5 rounded-lg border border-[#D5D2C9] focus:outline-none focus:border-[#2D5A43]"
                  />
                </div>
                <div>
                  <label className="block font-medium text-[#4A4742] mb-1">Low Stock Alert (Units)</label>
                  <input
                    type="number"
                    value={productForm.min_stock_alert_units}
                    onChange={(e) => setProductForm({ ...productForm, min_stock_alert_units: e.target.value })}
                    className="w-full p-2.5 rounded-lg border border-[#D5D2C9] focus:outline-none focus:border-[#2D5A43]"
                  />
                </div>
              </div>

              <div className="flex items-center justify-end gap-2.5 pt-3 border-t border-[#E5E2DA]">
                <button
                  type="button"
                  onClick={() => setIsAddProductModal(false)}
                  className="px-3.5 py-2 rounded-lg border border-[#D5D2C9] text-[#4A4742]"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={createProductMutation.isPending}
                  className="px-4 py-2 rounded-lg bg-[#2D5A43] text-white font-semibold"
                >
                  Save Product
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Modal: Edit Product */}
      {editingProduct && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4 backdrop-blur-xs">
          <div className="bg-white rounded-2xl border border-[#E5E2DA] shadow-xl w-full max-w-md p-6">
            <div className="flex items-center justify-between pb-3 border-b border-[#E5E2DA]">
              <h3 className="font-bold text-sm text-[#1F2421]">Edit Product: {editingProduct.name}</h3>
              <button onClick={() => setEditingProduct(null)} className="text-[#A39E93] hover:text-[#1F2421]">
                <X className="w-4 h-4" />
              </button>
            </div>
            <form
              onSubmit={(e) => {
                e.preventDefault()
                updateProductMutation.mutate({
                  id: editingProduct.id,
                  data: {
                    name: editingProduct.name,
                    sku: editingProduct.sku,
                    hsn_code: editingProduct.hsn_code,
                    gst_rate_percent: editingProduct.gst_rate_percent,
                    cost_price_paise: editingProduct.cost_price_paise,
                    selling_price_paise: editingProduct.selling_price_paise,
                  },
                })
              }}
              className="space-y-3.5 mt-4 text-xs"
            >
              <div>
                <label className="block font-medium text-[#4A4742] mb-1">Product Name</label>
                <input
                  type="text"
                  required
                  value={editingProduct.name}
                  onChange={(e) => setEditingProduct({ ...editingProduct, name: e.target.value })}
                  className="w-full p-2.5 rounded-lg border border-[#D5D2C9] focus:outline-none focus:border-[#2D5A43]"
                />
              </div>

              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block font-medium text-[#4A4742] mb-1">SKU</label>
                  <input
                    type="text"
                    value={editingProduct.sku || ""}
                    onChange={(e) => setEditingProduct({ ...editingProduct, sku: e.target.value })}
                    className="w-full p-2.5 rounded-lg border border-[#D5D2C9] font-mono focus:outline-none focus:border-[#2D5A43]"
                  />
                </div>
                <div>
                  <label className="block font-medium text-[#4A4742] mb-1">HSN Code</label>
                  <input
                    type="text"
                    value={editingProduct.hsn_code || ""}
                    onChange={(e) => setEditingProduct({ ...editingProduct, hsn_code: e.target.value })}
                    className="w-full p-2.5 rounded-lg border border-[#D5D2C9] font-mono focus:outline-none focus:border-[#2D5A43]"
                  />
                </div>
              </div>

              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block font-medium text-[#4A4742] mb-1">Selling Price (₹)</label>
                  <input
                    type="number"
                    step="0.01"
                    value={editingProduct.selling_price_paise != null ? Number(editingProduct.selling_price_paise) / 100 : ""}
                    onChange={(e) =>
                      setEditingProduct({
                        ...editingProduct,
                        selling_price_paise: e.target.value ? Math.round(parseFloat(e.target.value) * 100) : null,
                      })
                    }
                    className="w-full p-2.5 rounded-lg border border-[#D5D2C9] focus:outline-none focus:border-[#2D5A43]"
                  />
                </div>
                <div>
                  <label className="block font-medium text-[#4A4742] mb-1">Cost Price (₹)</label>
                  <input
                    type="number"
                    step="0.01"
                    value={Number(editingProduct.cost_price_paise || 0) / 100}
                    onChange={(e) =>
                      setEditingProduct({
                        ...editingProduct,
                        cost_price_paise: Math.round(parseFloat(e.target.value || "0") * 100),
                      })
                    }
                    className="w-full p-2.5 rounded-lg border border-[#D5D2C9] focus:outline-none focus:border-[#2D5A43]"
                  />
                </div>
              </div>

              <div className="flex items-center justify-end gap-2.5 pt-3 border-t border-[#E5E2DA]">
                <button
                  type="button"
                  onClick={() => setEditingProduct(null)}
                  className="px-3.5 py-2 rounded-lg border border-[#D5D2C9] text-[#4A4742]"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={updateProductMutation.isPending}
                  className="px-4 py-2 rounded-lg bg-[#2D5A43] text-white font-semibold"
                >
                  Update Product
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Modal: Add Customer */}
      {isAddCustomerModal && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4 backdrop-blur-xs">
          <div className="bg-white rounded-2xl border border-[#E5E2DA] shadow-xl w-full max-w-md p-6">
            <div className="flex items-center justify-between pb-3 border-b border-[#E5E2DA]">
              <h3 className="font-bold text-sm text-[#1F2421]">Add Customer Account Master</h3>
              <button onClick={() => setIsAddCustomerModal(false)} className="text-[#A39E93] hover:text-[#1F2421]">
                <X className="w-4 h-4" />
              </button>
            </div>
            <form
              onSubmit={(e) => {
                e.preventDefault()
                createCustomerMutation.mutate(customerForm)
              }}
              className="space-y-3.5 mt-4 text-xs"
            >
              <div>
                <label className="block font-medium text-[#4A4742] mb-1">
                  Customer / Company Name <span className="text-red-500">*</span>
                </label>
                <input
                  type="text"
                  required
                  value={customerForm.name}
                  onChange={(e) => setCustomerForm({ ...customerForm, name: e.target.value })}
                  placeholder="e.g. Apex Precision Tools Ltd"
                  className="w-full p-2.5 rounded-lg border border-[#D5D2C9] focus:outline-none focus:border-[#2D5A43]"
                />
              </div>
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block font-medium text-[#4A4742] mb-1">Phone</label>
                  <input
                    type="tel"
                    value={customerForm.phone}
                    onChange={(e) => setCustomerForm({ ...customerForm, phone: e.target.value })}
                    className="w-full p-2.5 rounded-lg border border-[#D5D2C9] focus:outline-none focus:border-[#2D5A43]"
                  />
                </div>
                <div>
                  <label className="block font-medium text-[#4A4742] mb-1">GSTIN</label>
                  <input
                    type="text"
                    value={customerForm.gstin}
                    onChange={(e) => setCustomerForm({ ...customerForm, gstin: e.target.value.toUpperCase() })}
                    placeholder="09AABCU..."
                    className="w-full p-2.5 rounded-lg border border-[#D5D2C9] font-mono focus:outline-none focus:border-[#2D5A43]"
                  />
                </div>
              </div>
              <div>
                <label className="block font-medium text-[#4A4742] mb-1">Billing Address</label>
                <input
                  type="text"
                  value={customerForm.address}
                  onChange={(e) => setCustomerForm({ ...customerForm, address: e.target.value })}
                  className="w-full p-2.5 rounded-lg border border-[#D5D2C9] focus:outline-none focus:border-[#2D5A43]"
                />
              </div>
              <div className="flex items-center justify-end gap-2.5 pt-3 border-t border-[#E5E2DA]">
                <button
                  type="button"
                  onClick={() => setIsAddCustomerModal(false)}
                  className="px-3.5 py-2 rounded-lg border border-[#D5D2C9] text-[#4A4742]"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={createCustomerMutation.isPending}
                  className="px-4 py-2 rounded-lg bg-[#2D5A43] text-white font-semibold"
                >
                  Save Customer
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Modal: Add Supplier */}
      {isAddSupplierModal && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4 backdrop-blur-xs">
          <div className="bg-white rounded-2xl border border-[#E5E2DA] shadow-xl w-full max-w-md p-6">
            <div className="flex items-center justify-between pb-3 border-b border-[#E5E2DA]">
              <h3 className="font-bold text-sm text-[#1F2421]">Add Vendor / Supplier Master</h3>
              <button onClick={() => setIsAddSupplierModal(false)} className="text-[#A39E93] hover:text-[#1F2421]">
                <X className="w-4 h-4" />
              </button>
            </div>
            <form
              onSubmit={(e) => {
                e.preventDefault()
                createSupplierMutation.mutate(supplierForm)
              }}
              className="space-y-3.5 mt-4 text-xs"
            >
              <div>
                <label className="block font-medium text-[#4A4742] mb-1">
                  Supplier Name <span className="text-red-500">*</span>
                </label>
                <input
                  type="text"
                  required
                  value={supplierForm.name}
                  onChange={(e) => setSupplierForm({ ...supplierForm, name: e.target.value })}
                  placeholder="e.g. MouldBase Steels India"
                  className="w-full p-2.5 rounded-lg border border-[#D5D2C9] focus:outline-none focus:border-[#2D5A43]"
                />
              </div>
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block font-medium text-[#4A4742] mb-1">Phone</label>
                  <input
                    type="tel"
                    value={supplierForm.phone}
                    onChange={(e) => setSupplierForm({ ...supplierForm, phone: e.target.value })}
                    className="w-full p-2.5 rounded-lg border border-[#D5D2C9] focus:outline-none focus:border-[#2D5A43]"
                  />
                </div>
                <div>
                  <label className="block font-medium text-[#4A4742] mb-1">GSTIN</label>
                  <input
                    type="text"
                    value={supplierForm.gstin}
                    onChange={(e) => setSupplierForm({ ...supplierForm, gstin: e.target.value.toUpperCase() })}
                    placeholder="27AAACM..."
                    className="w-full p-2.5 rounded-lg border border-[#D5D2C9] font-mono focus:outline-none focus:border-[#2D5A43]"
                  />
                </div>
              </div>
              <div className="flex items-center justify-end gap-2.5 pt-3 border-t border-[#E5E2DA]">
                <button
                  type="button"
                  onClick={() => setIsAddSupplierModal(false)}
                  className="px-3.5 py-2 rounded-lg border border-[#D5D2C9] text-[#4A4742]"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={createSupplierMutation.isPending}
                  className="px-4 py-2 rounded-lg bg-[#2D5A43] text-white font-semibold"
                >
                  Save Supplier
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  )
}
