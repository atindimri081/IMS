import jwt from "jsonwebtoken";
import { query } from "../config/db.js";

const JWT_SECRET = process.env.JWT_SECRET || "ims_enterprise_secure_jwt_secret_key_2026_superadmin_auth_token";
const TOKEN_EXPIRY = "30d";

export function signToken(user) {
  return jwt.sign(
    {
      id: user.id,
      username: user.username,
      name: user.name,
      role: user.role,
    },
    JWT_SECRET,
    { expiresIn: TOKEN_EXPIRY }
  );
}

export async function authenticateToken(req, res, next) {
  try {
    const authHeader = req.headers["authorization"] || req.headers["Authorization"];
    const token = authHeader && authHeader.startsWith("Bearer ") ? authHeader.split(" ")[1] : null;

    if (!token) {
      return res.status(401).json({ success: false, error: "Access token required" });
    }

    jwt.verify(token, JWT_SECRET, async (err, decoded) => {
      if (err) {
        return res.status(401).json({ success: false, error: "Invalid or expired token" });
      }

      // Verify user is still active in database
      const userRes = await query(
        "SELECT id, username, name, email, phone, role, is_active FROM users WHERE id = $1",
        [decoded.id]
      );

      if (userRes.rows.length === 0 || !userRes.rows[0].is_active) {
        return res.status(403).json({ success: false, error: "User account is suspended or inactive" });
      }

      req.user = userRes.rows[0];
      next();
    });
  } catch (error) {
    next(error);
  }
}

export function requireRoles(...allowedRoles) {
  return (req, res, next) => {
    if (!req.user) {
      return res.status(401).json({ success: false, error: "Authentication required" });
    }

    if (!allowedRoles.includes(req.user.role)) {
      return res.status(403).json({
        success: false,
        error: `Access denied. Requires one of roles: [${allowedRoles.join(", ")}]. Current role: ${req.user.role}`,
      });
    }

    next();
  };
}
