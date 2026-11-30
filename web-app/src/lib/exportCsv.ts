/**
 * Utility functions for exporting tabular records to CSV for Chartered Accountants & Audits.
 */

function downloadCsv(filename: string, csvContent: string) {
  const blob = new Blob(["\uFEFF" + csvContent], { type: "text/csv;charset=utf-8;" })
  const url = URL.createObjectURL(blob)
  const link = document.createElement("a")
  link.setAttribute("href", url)
  link.setAttribute("download", filename)
  document.body.appendChild(link)
  link.click()
  document.body.removeChild(link)
  URL.revokeObjectURL(url)
}

function escapeCsvCell(val: any): string {
  if (val === null || val === undefined) return '""'
  const str = String(val).replace(/"/g, '""')
  return `"${str}"`
}

export function exportInvoicesToCsv(invoices: any[], filename = `IMS_Invoices_${new Date().toISOString().slice(0, 10)}.csv`) {
  const headers = [
    "Invoice Number",
    "Invoice Type",
    "Date",
    "Month Bucket",
    "Customer Name",
    "Customer Phone",
    "Customer GSTIN",
    "Status",
    "Subtotal (₹)",
    "Discount (₹)",
    "Taxable Value (₹)",
    "CGST (₹)",
    "SGST (₹)",
    "IGST (₹)",
    "Round Off (₹)",
    "Total Amount (₹)",
    "Paid Amount (₹)",
    "Inter-State",
    "Place of Supply"
  ]

  const rows = invoices.map((inv) => [
    inv.invoice_number,
    inv.invoice_type || "GST",
    inv.invoice_date ? new Date(Number(inv.invoice_date)).toLocaleDateString("en-IN") : "",
    inv.month_bucket || "",
    inv.customer_name || "",
    inv.customer_phone || "",
    inv.customer_gstin || "Unregistered",
    inv.status,
    ((Number(inv.subtotal_paise) || 0) / 100).toFixed(2),
    ((Number(inv.discount_paise) || 0) / 100).toFixed(2),
    ((Number(inv.taxable_amount_paise) || 0) / 100).toFixed(2),
    ((Number(inv.cgst_paise) || 0) / 100).toFixed(2),
    ((Number(inv.sgst_paise) || 0) / 100).toFixed(2),
    ((Number(inv.igst_paise) || 0) / 100).toFixed(2),
    ((Number(inv.round_off_paise) || 0) / 100).toFixed(2),
    ((Number(inv.total_amount_paise) || 0) / 100).toFixed(2),
    ((Number(inv.paid_amount_paise) || 0) / 100).toFixed(2),
    inv.is_inter_state ? "YES" : "NO",
    inv.place_of_supply_state || ""
  ])

  const csvContent = [headers.map(escapeCsvCell).join(","), ...rows.map(r => r.map(escapeCsvCell).join(","))].join("\r\n")
  downloadCsv(filename, csvContent)
}

export function exportMonthlySalesToCsv(sales: any[], filename = `IMS_GSTR1_Monthly_Sales_${new Date().toISOString().slice(0, 10)}.csv`) {
  const headers = [
    "Billing Month",
    "Total Bills",
    "GST Tax Invoices",
    "Non-GST Bills",
    "Total Taxable Value (₹)",
    "Total GST Tax Collected (₹)",
    "GST Sales Total (₹)",
    "Non-GST Sales Total (₹)",
    "Gross Billed Total (₹)",
    "Total Payments Collected (₹)"
  ]

  const rows = sales.map((s) => [
    s.month_bucket,
    s.total_bills,
    s.gst_bills_count,
    s.non_gst_bills_count,
    ((Number(s.total_taxable_paise) || 0) / 100).toFixed(2),
    ((Number(s.total_tax_collected_paise) || 0) / 100).toFixed(2),
    ((Number(s.gst_billed_paise) || 0) / 100).toFixed(2),
    ((Number(s.non_gst_billed_paise) || 0) / 100).toFixed(2),
    ((Number(s.total_billed_paise) || 0) / 100).toFixed(2),
    ((Number(s.total_collected_paise) || 0) / 100).toFixed(2)
  ])

  const csvContent = [headers.map(escapeCsvCell).join(","), ...rows.map(r => r.map(escapeCsvCell).join(","))].join("\r\n")
  downloadCsv(filename, csvContent)
}

export function exportPurchasesToCsv(purchases: any[], filename = `IMS_Purchases_${new Date().toISOString().slice(0, 10)}.csv`) {
  const headers = [
    "Purchase Number",
    "Supplier Invoice No",
    "Date",
    "Month Bucket",
    "Supplier Name",
    "Supplier Phone",
    "Supplier GSTIN",
    "Total Procurement Cost (₹)",
    "Input Tax Paid (₹)"
  ]

  const rows = purchases.map((p) => [
    p.purchase_number,
    p.supplier_invoice_number || "",
    p.purchase_date ? new Date(Number(p.purchase_date)).toLocaleDateString("en-IN") : "",
    p.month_bucket,
    p.supplier_name || "",
    p.supplier_phone || "",
    p.supplier_gstin || "",
    ((Number(p.total_amount_paise) || 0) / 100).toFixed(2),
    ((Number(p.tax_amount_paise) || 0) / 100).toFixed(2)
  ])

  const csvContent = [headers.map(escapeCsvCell).join(","), ...rows.map(r => r.map(escapeCsvCell).join(","))].join("\r\n")
  downloadCsv(filename, csvContent)
}

export function exportLowStockAlertsToCsv(alerts: any[], filename = `IMS_Low_Stock_Alerts_${new Date().toISOString().slice(0, 10)}.csv`) {
  const headers = [
    "SKU",
    "Product Variant Name",
    "Parent Category",
    "Subcategory / Diameter",
    "Unit",
    "Current Stock (Pieces)",
    "Safety Threshold (Pieces)",
    "Deficit to Restock (Pieces)"
  ]

  const rows = alerts.map((a) => [
    a.sku || "—",
    a.name,
    a.parent_category_name || "",
    a.subcategory_name || "",
    a.unit || "PCS",
    ((Number(a.current_stock_qty) || 0) / 1000).toString(),
    "50",
    ((Number(a.deficit_milli) || 0) / 1000).toString()
  ])

  const csvContent = [headers.map(escapeCsvCell).join(","), ...rows.map(r => r.map(escapeCsvCell).join(","))].join("\r\n")
  downloadCsv(filename, csvContent)
}
