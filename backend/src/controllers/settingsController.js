import { query } from "../config/db.js";

export async function getSettings(req, res, next) {
  try {
    const result = await query("SELECT key, value, updated_at FROM app_settings ORDER BY key ASC");
    const map = {};
    result.rows.forEach(r => { map[r.key] = r.value; });
    res.json({ success: true, data: map, raw: result.rows });
  } catch (err) {
    next(err);
  }
}

export async function updateSettings(req, res, next) {
  try {
    const settings = req.body; // { key: value, ... }
    if (!settings || typeof settings !== "object") {
      return res.status(400).json({ success: false, error: "Settings object required" });
    }

    const now = Date.now();
    for (const [key, value] of Object.entries(settings)) {
      await query(`
        INSERT INTO app_settings (key, value, updated_at)
        VALUES ($1, $2, $3)
        ON CONFLICT (key) DO UPDATE SET value = $2, updated_at = $3
      `, [key, String(value ?? ""), now]);
    }

    res.json({ success: true, message: "Settings saved successfully" });
  } catch (err) {
    next(err);
  }
}

export async function getHealth(req, res, next) {
  try {
    const dbTest = await query("SELECT current_database(), current_user, version(), NOW() AS server_time");
    res.json({
      success: true,
      service: "IMS Express Backend",
      version: "1.0.0",
      status: "online",
      database: {
        engine: "PostgreSQL",
        connected: true,
        database: dbTest.rows[0].current_database,
        user: dbTest.rows[0].current_user,
        serverTime: dbTest.rows[0].server_time,
      },
      uptime: process.uptime(),
      memory: process.memoryUsage(),
    });
  } catch (err) {
    res.status(500).json({
      success: false,
      service: "IMS Express Backend",
      status: "degraded",
      database: { connected: false, error: err.message },
    });
  }
}
