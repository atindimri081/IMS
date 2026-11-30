import test from "node:test";
import assert from "node:assert/strict";

const BASE_URL = "http://127.0.0.1:5001/api";

test("IMS Feature 1: Stock Management", async () => {
  const res = await fetch(`${BASE_URL}/inventory/items`);
  assert.equal(res.status, 200);
  const json = await res.json();
  assert.equal(json.success, true);
  assert.ok(Array.isArray(json.data));
  assert.ok(json.data.length > 0);

  const sample = json.data[0];
  assert.ok(sample.name, "Product must have name");
  assert.ok(sample.unit, "Product must have unit");
  assert.ok(sample.cost_price_paise !== undefined, "Product must have cost price");
  assert.ok(sample.current_stock_qty !== undefined, "Product must have stock quantity");
});

test("IMS Feature 2: Low Stock Alerts (< 50 pieces)", async () => {
  const res = await fetch(`${BASE_URL}/inventory/low-stock-alerts`);
  assert.equal(res.status, 200);
  const json = await res.json();
  assert.equal(json.success, true);
  assert.equal(json.data.thresholdPieces, 50);
  assert.ok(Array.isArray(json.data.items));

  for (const item of json.data.items) {
    const stockMilli = item.current_stock_qty != null ? parseInt(item.current_stock_qty, 10) : 0;
    assert.ok(stockMilli < 50000, `Stock of ${item.name} (${stockMilli / 1000}) must be < 50 pieces`);
    assert.ok(parseInt(item.deficit_milli, 10) > 0, "Deficit must be calculated");
  }
});

test("IMS Feature 3: GST Billing System", async () => {
  const payload = {
    customer_id: 1,
    invoice_type: "GST",
    items: [
      {
        item_id: 4,
        quantity_milli: 2000, // 2 PCS
        unit_price_paise: 16500, // ₹165.00
      },
    ],
    notes: "Verified GST Tax Invoice test",
  };

  const res = await fetch(`${BASE_URL}/invoices`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(payload),
  });
  assert.equal(res.status, 201);
  const json = await res.json();
  assert.equal(json.success, true);
  assert.ok(json.data.invoice_number.startsWith("INV-2026-"), "GST invoice prefix must be INV-2026-");
  assert.equal(json.data.invoice_type, "GST");
  assert.ok(parseInt(json.data.tax_paise, 10) > 0, "GST tax must be computed");
  assert.ok(json.data.month_bucket, "Month bucket must be set");
});

test("IMS Feature 4: Non-GST Billing System", async () => {
  const payload = {
    customer_id: 2,
    invoice_type: "NON_GST",
    items: [
      {
        item_id: 4,
        quantity_milli: 1000, // 1 PC
        unit_price_paise: 16500,
      },
    ],
    notes: "Verified Non-GST Bill test",
  };

  const res = await fetch(`${BASE_URL}/invoices`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(payload),
  });
  assert.equal(res.status, 201);
  const json = await res.json();
  assert.equal(json.success, true);
  assert.ok(json.data.invoice_number.startsWith("BILL-2026-"), "Non-GST invoice prefix must be BILL-2026-");
  assert.equal(json.data.invoice_type, "NON_GST");
  assert.equal(json.data.tax_paise, "0", "Non-GST invoice must have 0 tax");
  assert.equal(json.data.cgst_paise, "0");
  assert.equal(json.data.sgst_paise, "0");
  assert.equal(json.data.igst_paise, "0");
});

test("IMS Feature 5: Monthly Bill Records", async () => {
  const res = await fetch(`${BASE_URL}/invoices/monthly-records`);
  assert.equal(res.status, 200);
  const json = await res.json();
  assert.equal(json.success, true);
  assert.ok(Array.isArray(json.data));
  assert.ok(json.data.length > 0, "Must have month records");

  const latestMonth = json.data[0];
  assert.ok(latestMonth.month_bucket, "Must have month_bucket like YYYY-MM");
  assert.ok(parseInt(latestMonth.total_bills, 10) > 0, "Must have total_bills");
  assert.ok(latestMonth.gst_bills !== undefined, "Must count GST bills");
  assert.ok(latestMonth.non_gst_bills !== undefined, "Must count Non-GST bills");
});

test("IMS Feature 6: Purchase Management", async () => {
  // 1. Fetch suppliers
  const supRes = await fetch(`${BASE_URL}/suppliers`);
  assert.equal(supRes.status, 200);
  const supJson = await supRes.json();
  assert.ok(supJson.data.length > 0, "Must have suppliers");
  const supplierId = supJson.data[0].id;

  // 2. Fetch current item stock before purchase
  const beforeRes = await fetch(`${BASE_URL}/inventory/items/4`);
  const beforeJson = await beforeRes.json();
  const stockBefore = parseInt(beforeJson.data.item.current_stock_qty, 10);

  // 3. Create Purchase (Inward 50 PCS = 50000 milli-units)
  const purchasePayload = {
    supplier_id: supplierId,
    supplier_invoice_number: "TEST-SUP-INV-001",
    items: [
      {
        item_id: 4,
        quantity_milli: 50000,
        unit_cost_paise: 10000, // ₹100.00
      },
    ],
    notes: "Automated test purchase inward",
  };

  const purRes = await fetch(`${BASE_URL}/purchases`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(purchasePayload),
  });
  assert.equal(purRes.status, 201);
  const purJson = await purRes.json();
  assert.ok(purJson.data.purchase_number.startsWith("PUR-2026-"));

  // 4. Verify stock increased by exactly 50000 milli-units
  const afterRes = await fetch(`${BASE_URL}/inventory/items/4`);
  const afterJson = await afterRes.json();
  const stockAfter = parseInt(afterJson.data.item.current_stock_qty, 10);
  assert.equal(stockAfter, stockBefore + 50000, "Stock must increase by purchased quantity");
});

test("IMS Feature 7: Reports and Records", async () => {
  const res = await fetch(`${BASE_URL}/reports/summary`);
  assert.equal(res.status, 200);
  const json = await res.json();
  assert.equal(json.success, true);

  const { summary, monthlySales, monthlyPurchases, lowStockAlerts } = json.data;
  assert.ok(summary.totalSalesPaise >= 0, "Must calculate total sales");
  assert.ok(summary.totalPurchasesPaise >= 0, "Must calculate total purchases");
  assert.ok(summary.stockValuationCostPaise > 0, "Must calculate stock valuation at cost");
  assert.ok(summary.stockValuationRetailPaise > 0, "Must calculate stock valuation at retail");
  assert.ok(Array.isArray(monthlySales), "Must provide monthly sales");
  assert.ok(Array.isArray(monthlyPurchases), "Must provide monthly purchases");
  assert.ok(Array.isArray(lowStockAlerts), "Must provide low stock alerts");
});

test("IMS Feature 8: User Authentication & RBAC Access Control", async () => {
  // 1. Superadmin login
  const loginRes = await fetch(`${BASE_URL}/auth/login`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ username: "superadmin", password: "SuperAdmin@2026" }),
  });
  assert.equal(loginRes.status, 200);
  const loginJson = await loginRes.json();
  assert.equal(loginJson.success, true);
  assert.equal(loginJson.user.role, "SUPERADMIN");
  assert.ok(loginJson.token, "Must return JWT token");

  const superadminToken = loginJson.token;

  // 2. Superadmin lists users
  const usersRes = await fetch(`${BASE_URL}/users`, {
    headers: { Authorization: `Bearer ${superadminToken}` },
  });
  assert.equal(usersRes.status, 200);
  const usersJson = await usersRes.json();
  assert.ok(Array.isArray(usersJson.data));
  assert.ok(usersJson.data.some(u => u.username === "superadmin"));

  // 3. Operator login
  const opLogin = await fetch(`${BASE_URL}/auth/login`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ username: "operator", password: "Operator@2026" }),
  });
  assert.equal(opLogin.status, 200);
  const opToken = (await opLogin.json()).token;

  // 4. Operator tries to access users (must be 403 Forbidden)
  const forbiddenRes = await fetch(`${BASE_URL}/users`, {
    headers: { Authorization: `Bearer ${opToken}` },
  });
  assert.equal(forbiddenRes.status, 403, "Operator should not access user management");
});

test("IMS Feature 9: Masters Management (Parent Categories & Subcategories)", async () => {
  // Login as Superadmin to get token
  const loginRes = await fetch(`${BASE_URL}/auth/login`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ username: "superadmin", password: "SuperAdmin@2026" }),
  });
  const token = (await loginRes.json()).token;

  // 1. Create a new Parent Category master
  const parentRes = await fetch(`${BASE_URL}/inventory/parent-categories`, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      Authorization: `Bearer ${token}`,
    },
    body: JSON.stringify({
      name: `Test Tooling Master ${Date.now()}`,
      description: "Automated test tooling master category",
      display_order: 99,
    }),
  });
  assert.equal(parentRes.status, 201);
  const parentJson = await parentRes.json();
  const parentId = parentJson.data.id;
  assert.ok(parentId);

  // 2. Create Subcategory master under it
  const catRes = await fetch(`${BASE_URL}/inventory/categories`, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      Authorization: `Bearer ${token}`,
    },
    body: JSON.stringify({
      parent_category_id: parentId,
      name: "Standard 50mm",
      description: "Subcategory variation",
      display_order: 1,
    }),
  });
  assert.equal(catRes.status, 201);
  const catJson = await catRes.json();
  const catId = catJson.data.id;
  assert.ok(catId);

  // 3. Clean up by deleting the created test masters
  const delCatRes = await fetch(`${BASE_URL}/inventory/categories/${catId}`, {
    method: "DELETE",
    headers: { Authorization: `Bearer ${token}` },
  });
  assert.equal(delCatRes.status, 200);

  const delParentRes = await fetch(`${BASE_URL}/inventory/parent-categories/${parentId}`, {
    method: "DELETE",
    headers: { Authorization: `Bearer ${token}` },
  });
  assert.equal(delParentRes.status, 200);
});

test("IMS Feature 10: GST Proportional Discount Allocation", async () => {
  // Test invoice with 2 items and an overall invoice discount
  const payload = {
    customer_id: 1,
    invoice_type: "GST",
    invoice_discount_paise: 1000, // ₹10.00 invoice discount
    items: [
      {
        item_id: 1,
        quantity_milli: 1000, // 1 PC
        unit_price_paise: 12000, // ₹120.00 (18% GST)
      },
      {
        item_id: 3,
        quantity_milli: 1000, // 1 PC
        unit_price_paise: 38000, // ₹380.00 (18% GST)
      },
    ],
    notes: "Proportional discount verification test",
  };

  const res = await fetch(`${BASE_URL}/invoices`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(payload),
  });
  assert.equal(res.status, 201);
  const json = await res.json();
  const inv = json.data;

  // Gross = 12000 + 38000 = 50000
  // Discount = 1000
  // Line 1: Taxable 11760 @ 18% = 2117 paise (CGST 1058 + SGST 1059)
  // Line 2: Taxable 37240 @ 18% = 6703 paise (CGST 3351 + SGST 3352)
  // Total Taxable = 49000
  // Total Tax = 2117 + 6703 = 8820 (CGST 4409 + SGST 4411)
  // Unrounded Total = 49000 + 8820 = 57820
  // Round-off to nearest rupee = -20 paise (57820 % 100 = 20 < 50 => -20)
  // Grand Total = 57800 (₹578.00)
  assert.equal(parseInt(inv.subtotal_paise, 10), 50000);
  assert.equal(parseInt(inv.discount_paise, 10), 1000);
  assert.equal(parseInt(inv.taxable_amount_paise, 10), 49000);
  assert.equal(parseInt(inv.tax_paise, 10), 8820);
  assert.equal(parseInt(inv.cgst_paise, 10), 4409);
  assert.equal(parseInt(inv.sgst_paise, 10), 4411);
  assert.equal(parseInt(inv.cgst_paise, 10) + parseInt(inv.sgst_paise, 10), 8820);
  assert.equal(parseInt(inv.round_off_paise, 10), -20);
  assert.equal(parseInt(inv.total_amount_paise, 10), 57800);
});

test("IMS Feature 11: GSTIN Validation & State Code Match", async () => {
  // 1. Invalid GSTIN structure should be rejected with 400
  const invalidRes = await fetch(`${BASE_URL}/customers`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({
      name: "Test Bad GSTIN Customer",
      gstin: "INVALID_GSTIN_123",
    }),
  });
  assert.equal(invalidRes.status, 400);
  const invalidJson = await invalidRes.json();
  assert.equal(invalidJson.success, false);
  assert.ok(invalidJson.error.includes("GSTIN"));

  // 2. Valid UP GSTIN (09...) should be accepted and auto-populate Uttar Pradesh
  const validRes = await fetch(`${BASE_URL}/customers`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({
      name: `Verified GSTIN Customer ${Date.now()}`,
      gstin: "09AAACI1992A1Z4",
    }),
  });
  assert.equal(validRes.status, 201);
  const validJson = await validRes.json();
  assert.equal(validJson.data.state_code, "09");
  assert.equal(validJson.data.state, "Uttar Pradesh");
});

test("IMS Feature 12: Invoice Cancellation Settlement", async () => {
  // 1. Create a bill with immediate payment
  const payload = {
    customer_id: 1,
    invoice_type: "GST",
    immediate_payment_paise: 5000,
    items: [
      {
        item_id: 1,
        quantity_milli: 1000,
        unit_price_paise: 12000,
      },
    ],
    notes: "Cancellation settlement test",
  };

  const createRes = await fetch(`${BASE_URL}/invoices`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(payload),
  });
  assert.equal(createRes.status, 201);
  const bill = (await createRes.json()).data;

  // 2. Cancel the bill with refund_payment: true
  const cancelRes = await fetch(`${BASE_URL}/invoices/${bill.id}/cancel`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({
      reason: "Customer order cancelled and advance refunded",
      refund_payment: true,
      refund_mode: "CASH",
    }),
  });
  assert.equal(cancelRes.status, 200);
  const cancelJson = await cancelRes.json();
  assert.equal(cancelJson.success, true);
  assert.equal(cancelJson.data.status, "CANCELLED");

  // 3. Trying to cancel already cancelled bill must fail
  const repeatCancel = await fetch(`${BASE_URL}/invoices/${bill.id}/cancel`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ reason: "Duplicate cancel attempt" }),
  });
  assert.equal(repeatCancel.status, 400);
});
