-- What happened at a visit, written by the visit's doctor when they complete it.
-- One record per appointment, and write-once: the app never updates or deletes it.
CREATE TABLE visit_records (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    appointment_id  BIGINT        NOT NULL UNIQUE REFERENCES appointments (id),
    diagnosis       VARCHAR(500),
    notes           VARCHAR(4000) NOT NULL,
    follow_up       VARCHAR(500),
    created_at      TIMESTAMPTZ   NOT NULL DEFAULT now()
);

-- One line of a prescription: "Paracetamol, 500 mg, twice a day, 5 days"
CREATE TABLE prescription_items (
    id               BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    visit_record_id  BIGINT       NOT NULL REFERENCES visit_records (id),
    position         INT          NOT NULL,
    medicine         VARCHAR(200) NOT NULL,
    dose             VARCHAR(100) NOT NULL,
    frequency        VARCHAR(100) NOT NULL,
    duration         VARCHAR(100) NOT NULL,
    instructions     VARCHAR(500)
);

-- A lab result the doctor types in: "Haemoglobin, 13.2 g/dL, normal 12-15.5"
CREATE TABLE lab_results (
    id               BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    visit_record_id  BIGINT       NOT NULL REFERENCES visit_records (id),
    position         INT          NOT NULL,
    test_name        VARCHAR(200) NOT NULL,
    result           VARCHAR(200) NOT NULL,
    unit             VARCHAR(50),
    reference_range  VARCHAR(100),
    taken_on         DATE         NOT NULL
);

CREATE INDEX idx_prescription_items_record ON prescription_items (visit_record_id);
CREATE INDEX idx_lab_results_record ON lab_results (visit_record_id);
