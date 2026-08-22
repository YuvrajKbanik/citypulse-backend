-- V2: Create all core tables

-- Users
CREATE TABLE users (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name            VARCHAR(255) NOT NULL,
    email           VARCHAR(255) UNIQUE NOT NULL,
    phone           VARCHAR(20),
    password_hash   VARCHAR(255) NOT NULL,
    role            VARCHAR(20) NOT NULL CHECK (role IN ('CITIZEN','OPERATOR','FIELD_OFFICER','ADMIN')),
    active          BOOLEAN DEFAULT true,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Departments
CREATE TABLE departments (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name            VARCHAR(255) UNIQUE NOT NULL,
    description     TEXT,
    active          BOOLEAN DEFAULT true,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Divisions
CREATE TABLE divisions (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    department_id   UUID NOT NULL REFERENCES departments(id),
    name            VARCHAR(255) NOT NULL,
    zone            VARCHAR(100),
    active          BOOLEAN DEFAULT true,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE(department_id, name)
);

-- Teams
CREATE TABLE teams (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    division_id     UUID NOT NULL REFERENCES divisions(id),
    name            VARCHAR(255) NOT NULL,
    active          BOOLEAN DEFAULT true,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE(division_id, name)
);

-- Incidents
CREATE TABLE incidents (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    incident_number   VARCHAR(20) UNIQUE NOT NULL,
    citizen_id        UUID NOT NULL REFERENCES users(id),
    description       TEXT,
    category          VARCHAR(50),
    ai_category       VARCHAR(50),
    severity          NUMERIC(4,2),
    priority          VARCHAR(20) CHECK (priority IN ('CRITICAL','HIGH','MEDIUM','LOW')),
    status            VARCHAR(30) NOT NULL CHECK (status IN (
                          'SUBMITTED','AI_ANALYSIS','AWAITING_REVIEW',
                          'MANUAL_REVIEW','ASSIGNED','IN_PROGRESS',
                          'RESOLVED','CITIZEN_VERIFICATION','CLOSED','REOPENED'
                      )),
    location          GEOMETRY(Point, 4326) NOT NULL,
    location_accuracy NUMERIC(10,2),
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Incident Images
CREATE TABLE incident_images (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    incident_id       UUID NOT NULL REFERENCES incidents(id),
    storage_key       VARCHAR(500) NOT NULL,
    original_filename VARCHAR(255),
    mime_type         VARCHAR(50) NOT NULL,
    file_size_bytes   BIGINT NOT NULL,
    image_type        VARCHAR(20) NOT NULL CHECK (image_type IN ('PRIMARY','ADDITIONAL','RESOLUTION')),
    uploaded_by       UUID NOT NULL REFERENCES users(id),
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- AI Analyses
CREATE TABLE ai_analyses (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    incident_id         UUID NOT NULL REFERENCES incidents(id),
    model_version       VARCHAR(100),
    predicted_category  VARCHAR(50),
    confidence          NUMERIC(5,4),
    severity            NUMERIC(4,2),
    severity_label      VARCHAR(20),
    detected_features   JSONB,
    debug_data          JSONB,
    analysis_status     VARCHAR(20) NOT NULL CHECK (analysis_status IN ('SUCCESS','FAILED','TIMEOUT')),
    error_message       TEXT,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE(incident_id)
);

-- Assignments
CREATE TABLE assignments (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    incident_id     UUID NOT NULL REFERENCES incidents(id),
    department_id   UUID NOT NULL REFERENCES departments(id),
    division_id     UUID NOT NULL REFERENCES divisions(id),
    team_id         UUID NOT NULL REFERENCES teams(id),
    assigned_by     UUID NOT NULL REFERENCES users(id),
    assigned_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    notes           TEXT,
    active          BOOLEAN DEFAULT true
);

-- Incident Status History
CREATE TABLE incident_status_history (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    incident_id     UUID NOT NULL REFERENCES incidents(id),
    old_status      VARCHAR(30),
    new_status      VARCHAR(30) NOT NULL,
    changed_by      UUID REFERENCES users(id),
    remarks         TEXT,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Resolution Evidence
CREATE TABLE resolution_evidence (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    incident_id         UUID NOT NULL REFERENCES incidents(id),
    officer_id          UUID NOT NULL REFERENCES users(id),
    image_storage_key   VARCHAR(500),
    description         TEXT,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Notifications
CREATE TABLE notifications (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    recipient_id     UUID NOT NULL REFERENCES users(id),
    incident_id      UUID REFERENCES incidents(id),
    type             VARCHAR(50) NOT NULL,
    title            VARCHAR(255) NOT NULL,
    message          TEXT NOT NULL,
    read             BOOLEAN DEFAULT false,
    delivered        BOOLEAN DEFAULT false,
    delivery_channel VARCHAR(20) DEFAULT 'IN_APP',
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    read_at          TIMESTAMPTZ
);

-- Audit Events
CREATE TABLE audit_events (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    actor_id        UUID REFERENCES users(id),
    action          VARCHAR(100) NOT NULL,
    resource_type   VARCHAR(50) NOT NULL,
    resource_id     UUID NOT NULL,
    old_value       JSONB,
    new_value       JSONB,
    ip_address      VARCHAR(45),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Indexes
CREATE INDEX idx_incidents_location ON incidents USING GIST (location);
CREATE INDEX idx_incidents_status ON incidents (status);
CREATE INDEX idx_incidents_category ON incidents (category);
CREATE INDEX idx_incidents_priority ON incidents (priority);
CREATE INDEX idx_incidents_created_at ON incidents (created_at);
CREATE INDEX idx_incidents_citizen_id ON incidents (citizen_id);
CREATE INDEX idx_incident_images_incident_id ON incident_images (incident_id);
CREATE INDEX idx_assignments_incident_id ON assignments (incident_id);
CREATE INDEX idx_status_history_incident_id ON incident_status_history (incident_id);
CREATE INDEX idx_notifications_recipient ON notifications (recipient_id, read);
CREATE INDEX idx_audit_events_resource ON audit_events (resource_type, resource_id);

-- Incident number sequence
CREATE SEQUENCE incident_number_seq START WITH 1 INCREMENT BY 1;
