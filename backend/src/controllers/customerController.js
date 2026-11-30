import { query, withTransaction } from "../config/db.js";
import { validateGstin, getStateByCode } from "../utils/gstValidator.js";
import { recordAuditLog } from "../utils/auditLogger.js";

export async function getCustomers(req, res, next) {
  try {
    const { search, filter } = req.query;
    let sql = `
      SELECT 
        c.*,
        COUNT(b.id) AS invoices_count,
        MAX(lt.transaction_date) AS last_activity_date
      FROM customers c
      LEFT JOIN bills b ON b.customer_id = c.id
      LEFT JOIN ledger_transactions lt ON lt.customer_id = c.id
      WHERE c.is_active = true
    `;
    const params = [];

    if (search && search.trim()) {
      params.push(`%${search.trim()}%`);
      const pIdx = params.length;
      sql += ` AND (c.name ILIKE $${pIdx} OR c.phone ILIKE $${pIdx} OR c.gstin ILIKE $${pIdx} OR c.email ILIKE $${pIdx})`;
    }

    if (filter === "debtors") {
      sql += ` AND c.current_balance_paise > 0`;
    } else if (filter === "advances") {
      sql += ` AND c.current_balance_paise < 0`;
    } else if (filter === "settled") {
      sql += ` AND c.current_balance_paise = 0`;
    }

    sql += ` GROUP BY c.id ORDER BY c.name ASC`;

    const result = await query(sql, params);
    res.json({ success: true, data: result.rows });
  } catch (err) {
    next(err);
  }
}

export async function getCustomerById(req, res, next) {
  try {
    const { id } = req.params;
    const custRes = await query("SELECT * FROM customers WHERE id = $1", [id]);
    if (custRes.rows.length === 0) {
      return res.status(404).json({ success: false, error: "Customer not found" });
    }

    const txRes = await query(`
      SELECT * FROM ledger_transactions
      WHERE customer_id = $1
      ORDER BY transaction_date DESC, id DESC
      LIMIT 100
    `, [id]);

    const billsRes = await query(`
      SELECT * FROM bills
      WHERE customer_id = $1
      ORDER BY invoice_date DESC
      LIMIT 20
    `, [id]);

    res.json({
      success: true,
      data: {
        customer: custRes.rows[0],
        transactions: txRes.rows,
        invoices: billsRes.rows,
      },
    });
  } catch (err) {
    next(err);
  }
}

export async function createCustomer(req, res, next) {
  try {
    const {
      name,
      phone,
      email,
      address,
      state = "Uttar Pradesh",
      state_code = "09",
      gstin,
      opening_balance_paise = 0,
      credit_limit_paise = 0,
      notes,
    } = req.body;

    if (!name || !name.trim()) {
      return res.status(400).json({ success: false, error: "Customer name is required" });
    }

    let finalGstin = null;
    let finalState = state?.trim() || "Uttar Pradesh";
    let finalStateCode = state_code?.trim() || "09";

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
    const openingPaise = parseInt(opening_balance_paise, 10) || 0;

    const result = await withTransaction(async (client) => {
      const insertRes = await client.query(`
        INSERT INTO customers (
          name, phone, email, address, state, state_code, gstin,
          opening_balance_paise, current_balance_paise, credit_limit_paise,
          is_active, notes, created_at, updated_at
        ) VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $8, $9, true, $10, $11, $11)
        RETURNING *
      `, [
        name.trim(), phone?.trim() || null, email?.trim() || null,
        address?.trim() || null, finalState,
        finalStateCode, finalGstin,
        openingPaise, parseInt(credit_limit_paise, 10) || 0,
        notes?.trim() || null, now
      ]);

      const customer = insertRes.rows[0];

      if (openingPaise !== 0) {
        const isDebit = openingPaise > 0;
        await client.query(`
          INSERT INTO ledger_transactions (
            customer_id, transaction_date, transaction_type, amount_paise,
            running_balance_paise, reference_type, description, created_at
          ) VALUES ($1, $2, $3, $4, $5, 'OPENING_BALANCE', 'Opening account balance migrated', $2)
        `, [
          customer.id, now, isDebit ? "DEBIT" : "CREDIT",
          Math.abs(openingPaise), openingPaise
        ]);
      }

      await recordAuditLog(client, {
        entityType: "CUSTOMER",
        entityId: customer.id,
        action: "CREATE_CUSTOMER",
        newState: { name: customer.name, gstin: customer.gstin, state: customer.state },
      });

      return customer;
    });

    res.status(201).json({ success: true, data: result });
  } catch (err) {
    next(err);
  }
}

export async function updateCustomer(req, res, next) {
  try {
    const { id } = req.params;
    const {
      name,
      phone,
      email,
      address,
      state,
      state_code,
      gstin,
      credit_limit_paise,
      is_active,
      notes,
    } = req.body;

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
    const updateRes = await query(`
      UPDATE customers SET
        name = COALESCE($1, name),
        phone = COALESCE($2, phone),
        email = COALESCE($3, email),
        address = COALESCE($4, address),
        state = COALESCE($5, state),
        state_code = COALESCE($6, state_code),
        gstin = COALESCE($7, gstin),
        credit_limit_paise = COALESCE($8, credit_limit_paise),
        is_active = COALESCE($9, is_active),
        notes = COALESCE($10, notes),
        updated_at = $11
      WHERE id = $12
      RETURNING *
    `, [
      name?.trim(), phone?.trim() || null, email?.trim() || null,
      address?.trim() || null, finalState, finalStateCode,
      finalGstin,
      credit_limit_paise != null ? parseInt(credit_limit_paise, 10) : null,
      is_active, notes?.trim() || null, now, id
    ]);

    if (updateRes.rows.length === 0) {
      return res.status(404).json({ success: false, error: "Customer not found" });
    }

    await recordAuditLog(query, {
      entityType: "CUSTOMER",
      entityId: id,
      action: "UPDATE_CUSTOMER",
      newState: updateRes.rows[0],
    });

    res.json({ success: true, data: updateRes.rows[0] });
  } catch (err) {
    next(err);
  }
}

export async function deleteCustomer(req, res, next) {
  try {
    const { id } = req.params;

    // Check if customer has outstanding balance
    const custRes = await query("SELECT current_balance_paise, name FROM customers WHERE id = $1", [id]);
    if (custRes.rows.length === 0) {
      return res.status(404).json({ success: false, error: "Customer not found" });
    }

    const bal = parseInt(custRes.rows[0].current_balance_paise, 10);
    if (bal !== 0) {
      return res.status(400).json({
        success: false,
        error: `Cannot delete customer with non-zero ledger balance (Current Balance: ₹${(bal / 100).toFixed(2)})`,
      });
    }

    await query("UPDATE customers SET is_active = false, updated_at = $1 WHERE id = $2", [Date.now(), id]);

    await recordAuditLog(query, {
      entityType: "CUSTOMER",
      entityId: id,
      action: "DEACTIVATE_CUSTOMER",
      oldState: { name: custRes.rows[0].name, is_active: true },
      newState: { is_active: false },
    });

    res.json({ success: true, message: `Customer '${custRes.rows[0].name}' deactivated successfully` });
  } catch (err) {
    next(err);
  }
}
