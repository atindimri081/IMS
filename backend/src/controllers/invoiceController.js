import { query, withTransaction } from "../config/db.js";
import { calculateGstInvoice } from "../utils/gstEngine.js";
import { recordAuditLog } from "../utils/auditLogger.js";

export async function getInvoices(req, res, next) {
  try {
    const { status, customer_id, search, type, month } = req.query;
    let sql = `
      SELECT 
        b.*,
        c.name AS customer_name,
        c.phone AS customer_phone,
        c.gstin AS customer_gstin,
        COUNT(bi.id) AS items_count
      FROM bills b
      JOIN customers c ON b.customer_id = c.id
      LEFT JOIN bill_items bi ON bi.bill_id = b.id
      WHERE 1=1
    `;
    const params = [];

    if (status && status !== "ALL") {
      params.push(status.toUpperCase());
      sql += ` AND b.status = $${params.length}`;
    }
    if (type && type !== "ALL") {
      params.push(type.toUpperCase());
      sql += ` AND b.invoice_type = $${params.length}`;
    }
    if (month && month.trim()) {
      params.push(month.trim());
      sql += ` AND b.month_bucket = $${params.length}`;
    }
    if (customer_id) {
      params.push(customer_id);
      sql += ` AND b.customer_id = $${params.length}`;
    }
    if (search && search.trim()) {
      params.push(`%${search.trim()}%`);
      const pIdx = params.length;
      sql += ` AND (b.invoice_number ILIKE $${pIdx} OR c.name ILIKE $${pIdx})`;
    }

    sql += ` GROUP BY b.id, c.id ORDER BY b.invoice_date DESC, b.id DESC`;

    const result = await query(sql, params);
    res.json({ success: true, data: result.rows });
  } catch (err) {
    next(err);
  }
}

export async function getMonthlyInvoiceRecords(req, res, next) {
  try {
    const result = await query(`
      SELECT 
        b.month_bucket,
        COUNT(b.id) AS total_bills,
        COUNT(CASE WHEN b.invoice_type = 'GST' THEN 1 END) AS gst_bills,
        COUNT(CASE WHEN b.invoice_type = 'NON_GST' THEN 1 END) AS non_gst_bills,
        COALESCE(SUM(b.total_amount_paise), 0) AS total_amount_paise,
        COALESCE(SUM(CASE WHEN b.invoice_type = 'GST' THEN b.total_amount_paise ELSE 0 END), 0) AS gst_amount_paise,
        COALESCE(SUM(CASE WHEN b.invoice_type = 'NON_GST' THEN b.total_amount_paise ELSE 0 END), 0) AS non_gst_amount_paise,
        COALESCE(SUM(b.paid_amount_paise), 0) AS total_paid_paise
      FROM bills b
      WHERE b.status != 'CANCELLED' AND b.month_bucket IS NOT NULL
      GROUP BY b.month_bucket
      ORDER BY b.month_bucket DESC
    `);
    res.json({ success: true, data: result.rows });
  } catch (err) {
    next(err);
  }
}

export async function getInvoiceById(req, res, next) {
  try {
    const { id } = req.params;
    const billRes = await query(`
      SELECT b.*, c.name AS customer_name, c.phone AS customer_phone, c.email AS customer_email,
             c.address AS customer_address, c.gstin AS customer_gstin, c.state AS customer_state
      FROM bills b
      JOIN customers c ON b.customer_id = c.id
      WHERE b.id = $1
    `, [id]);

    if (billRes.rows.length === 0) {
      return res.status(404).json({ success: false, error: "Invoice not found" });
    }

    const itemsRes = await query(`
      SELECT bi.*, i.sku, i.name AS live_item_name
      FROM bill_items bi
      JOIN items i ON bi.item_id = i.id
      WHERE bi.bill_id = $1
      ORDER BY bi.id ASC
    `, [id]);

    const paymentsRes = await query(`
      SELECT * FROM customer_payments
      WHERE bill_id = $1
      ORDER BY payment_date ASC
    `, [id]);

    res.json({
      success: true,
      data: {
        invoice: billRes.rows[0],
        items: itemsRes.rows,
        payments: paymentsRes.rows,
      },
    });
  } catch (err) {
    next(err);
  }
}

export async function createInvoice(req, res, next) {
  try {
    const {
      customer_id,
      invoice_type = "GST",
      items, // array of { item_id, quantity_milli, unit_price_paise, discount_paise }
      invoice_date = Date.now(),
      due_date,
      invoice_discount_paise = 0,
      immediate_payment_paise = 0,
      payment_mode = "CASH",
      payment_terms,
      delivery_terms,
      notes,
    } = req.body;

    if (!customer_id) {
      return res.status(400).json({ success: false, error: "Customer is required" });
    }
    if (!items || !Array.isArray(items) || items.length === 0) {
      return res.status(400).json({ success: false, error: "Invoice must contain at least one line item" });
    }

    const now = Date.now();
    const isNonGst = invoice_type === "NON_GST";
    const invoiceDateObj = new Date(Number(invoice_date));
    const monthBucket = `${invoiceDateObj.getFullYear()}-${String(invoiceDateObj.getMonth() + 1).padStart(2, "0")}`;

    const result = await withTransaction(async (client) => {
      // 1. Fetch customer
      const custRes = await client.query("SELECT * FROM customers WHERE id = $1 FOR UPDATE", [customer_id]);
      if (custRes.rows.length === 0) throw new Error("Customer not found");
      const customer = custRes.rows[0];

      // 2. Fetch business settings for GST / place of supply
      const settingsRes = await client.query("SELECT key, value FROM app_settings");
      const settingsMap = {};
      settingsRes.rows.forEach(r => { settingsMap[r.key] = r.value; });

      const supplierStateCode = settingsMap["state_code"] || "09";
      const supplierStateName = settingsMap["state_name"] || "Uttar Pradesh";
      const posCode = customer.state_code || "09";
      const posState = customer.state || "Uttar Pradesh";
      const isInterState = isNonGst ? false : supplierStateCode !== posCode;

      // 3. Sequential Invoice Number Generator (GST vs Non-GST)
      const prefix = isNonGst
        ? (settingsMap["non_gst_prefix"] || "BILL-2026-")
        : (settingsMap["invoice_prefix"] || "INV-2026-");

      const seqRes = await client.query(
        "SELECT last_number FROM invoice_sequences WHERE prefix = $1 FOR UPDATE",
        [prefix]
      );
      const nextNum = (seqRes.rows[0]?.last_number || 0) + 1;
      await client.query(
        "UPDATE invoice_sequences SET last_number = $1, updated_at = $2 WHERE prefix = $3",
        [nextNum, now, prefix]
      );
      const invoiceNumber = `${prefix}${String(nextNum).padStart(4, "0")}`;

      // 4. Pre-flight Item Verification & Stock Check
      const verifiedItems = [];
      for (const line of items) {
        const itemRes = await client.query("SELECT * FROM items WHERE id = $1 FOR UPDATE", [line.item_id]);
        if (itemRes.rows.length === 0) throw new Error(`Product #${line.item_id} not found`);
        const item = itemRes.rows[0];

        const qtyMilli = parseInt(line.quantity_milli, 10);
        if (isNaN(qtyMilli) || qtyMilli <= 0) {
          throw new Error(`Invalid quantity for product '${item.name}'`);
        }

        const currStock = item.current_stock_qty != null ? parseInt(item.current_stock_qty, 10) : null;
        if (currStock == null) {
          throw new Error(`Cannot invoice '${item.name}': stock quantity is uncounted. Set stock first.`);
        }
        if (currStock < qtyMilli) {
          throw new Error(`Insufficient stock for '${item.name}'. Available: ${currStock / 1000}, Required: ${qtyMilli / 1000}`);
        }

        const unitPricePaise = parseInt(line.unit_price_paise || item.selling_price_paise, 10);
        if (isNaN(unitPricePaise) || unitPricePaise <= 0) {
          throw new Error(`Unset selling price for '${item.name}'. Configure selling price first.`);
        }

        verifiedItems.push({
          item,
          itemId: item.id,
          itemName: item.name,
          hsnCode: item.hsn_code,
          unit: item.unit || "PCS",
          quantityMilli: qtyMilli,
          unitPricePaise,
          itemDiscountPaise: parseInt(line.discount_paise || 0, 10),
          gstRatePercent: isNonGst ? 0 : parseFloat(item.gst_rate_percent || 0),
        });
      }

      // Execute Deterministic GST & Proportional Discount Calculation
      const gstCalc = calculateGstInvoice({
        items: verifiedItems,
        invoiceDiscountPaise: parseInt(invoice_discount_paise || 0, 10),
        supplierStateCode,
        placeOfSupplyCode: posCode,
        isNonGst,
      });

      const grandTotalPaise = gstCalc.grandTotalPaise;
      const immediatePay = parseInt(immediate_payment_paise || 0, 10);
      const status = immediatePay >= grandTotalPaise ? "PAID" : immediatePay > 0 ? "PARTIAL" : "ISSUED";

      // 5. Insert Bill with exact proportional GST totals and month_bucket
      const billRes = await client.query(`
        INSERT INTO bills (
          invoice_number, invoice_type, month_bucket, customer_id, invoice_date, due_date, status,
          subtotal_paise, discount_paise, taxable_amount_paise,
          cgst_paise, sgst_paise, igst_paise, round_off_paise, tax_paise,
          total_amount_paise, paid_amount_paise, place_of_supply_state,
          place_of_supply_code, is_inter_state, payment_terms, delivery_terms,
          notes, created_at, updated_at
        ) VALUES (
          $1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, $12, $13,
          $14, $15, $16, $17, $18, $19, $20, $21, $22, $23, $24, $24
        ) RETURNING *
      `, [
        invoiceNumber, invoice_type, monthBucket, customer_id, invoice_date, due_date || null, status,
        gstCalc.subtotalPaise, gstCalc.totalDiscountPaise, gstCalc.totalTaxablePaise,
        gstCalc.totalCgstPaise, gstCalc.totalSgstPaise, gstCalc.totalIgstPaise, gstCalc.roundOffPaise, gstCalc.totalTaxPaise,
        grandTotalPaise, immediatePay, posState, posCode, isInterState,
        payment_terms || null, delivery_terms || null, notes || null, now
      ]);

      const bill = billRes.rows[0];

      // 6. Insert Bill Items & Deduct Stock with proportional line values
      for (let i = 0; i < gstCalc.lines.length; i++) {
        const calcLine = gstCalc.lines[i];
        const vItem = verifiedItems[i].item;

        await client.query(`
          INSERT INTO bill_items (
            bill_id, item_id, item_name_snapshot, unit_snapshot, hsn_snapshot,
            gst_rate_percent, quantity, unit_price_paise, discount_paise,
            taxable_amount_paise, cgst_paise, sgst_paise, igst_paise, line_total_paise
          ) VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, $12, $13, $14)
        `, [
          bill.id, calcLine.itemId, calcLine.itemName, calcLine.unit, calcLine.hsnCode,
          calcLine.gstRatePercent, calcLine.quantityMilli, calcLine.unitPricePaise, calcLine.totalDiscountPaise,
          calcLine.taxableAmountPaise, calcLine.cgstPaise, calcLine.sgstPaise, calcLine.igstPaise, calcLine.lineTotalPaise
        ]);

        // Deduct inventory
        const newStock = parseInt(vItem.current_stock_qty, 10) - calcLine.quantityMilli;
        await client.query("UPDATE items SET current_stock_qty = $1, updated_at = $2 WHERE id = $3", [
          newStock, now, vItem.id
        ]);

        // Record stock movement
        await client.query(`
          INSERT INTO stock_movements (
            item_id, movement_type, quantity_delta, resulting_stock,
            unit_cost_paise, reference_type, reference_id, notes, created_at
          ) VALUES ($1, 'STOCK_OUT', $2, $3, $4, 'BILL', $5, $6, $7)
        `, [
          vItem.id, -calcLine.quantityMilli, newStock, vItem.cost_price_paise,
          bill.id, `Deduction for Invoice #${invoiceNumber}`, now
        ]);
      }

      // 7. Post Ledger DEBIT (+ increase customer debt)
      const prevBal = parseInt(customer.current_balance_paise, 10);
      const afterDebitBal = prevBal + grandTotalPaise;

      const debitTxRes = await client.query(`
        INSERT INTO ledger_transactions (
          customer_id, transaction_date, transaction_type, amount_paise,
          running_balance_paise, reference_type, reference_id, description,
          created_at
        ) VALUES ($1, $2, 'DEBIT', $3, $4, 'INVOICE', $5, $6, $7)
        RETURNING id
      `, [
        customer_id, invoice_date, grandTotalPaise, afterDebitBal, bill.id,
        `Tax Invoice issued: #${invoiceNumber}`, now
      ]);

      let finalCustBalance = afterDebitBal;

      // 8. If immediate payment made, record payment and CREDIT
      if (immediatePay > 0) {
        finalCustBalance = afterDebitBal - immediatePay;

        const creditTxRes = await client.query(`
          INSERT INTO ledger_transactions (
            customer_id, transaction_date, transaction_type, amount_paise,
            running_balance_paise, reference_type, reference_id, description,
            created_at
          ) VALUES ($1, $2, 'CREDIT', $3, $4, 'PAYMENT', $5, $6, $7)
          RETURNING id
        `, [
          customer_id, invoice_date, immediatePay, finalCustBalance, bill.id,
          `Immediate settlement for Invoice #${invoiceNumber}`, now
        ]);

        await client.query(`
          INSERT INTO customer_payments (
            customer_id, bill_id, ledger_transaction_id, amount_paise,
            payment_date, payment_mode, reference_number, notes, created_at
          ) VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9)
        `, [
          customer_id, bill.id, creditTxRes.rows[0].id, immediatePay,
          invoice_date, payment_mode.toUpperCase(), `IMM-${invoiceNumber}`,
          "Settled at invoicing", now
        ]);
      }

      // 9. Update customer's current balance
      await client.query("UPDATE customers SET current_balance_paise = $1, updated_at = $2 WHERE id = $3", [
        finalCustBalance, now, customer_id
      ]);

      // 10. Record Audit Log
      await recordAuditLog(client, {
        entityType: "BILL",
        entityId: bill.id,
        action: "CREATE_INVOICE",
        newState: { invoice_number: invoiceNumber, type: invoice_type, grand_total: grandTotalPaise, customer_id },
      });

      return bill;
    });

    res.status(201).json({ success: true, data: result });
  } catch (err) {
    res.status(400).json({ success: false, error: err.message });
  }
}

export async function cancelInvoice(req, res, next) {
  try {
    const { id } = req.params;
    const { reason = "Invoice cancelled by merchant", refund_payment = false, refund_mode = "CASH" } = req.body;
    const now = Date.now();

    const result = await withTransaction(async (client) => {
      const billRes = await client.query("SELECT * FROM bills WHERE id = $1 FOR UPDATE", [id]);
      if (billRes.rows.length === 0) throw new Error("Invoice not found");
      const bill = billRes.rows[0];

      if (bill.status === "CANCELLED") {
        throw new Error("Invoice is already cancelled");
      }

      // 1. Restock items
      const itemsRes = await client.query("SELECT * FROM bill_items WHERE bill_id = $1", [id]);
      for (const line of itemsRes.rows) {
        const itemRes = await client.query("SELECT current_stock_qty FROM items WHERE id = $1 FOR UPDATE", [line.item_id]);
        if (itemRes.rows.length > 0) {
          const curr = parseInt(itemRes.rows[0].current_stock_qty || 0, 10);
          const restocked = curr + parseInt(line.quantity, 10);
          await client.query("UPDATE items SET current_stock_qty = $1, updated_at = $2 WHERE id = $3", [
            restocked, now, line.item_id
          ]);
          await client.query(`
            INSERT INTO stock_movements (
              item_id, movement_type, quantity_delta, resulting_stock,
              unit_cost_paise, reference_type, reference_id, notes, created_at
            ) VALUES ($1, 'STOCK_IN', $2, $3, 0, 'CANCELLATION', $4, $5, $6)
          `, [
            line.item_id, line.quantity, restocked, bill.id,
            `Restocked from cancelled Invoice #${bill.invoice_number}`, now
          ]);
        }
      }

      // 2. Reverse customer debit & settle paid amounts
      const custRes = await client.query("SELECT current_balance_paise FROM customers WHERE id = $1 FOR UPDATE", [bill.customer_id]);
      const currentBal = parseInt(custRes.rows[0].current_balance_paise, 10);
      const totalAmount = parseInt(bill.total_amount_paise, 10);
      const paidAmount = parseInt(bill.paid_amount_paise || 0, 10);
      const shouldRefund = Boolean(refund_payment);

      let newBal = currentBal - totalAmount;

      const reversalNote = paidAmount > 0
        ? (shouldRefund
            ? `Reversal of cancelled Invoice #${bill.invoice_number} (₹${(paidAmount / 100).toFixed(2)} refunded to customer)`
            : `Reversal of cancelled Invoice #${bill.invoice_number} (₹${(paidAmount / 100).toFixed(2)} retained as Advance Credit)`)
        : `Reversal of cancelled Invoice #${bill.invoice_number}`;

      await client.query(`
        INSERT INTO ledger_transactions (
          customer_id, transaction_date, transaction_type, amount_paise,
          running_balance_paise, reference_type, reference_id, description,
          notes, created_at
        ) VALUES ($1, $2, 'CREDIT', $3, $4, 'REVERSAL', $5, $6, $7, $8)
      `, [
        bill.customer_id, now, totalAmount, newBal, bill.id,
        reversalNote, reason, now
      ]);

      // If merchant chose to return collected cash/funds to customer:
      if (paidAmount > 0 && shouldRefund) {
        newBal += paidAmount;
        await client.query(`
          INSERT INTO ledger_transactions (
            customer_id, transaction_date, transaction_type, amount_paise,
            running_balance_paise, reference_type, reference_id, description,
            notes, created_at
          ) VALUES ($1, $2, 'DEBIT', $3, $4, 'REFUND', $5, $6, $7, $8)
        `, [
          bill.customer_id, now, paidAmount, newBal, bill.id,
          `Cash/Payment refund for cancelled Invoice #${bill.invoice_number}`,
          `Refund issued via ${refund_mode.toUpperCase()}`, now
        ]);
      }

      await client.query("UPDATE customers SET current_balance_paise = $1, updated_at = $2 WHERE id = $3", [
        newBal, now, bill.customer_id
      ]);

      // 3. Mark bill cancelled
      await client.query("UPDATE bills SET status = 'CANCELLED', updated_at = $1 WHERE id = $2", [now, id]);

      // 4. Record Audit Log
      await recordAuditLog(client, {
        entityType: "BILL",
        entityId: id,
        action: "CANCEL_INVOICE",
        oldState: { status: bill.status, total: bill.total_amount_paise, paid: bill.paid_amount_paise },
        newState: { status: "CANCELLED", reason, shouldRefund },
      });

      return { bill_id: id, status: "CANCELLED" };
    });

    res.json({ success: true, data: result });
  } catch (err) {
    res.status(400).json({ success: false, error: err.message });
  }
}
