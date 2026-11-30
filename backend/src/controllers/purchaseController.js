import { query, withTransaction } from "../config/db.js";
import { validateGstin } from "../utils/gstValidator.js";
import { recordAuditLog } from "../utils/auditLogger.js";

/**
 * Get all suppliers with optional search
 */
export async function getSuppliers(req, res, next) {
  try {
    const { search } = req.query;
    let sql = "SELECT * FROM suppliers WHERE is_active = true";
    const params = [];

    if (search && search.trim()) {
      params.push(`%${search.trim()}%`);
      sql += ` AND (name ILIKE $1 OR phone ILIKE $1 OR gstin ILIKE $1)`;
    }

    sql += " ORDER BY name ASC";
    const result = await query(sql, params);
    res.json({ success: true, data: result.rows });
  } catch (err) {
    next(err);
  }
}

/**
 * Create a new supplier
 */
export async function createSupplier(req, res, next) {
  try {
    const { name, phone, email, address, state = "Maharashtra", state_code = "27", gstin, notes } = req.body;
    if (!name || !name.trim()) {
      return res.status(400).json({ success: false, error: "Supplier name is required" });
    }

    let finalGstin = null;
    let finalState = state?.trim() || "Maharashtra";
    let finalStateCode = state_code?.trim() || "27";

    if (gstin && gstin.trim()) {
      const gstinVal = validateGstin(gstin);
      if (!gstinVal.isValid) {
        return res.status(400).json({ success: false, error: gstinVal.error });
      }
      finalGstin = gstinVal.gstin;
      finalStateCode = gstinVal.stateCode;
      finalState = gstinVal.stateName;
    }

    const now = Date.now();
    const result = await query(
      `INSERT INTO suppliers (name, phone, email, address, state, state_code, gstin, notes, is_active, created_at, updated_at)
       VALUES ($1, $2, $3, $4, $5, $6, $7, $8, true, $9, $9)
       RETURNING *`,
      [name.trim(), phone?.trim() || null, email?.trim() || null, address?.trim() || null, finalState, finalStateCode, finalGstin, notes?.trim() || null, now]
    );

    await recordAuditLog(query, {
      entityType: "SUPPLIER",
      entityId: result.rows[0].id,
      action: "CREATE_SUPPLIER",
      newState: { name: result.rows[0].name, gstin: result.rows[0].gstin },
    });

    res.status(201).json({ success: true, data: result.rows[0] });
  } catch (err) {
    next(err);
  }
}

/**
 * Update an existing supplier
 */
export async function updateSupplier(req, res, next) {
  try {
    const { id } = req.params;
    const { name, phone, email, address, state, state_code, gstin, notes, is_active } = req.body;

    const existingRes = await query("SELECT * FROM suppliers WHERE id = $1", [id]);
    if (existingRes.rows.length === 0) {
      return res.status(404).json({ success: false, error: "Supplier not found" });
    }

    const current = existingRes.rows[0];
    let finalGstin = undefined;
    let finalState = state?.trim() || undefined;
    let finalStateCode = state_code?.trim() || undefined;

    if (gstin !== undefined) {
      if (gstin && gstin.trim()) {
        const gstinVal = validateGstin(gstin);
        if (!gstinVal.isValid) {
          return res.status(400).json({ success: false, error: gstinVal.error });
        }
        finalGstin = gstinVal.gstin;
        finalStateCode = gstinVal.stateCode;
        finalState = gstinVal.stateName;
      } else {
        finalGstin = null;
      }
    }

    const now = Date.now();

    const result = await query(
      `UPDATE suppliers SET
        name = COALESCE($1, name),
        phone = COALESCE($2, phone),
        email = COALESCE($3, email),
        address = COALESCE($4, address),
        state = COALESCE($5, state),
        state_code = COALESCE($6, state_code),
        gstin = COALESCE($7, gstin),
        notes = COALESCE($8, notes),
        is_active = COALESCE($9, is_active),
        updated_at = $10
       WHERE id = $11
       RETURNING *`,
      [
        name ? name.trim() : current.name,
        phone !== undefined ? (phone ? phone.trim() : null) : current.phone,
        email !== undefined ? (email ? email.trim() : null) : current.email,
        address !== undefined ? (address ? address.trim() : null) : current.address,
        finalState || current.state,
        finalStateCode || current.state_code,
        finalGstin !== undefined ? finalGstin : current.gstin,
        notes !== undefined ? (notes ? notes.trim() : null) : current.notes,
        is_active !== undefined ? Boolean(is_active) : current.is_active,
        now,
        id,
      ]
    );

    await recordAuditLog(query, {
      entityType: "SUPPLIER",
      entityId: id,
      action: "UPDATE_SUPPLIER",
      newState: result.rows[0],
    });

    res.json({ success: true, data: result.rows[0] });
  } catch (err) {
    next(err);
  }
}

/**
 * Delete / deactivate a supplier
 */
export async function deleteSupplier(req, res, next) {
  try {
    const { id } = req.params;

    const purchaseCheck = await query("SELECT COUNT(*) FROM purchases WHERE supplier_id = $1", [id]);
    if (parseInt(purchaseCheck.rows[0].count, 10) > 0) {
      return res.status(400).json({
        success: false,
        error: `Cannot delete supplier: ${purchaseCheck.rows[0].count} purchase records linked to this supplier.`,
      });
    }

    await query("UPDATE suppliers SET is_active = false, updated_at = $1 WHERE id = $2", [Date.now(), id]);
    res.json({ success: true, message: "Supplier deactivated successfully" });
  } catch (err) {
    next(err);
  }
}

/**
 * Get purchases list with month and supplier filters
 */
export async function getPurchases(req, res, next) {
  try {
    const { supplier_id, month, search } = req.query;
    let sql = `
      SELECT 
        p.*,
        s.name AS supplier_name,
        s.phone AS supplier_phone,
        s.gstin AS supplier_gstin,
        COUNT(pi.id) AS items_count
      FROM purchases p
      JOIN suppliers s ON p.supplier_id = s.id
      LEFT JOIN purchase_items pi ON pi.purchase_id = p.id
      WHERE 1=1
    `;
    const params = [];

    if (supplier_id) {
      params.push(supplier_id);
      sql += ` AND p.supplier_id = $${params.length}`;
    }
    if (month && month.trim()) {
      params.push(month.trim());
      sql += ` AND p.month_bucket = $${params.length}`;
    }
    if (search && search.trim()) {
      params.push(`%${search.trim()}%`);
      const pIdx = params.length;
      sql += ` AND (p.purchase_number ILIKE $${pIdx} OR s.name ILIKE $${pIdx} OR p.supplier_invoice_number ILIKE $${pIdx})`;
    }

    sql += ` GROUP BY p.id, s.id ORDER BY p.purchase_date DESC, p.id DESC`;

    const result = await query(sql, params);
    res.json({ success: true, data: result.rows });
  } catch (err) {
    next(err);
  }
}

/**
 * Get purchase details by ID with line items
 */
export async function getPurchaseById(req, res, next) {
  try {
    const { id } = req.params;
    const purchaseRes = await query(`
      SELECT p.*, s.name AS supplier_name, s.phone AS supplier_phone, s.email AS supplier_email,
             s.address AS supplier_address, s.gstin AS supplier_gstin, s.state AS supplier_state
      FROM purchases p
      JOIN suppliers s ON p.supplier_id = s.id
      WHERE p.id = $1
    `, [id]);

    if (purchaseRes.rows.length === 0) {
      return res.status(404).json({ success: false, error: "Purchase record not found" });
    }

    const itemsRes = await query(`
      SELECT pi.*, i.sku, i.name AS live_item_name, i.unit
      FROM purchase_items pi
      JOIN items i ON pi.item_id = i.id
      WHERE pi.purchase_id = $1
      ORDER BY pi.id ASC
    `, [id]);

    res.json({
      success: true,
      data: {
        purchase: purchaseRes.rows[0],
        items: itemsRes.rows,
      },
    });
  } catch (err) {
    next(err);
  }
}

/**
 * Create a new purchase record and atomically increment inventory stock
 */
export async function createPurchase(req, res, next) {
  try {
    const {
      supplier_id,
      supplier_invoice_number,
      purchase_date = Date.now(),
      items, // array of { item_id, quantity_milli, unit_cost_paise }
      tax_amount_paise = 0,
      notes,
    } = req.body;

    if (!supplier_id) {
      return res.status(400).json({ success: false, error: "Supplier is required" });
    }
    if (!items || !Array.isArray(items) || items.length === 0) {
      return res.status(400).json({ success: false, error: "Purchase must contain at least one line item" });
    }

    const now = Date.now();
    const dateObj = new Date(Number(purchase_date));
    const monthBucket = `${dateObj.getFullYear()}-${String(dateObj.getMonth() + 1).padStart(2, "0")}`;

    const result = await withTransaction(async (client) => {
      // 1. Verify supplier
      const supRes = await client.query("SELECT * FROM suppliers WHERE id = $1", [supplier_id]);
      if (supRes.rows.length === 0) throw new Error("Supplier not found");
      const supplier = supRes.rows[0];

      // 2. Sequential Purchase Number Generator
      const prefix = "PUR-2026-";
      const seqRes = await client.query(
        "SELECT last_number FROM invoice_sequences WHERE prefix = $1 FOR UPDATE",
        [prefix]
      );
      const nextNum = (seqRes.rows[0]?.last_number || 0) + 1;
      await client.query(
        "UPDATE invoice_sequences SET last_number = $1, updated_at = $2 WHERE prefix = $3",
        [nextNum, now, prefix]
      );
      const purchaseNumber = `${prefix}${String(nextNum).padStart(4, "0")}`;

      // 3. Compute item totals & update inventory
      let totalAmountPaise = 0;
      const lineItemsToInsert = [];

      for (const line of items) {
        const itemRes = await client.query("SELECT * FROM items WHERE id = $1 FOR UPDATE", [line.item_id]);
        if (itemRes.rows.length === 0) throw new Error(`Product #${line.item_id} not found`);
        const item = itemRes.rows[0];

        const qtyMilli = parseInt(line.quantity_milli, 10);
        if (isNaN(qtyMilli) || qtyMilli <= 0) {
          throw new Error(`Invalid purchase quantity for '${item.name}'`);
        }
        const unitCostPaise = parseInt(line.unit_cost_paise, 10);
        if (isNaN(unitCostPaise) || unitCostPaise < 0) {
          throw new Error(`Invalid unit cost for '${item.name}'`);
        }

        const lineCostPaise = Math.round((qtyMilli / 1000) * unitCostPaise);
        totalAmountPaise += lineCostPaise;

        // Calculate new resulting stock
        const currentStock = item.current_stock_qty != null ? parseInt(item.current_stock_qty, 10) : 0;
        const newStock = currentStock + qtyMilli;

        lineItemsToInsert.push({
          item_id: item.id,
          item_name_snapshot: item.name,
          quantity: qtyMilli,
          unit_cost_paise: unitCostPaise,
          total_cost_paise: lineCostPaise,
          new_stock: newStock,
        });
      }

      totalAmountPaise += parseInt(tax_amount_paise, 10) || 0;

      // 4. Insert Purchase Record
      const insertPurchaseRes = await client.query(
        `INSERT INTO purchases (
          purchase_number, supplier_id, purchase_date, month_bucket,
          supplier_invoice_number, total_amount_paise, tax_amount_paise,
          notes, created_at, updated_at
        ) VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $9)
        RETURNING *`,
        [
          purchaseNumber, supplier_id, purchase_date, monthBucket,
          supplier_invoice_number?.trim() || null, totalAmountPaise, tax_amount_paise || 0,
          notes?.trim() || null, now
        ]
      );
      const purchaseRecord = insertPurchaseRes.rows[0];

      // 5. Insert Line Items, Update Inventory Stock & Log Movements
      for (const line of lineItemsToInsert) {
        await client.query(
          `INSERT INTO purchase_items (
            purchase_id, item_id, item_name_snapshot, quantity,
            unit_cost_paise, total_cost_paise
          ) VALUES ($1, $2, $3, $4, $5, $6)`,
          [
            purchaseRecord.id, line.item_id, line.item_name_snapshot,
            line.quantity, line.unit_cost_paise, line.total_cost_paise
          ]
        );

        // Update product stock and optionally update latest cost price
        await client.query(
          `UPDATE items
           SET current_stock_qty = $1, cost_price_paise = $2, updated_at = $3
           WHERE id = $4`,
          [line.new_stock, line.unit_cost_paise, now, line.item_id]
        );

        // Record stock movement
        await client.query(
          `INSERT INTO stock_movements (
            item_id, movement_type, quantity_delta, resulting_stock,
            unit_cost_paise, reference_type, reference_id, notes, created_at
          ) VALUES ($1, 'STOCK_IN', $2, $3, $4, 'PURCHASE', $5, $6, $7)`,
          [
            line.item_id, line.quantity, line.new_stock, line.unit_cost_paise,
            purchaseRecord.id, `Received from ${supplier.name} (${purchaseNumber})`, now
          ]
        );
      }

      return purchaseRecord;
    });

    res.status(201).json({ success: true, data: result });
  } catch (err) {
    next(err);
  }
}
