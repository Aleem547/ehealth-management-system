-- Lets one constraint combine "same doctor" (=) with "overlapping time" (&&).
-- It ships with PostgreSQL, we just switch it on.
CREATE EXTENSION IF NOT EXISTS btree_gist;

CREATE TABLE doctors (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    first_name      VARCHAR(100) NOT NULL,
    last_name       VARCHAR(100) NOT NULL,
    specialization  VARCHAR(100) NOT NULL,
    email           VARCHAR(255) NOT NULL UNIQUE,
    phone           VARCHAR(20),
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE patients (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    first_name     VARCHAR(100) NOT NULL,
    last_name      VARCHAR(100) NOT NULL,
    date_of_birth  DATE         NOT NULL,
    gender         VARCHAR(10)  NOT NULL,
    blood_group    VARCHAR(3),
    -- Many patients have a phone but no email, so email is optional.
    -- UNIQUE still applies to the ones that are filled in.
    email          VARCHAR(255) UNIQUE,
    phone          VARCHAR(20)  NOT NULL,
    address_line   VARCHAR(255),
    city           VARCHAR(100),
    state          VARCHAR(100),
    postal_code    VARCHAR(10),
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT chk_patients_gender
        CHECK (gender IN ('MALE', 'FEMALE', 'OTHER')),
    CONSTRAINT chk_patients_blood_group
        CHECK (blood_group IN ('A+', 'A-', 'B+', 'B-', 'AB+', 'AB-', 'O+', 'O-'))
);

CREATE TABLE appointments (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    patient_id  BIGINT       NOT NULL REFERENCES patients (id),
    doctor_id   BIGINT       NOT NULL REFERENCES doctors (id),
    starts_at   TIMESTAMPTZ  NOT NULL,
    ends_at     TIMESTAMPTZ  NOT NULL,
    status      VARCHAR(20)  NOT NULL DEFAULT 'SCHEDULED',
    reason      VARCHAR(500),
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT chk_appointments_time_order
        CHECK (ends_at > starts_at),
    CONSTRAINT chk_appointments_status
        CHECK (status IN ('SCHEDULED', 'COMPLETED', 'CANCELLED')),

    -- A doctor can't be in two scheduled appointments at once.
    -- Enforced here, so even two bookings at the same instant can't both win.
    CONSTRAINT no_overlapping_doctor_appointments
        EXCLUDE USING gist (
            doctor_id WITH =,
            tstzrange(starts_at, ends_at) WITH &&
        ) WHERE (status = 'SCHEDULED')
);

-- Our two most common lookups: a doctor's schedule and a patient's history.
CREATE INDEX idx_appointments_doctor_starts  ON appointments (doctor_id, starts_at);
CREATE INDEX idx_appointments_patient_starts ON appointments (patient_id, starts_at);