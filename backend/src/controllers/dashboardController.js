import { query } from "../config/db.js";

export async function getDashboardMetrics(req, res, next) {
  try {
    const receivablesRes = await query(`
      SELECT 
        COALESCE(SUM(CASE WHEN current_balance_paise > 0 THEN current_balance_paise ELSE 0 END), 0) AS total_receivables,
        COALESCE(SUM(CASE WHEN current_balance_paise < 0 THEN ABS(current_balance_paise) ELSE 0 END), 0) AS total_advances,
        COUNT(id) AS customer_count
      FROM customers WHERE is_active = true
    `);

    const itemsRes = await query(`
      SELECT 
        COUNT(id) AS items_count,
        COUNT(CASE WHEN current_stock_qty IS NOT NULL AND current_stock_qty <= min_stock_alert THEN 1 END) AS low_stock_count,
        COUNT(CASE WHEN is_review_required = true THEN 1 END) AS review_required_count
      FROM items WHERE is_active = true
    `);

    const billsRes = await query(`
      SELECT 
        COUNT(id) AS invoices_count,
        COALESCE(SUM(total_amount_paise), 0) AS total_invoiced_paise,
        COALESCE(SUM(paid_amount_paise), 0) AS total_collected_paise
      FROM bills WHERE status != 'CANCELLED'
    `);

    const recentTxRes = await query(`
      SELECT 
        lt.id, lt.transaction_date, lt.transaction_type, lt.amount_paise,
        lt.running_balance_paise, lt.reference_type, lt.description,
        c.id AS customer_id, c.name AS customer_name
      FROM ledger_transactions lt
      JOIN customers c ON lt.customer_id = c.id
      ORDER BY lt.transaction_date DESC, lt.id DESC
      LIMIT 8
    `);

    res.json({
      success: true,
      data: {
        totalReceivablesPaise: parseInt(receivablesRes.rows[0].total_receivables, 10),
        totalAdvancesPaise: parseInt(receivablesRes.rows[0].total_advances, 10),
        customersCount: parseInt(receivablesRes.rows[0].customer_count, 10),
        itemsCount: parseInt(itemsRes.rows[0].items_count, 10),
        lowStockCount: parseInt(itemsRes.rows[0].low_stock_count, 10),
        reviewRequiredCount: parseInt(itemsRes.rows[0].review_required_count, 10),
        invoicesCount: parseInt(billsRes.rows[0].invoices_count, 10),
        totalInvoicedPaise: parseInt(billsRes.rows[0].total_invoiced_paise, 10),
        totalCollectedPaise: parseInt(billsRes.rows[0].total_collected_paise, 10),
        recentTransactions: recentTxRes.rows,
        database: {
          engine: "PostgreSQL 18",
          status: "connected",
        },
      },
    });
  } catch (err) {
    next(err);
  }
}
