CREATE TABLE employee (
    id                 BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    external_id        VARCHAR(64)  NOT NULL,
    first_name         VARCHAR(100) NOT NULL,
    last_name          VARCHAR(100) NOT NULL,
    email              VARCHAR(254) NOT NULL,
    department         VARCHAR(100),
    job_title          VARCHAR(150),
    status             VARCHAR(20)  NOT NULL,
    hire_date          DATE         NOT NULL,
    termination_date   DATE,
    source_updated_at  TIMESTAMPTZ  NOT NULL,
    created_at         TIMESTAMPTZ  NOT NULL,
    updated_at         TIMESTAMPTZ  NOT NULL,
    version            BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uk_employee_external_id UNIQUE (external_id),
    CONSTRAINT ck_employee_status CHECK (status IN ('ACTIVE', 'ON_LEAVE', 'TERMINATED')),
    CONSTRAINT ck_employee_termination CHECK (termination_date IS NULL OR termination_date >= hire_date)
);

CREATE INDEX ix_employee_department ON employee (department);
CREATE INDEX ix_employee_status ON employee (status);

CREATE TABLE sync_run (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    bucket          VARCHAR(63)   NOT NULL,
    object_key      VARCHAR(1024) NOT NULL,
    object_etag     VARCHAR(128)  NOT NULL,
    status          VARCHAR(20)   NOT NULL,
    total_rows      INTEGER       NOT NULL DEFAULT 0,
    inserted_rows   INTEGER       NOT NULL DEFAULT 0,
    updated_rows    INTEGER       NOT NULL DEFAULT 0,
    skipped_rows    INTEGER       NOT NULL DEFAULT 0,
    rejected_rows   INTEGER       NOT NULL DEFAULT 0,
    error_message   VARCHAR(2000),
    started_at      TIMESTAMPTZ   NOT NULL,
    finished_at     TIMESTAMPTZ,
    CONSTRAINT uk_sync_run_object UNIQUE (bucket, object_key, object_etag),
    CONSTRAINT ck_sync_run_status CHECK (status IN ('RUNNING', 'COMPLETED', 'FAILED'))
);

CREATE INDEX ix_sync_run_started_at ON sync_run (started_at DESC);

CREATE TABLE sync_rejection (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    sync_run_id  BIGINT        NOT NULL REFERENCES sync_run (id) ON DELETE CASCADE,
    line_number  INTEGER       NOT NULL,
    reason       VARCHAR(1000) NOT NULL
);

CREATE INDEX ix_sync_rejection_run ON sync_rejection (sync_run_id);
