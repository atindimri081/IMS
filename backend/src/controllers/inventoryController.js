import { query, withTransaction } from "../config/db.js";
import { recordAuditLog } from "../utils/auditLogger.js";

export async function getParentCategories(req, res, next) {
  try {
    const result = await query(`
      SELECT 
        pc.*, 
        COUNT(c.id) AS subcategory_count,
        COUNT(i.id) AS item_count
      FROM parent_categories pc
      LEFT JOIN categories c ON c.parent_category_id = pc.id AND c.is_active = true
      LEFT JOIN items i ON i.parent_category_id = pc.id AND i.is_active = true
      WHERE pc.is_active = true
      GROUP BY pc.id
      ORDER BY pc.display_order ASC, pc.name ASC
    `);
    res.json({ success: true, data: result.rows });
  } catch (err) {
    next(err);
  }
}

export async function getCategories(req, res, next) {
  try {
    const { parent_id } = req.query;
    let sql = `
      SELECT c.*, pc.name AS parent_name, COUNT(i.id) AS item_count
      FROM categories c
      JOIN parent_categories pc ON c.parent_category_id = pc.id
      LEFT JOIN items i ON i.category_id = c.id AND i.is_active = true
      WHERE c.is_active = true
    `;
    const params = [];
    if (parent_id) {
      params.push(parent_id);
      sql += ` AND c.parent_category_id = $${params.length}`;
    }
    sql += ` GROUP BY c.id, pc.name ORDER BY c.display_order ASC, c.name ASC`;

    const result = await query(sql, params);
    res.json({ success: true, data: result.rows });
  } catch (err) {
    next(err);
  }
}

export async function getItems(req, res, next) {
  try {
    const { parent_id, category_id, search, low_stock, review_required } = req.query;

    let sql = `
      SELECT 
        i.*,
        pc.name AS parent_category_name,
        c.name AS subcategory_name
      FROM items i
      LEFT JOIN parent_categories pc ON i.parent_category_id = pc.id
      LEFT JOIN categories c ON i.category_id = c.id
      WHERE i.is_active = true
    `;
    const params = [];

    if (parent_id) {
      params.push(parent_id);
      sql += ` AND i.parent_category_id = $${params.length}`;
    }
    if (category_id) {
      params.push(category_id);
      sql += ` AND i.category_id = $${params.length}`;
    }
    if (low_stock === "true") {
      sql += ` AND (i.current_stock_qty IS NULL OR i.current_stock_qty < 50000 OR i.current_stock_qty <= i.min_stock_alert)`;
    }
    if (review_required === "true") {
      sql += ` AND i.is_review_required = true`;
    }
    if (search && search.trim()) {
      params.push(`%${search.trim()}%`);
      const pIndex = params.length;
      sql += ` AND (i.name ILIKE $${pIndex} OR i.sku ILIKE $${pIndex} OR pc.name ILIKE $${pIndex} OR c.name ILIKE $${pIndex})`;
    }

    sql += ` ORDER BY pc.display_order ASC, c.display_order ASC, i.name ASC`;

    const result = await query(sql, params);
    res.json({ success: true, data: result.rows });
  } catch (err) {
    next(err);
  }
}

export async function getItemById(req, res, next) {
  try {
    const { id } = req.params;
    const itemRes = await query(`
      SELECT 
        i.*,
        pc.name AS parent_category_name,
        c.name AS subcategory_name
      FROM items i
      LEFT JOIN parent_categories pc ON i.parent_category_id = pc.id
      LEFT JOIN categories c ON i.category_id = c.id
      WHERE i.id = $1
    `, [id]);

    if (itemRes.rows.length === 0) {
      return res.status(404).json({ success: false, error: "Product not found" });
    }

    const movementsRes = await query(`
      SELECT * FROM stock_movements
      WHERE item_id = $1
      ORDER BY created_at DESC, id DESC
      LIMIT 30
    `, [id]);

    res.json({
      success: true,
      data: {
        item: itemRes.rows[0],
        movements: movementsRes.rows,
      },
    });
  } catch (err) {
    next(err);
  }
}

export async function createItem(req, res, next) {
  try {
    const {
      parent_category_id,
      category_id,
      sku,
      name,
      description,
      unit = "PCS",
      hsn_code,
      gst_rate_percent = 18.0,
      cost_price_paise = 0,
      selling_price_paise,
      current_stock_qty = 0,
      min_stock_alert = 0,
      is_review_required = false,
      source_notes,
    } = req.body;

    if (!name || !name.trim()) {
      return res.status(400).json({ success: false, error: "Product name is required" });
    }
    if (!parent_category_id || !category_id) {
      return res.status(400).json({ success: false, error: "Parent category and Subcategory are required" });
    }

    const now = Date.now();
    const finalStockMilli = current_stock_qty != null ? parseInt(current_stock_qty, 10) : null;

    const result = await withTransaction(async (client) => {
      const insertRes = await client.query(`
        INSERT INTO items (
          parent_category_id, category_id, sku, name, description, unit,
          hsn_code, gst_rate_percent, cost_price_paise, selling_price_paise,
          current_stock_qty, min_stock_alert, is_active, is_review_required,
          source_notes, created_at, updated_at
        ) VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, $12, true, $13, $14, $15, $15)
        RETURNING *
      `, [
        parent_category_id, category_id, sku?.trim() || null, name.trim(), description || null,
        unit.trim().toUpperCase(), hsn_code?.trim() || null, parseFloat(gst_rate_percent),
        parseInt(cost_price_paise, 10) || 0,
        selling_price_paise != null ? parseInt(selling_price_paise, 10) : null,
        finalStockMilli, parseInt(min_stock_alert, 10) || 0,
        Boolean(is_review_required), source_notes || null, now
      ]);

      const newItem = insertRes.rows[0];

      if (finalStockMilli != null && finalStockMilli > 0) {
        await client.query(`
          INSERT INTO stock_movements (
            item_id, movement_type, quantity_delta, resulting_stock,
            unit_cost_paise, reference_type, notes, created_at
          ) VALUES ($1, 'OPENING_STOCK', $2, $2, $3, 'OPENING_STOCK', 'Opening catalogue stock', $4)
        `, [newItem.id, finalStockMilli, newItem.cost_price_paise, now]);
      }

      return newItem;
    });

    res.status(201).json({ success: true, data: result });
  } catch (err) {
    if (err.code === "23505") {
      return res.status(409).json({ success: false, error: "Product SKU already exists" });
    }
    next(err);
  }
}

export async function updateItem(req, res, next) {
  try {
    const { id } = req.params;
    const {
      parent_category_id,
      category_id,
      sku,
      name,
      description,
      unit,
      hsn_code,
      gst_rate_percent,
      cost_price_paise,
      selling_price_paise,
      min_stock_alert,
      is_active,
      is_review_required,
      source_notes,
    } = req.body;

    const now = Date.now();
    const updateRes = await query(`
      UPDATE items SET
        parent_category_id = COALESCE($1, parent_category_id),
        category_id = COALESCE($2, category_id),
        sku = COALESCE($3, sku),
        name = COALESCE($4, name),
        description = COALESCE($5, description),
        unit = COALESCE($6, unit),
        hsn_code = COALESCE($7, hsn_code),
        gst_rate_percent = COALESCE($8, gst_rate_percent),
        cost_price_paise = COALESCE($9, cost_price_paise),
        selling_price_paise = $10,
        min_stock_alert = COALESCE($11, min_stock_alert),
        is_active = COALESCE($12, is_active),
        is_review_required = COALESCE($13, is_review_required),
        source_notes = COALESCE($14, source_notes),
        updated_at = $15
      WHERE id = $16
      RETURNING *
    `, [
      parent_category_id, category_id, sku?.trim() || null, name?.trim(),
      description, unit, hsn_code?.trim() || null,
      gst_rate_percent != null ? parseFloat(gst_rate_percent) : null,
      cost_price_paise != null ? parseInt(cost_price_paise, 10) : null,
      selling_price_paise != null ? parseInt(selling_price_paise, 10) : null,
      min_stock_alert != null ? parseInt(min_stock_alert, 10) : null,
      is_active, is_review_required, source_notes, now, id
    ]);

    if (updateRes.rows.length === 0) {
      return res.status(404).json({ success: false, error: "Product not found" });
    }

    res.json({ success: true, data: updateRes.rows[0] });
  } catch (err) {
    next(err);
  }
}

export async function adjustStock(req, res, next) {
  try {
    const { id } = req.params;
    const { movement_type, quantity_delta, notes } = req.body;
    // movement_type: 'STOCK_IN', 'STOCK_OUT', 'AUDIT_CORRECTION'
    const deltaMilli = parseInt(quantity_delta, 10);
    if (isNaN(deltaMilli) || deltaMilli === 0) {
      return res.status(400).json({ success: false, error: "Valid non-zero quantity delta is required" });
    }

    const now = Date.now();

    const result = await withTransaction(async (client) => {
      const itemRes = await client.query("SELECT * FROM items WHERE id = $1 FOR UPDATE", [id]);
      if (itemRes.rows.length === 0) {
        throw new Error("Product not found");
      }
      const item = itemRes.rows[0];
      const prevStock = item.current_stock_qty != null ? parseInt(item.current_stock_qty, 10) : 0;
      const newStock = prevStock + deltaMilli;

      if (newStock < 0) {
        throw new Error(`Insufficient stock. Current: ${prevStock / 1000}, Requested deduction: ${Math.abs(deltaMilli) / 1000}`);
      }

      await client.query("UPDATE items SET current_stock_qty = $1, updated_at = $2 WHERE id = $3", [
        newStock, now, id
      ]);

      const mRes = await client.query(`
        INSERT INTO stock_movements (
          item_id, movement_type, quantity_delta, resulting_stock,
          unit_cost_paise, reference_type, notes, created_at
        ) VALUES ($1, $2, $3, $4, $5, 'MANUAL_ADJUSTMENT', $6, $7)
        RETURNING *
      `, [id, movement_type || (deltaMilli > 0 ? "STOCK_IN" : "STOCK_OUT"), deltaMilli, newStock, item.cost_price_paise, notes || "Manual stock adjustment", now]);

      await recordAuditLog(client, {
        entityType: "ITEM",
        entityId: id,
        action: "ADJUST_STOCK",
        oldState: { current_stock_qty: prevStock },
        newState: { current_stock_qty: newStock, delta: deltaMilli, reason: notes },
      });

      return {
        item_id: id,
        previous_stock_milli: prevStock,
        new_stock_milli: newStock,
        movement: mRes.rows[0],
      };
    });

    res.json({ success: true, data: result });
  } catch (err) {
    res.status(400).json({ success: false, error: err.message });
  }
}

/**
 * Get all low stock alerts (< 50 pieces)
 */
export async function getLowStockAlerts(req, res, next) {
  try {
    const result = await query(`
      SELECT 
        i.*,
        pc.name AS parent_category_name,
        c.name AS subcategory_name,
        (50000 - COALESCE(i.current_stock_qty, 0)) AS deficit_milli
      FROM items i
      LEFT JOIN parent_categories pc ON i.parent_category_id = pc.id
      LEFT JOIN categories c ON i.category_id = c.id
      WHERE i.is_active = true AND (i.current_stock_qty IS NULL OR i.current_stock_qty < 50000)
      ORDER BY i.current_stock_qty ASC NULLS FIRST
    `);
    res.json({
      success: true,
      data: {
        thresholdPieces: 50,
        count: result.rows.length,
        items: result.rows,
      },
    });
  } catch (err) {
    next(err);
  }
}

/**
 * Parent Category Masters CRUD
 */
export async function createParentCategory(req, res, next) {
  try {
    const { name, description, display_order = 0 } = req.body;
    if (!name || !name.trim()) {
      return res.status(400).json({ success: false, error: "Parent category name is required" });
    }

    const now = Date.now();
    const result = await query(
      `INSERT INTO parent_categories (name, description, display_order, is_active, created_at, updated_at)
       VALUES ($1, $2, $3, true, $4, $4)
       RETURNING *`,
      [name.trim(), description || null, parseInt(display_order, 10) || 0, now]
    );

    res.status(201).json({ success: true, data: result.rows[0] });
  } catch (err) {
    if (err.code === "23505") {
      return res.status(409).json({ success: false, error: "Parent category with this name already exists" });
    }
    next(err);
  }
}

export async function updateParentCategory(req, res, next) {
  try {
    const { id } = req.params;
    const { name, description, display_order, is_active } = req.body;

    const existingRes = await query("SELECT * FROM parent_categories WHERE id = $1", [id]);
    if (existingRes.rows.length === 0) {
      return res.status(404).json({ success: false, error: "Parent category not found" });
    }

    const current = existingRes.rows[0];
    const now = Date.now();

    const result = await query(
      `UPDATE parent_categories 
       SET name = $1, description = $2, display_order = $3, is_active = $4, updated_at = $5
       WHERE id = $6
       RETURNING *`,
      [
        name ? name.trim() : current.name,
        description !== undefined ? description : current.description,
        display_order !== undefined ? parseInt(display_order, 10) : current.display_order,
        is_active !== undefined ? Boolean(is_active) : current.is_active,
        now,
        id,
      ]
    );

    res.json({ success: true, data: result.rows[0] });
  } catch (err) {
    if (err.code === "23505") {
      return res.status(409).json({ success: false, error: "Parent category with this name already exists" });
    }
    next(err);
  }
}

export async function deleteParentCategory(req, res, next) {
  try {
    const { id } = req.params;

    // Check if items or subcategories exist under it
    const itemCheck = await query(
      "SELECT COUNT(*) FROM items WHERE parent_category_id = $1 AND is_active = true",
      [id]
    );
    if (parseInt(itemCheck.rows[0].count, 10) > 0) {
      return res.status(400).json({
        success: false,
        error: `Cannot delete parent category: ${itemCheck.rows[0].count} active product(s) linked to it.`,
      });
    }

    // Soft delete
    await query("UPDATE parent_categories SET is_active = false, updated_at = $1 WHERE id = $2", [Date.now(), id]);
    res.json({ success: true, message: "Parent category deleted successfully" });
  } catch (err) {
    next(err);
  }
}

/**
 * Subcategory Masters CRUD
 */
export async function createCategory(req, res, next) {
  try {
    const { parent_category_id, name, description, display_order = 0 } = req.body;
    if (!name || !name.trim()) {
      return res.status(400).json({ success: false, error: "Category name is required" });
    }
    if (!parent_category_id) {
      return res.status(400).json({ success: false, error: "Parent category ID is required" });
    }

    const now = Date.now();
    const result = await query(
      `INSERT INTO categories (parent_category_id, name, description, display_order, is_active, created_at, updated_at)
       VALUES ($1, $2, $3, $4, true, $5, $5)
       RETURNING *`,
      [parent_category_id, name.trim(), description || null, parseInt(display_order, 10) || 0, now]
    );

    res.status(201).json({ success: true, data: result.rows[0] });
  } catch (err) {
    next(err);
  }
}

export async function updateCategory(req, res, next) {
  try {
    const { id } = req.params;
    const { parent_category_id, name, description, display_order, is_active } = req.body;

    const existingRes = await query("SELECT * FROM categories WHERE id = $1", [id]);
    if (existingRes.rows.length === 0) {
      return res.status(404).json({ success: false, error: "Category not found" });
    }

    const current = existingRes.rows[0];
    const now = Date.now();

    const result = await query(
      `UPDATE categories 
       SET parent_category_id = $1, name = $2, description = $3, display_order = $4, is_active = $5, updated_at = $6
       WHERE id = $7
       RETURNING *`,
      [
        parent_category_id ? parseInt(parent_category_id, 10) : current.parent_category_id,
        name ? name.trim() : current.name,
        description !== undefined ? description : current.description,
        display_order !== undefined ? parseInt(display_order, 10) : current.display_order,
        is_active !== undefined ? Boolean(is_active) : current.is_active,
        now,
        id,
      ]
    );

    res.json({ success: true, data: result.rows[0] });
  } catch (err) {
    next(err);
  }
}

export async function deleteCategory(req, res, next) {
  try {
    const { id } = req.params;

    const itemCheck = await query(
      "SELECT COUNT(*) FROM items WHERE category_id = $1 AND is_active = true",
      [id]
    );
    if (parseInt(itemCheck.rows[0].count, 10) > 0) {
      return res.status(400).json({
        success: false,
        error: `Cannot delete subcategory: ${itemCheck.rows[0].count} active product(s) linked to it.`,
      });
    }

    await query("UPDATE categories SET is_active = false, updated_at = $1 WHERE id = $2", [Date.now(), id]);
    res.json({ success: true, message: "Category deleted successfully" });
  } catch (err) {
    next(err);
  }
}
