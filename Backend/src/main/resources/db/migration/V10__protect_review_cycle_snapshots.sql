CREATE UNIQUE INDEX ux_review_cycles_one_in_review_per_request
    ON review_cycles (request_id)
    WHERE status = 'IN_REVIEW';

CREATE FUNCTION reject_review_cycle_submission_change() RETURNS trigger
    LANGUAGE plpgsql
AS $$
BEGIN
    RAISE EXCEPTION 'Review cycle submission data cannot be changed'
        USING ERRCODE = 'check_violation',
              CONSTRAINT = 'review_cycle_submission_immutable';
END;
$$;

CREATE TRIGGER review_cycle_submission_immutable
    BEFORE UPDATE ON review_cycles
    FOR EACH ROW
    WHEN (
        ROW(OLD.id, OLD.created_at, OLD.request_id, OLD.reviewer_id, OLD.cycle_number,
            OLD.submitted_at, OLD.content_snapshot, OLD.source_snapshot, OLD.snapshot_hash)
        IS DISTINCT FROM
        ROW(NEW.id, NEW.created_at, NEW.request_id, NEW.reviewer_id, NEW.cycle_number,
            NEW.submitted_at, NEW.content_snapshot, NEW.source_snapshot, NEW.snapshot_hash)
    )
    EXECUTE FUNCTION reject_review_cycle_submission_change();
