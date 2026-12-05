CREATE TABLE audit_log (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    occurred_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    account_id   BIGINT      NOT NULL REFERENCES users (id),
    role         VARCHAR(20) NOT NULL,
    action       VARCHAR(50) NOT NULL,
    -- No foreign key on purpose: we also log attempts to view patients
    -- that don't exist, and those ids must still be recorded.
    patient_id   BIGINT,
    outcome      VARCHAR(10) NOT NULL,

    CONSTRAINT chk_audit_outcome CHECK (outcome IN ('ALLOWED', 'DENIED'))
);

-- "Who has looked at this patient?" is the question we'll ask most
CREATE INDEX idx_audit_log_patient ON audit_log (patient_id, occurred_at);

-- The log can only grow. Any UPDATE or DELETE is refused by the database itself,
-- whoever tries it and however they connect.
CREATE FUNCTION forbid_audit_log_changes() RETURNS trigger AS $$
BEGIN
    RAISE EXCEPTION 'audit_log is append-only';
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER audit_log_append_only
    BEFORE UPDATE OR DELETE ON audit_log
    FOR EACH ROW EXECUTE FUNCTION forbid_audit_log_changes();