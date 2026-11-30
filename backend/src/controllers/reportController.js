import { query } from "../config/db.js";

/**
 * Get comprehensive business reports & records:
 * - Monthly Sales (GST & Non-GST)
 * - Monthly Purchases
 * - Current Stock & Inventory Valuation
 * - Low Stock Alerts (< 50 pcs)
 * - Gross Profit Estimate
 */
export async function getReports(req, res, next) {
  try {
    // 1. Monthly Sales Breakdown (GST vs Non-GST)
    const monthlySalesRes = await query(`
      SELECT 
        b.month_bucket,
        COUNT(b.id) AS total_bills,
        COUNT(CASE WHEN b.invoice_type = 'GST' THEN 1 END) AS gst_bills_count,
        COUNT(CASE WHEN b.invoice_type = 'NON_GST' THEN 1 END) AS non_gst_bills_count,
        COALESCE(SUM(b.taxable_amount_paise), 0) AS total_taxable_paise,
        COALESCE(SUM(b.tax_paise), 0) AS total_tax_collected_paise,
        COALESCE(SUM(b.total_amount_paise), 0) AS total_billed_paise,
        COALESCE(SUM(CASE WHEN b.invoice_type = 'GST' THEN b.total_amount_paise ELSE 0 END), 0) AS gst_billed_paise,
        COALESCE(SUM(CASE WHEN b.invoice_type = 'NON_GST' THEN b.total_amount_paise ELSE 0 END), 0) AS non_gst_billed_paise,
        COALESCE(SUM(b.paid_amount_paise), 0) AS total_collected_paise
      FROM bills b
      WHERE b.status != 'CANCELLED'
      GROUP BY b.month_bucket
      ORDER BY b.month_bucket DESC
    `);

    // 2. Monthly Purchases Breakdown
    const monthlyPurchasesRes = await query(`
      SELECT 
        p.month_bucket,
        COUNT(p.id) AS purchases_count,
        COALESCE(SUM(p.total_amount_paise), 0) AS total_purchase_paise,
        COALESCE(SUM(p.tax_amount_paise), 0) AS total_tax_paid_paise
      FROM purchases p
      GROUP BY p.month_bucket
      ORDER BY p.month_bucket DESC
    `);

    // 3. Current Stock Inventory & Valuation
    const stockValuationRes = await query(`
      SELECT 
        COUNT(id) AS total_products_count,
        COALESCE(SUM(current_stock_qty), 0) AS total_stock_milli,
        COALESCE(SUM((current_stock_qty / 1000) * cost_price_paise), 0) AS total_valuation_cost_paise,
        COALESCE(SUM((current_stock_qty / 1000) * COALESCE(selling_price_paise, cost_price_paise)), 0) AS total_valuation_retail_paise,
        COUNT(CASE WHEN current_stock_qty < 50000 THEN 1 END) AS low_stock_count
      FROM items
      WHERE is_active = true
    `);

    // 4. Low Stock Alerts List (< 50 pieces = 50000 milli-units)
    const lowStockAlertsRes = await query(`
      SELECT 
        i.id,
        i.sku,
        i.name,
        i.unit,
        i.current_stock_qty,
        i.min_stock_alert,
        pc.name AS parent_category_name,
        c.name AS subcategory_name,
        (50000 - COALESCE(i.current_stock_qty, 0)) AS deficit_milli
      FROM items i
      LEFT JOIN parent_categories pc ON i.parent_category_id = pc.id
      LEFT JOIN categories c ON i.category_id = c.id
      WHERE i.is_active = true AND (i.current_stock_qty IS NULL OR i.current_stock_qty < 50000)
      ORDER BY i.current_stock_qty ASC NULLS FIRST
    `);

    // 5. Overall Totals
    const totalSalesPaise = monthlySalesRes.rows.reduce((sum, r) => sum + parseInt(r.total_billed_paise, 10), 0);
    const totalPurchasesPaise = monthlyPurchasesRes.rows.reduce((sum, r) => sum + parseInt(r.total_purchase_paise, 10), 0);
    const totalGstSalesPaise = monthlySalesRes.rows.reduce((sum, r) => sum + parseInt(r.gst_billed_paise, 10), 0);
    const totalNonGstSalesPaise = monthlySalesRes.rows.reduce((sum, r) => sum + parseInt(r.non_gst_billed_paise, 10), 0);

    res.json({
      success: true,
      data: {
        summary: {
          totalSalesPaise,
          totalPurchasesPaise,
          totalGstSalesPaise,
          totalNonGstSalesPaise,
          stockValuationCostPaise: parseInt(stockValuationRes.rows[0].total_valuation_cost_paise, 10),
          stockValuationRetailPaise: parseInt(stockValuationRes.rows[0].total_valuation_retail_paise, 10),
          totalProductsCount: parseInt(stockValuationRes.rows[0].total_products_count, 10),
          totalStockUnits: parseInt(stockValuationRes.rows[0].total_stock_milli, 10) / 1000,
          lowStockAlertsCount: parseInt(stockValuationRes.rows[0].low_stock_count, 10),
        },
        monthlySales: monthlySalesRes.rows,
        monthlyPurchases: monthlyPurchasesRes.rows,
        lowStockAlerts: lowStockAlertsRes.rows,
      },
    });
  } catch (err) {
    next(err);
  }
}
