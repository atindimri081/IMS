import { query, withTransaction } from "../config/db.js";

export async function getTransactions(req, res, next) {
  try {
    const { customer_id, type, search, limit = 100, offset = 0 } = req.query;

    let sql = `
      SELECT 
        lt.*,
        c.name AS customer_name,
        c.phone AS customer_phone
      FROM ledger_transactions lt
      JOIN customers c ON lt.customer_id = c.id
      WHERE 1=1
    `;
    const params = [];

    if (customer_id) {
      params.push(customer_id);
      sql += ` AND lt.customer_id = $${params.length}`;
    }
    if (type && type !== "ALL") {
      params.push(type.toUpperCase());
      sql += ` AND lt.transaction_type = $${params.length}`;
    }
    if (search && search.trim()) {
      params.push(`%${search.trim()}%`);
      const pIdx = params.length;
      sql += ` AND (c.name ILIKE $${pIdx} OR lt.description ILIKE $${pIdx} OR lt.reference_type ILIKE $${pIdx})`;
    }

    sql += ` ORDER BY lt.transaction_date DESC, lt.id DESC LIMIT $${params.length + 1} OFFSET $${params.length + 2}`;
    params.push(parseInt(limit, 10), parseInt(offset, 10));

    const result = await query(sql, params);
    res.json({ success: true, data: result.rows });
  } catch (err) {
    next(err);
  }
}

export async function recordPayment(req, res, next) {
  try {
    const {
      customer_id,
      bill_id,
      amount_paise,
      payment_mode = "CASH",
      reference_number,
      notes,
      payment_date = Date.now(),
    } = req.body;

    const amtPaise = parseInt(amount_paise, 10);
    if (!customer_id || isNaN(amtPaise) || amtPaise <= 0) {
      return res.status(400).json({ success: false, error: "Valid customer and positive payment amount in paise required" });
    }

    const now = Date.now();

    const result = await withTransaction(async (client) => {
      // 1. Lock customer row for update
      const custRes = await client.query("SELECT * FROM customers WHERE id = $1 FOR UPDATE", [customer_id]);
      if (custRes.rows.length === 0) {
        throw new Error("Customer not found");
      }
      const customer = custRes.rows[0];
      const prevBal = parseInt(customer.current_balance_paise, 10);
      const newBal = prevBal - amtPaise; // Credit decreases what customer owes

      // 2. Post CREDIT to ledger
      const desc = bill_id ? `Payment received for Bill #${bill_id}` : "General customer payment received";
      const txRes = await client.query(`
        INSERT INTO ledger_transactions (
          customer_id, transaction_date, transaction_type, amount_paise,
          running_balance_paise, reference_type, reference_id, description,
          notes, created_at
        ) VALUES ($1, $2, 'CREDIT', $3, $4, 'PAYMENT', $5, $6, $7, $8)
        RETURNING *
      `, [customer_id, payment_date, amtPaise, newBal, bill_id || null, desc, notes || null, now]);

      const ledgerTx = txRes.rows[0];

      // 3. Update customer balance
      await client.query("UPDATE customers SET current_balance_paise = $1, updated_at = $2 WHERE id = $3", [
        newBal, now, customer_id
      ]);

      // 4. Save Payment Record
      const payRes = await client.query(`
        INSERT INTO customer_payments (
          customer_id, bill_id, ledger_transaction_id, amount_paise,
          payment_date, payment_mode, reference_number, notes, created_at
        ) VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9)
        RETURNING *
      `, [
        customer_id, bill_id || null, ledgerTx.id, amtPaise,
        payment_date, payment_mode.toUpperCase(), reference_number || null,
        notes || null, now
      ]);

      // 5. If linked to bill, update bill paid amount & status
      if (bill_id) {
        const billRes = await client.query("SELECT * FROM bills WHERE id = $1 FOR UPDATE", [bill_id]);
        if (billRes.rows.length > 0) {
          const bill = billRes.rows[0];
          const prevPaid = parseInt(bill.paid_amount_paise, 10);
          const totalAmt = parseInt(bill.total_amount_paise, 10);
          const newPaid = prevPaid + amtPaise;
          const newStatus = newPaid >= totalAmt ? "PAID" : "PARTIAL";

          await client.query("UPDATE bills SET paid_amount_paise = $1, status = $2, updated_at = $3 WHERE id = $4", [
            newPaid, newStatus, now, bill_id
          ]);
        }
      }

      return {
        payment: payRes.rows[0],
        ledger_transaction: ledgerTx,
        new_balance_paise: newBal,
      };
    });

    res.status(201).json({ success: true, data: result });
  } catch (err) {
    res.status(400).json({ success: false, error: err.message });
  }
}

export async function reverseTransaction(req, res, next) {
  try {
    const { transaction_id, reason } = req.body;
    if (!transaction_id || !reason || !reason.trim()) {
      return res.status(400).json({ success: false, error: "Transaction ID and non-empty explanation reason are mandatory" });
    }

    const now = Date.now();

    const result = await withTransaction(async (client) => {
      const origRes = await client.query("SELECT * FROM ledger_transactions WHERE id = $1", [transaction_id]);
      if (origRes.rows.length === 0) {
        throw new Error("Transaction not found");
      }
      const orig = origRes.rows[0];

      if (orig.reference_type === "REVERSAL") {
        throw new Error("Cannot reverse a reversal transaction");
      }

      const custRes = await client.query("SELECT * FROM customers WHERE id = $1 FOR UPDATE", [orig.customer_id]);
      const customer = custRes.rows[0];
      const prevBal = parseInt(customer.current_balance_paise, 10);
      const amtPaise = parseInt(orig.amount_paise, 10);

      // Reversal is contra entry:
      // If original was DEBIT (+), contra is CREDIT (-).
      // If original was CREDIT (-), contra is DEBIT (+).
      const contraType = orig.transaction_type === "DEBIT" ? "CREDIT" : "DEBIT";
      const newBal = contraType === "DEBIT" ? prevBal + amtPaise : prevBal - amtPaise;

      const contraRes = await client.query(`
        INSERT INTO ledger_transactions (
          customer_id, transaction_date, transaction_type, amount_paise,
          running_balance_paise, reference_type, reference_id, description,
          notes, created_at
        ) VALUES ($1, $2, $3, $4, $5, 'REVERSAL', $6, $7, $8, $2)
        RETURNING *
      `, [
        orig.customer_id, now, contraType, amtPaise, newBal, orig.id,
        `Reversal of Tx #${orig.id}: ${reason.trim()}`,
        `Original: ${orig.description}`,
      ]);

      await client.query("UPDATE customers SET current_balance_paise = $1, updated_at = $2 WHERE id = $3", [
        newBal, now, orig.customer_id
      ]);

      // Log in audit_logs
      await client.query(`
        INSERT INTO audit_logs (entity_type, entity_id, action, old_state, new_state, created_at)
        VALUES ('ledger_transaction', $1, 'REVERSAL', $2, $3, $4)
      `, [orig.id, JSON.stringify(orig), JSON.stringify(contraRes.rows[0]), now]);

      return {
        reversal_transaction: contraRes.rows[0],
        new_balance_paise: newBal,
      };
    });

    res.json({ success: true, data: result });
  } catch (err) {
    res.status(400).json({ success: false, error: err.message });
  }
}
