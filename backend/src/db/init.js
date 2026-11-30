import bcrypt from "bcryptjs";
import pkg from "pg";
import { query, withTransaction } from "../config/db.js";

const { Client } = pkg;

export async function ensureDatabaseExists() {
  const targetDb = process.env.DB_NAME || "ims_db";
  const client = new Client({
    host: process.env.DB_HOST || "localhost",
    port: parseInt(process.env.DB_PORT || "5432", 10),
    database: "postgres",
    user: process.env.DB_USER || "postgres",
    password: process.env.DB_PASSWORD || undefined,
  });

  try {
    await client.connect();
    const res = await client.query("SELECT 1 FROM pg_database WHERE datname = $1", [targetDb]);
    if (res.rows.length === 0) {
      console.log(`Database '${targetDb}' does not exist. Creating it now...`);
      await client.query(`CREATE DATABASE "${targetDb.replace(/"/g, '""')}"`);
      console.log(`Database '${targetDb}' created successfully.`);
    }
  } catch (err) {
    console.warn(`Note on checking database existence: ${err.message}`);
  } finally {
    try {
      await client.end();
    } catch {}
  }
}

export async function initDatabase() {
  await ensureDatabaseExists();
  console.log("Initializing PostgreSQL schema for IMS...");

  const ddl = `
    CREATE TABLE IF NOT EXISTS parent_categories (
      id SERIAL PRIMARY KEY,
      name VARCHAR(255) UNIQUE NOT NULL,
      description TEXT,
      display_order INT NOT NULL DEFAULT 0,
      is_active BOOLEAN NOT NULL DEFAULT TRUE,
      created_at BIGINT NOT NULL,
      updated_at BIGINT NOT NULL
    );

    CREATE TABLE IF NOT EXISTS categories (
      id SERIAL PRIMARY KEY,
      parent_category_id INT REFERENCES parent_categories(id) ON DELETE RESTRICT,
      name VARCHAR(255) NOT NULL,
      description TEXT,
      display_order INT NOT NULL DEFAULT 0,
      is_active BOOLEAN NOT NULL DEFAULT TRUE,
      created_at BIGINT NOT NULL,
      updated_at BIGINT NOT NULL
    );
    CREATE INDEX IF NOT EXISTS idx_categories_parent ON categories(parent_category_id);

    CREATE TABLE IF NOT EXISTS items (
      id SERIAL PRIMARY KEY,
      parent_category_id INT REFERENCES parent_categories(id) ON DELETE RESTRICT,
      category_id INT REFERENCES categories(id) ON DELETE RESTRICT,
      sku VARCHAR(100) UNIQUE,
      name VARCHAR(255) NOT NULL,
      description TEXT,
      unit VARCHAR(50) NOT NULL DEFAULT 'PCS',
      hsn_code VARCHAR(50),
      gst_rate_percent NUMERIC(5,2) DEFAULT 18.0,
      cost_price_paise BIGINT NOT NULL DEFAULT 0,
      selling_price_paise BIGINT,
      current_stock_qty BIGINT,
      min_stock_alert BIGINT NOT NULL DEFAULT 0,
      is_active BOOLEAN NOT NULL DEFAULT TRUE,
      is_review_required BOOLEAN NOT NULL DEFAULT FALSE,
      source_raw_quantity TEXT,
      source_notes TEXT,
      created_at BIGINT NOT NULL,
      updated_at BIGINT NOT NULL
    );
    CREATE INDEX IF NOT EXISTS idx_items_cat ON items(category_id);
    CREATE INDEX IF NOT EXISTS idx_items_parent ON items(parent_category_id);
    CREATE INDEX IF NOT EXISTS idx_items_sku ON items(sku);
    CREATE INDEX IF NOT EXISTS idx_items_name ON items(name);

    CREATE TABLE IF NOT EXISTS stock_movements (
      id SERIAL PRIMARY KEY,
      item_id INT REFERENCES items(id) ON DELETE RESTRICT,
      movement_type VARCHAR(50) NOT NULL,
      quantity_delta BIGINT NOT NULL,
      resulting_stock BIGINT NOT NULL,
      unit_cost_paise BIGINT NOT NULL DEFAULT 0,
      reference_type VARCHAR(50),
      reference_id BIGINT,
      notes TEXT,
      created_at BIGINT NOT NULL
    );
    CREATE INDEX IF NOT EXISTS idx_stock_movements_item ON stock_movements(item_id);

    CREATE TABLE IF NOT EXISTS customers (
      id SERIAL PRIMARY KEY,
      name VARCHAR(255) NOT NULL,
      phone VARCHAR(50),
      email VARCHAR(255),
      address TEXT,
      state VARCHAR(100) DEFAULT 'Uttar Pradesh',
      state_code VARCHAR(10) DEFAULT '09',
      gstin VARCHAR(50),
      opening_balance_paise BIGINT NOT NULL DEFAULT 0,
      current_balance_paise BIGINT NOT NULL DEFAULT 0,
      credit_limit_paise BIGINT DEFAULT 0,
      is_active BOOLEAN NOT NULL DEFAULT TRUE,
      notes TEXT,
      created_at BIGINT NOT NULL,
      updated_at BIGINT NOT NULL
    );
    CREATE INDEX IF NOT EXISTS idx_customers_name ON customers(name);
    CREATE INDEX IF NOT EXISTS idx_customers_phone ON customers(phone);

    CREATE TABLE IF NOT EXISTS bills (
      id SERIAL PRIMARY KEY,
      invoice_number VARCHAR(100) UNIQUE NOT NULL,
      invoice_type VARCHAR(20) NOT NULL DEFAULT 'GST',
      month_bucket VARCHAR(7),
      customer_id INT REFERENCES customers(id) ON DELETE RESTRICT,
      invoice_date BIGINT NOT NULL,
      due_date BIGINT,
      status VARCHAR(50) NOT NULL DEFAULT 'ISSUED',
      subtotal_paise BIGINT NOT NULL DEFAULT 0,
      discount_paise BIGINT NOT NULL DEFAULT 0,
      taxable_amount_paise BIGINT NOT NULL DEFAULT 0,
      cgst_paise BIGINT NOT NULL DEFAULT 0,
      sgst_paise BIGINT NOT NULL DEFAULT 0,
      igst_paise BIGINT NOT NULL DEFAULT 0,
      round_off_paise BIGINT NOT NULL DEFAULT 0,
      tax_paise BIGINT NOT NULL DEFAULT 0,
      total_amount_paise BIGINT NOT NULL DEFAULT 0,
      paid_amount_paise BIGINT NOT NULL DEFAULT 0,
      place_of_supply_state VARCHAR(100) DEFAULT 'Uttar Pradesh',
      place_of_supply_code VARCHAR(10) DEFAULT '09',
      is_inter_state BOOLEAN DEFAULT FALSE,
      payment_terms TEXT,
      delivery_terms TEXT,
      notes TEXT,
      created_at BIGINT NOT NULL,
      updated_at BIGINT NOT NULL
    );
    ALTER TABLE bills ADD COLUMN IF NOT EXISTS invoice_type VARCHAR(20) NOT NULL DEFAULT 'GST';
    ALTER TABLE bills ADD COLUMN IF NOT EXISTS month_bucket VARCHAR(7);

    CREATE INDEX IF NOT EXISTS idx_bills_customer ON bills(customer_id);
    CREATE INDEX IF NOT EXISTS idx_bills_number ON bills(invoice_number);
    CREATE INDEX IF NOT EXISTS idx_bills_month ON bills(month_bucket);
    CREATE INDEX IF NOT EXISTS idx_bills_type ON bills(invoice_type);

    -- Suppliers table for purchase management
    CREATE TABLE IF NOT EXISTS suppliers (
      id SERIAL PRIMARY KEY,
      name VARCHAR(255) NOT NULL,
      phone VARCHAR(50),
      email VARCHAR(255),
      address TEXT,
      state VARCHAR(100) DEFAULT 'Maharashtra',
      state_code VARCHAR(10) DEFAULT '27',
      gstin VARCHAR(50),
      is_active BOOLEAN NOT NULL DEFAULT TRUE,
      notes TEXT,
      created_at BIGINT NOT NULL,
      updated_at BIGINT NOT NULL
    );
    CREATE INDEX IF NOT EXISTS idx_suppliers_name ON suppliers(name);

    -- Purchases table
    CREATE TABLE IF NOT EXISTS purchases (
      id SERIAL PRIMARY KEY,
      purchase_number VARCHAR(100) UNIQUE NOT NULL,
      supplier_id INT REFERENCES suppliers(id) ON DELETE RESTRICT,
      purchase_date BIGINT NOT NULL,
      month_bucket VARCHAR(7) NOT NULL,
      supplier_invoice_number VARCHAR(100),
      total_amount_paise BIGINT NOT NULL DEFAULT 0,
      tax_amount_paise BIGINT NOT NULL DEFAULT 0,
      notes TEXT,
      created_at BIGINT NOT NULL,
      updated_at BIGINT NOT NULL
    );
    CREATE INDEX IF NOT EXISTS idx_purchases_supplier ON purchases(supplier_id);
    CREATE INDEX IF NOT EXISTS idx_purchases_month ON purchases(month_bucket);

    -- Purchase items table
    CREATE TABLE IF NOT EXISTS purchase_items (
      id SERIAL PRIMARY KEY,
      purchase_id INT REFERENCES purchases(id) ON DELETE CASCADE,
      item_id INT REFERENCES items(id) ON DELETE RESTRICT,
      item_name_snapshot VARCHAR(255) NOT NULL,
      quantity BIGINT NOT NULL,
      unit_cost_paise BIGINT NOT NULL,
      total_cost_paise BIGINT NOT NULL
    );
    CREATE INDEX IF NOT EXISTS idx_purchase_items_purchase ON purchase_items(purchase_id);
    CREATE INDEX IF NOT EXISTS idx_purchase_items_item ON purchase_items(item_id);

    CREATE TABLE IF NOT EXISTS bill_items (
      id SERIAL PRIMARY KEY,
      bill_id INT REFERENCES bills(id) ON DELETE CASCADE,
      item_id INT REFERENCES items(id) ON DELETE RESTRICT,
      item_name_snapshot VARCHAR(255) NOT NULL,
      unit_snapshot VARCHAR(50) NOT NULL DEFAULT 'PCS',
      hsn_snapshot VARCHAR(50),
      gst_rate_percent NUMERIC(5,2) DEFAULT 0,
      quantity BIGINT NOT NULL,
      unit_price_paise BIGINT NOT NULL,
      discount_paise BIGINT NOT NULL DEFAULT 0,
      taxable_amount_paise BIGINT NOT NULL DEFAULT 0,
      cgst_paise BIGINT NOT NULL DEFAULT 0,
      sgst_paise BIGINT NOT NULL DEFAULT 0,
      igst_paise BIGINT NOT NULL DEFAULT 0,
      line_total_paise BIGINT NOT NULL
    );
    CREATE INDEX IF NOT EXISTS idx_bill_items_bill ON bill_items(bill_id);

    CREATE TABLE IF NOT EXISTS ledger_transactions (
      id SERIAL PRIMARY KEY,
      customer_id INT REFERENCES customers(id) ON DELETE RESTRICT,
      transaction_date BIGINT NOT NULL,
      transaction_type VARCHAR(20) NOT NULL,
      amount_paise BIGINT NOT NULL,
      running_balance_paise BIGINT NOT NULL,
      reference_type VARCHAR(50) NOT NULL,
      reference_id BIGINT,
      description TEXT,
      notes TEXT,
      created_at BIGINT NOT NULL
    );
    CREATE INDEX IF NOT EXISTS idx_ledger_customer ON ledger_transactions(customer_id);
    CREATE INDEX IF NOT EXISTS idx_ledger_date ON ledger_transactions(transaction_date);

    CREATE TABLE IF NOT EXISTS customer_payments (
      id SERIAL PRIMARY KEY,
      customer_id INT REFERENCES customers(id) ON DELETE RESTRICT,
      bill_id INT REFERENCES bills(id) ON DELETE SET NULL,
      ledger_transaction_id INT REFERENCES ledger_transactions(id) ON DELETE RESTRICT,
      amount_paise BIGINT NOT NULL,
      payment_date BIGINT NOT NULL,
      payment_mode VARCHAR(50) NOT NULL DEFAULT 'CASH',
      reference_number VARCHAR(100),
      notes TEXT,
      created_at BIGINT NOT NULL
    );
    CREATE INDEX IF NOT EXISTS idx_payments_customer ON customer_payments(customer_id);

    CREATE TABLE IF NOT EXISTS app_settings (
      key VARCHAR(100) PRIMARY KEY,
      value TEXT,
      updated_at BIGINT NOT NULL
    );

    CREATE TABLE IF NOT EXISTS audit_logs (
      id SERIAL PRIMARY KEY,
      entity_type VARCHAR(50) NOT NULL,
      entity_id BIGINT,
      action VARCHAR(50) NOT NULL,
      old_state TEXT,
      new_state TEXT,
      created_at BIGINT NOT NULL
    );

    CREATE TABLE IF NOT EXISTS invoice_sequences (
      prefix VARCHAR(50) PRIMARY KEY,
      last_number INT NOT NULL DEFAULT 0,
      updated_at BIGINT NOT NULL
    );

    CREATE TABLE IF NOT EXISTS users (
      id SERIAL PRIMARY KEY,
      username VARCHAR(100) UNIQUE NOT NULL,
      name VARCHAR(255) NOT NULL,
      email VARCHAR(255) UNIQUE,
      phone VARCHAR(50),
      password_hash VARCHAR(255) NOT NULL,
      role VARCHAR(50) NOT NULL DEFAULT 'USER',
      is_active BOOLEAN NOT NULL DEFAULT TRUE,
      created_at BIGINT NOT NULL,
      updated_at BIGINT NOT NULL
    );
    CREATE INDEX IF NOT EXISTS idx_users_username ON users(username);
    CREATE INDEX IF NOT EXISTS idx_users_role ON users(role);
  `;

  await query(ddl);
  console.log("PostgreSQL schema successfully verified.");

  // Safe migrations for existing databases
  const now = Date.now();
  await query(`
    ALTER TABLE bills ADD COLUMN IF NOT EXISTS invoice_type VARCHAR(20) NOT NULL DEFAULT 'GST';
    ALTER TABLE bills ADD COLUMN IF NOT EXISTS month_bucket VARCHAR(7);
    UPDATE bills SET month_bucket = TO_CHAR(TO_TIMESTAMP(invoice_date / 1000), 'YYYY-MM') WHERE month_bucket IS NULL;
    
    INSERT INTO invoice_sequences (prefix, last_number, updated_at)
    VALUES 
      ('INV-2026-', 0, ${now}),
      ('BILL-2026-', 0, ${now}),
      ('PUR-2026-', 0, ${now})
    ON CONFLICT (prefix) DO NOTHING;
  `);

  // Seed default Superadmin and Operator if empty
  const userCount = await query("SELECT count(*) FROM users");
  if (parseInt(userCount.rows[0].count, 10) === 0) {
    const salt = bcrypt.genSaltSync(10);
    const superadminHash = bcrypt.hashSync("SuperAdmin@2026", salt);
    const operatorHash = bcrypt.hashSync("Operator@2026", salt);

    await query(
      `INSERT INTO users (username, name, email, phone, password_hash, role, is_active, created_at, updated_at)
       VALUES 
       ('superadmin', 'System Superadmin', 'superadmin@ims.local', '+91 98112 00001', $1, 'SUPERADMIN', true, $2, $2),
       ('operator', 'Sales & Store Operator', 'operator@ims.local', '+91 98112 00002', $3, 'USER', true, $2, $2)
       ON CONFLICT (username) DO NOTHING`,
      [superadminHash, now, operatorHash]
    );
    console.log("Seeded default users: superadmin (SuperAdmin@2026) and operator (Operator@2026)");
  }

  // Seed sample suppliers if empty
  const supCount = await query("SELECT count(*) FROM suppliers");
  if (parseInt(supCount.rows[0].count, 10) === 0) {
    const sampleSuppliers = [
      { name: "MouldBase Steels India Ltd", phone: "9822011223", email: "sales@mouldbaseindia.com", address: "Plot 55, Bhosari MIDC, Pune", gstin: "27AAACM1234F1Z8", state: "Maharashtra", state_code: "27" },
      { name: "Precision Spring Manufacturers", phone: "9819033445", email: "orders@precisionsprings.in", address: "Gala 14, Industrial Estate, Thane", gstin: "27AAACP5678B1Z3", state: "Maharashtra", state_code: "27" },
      { name: "Apex Tooling Hardening Works", phone: "9833077889", email: "info@apextooling.com", address: "Sector 10, PCMC, Pune", gstin: "27AAACA9012C1Z6", state: "Maharashtra", state_code: "27" },
    ];
    for (const s of sampleSuppliers) {
      await query(
        "INSERT INTO suppliers (name, phone, email, address, state, state_code, gstin, created_at, updated_at) VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $8)",
        [s.name, s.phone, s.email, s.address, s.state, s.state_code, s.gstin, now]
      );
    }
    console.log("Seeded sample suppliers.");
  }

  // Seed default data if empty
  await seedInitialData();
}

async function seedInitialData() {
  const pCatCount = await query("SELECT count(*) FROM parent_categories");
  if (parseInt(pCatCount.rows[0].count, 10) > 0) {
    return; // Already seeded
  }

  console.log("Seeding initial IMS Catalogue Hierarchy & Business Settings...");
  const now = Date.now();

  await withTransaction(async (client) => {
    // 1. Parent Categories
    const parentCats = [
      { name: "Sprew Bush", desc: "Mould injection sprew bushes and accessories", order: 1 },
      { name: "Ejector Pin", desc: "High precision hardened ejector pins", order: 2 },
      { name: "Spring", desc: "Heavy duty die and mould coil springs", order: 3 },
      { name: "Parting Lock", desc: "Precision mechanical mould parting locks", order: 4 },
    ];

    const parentMap = {};
    for (const p of parentCats) {
      const res = await client.query(
        "INSERT INTO parent_categories (name, description, display_order, is_active, created_at, updated_at) VALUES ($1, $2, $3, true, $4, $4) RETURNING id, name",
        [p.name, p.desc, p.order, now]
      );
      parentMap[p.name] = res.rows[0].id;
    }

    // 2. Subcategories
    const subcats = [
      // Springs
      { parent: "Spring", name: "Green", desc: "Heavy load green springs" },
      { parent: "Spring", name: "Blue", desc: "Medium load blue springs" },
      { parent: "Spring", name: "Red", desc: "Extra heavy load red springs" },
      { parent: "Spring", name: "Yellow", desc: "Light load yellow springs" },
      { parent: "Spring", name: "VL Green", desc: "Very light load green springs" },

      // Parting Locks
      { parent: "Parting Lock", name: "12mm", desc: "12mm Parting Lock Sets" },
      { parent: "Parting Lock", name: "16mm", desc: "16mm Parting Lock Sets" },
      { parent: "Parting Lock", name: "20mm", desc: "20mm Parting Lock Sets" },
      { parent: "Parting Lock", name: "25mm M10", desc: "25mm M10 Parting Lock Sets" },
      { parent: "Parting Lock", name: "25mm M12", desc: "25mm M12 Parting Lock Sets" },

      // Sprew Bush
      { parent: "Sprew Bush", name: "12 Dia", desc: "12mm diameter sprew bush variants" },
      { parent: "Sprew Bush", name: "16 Dia", desc: "16mm diameter sprew bush variants" },
      { parent: "Sprew Bush", name: "20 Dia", desc: "20mm diameter sprew bush variants" },

      // Ejector Pin
      { parent: "Ejector Pin", name: "1.0 - 2.5 mm", desc: "Precision micro ejector pins" },
      { parent: "Ejector Pin", name: "3.0 - 5.0 mm", desc: "Standard mould ejector pins" },
      { parent: "Ejector Pin", name: "6.0 - 10.0 mm", desc: "Heavy duty ejector pins" },
    ];

    const subMap = {};
    for (const s of subcats) {
      const parentId = parentMap[s.parent];
      const res = await client.query(
        "INSERT INTO categories (parent_category_id, name, description, is_active, created_at, updated_at) VALUES ($1, $2, $3, true, $4, $4) RETURNING id, name",
        [parentId, s.name, s.desc, now]
      );
      subMap[`${s.parent}::${s.name}`] = res.rows[0].id;
    }

    // 3. Initial Sample Products
    const sampleItems = [
      {
        parent: "Spring",
        sub: "Green",
        sku: "SP-GR-25-50",
        name: "Spring Green 25x50",
        unit: "PCS",
        hsn: "7320",
        gst: 18.0,
        costPaise: 8000, // ₹80.00
        sellPaise: 12000, // ₹120.00
        stockMilli: 45000, // 45 PCS
        minAlert: 10000, // 10 PCS
      },
      {
        parent: "Spring",
        sub: "Blue",
        sku: "SP-BL-20-40",
        name: "Spring Blue 20x40",
        unit: "PCS",
        hsn: "7320",
        gst: 18.0,
        costPaise: 6500, // ₹65.00
        sellPaise: 9500, // ₹95.00
        stockMilli: 12000, // 12 PCS
        minAlert: 15000, // 15 PCS (Low stock alert)
      },
      {
        parent: "Parting Lock",
        sub: "16mm",
        sku: "PL-16-STD",
        name: "Parting Lock 16mm Set",
        unit: "SET",
        hsn: "8480",
        gst: 18.0,
        costPaise: 25000, // ₹250.00
        sellPaise: 38000, // ₹380.00
        stockMilli: 20000, // 20 SET
        minAlert: 5000,
      },
      {
        parent: "Sprew Bush",
        sub: "16 Dia",
        sku: "SB-16-65",
        name: "Sprew Bush 16x65",
        unit: "PCS",
        hsn: "8480",
        gst: 18.0,
        costPaise: 11000,
        sellPaise: 16500, // ₹165.00
        stockMilli: 30000, // 30 PCS
        minAlert: 5000,
      },
      {
        parent: "Ejector Pin",
        sub: "3.0 - 5.0 mm",
        sku: "EP-3X100",
        name: "Ejector Pin 3x100mm",
        unit: "PCS",
        hsn: "8480",
        gst: 18.0,
        costPaise: 2200, // ₹22.00
        sellPaise: 3500, // ₹35.00
        stockMilli: 120000, // 120 PCS
        minAlert: 20000,
      },
      {
        parent: "Ejector Pin",
        sub: "3.0 - 5.0 mm",
        sku: "EP-4X150",
        name: "Ejector Pin 4x150mm",
        unit: "PCS",
        hsn: "8480",
        gst: 18.0,
        costPaise: 3200,
        sellPaise: 4800,
        stockMilli: 8000, // 8 PCS (Low Stock)
        minAlert: 15000,
      },
    ];

    for (const item of sampleItems) {
      const parentId = parentMap[item.parent];
      const subId = subMap[`${item.parent}::${item.sub}`];
      const itemRes = await client.query(
        `INSERT INTO items (
          parent_category_id, category_id, sku, name, unit, hsn_code,
          gst_rate_percent, cost_price_paise, selling_price_paise,
          current_stock_qty, min_stock_alert, is_active, created_at, updated_at
        ) VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, true, $12, $12) RETURNING id`,
        [
          parentId, subId, item.sku, item.name, item.unit, item.hsn,
          item.gst, item.costPaise, item.sellPaise, item.stockMilli,
          item.minAlert, now
        ]
      );

      const itemId = itemRes.rows[0].id;
      // Record opening stock movement
      await client.query(
        `INSERT INTO stock_movements (
          item_id, movement_type, quantity_delta, resulting_stock,
          unit_cost_paise, reference_type, notes, created_at
        ) VALUES ($1, 'OPENING_STOCK', $2, $2, $3, 'OPENING_STOCK', 'Initial setup inventory count', $4)`,
        [itemId, item.stockMilli, item.costPaise, now]
      );
    }

    // 4. Sample Customers
    const sampleCustomers = [
      {
        name: "Precision Tools & Dies",
        phone: "+91 98765 43210",
        email: "accounts@precisiontools.in",
        address: "Plot 42, Sector 8, Industrial Area",
        state: "Uttar Pradesh",
        stateCode: "09",
        gstin: "09AAACP1234A1Z5",
        openingPaise: 4500000, // ₹45,000.00 receivable
      },
      {
        name: "Apex Polymer Moulds Ltd",
        phone: "+91 91234 56789",
        email: "purchase@apexpolymer.com",
        address: "B-12, Okhla Phase 1",
        state: "Delhi",
        stateCode: "07",
        gstin: "07AABCA5678B1Z2",
        openingPaise: 1850000, // ₹18,500.00 receivable
      },
      {
        name: "Shree Ganesh Industries",
        phone: "+91 99887 76655",
        email: "ganesh.ind@gmail.com",
        address: "G.T. Road, Ghaziabad",
        state: "Uttar Pradesh",
        stateCode: "09",
        gstin: "09BBBPG9988C1Z8",
        openingPaise: -500000, // ₹5,000.00 Advance credit
      },
      {
        name: "Standard Mouldcrafts",
        phone: "+91 94567 11223",
        email: "info@standardmoulds.co",
        address: "Surajpur Industrial Area, Greater Noida",
        state: "Uttar Pradesh",
        stateCode: "09",
        gstin: "09AACCS4433D1Z1",
        openingPaise: 0, // Settled
      },
    ];

    for (const c of sampleCustomers) {
      const custRes = await client.query(
        `INSERT INTO customers (
          name, phone, email, address, state, state_code, gstin,
          opening_balance_paise, current_balance_paise, is_active, created_at, updated_at
        ) VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $8, true, $9, $9) RETURNING id`,
        [
          c.name, c.phone, c.email, c.address, c.state, c.stateCode, c.gstin,
          c.openingPaise, now
        ]
      );

      const custId = custRes.rows[0].id;
      if (c.openingPaise !== 0) {
        const isDebit = c.openingPaise > 0;
        await client.query(
          `INSERT INTO ledger_transactions (
            customer_id, transaction_date, transaction_type, amount_paise,
            running_balance_paise, reference_type, description, created_at
          ) VALUES ($1, $2, $3, $4, $5, 'OPENING_BALANCE', 'Opening account balance migrated', $2)`,
          [
            custId, now, isDebit ? 'DEBIT' : 'CREDIT', Math.abs(c.openingPaise),
            c.openingPaise
          ]
        );
      }
    }

    // 5. App Settings
    const defaultSettings = [
      ["business_name", "Industrial Mould Supplies"],
      ["business_address", "Plot 18, Phase 2, Industrial Area, Ghaziabad, UP 201001"],
      ["business_phone", "+91 98112 34567"],
      ["business_email", "billing@industrialmouldsupplies.com"],
      ["business_gstin", "09AAACI1992A1Z4"],
      ["state_code", "09"],
      ["state_name", "Uttar Pradesh"],
      ["invoice_prefix", "INV-2026-"],
      ["default_terms", "1. Goods once sold will not be taken back.\n2. Interest @ 18% p.a. will be charged after due date.\n3. Subject to Ghaziabad jurisdiction."],
    ];

    for (const [key, val] of defaultSettings) {
      await client.query(
        "INSERT INTO app_settings (key, value, updated_at) VALUES ($1, $2, $3) ON CONFLICT (key) DO NOTHING",
        [key, val, now]
      );
    }

    // 6. Invoice sequence
    await client.query(
      "INSERT INTO invoice_sequences (prefix, last_number, updated_at) VALUES ('INV-2026-', 0, $1) ON CONFLICT (prefix) DO NOTHING",
      [now]
    );
  });

  console.log("Seeding completed successfully.");
}

// Allow direct CLI execution: node src/db/init.js
if (process.argv[1]?.endsWith("init.js")) {
  initDatabase()
    .then(() => {
      console.log("Database initialized successfully!");
      process.exit(0);
    })
    .catch((err) => {
      console.error("Database initialization failed:", err);
      process.exit(1);
    });
}
