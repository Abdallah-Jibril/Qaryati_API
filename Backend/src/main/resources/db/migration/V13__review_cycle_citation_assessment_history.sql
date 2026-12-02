ALTER TABLE review_cycles
    ADD COLUMN assessment_history_complete BOOLEAN NOT NULL DEFAULT FALSE;

CREATE TABLE review_cycle_citation_assessments (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    review_cycle_id UUID NOT NULL REFERENCES review_cycles(id) ON DELETE RESTRICT,
    citation_id UUID NOT NULL,
    content_change_id UUID NOT NULL,
    source_id UUID NOT NULL,
    citation_snapshot JSONB NOT NULL CHECK (jsonb_typeof(citation_snapshot) = 'object'),
    source_snapshot JSONB NOT NULL CHECK (jsonb_typeof(source_snapshot) = 'object'),
    evidence_status VARCHAR(20) NOT NULL CHECK (evidence_status IN ('ACCEPTED', 'REJECTED')),
    assessment_note TEXT,
    assessed_by UUID NOT NULL REFERENCES staff_users(id) ON DELETE RESTRICT,
    assessed_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_review_cycle_citation_assessment UNIQUE (review_cycle_id, citation_id),
    CONSTRAINT ck_rejected_citation_assessment_note CHECK (
        evidence_status <> 'REJECTED'
        OR (assessment_note IS NOT NULL AND BTRIM(assessment_note) <> ''))
);

CREATE INDEX ix_citation_assessment_history_cycle_time
    ON review_cycle_citation_assessments (review_cycle_id, assessed_at, id);
CREATE INDEX ix_citation_assessment_history_citation
    ON review_cycle_citation_assessments (citation_id);

CREATE FUNCTION reject_citation_assessment_history_mutation() RETURNS trigger
    LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'Citation assessment history is immutable'
        USING ERRCODE = 'check_violation',
              CONSTRAINT = 'citation_assessment_history_immutable';
END;
$$;

CREATE TRIGGER citation_assessment_history_immutable
    BEFORE UPDATE OR DELETE ON review_cycle_citation_assessments
    FOR EACH ROW EXECUTE FUNCTION reject_citation_assessment_history_mutation();

CREATE FUNCTION protect_review_cycle_assessment_history_flag() RETURNS trigger
    LANGUAGE plpgsql AS $$
BEGIN
    IF OLD.assessment_history_complete IS DISTINCT FROM NEW.assessment_history_complete THEN
        RAISE EXCEPTION 'Review cycle assessment coverage is immutable'
            USING ERRCODE = 'check_violation',
                  CONSTRAINT = 'review_cycle_assessment_coverage_immutable';
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER review_cycle_assessment_coverage_immutable
    BEFORE UPDATE OF assessment_history_complete ON review_cycles
    FOR EACH ROW EXECUTE FUNCTION protect_review_cycle_assessment_history_flag();
