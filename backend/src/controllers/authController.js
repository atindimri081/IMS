import bcrypt from "bcryptjs";
import { query } from "../config/db.js";
import { signToken } from "../middleware/auth.js";
import { recordAuditLog } from "../utils/auditLogger.js";

const loginAttempts = new Map();

function checkRateLimit(ip) {
  const now = Date.now();
  const windowMs = 5 * 60 * 1000; // 5 minutes
  const maxAttempts = 15;

  const record = loginAttempts.get(ip);
  if (!record || now > record.resetAt) {
    loginAttempts.set(ip, { count: 1, resetAt: now + windowMs });
    return true;
  }

  if (record.count >= maxAttempts) {
    return false;
  }

  record.count += 1;
  return true;
}

export async function login(req, res, next) {
  try {
    const clientIp = req.ip || req.connection?.remoteAddress || "unknown";
    if (!checkRateLimit(clientIp)) {
      return res.status(429).json({
        success: false,
        error: "Too many failed login attempts. Please try again after 5 minutes.",
      });
    }

    const { username, password } = req.body;

    if (!username || !password) {
      return res.status(400).json({
        success: false,
        error: "Both username and password are required",
      });
    }

    const trimmedUsername = username.trim().toLowerCase();
    const userRes = await query(
      "SELECT * FROM users WHERE LOWER(username) = $1 OR LOWER(email) = $1",
      [trimmedUsername]
    );

    if (userRes.rows.length === 0) {
      return res.status(401).json({
        success: false,
        error: "Invalid username or password",
      });
    }

    const user = userRes.rows[0];

    if (!user.is_active) {
      return res.status(403).json({
        success: false,
        error: "This account has been deactivated. Please contact the Superadmin.",
      });
    }

    const isMatch = bcrypt.compareSync(password, user.password_hash);
    if (!isMatch) {
      return res.status(401).json({
        success: false,
        error: "Invalid username or password",
      });
    }

    const token = signToken(user);
    loginAttempts.delete(clientIp);

    const safeUser = {
      id: user.id,
      username: user.username,
      name: user.name,
      email: user.email,
      phone: user.phone,
      role: user.role,
      is_active: user.is_active,
      created_at: user.created_at,
    };

    res.json({
      success: true,
      message: "Authentication successful",
      token,
      user: safeUser,
    });
  } catch (err) {
    next(err);
  }
}

export async function getMe(req, res, next) {
  try {
    res.json({
      success: true,
      user: req.user,
    });
  } catch (err) {
    next(err);
  }
}

export async function changePassword(req, res, next) {
  try {
    const { currentPassword, newPassword } = req.body;

    if (!currentPassword || !newPassword) {
      return res.status(400).json({
        success: false,
        error: "Both current and new password are required",
      });
    }

    if (newPassword.length < 6) {
      return res.status(400).json({
        success: false,
        error: "New password must be at least 6 characters long",
      });
    }

    const userRes = await query("SELECT * FROM users WHERE id = $1", [req.user.id]);
    const user = userRes.rows[0];

    const isMatch = bcrypt.compareSync(currentPassword, user.password_hash);
    if (!isMatch) {
      return res.status(400).json({
        success: false,
        error: "Current password does not match",
      });
    }

    const newHash = bcrypt.hashSync(newPassword, 10);
    const now = Date.now();

    await query(
      "UPDATE users SET password_hash = $1, updated_at = $2 WHERE id = $3",
      [newHash, now, req.user.id]
    );

    res.json({
      success: true,
      message: "Password updated successfully",
    });
  } catch (err) {
    next(err);
  }
}
