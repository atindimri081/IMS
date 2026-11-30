import bcrypt from "bcryptjs";
import { query } from "../config/db.js";
import { recordAuditLog } from "../utils/auditLogger.js";

export async function getUsers(req, res, next) {
  try {
    const result = await query(`
      SELECT 
        id, 
        username, 
        name, 
        email, 
        phone, 
        role, 
        is_active, 
        created_at, 
        updated_at
      FROM users
      ORDER BY 
        CASE role 
          WHEN 'SUPERADMIN' THEN 1 
          WHEN 'ADMIN' THEN 2 
          ELSE 3 
        END,
        name ASC
    `);

    res.json({
      success: true,
      data: result.rows,
    });
  } catch (err) {
    next(err);
  }
}

export async function createUser(req, res, next) {
  try {
    const { username, name, email, phone, password, role = "USER" } = req.body;

    if (!username || !username.trim()) {
      return res.status(400).json({ success: false, error: "Username is required" });
    }
    if (!name || !name.trim()) {
      return res.status(400).json({ success: false, error: "Full Name is required" });
    }
    if (!password || password.length < 6) {
      return res.status(400).json({ success: false, error: "Password must be at least 6 characters long" });
    }

    const cleanUsername = username.trim().toLowerCase();
    const cleanRole = ["SUPERADMIN", "ADMIN", "USER"].includes(role?.toUpperCase())
      ? role.toUpperCase()
      : "USER";

    // Check duplicate
    const existing = await query(
      "SELECT id FROM users WHERE LOWER(username) = $1 OR (email IS NOT NULL AND LOWER(email) = $2)",
      [cleanUsername, email ? email.trim().toLowerCase() : ""]
    );

    if (existing.rows.length > 0) {
      return res.status(409).json({
        success: false,
        error: "A user with this username or email already exists",
      });
    }

    const salt = bcrypt.genSaltSync(10);
    const passwordHash = bcrypt.hashSync(password, salt);
    const now = Date.now();

    const result = await query(
      `INSERT INTO users (
        username, name, email, phone, password_hash, role, is_active, created_at, updated_at
      ) VALUES ($1, $2, $3, $4, $5, $6, true, $7, $7)
      RETURNING id, username, name, email, phone, role, is_active, created_at`,
      [cleanUsername, name.trim(), email?.trim() || null, phone?.trim() || null, passwordHash, cleanRole, now]
    );

    await recordAuditLog(query, {
      entityType: "USER",
      entityId: result.rows[0].id,
      action: "CREATE_USER",
      newState: { username: cleanUsername, name: name.trim(), role: cleanRole },
    });

    res.status(201).json({
      success: true,
      message: `User '${cleanUsername}' created successfully`,
      data: result.rows[0],
    });
  } catch (err) {
    next(err);
  }
}

export async function updateUser(req, res, next) {
  try {
    const { id } = req.params;
    const { name, email, phone, role, is_active } = req.body;

    const userRes = await query("SELECT * FROM users WHERE id = $1", [id]);
    if (userRes.rows.length === 0) {
      return res.status(404).json({ success: false, error: "User not found" });
    }

    const existingUser = userRes.rows[0];

    // Protect primary superadmin from deactivation or role demotion
    if (existingUser.username === "superadmin" && (is_active === false || (role && role !== "SUPERADMIN"))) {
      return res.status(400).json({
        success: false,
        error: "Default Superadmin account cannot be deactivated or demoted",
      });
    }

    const cleanRole = role && ["SUPERADMIN", "ADMIN", "USER"].includes(role.toUpperCase())
      ? role.toUpperCase()
      : existingUser.role;

    const newActiveState = is_active !== undefined ? Boolean(is_active) : existingUser.is_active;
    const now = Date.now();

    const result = await query(
      `UPDATE users 
       SET name = $1, email = $2, phone = $3, role = $4, is_active = $5, updated_at = $6
       WHERE id = $7
       RETURNING id, username, name, email, phone, role, is_active, updated_at`,
      [
        name ? name.trim() : existingUser.name,
        email !== undefined ? (email ? email.trim() : null) : existingUser.email,
        phone !== undefined ? (phone ? phone.trim() : null) : existingUser.phone,
        cleanRole,
        newActiveState,
        now,
        id,
      ]
    );

    await recordAuditLog(query, {
      entityType: "USER",
      entityId: id,
      action: "UPDATE_USER",
      oldState: { name: existingUser.name, role: existingUser.role, is_active: existingUser.is_active },
      newState: result.rows[0],
    });

    res.json({
      success: true,
      message: "User updated successfully",
      data: result.rows[0],
    });
  } catch (err) {
    next(err);
  }
}

export async function resetUserPassword(req, res, next) {
  try {
    const { id } = req.params;
    const { newPassword } = req.body;

    if (!newPassword || newPassword.length < 6) {
      return res.status(400).json({
        success: false,
        error: "New password must be at least 6 characters long",
      });
    }

    const userRes = await query("SELECT id, username FROM users WHERE id = $1", [id]);
    if (userRes.rows.length === 0) {
      return res.status(404).json({ success: false, error: "User not found" });
    }

    const salt = bcrypt.genSaltSync(10);
    const passwordHash = bcrypt.hashSync(newPassword, salt);
    const now = Date.now();

    await query("UPDATE users SET password_hash = $1, updated_at = $2 WHERE id = $3", [
      passwordHash,
      now,
      id,
    ]);

    await recordAuditLog(query, {
      entityType: "USER",
      entityId: id,
      action: "RESET_PASSWORD",
      newState: { username: userRes.rows[0].username },
    });

    res.json({
      success: true,
      message: `Password reset successfully for user '${userRes.rows[0].username}'`,
    });
  } catch (err) {
    next(err);
  }
}

export async function deleteUser(req, res, next) {
  try {
    const { id } = req.params;

    const userRes = await query("SELECT id, username, role FROM users WHERE id = $1", [id]);
    if (userRes.rows.length === 0) {
      return res.status(404).json({ success: false, error: "User not found" });
    }

    if (userRes.rows[0].username === "superadmin") {
      return res.status(400).json({
        success: false,
        error: "Primary Superadmin account cannot be deleted",
      });
    }

    // Soft delete by setting is_active = false
    await query("UPDATE users SET is_active = false, updated_at = $1 WHERE id = $2", [Date.now(), id]);

    await recordAuditLog(query, {
      entityType: "USER",
      entityId: id,
      action: "DEACTIVATE_USER",
      newState: { username: userRes.rows[0].username, is_active: false },
    });

    res.json({
      success: true,
      message: `User '${userRes.rows[0].username}' has been deactivated`,
    });
  } catch (err) {
    next(err);
  }
}
