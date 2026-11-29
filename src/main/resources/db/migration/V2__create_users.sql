-- Login accounts live apart from medical records.
-- Patient and doctor code never needs to touch password hashes.
CREATE TABLE users (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email          VARCHAR(255) NOT NULL UNIQUE,
    password_hash  VARCHAR(255) NOT NULL,
    role           VARCHAR(20)  NOT NULL,
    -- UNIQUE: one login per doctor and one per patient, never two
    doctor_id      BIGINT UNIQUE REFERENCES doctors (id),
    patient_id     BIGINT UNIQUE REFERENCES patients (id),
    enabled        BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT chk_users_role
        CHECK (role IN ('ADMIN', 'DOCTOR', 'PATIENT')),

    -- Each role links to exactly the profile it needs, and nothing else
    CONSTRAINT chk_users_profile_matches_role CHECK (
        (role = 'ADMIN'   AND doctor_id IS NULL     AND patient_id IS NULL) OR
        (role = 'DOCTOR'  AND doctor_id IS NOT NULL AND patient_id IS NULL) OR
        (role = 'PATIENT' AND patient_id IS NOT NULL AND doctor_id IS NULL)
    )
);