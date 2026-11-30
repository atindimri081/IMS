import { Router } from "express";
import { authenticateToken, requireRoles } from "../middleware/auth.js";
import { login, getMe, changePassword } from "../controllers/authController.js";
import {
  getUsers,
  createUser,
  updateUser,
  resetUserPassword,
  deleteUser,
} from "../controllers/userController.js";
import { getDashboardMetrics } from "../controllers/dashboardController.js";
import {
  getParentCategories,
  createParentCategory,
  updateParentCategory,
  deleteParentCategory,
  getCategories,
  createCategory,
  updateCategory,
  deleteCategory,
  getItems,
  getItemById,
  createItem,
  updateItem,
  adjustStock,
  getLowStockAlerts,
} from "../controllers/inventoryController.js";
import {
  getCustomers,
  getCustomerById,
  createCustomer,
  updateCustomer,
  deleteCustomer,
} from "../controllers/customerController.js";
import {
  getTransactions,
  recordPayment,
  reverseTransaction,
} from "../controllers/ledgerController.js";
import {
  getInvoices,
  getInvoiceById,
  createInvoice,
  cancelInvoice,
  getMonthlyInvoiceRecords,
} from "../controllers/invoiceController.js";
import {
  getSuppliers,
  createSupplier,
  updateSupplier,
  deleteSupplier,
  getPurchases,
  getPurchaseById,
  createPurchase,
} from "../controllers/purchaseController.js";
import { getReports } from "../controllers/reportController.js";
import {
  getSettings,
  updateSettings,
  getHealth,
} from "../controllers/settingsController.js";

export const apiRouter = Router();

// ============================================================================
// 1. Health & Status
// ============================================================================
apiRouter.get("/health", getHealth);

// ============================================================================
// 2. Authentication & Profile
// ============================================================================
apiRouter.post("/auth/login", login);
apiRouter.get("/auth/me", authenticateToken, getMe);
apiRouter.post("/auth/change-password", authenticateToken, changePassword);

// ============================================================================
// 3. User Management (Superadmin / Admin Only)
// ============================================================================
apiRouter.get("/users", authenticateToken, requireRoles("SUPERADMIN", "ADMIN"), getUsers);
apiRouter.post("/users", authenticateToken, requireRoles("SUPERADMIN"), createUser);
apiRouter.put("/users/:id", authenticateToken, requireRoles("SUPERADMIN"), updateUser);
apiRouter.post("/users/:id/reset-password", authenticateToken, requireRoles("SUPERADMIN"), resetUserPassword);
apiRouter.delete("/users/:id", authenticateToken, requireRoles("SUPERADMIN"), deleteUser);

// ============================================================================
// 4. Dashboard Metrics
// ============================================================================
apiRouter.get("/dashboard/metrics", getDashboardMetrics);

// ============================================================================
// 5. Masters: Parent Categories & Subcategories
// ============================================================================
apiRouter.get("/inventory/parent-categories", getParentCategories);
apiRouter.post("/inventory/parent-categories", authenticateToken, requireRoles("SUPERADMIN", "ADMIN"), createParentCategory);
apiRouter.put("/inventory/parent-categories/:id", authenticateToken, requireRoles("SUPERADMIN", "ADMIN"), updateParentCategory);
apiRouter.delete("/inventory/parent-categories/:id", authenticateToken, requireRoles("SUPERADMIN"), deleteParentCategory);

apiRouter.get("/inventory/categories", getCategories);
apiRouter.post("/inventory/categories", authenticateToken, requireRoles("SUPERADMIN", "ADMIN"), createCategory);
apiRouter.put("/inventory/categories/:id", authenticateToken, requireRoles("SUPERADMIN", "ADMIN"), updateCategory);
apiRouter.delete("/inventory/categories/:id", authenticateToken, requireRoles("SUPERADMIN"), deleteCategory);

// ============================================================================
// 6. Masters: Products / Items & Inventory
// ============================================================================
apiRouter.get("/inventory/items", getItems);
apiRouter.get("/inventory/low-stock-alerts", getLowStockAlerts);
apiRouter.post("/inventory/items", createItem);
apiRouter.get("/inventory/items/:id", getItemById);
apiRouter.put("/inventory/items/:id", updateItem);
apiRouter.post("/inventory/items/:id/adjust-stock", adjustStock);

// ============================================================================
// 7. Masters: Customers
// ============================================================================
apiRouter.get("/customers", getCustomers);
apiRouter.post("/customers", createCustomer);
apiRouter.get("/customers/:id", getCustomerById);
apiRouter.put("/customers/:id", updateCustomer);
apiRouter.delete("/customers/:id", authenticateToken, requireRoles("SUPERADMIN"), deleteCustomer);

// ============================================================================
// 8. Masters: Suppliers
// ============================================================================
apiRouter.get("/suppliers", getSuppliers);
apiRouter.post("/suppliers", createSupplier);
apiRouter.put("/suppliers/:id", authenticateToken, requireRoles("SUPERADMIN", "ADMIN"), updateSupplier);
apiRouter.delete("/suppliers/:id", authenticateToken, requireRoles("SUPERADMIN"), deleteSupplier);

// ============================================================================
// 9. Ledger & Payments
// ============================================================================
apiRouter.get("/ledger/transactions", getTransactions);
apiRouter.post("/ledger/payments", recordPayment);
apiRouter.post("/ledger/transactions/reverse", reverseTransaction);

// ============================================================================
// 10. Invoicing & Billing (GST, Non-GST, Monthly Records)
// ============================================================================
apiRouter.get("/invoices", getInvoices);
apiRouter.get("/invoices/monthly-records", getMonthlyInvoiceRecords);
apiRouter.post("/invoices", createInvoice);
apiRouter.get("/invoices/:id", getInvoiceById);
apiRouter.post("/invoices/:id/cancel", cancelInvoice);

// ============================================================================
// 11. Purchases
// ============================================================================
apiRouter.get("/purchases", getPurchases);
apiRouter.post("/purchases", createPurchase);
apiRouter.get("/purchases/:id", getPurchaseById);

// ============================================================================
// 12. Reports & Records
// ============================================================================
apiRouter.get("/reports/summary", getReports);

// ============================================================================
// 13. Masters: Company & App Settings
// ============================================================================
apiRouter.get("/settings", getSettings);
apiRouter.put("/settings", updateSettings);
