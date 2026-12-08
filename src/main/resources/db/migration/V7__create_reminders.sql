-- Messages to a patient about an upcoming visit, shown under the bell in the app.
-- AUTO: created by the scheduled check the day before. MANUAL: sent by the doctor or an admin.
CREATE TABLE reminders (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    appointment_id  BIGINT       NOT NULL REFERENCES appointments (id),
    patient_id      BIGINT       NOT NULL REFERENCES patients (id),
    kind            VARCHAR(10)  NOT NULL,
    message         VARCHAR(300) NOT NULL,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    read_at         TIMESTAMPTZ,

    CONSTRAINT chk_reminders_kind CHECK (kind IN ('AUTO', 'MANUAL'))
);

-- At most one automatic reminder per visit, even if two checks ran at the same moment
CREATE UNIQUE INDEX uq_reminders_auto_per_visit ON reminders (appointment_id) WHERE kind = 'AUTO';

-- The bell asks "what are this patient's reminders?" every minute
CREATE INDEX idx_reminders_patient ON reminders (patient_id, created_at);
