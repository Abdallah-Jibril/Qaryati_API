ALTER TABLE audit_logs DROP CONSTRAINT audit_logs_action_check;

ALTER TABLE audit_logs ADD CONSTRAINT audit_logs_action_check
    CHECK (action IN ('STAFF_LOGIN_SUCCEEDED', 'STAFF_LOGIN_FAILED', 'PASSWORD_RESET_REQUESTED',
                      'PASSWORD_RESET_COMPLETED', 'STAFF_USER_CREATED', 'STAFF_USER_UPDATED',
                      'STAFF_ROLE_CHANGED', 'STAFF_STATUS_CHANGED', 'STAFF_ACCOUNT_LOCKED',
                      'STAFF_ACCOUNT_UNLOCKED', 'SUGGESTION_SUBMITTED', 'SUGGESTION_ACCEPTED',
                      'SUGGESTION_REJECTED', 'CONTENT_REQUEST_CREATED', 'CONTENT_REQUEST_ASSIGNED',
                      'CONTENT_REQUEST_UPDATED', 'CONTENT_REQUEST_SUBMITTED', 'CONTENT_REQUEST_WITHDRAWN',
                      'CONTENT_REQUEST_APPROVED', 'CONTENT_REQUEST_REJECTED', 'REVIEW_STARTED',
                      'REVIEW_APPROVED', 'REVIEW_REJECTED', 'CONFLICT_DETECTED', 'CONFLICT_RESOLVED',
                      'VILLAGE_ARCHIVED', 'VILLAGE_RESTORED', 'SYSTEM_ALERT_REVIEWED',
                      'SYSTEM_ALERT_CLOSED'));

-- The reviewer workflow owns the counter. Alert when its persisted value crosses ten.
CREATE FUNCTION raise_editor_rejection_alert() RETURNS trigger
    LANGUAGE plpgsql
AS $$
BEGIN
    INSERT INTO system_alerts (target_user_id, type, severity, trigger_count)
    SELECT NEW.id, 'EDITOR_REJECTION_THRESHOLD', 'MEDIUM', NEW.rejected_submission_count
    WHERE NOT EXISTS (
        SELECT 1 FROM system_alerts
        WHERE target_user_id = NEW.id AND type = 'EDITOR_REJECTION_THRESHOLD' AND status <> 'CLOSED'
    );
    RETURN NEW;
END;
$$;

CREATE TRIGGER editor_rejection_threshold
    AFTER UPDATE OF rejected_submission_count ON staff_users
    FOR EACH ROW
    WHEN (NEW.role = 'EDITOR' AND OLD.rejected_submission_count < 10 AND NEW.rejected_submission_count >= 10)
    EXECUTE FUNCTION raise_editor_rejection_alert();

INSERT INTO system_alerts (target_user_id, type, severity, trigger_count, created_at)
SELECT staff.id, 'ACCOUNT_LOCKED', 'HIGH', staff.failed_login_attempts, staff.locked_at
FROM staff_users staff
WHERE staff.account_locked
  AND staff.failed_login_attempts >= 5
  AND NOT EXISTS (
      SELECT 1 FROM system_alerts alert
      WHERE alert.target_user_id = staff.id AND alert.type = 'ACCOUNT_LOCKED'
        AND alert.status <> 'CLOSED'
  );

INSERT INTO system_alerts (target_user_id, type, severity, trigger_count)
SELECT staff.id, 'EDITOR_REJECTION_THRESHOLD', 'MEDIUM', staff.rejected_submission_count
FROM staff_users staff
WHERE staff.role = 'EDITOR'
  AND staff.rejected_submission_count >= 10
  AND NOT EXISTS (
      SELECT 1 FROM system_alerts alert
      WHERE alert.target_user_id = staff.id AND alert.type = 'EDITOR_REJECTION_THRESHOLD'
  );
