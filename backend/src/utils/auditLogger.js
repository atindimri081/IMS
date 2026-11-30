/**
 * Centralized audit log recorder for IMS Backend.
 * Records state transitions, modifications, and administrative actions.
 */
export async function recordAuditLog(clientOrPool, {
  entityType,
  entityId,
  action,
  oldState = null,
  newState = null,
}) {
  try {
    const oldStr = oldState ? (typeof oldState === "string" ? oldState : JSON.stringify(oldState)) : null;
    const newStr = newState ? (typeof newState === "string" ? newState : JSON.stringify(newState)) : null;
    const now = Date.now();

    await clientOrPool.query(
      `INSERT INTO audit_logs (entity_type, entity_id, action, old_state, new_state, created_at)
       VALUES ($1, $2, $3, $4, $5, $6)`,
      [entityType, entityId, action, oldStr, newStr, now]
    );
  } catch (err) {
    // Audit logging should not crash the primary transaction, but log a warning
    console.warn("Failed to record audit log:", err.message);
  }
}
