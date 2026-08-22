# CityPulse — Backend Architecture Design

**Source of Truth:** `CityPulse_PRD.md`, `frontend-api-contract.md`, `ai-contract.md`
**Date:** 2026-08-21
**Status:** Architecture Analysis — No Implementation

---

## 1. System Architecture Overview

```
┌──────────────┐     ┌──────────────────────┐     ┌────────────────────┐
│              │     │                      │     │                    │
│  React SPA   │────▶│  Spring Boot Backend │────▶│  FastAPI AI Service│
│  (Frontend)  │◀────│  (citypulse-backend) │◀────│  (citypulse-ml)    │
│              │     │                      │     │                    │
└──────────────┘     └──────────┬───────────┘     └────────────────────┘
                               │
                    ┌──────────┼───────────┐
                    │          │           │
              ┌─────▼──┐ ┌────▼────┐ ┌────▼─────┐
              │PostgreSQL│ │ PostGIS │ │  Object  │
              │  + pgSQL │ │Extension│ │  Storage │
              └──────────┘ └─────────┘ └──────────┘
```

### Component Responsibilities

| Component | Technology | Responsibility |
|---|---|---|
| Frontend | React | User experience, interaction, map visualization |
| Backend | Spring Boot (Java 17+) | Business logic, workflow orchestration, security, REST API |
| AI Service | FastAPI (Python) | Image classification, severity estimation, computer vision |
| Database | PostgreSQL 15+ | Relational data, audit trail, notifications |
| GIS Extension | PostGIS 3.x | Geographic point storage, spatial queries, radius search |
| Object Storage | Local filesystem (MVP) / S3-compatible (production) | Image binary storage |

---

## 2. Backend Module Boundaries

The Spring Boot backend follows a layered architecture with vertical feature slices.

### 2.1 Package Structure

```
com.citypulse.backend
├── auth/                    # Authentication & authorization
│   ├── controller/
│   ├── service/
│   ├── dto/
│   ├── entity/              # User entity
│   └── repository/
├── incident/                # Core incident lifecycle
│   ├── controller/
│   ├── service/
│   ├── dto/
│   ├── entity/              # Incident, IncidentImage entities
│   ├── repository/
│   ├── mapper/
│   └── statemachine/        # Status transition validation
├── ai/                      # AI service integration
│   ├── client/              # HTTP client to FastAPI
│   ├── dto/                 # AI request/response DTOs
│   ├── service/             # AI orchestration, mapping, fallback
│   ├── entity/              # AiAnalysis entity
│   └── repository/
├── assignment/              # Department routing & assignment
│   ├── controller/
│   ├── service/
│   ├── dto/
│   ├── entity/              # Assignment, Department, Division, Team
│   ├── repository/
│   └── mapper/
├── resolution/              # Field officer resolution workflow
│   ├── controller/
│   ├── service/
│   ├── dto/
│   ├── entity/              # ResolutionEvidence
│   └── repository/
├── notification/            # Notification generation & delivery
│   ├── service/
│   ├── entity/              # Notification
│   └── repository/
├── analytics/               # Dashboard analytics & reporting
│   ├── controller/
│   ├── service/
│   └── dto/
├── audit/                   # Audit logging
│   ├── service/
│   ├── entity/              # AuditEvent
│   └── repository/
├── storage/                 # Image/file storage abstraction
│   ├── service/             # StorageService interface
│   └── impl/               # LocalStorage, S3Storage
├── common/                  # Shared infrastructure
│   ├── config/              # Security config, CORS, WebClient
│   ├── exception/           # Global exception handler
│   ├── dto/                 # ErrorResponse, PageResponse
│   ├── security/            # JWT filter, UserDetails
│   └── validation/          # Custom validators
└── CityPulseApplication.java
```

### 2.2 Module Dependency Rules

```
controller → service → repository
              ↓
           mapper (DTO ↔ Entity)
              ↓
           entity

Cross-module calls:
  incident.service → ai.service (trigger analysis)
  incident.service → notification.service (send updates)
  incident.service → audit.service (log changes)
  assignment.service → incident.service (update incident status)
  resolution.service → incident.service (update incident status)
  resolution.service → notification.service (notify citizen)
```

### 2.3 Module Boundary Constraints

| Module | Depends On | Never Depends On |
|---|---|---|
| `auth` | `common` | `incident`, `assignment`, `ai` |
| `incident` | `auth`, `ai`, `notification`, `audit`, `storage`, `common` | `assignment`, `resolution` |
| `ai` | `storage`, `common` | `incident` (uses events/interfaces) |
| `assignment` | `incident`, `auth`, `audit`, `notification`, `common` | `ai`, `resolution` |
| `resolution` | `incident`, `auth`, `audit`, `notification`, `storage`, `common` | `ai`, `assignment` |
| `analytics` | `incident`, `assignment`, `common` | `ai`, `auth` |
| `audit` | `common` | Everything else |
| `notification` | `common` | Everything else |
| `storage` | `common` | Everything else |

---

## 3. Database Entities

### 3.1 Entity-Relationship Diagram

```
┌──────────┐      ┌──────────────┐      ┌────────────┐
│   User   │──1:N─│   Incident   │──1:1─│ AiAnalysis │
└──────────┘      └──────┬───────┘      └────────────┘
                         │
              ┌──────────┼──────────┬──────────────┐
              │          │          │              │
         ┌────▼────┐ ┌───▼───┐ ┌───▼────┐  ┌──────▼──────────┐
         │IncImage │ │Assign │ │StatusHx│  │ResolutionEvidence│
         └─────────┘ └───┬───┘ └────────┘  └─────────────────┘
                         │
              ┌──────────┼──────────┐
              │          │          │
         ┌────▼─────┐ ┌─▼──────┐ ┌─▼───┐
         │Department│ │Division│ │Team │
         └──────────┘ └────────┘ └─────┘
```

### 3.2 Entity Definitions

#### `users`
```sql
id              UUID PRIMARY KEY DEFAULT gen_random_uuid()
name            VARCHAR(255) NOT NULL
email           VARCHAR(255) UNIQUE NOT NULL
phone           VARCHAR(20)
password_hash   VARCHAR(255) NOT NULL
role            VARCHAR(20) NOT NULL CHECK (role IN ('CITIZEN','OPERATOR','FIELD_OFFICER','ADMIN'))
active          BOOLEAN DEFAULT true
created_at      TIMESTAMPTZ NOT NULL DEFAULT now()
updated_at      TIMESTAMPTZ NOT NULL DEFAULT now()
```

#### `departments`
```sql
id              UUID PRIMARY KEY DEFAULT gen_random_uuid()
name            VARCHAR(255) UNIQUE NOT NULL
description     TEXT
active          BOOLEAN DEFAULT true
created_at      TIMESTAMPTZ NOT NULL DEFAULT now()
```

#### `divisions`
```sql
id              UUID PRIMARY KEY DEFAULT gen_random_uuid()
department_id   UUID NOT NULL REFERENCES departments(id)
name            VARCHAR(255) NOT NULL
zone            VARCHAR(100)
active          BOOLEAN DEFAULT true
created_at      TIMESTAMPTZ NOT NULL DEFAULT now()

UNIQUE(department_id, name)
```

#### `teams`
```sql
id              UUID PRIMARY KEY DEFAULT gen_random_uuid()
division_id     UUID NOT NULL REFERENCES divisions(id)
name            VARCHAR(255) NOT NULL
active          BOOLEAN DEFAULT true
created_at      TIMESTAMPTZ NOT NULL DEFAULT now()

UNIQUE(division_id, name)
```

#### `incidents`
```sql
id              UUID PRIMARY KEY DEFAULT gen_random_uuid()
incident_number VARCHAR(20) UNIQUE NOT NULL       -- e.g., "CP-2026-001042"
citizen_id      UUID NOT NULL REFERENCES users(id)
description     TEXT
category        VARCHAR(50)                        -- effective/final category (initially from AI, overridable by operator)
ai_category     VARCHAR(50)                        -- original AI-predicted category (denormalized, immutable)
severity        NUMERIC(4,2)                       -- AI severity score 0.00-10.00
priority        VARCHAR(20) CHECK (priority IN ('CRITICAL','HIGH','MEDIUM','LOW'))
status          VARCHAR(30) NOT NULL CHECK (status IN (
                    'SUBMITTED','AI_ANALYSIS','AWAITING_REVIEW',
                    'MANUAL_REVIEW','ASSIGNED','IN_PROGRESS',
                    'RESOLVED','CITIZEN_VERIFICATION','CLOSED','REOPENED'
                ))
location        GEOMETRY(Point, 4326) NOT NULL     -- PostGIS point, WGS84
location_accuracy NUMERIC(10,2)                    -- GPS accuracy in meters
created_at      TIMESTAMPTZ NOT NULL DEFAULT now()
updated_at      TIMESTAMPTZ NOT NULL DEFAULT now()
```

#### `incident_images`
```sql
id              UUID PRIMARY KEY DEFAULT gen_random_uuid()
incident_id     UUID NOT NULL REFERENCES incidents(id)
storage_key     VARCHAR(500) NOT NULL              -- object storage path/key
original_filename VARCHAR(255)
mime_type       VARCHAR(50) NOT NULL
file_size_bytes BIGINT NOT NULL
image_type      VARCHAR(20) NOT NULL CHECK (image_type IN ('PRIMARY','ADDITIONAL','RESOLUTION'))
uploaded_by     UUID NOT NULL REFERENCES users(id)
created_at      TIMESTAMPTZ NOT NULL DEFAULT now()
```

#### `ai_analyses`
```sql
id              UUID PRIMARY KEY DEFAULT gen_random_uuid()
incident_id     UUID NOT NULL REFERENCES incidents(id)
model_version   VARCHAR(100) NOT NULL
predicted_category VARCHAR(50) NOT NULL
confidence      NUMERIC(5,4) NOT NULL              -- 0.0000 to 1.0000
severity        NUMERIC(4,2) NOT NULL              -- 0.00 to 10.00
severity_label  VARCHAR(20) NOT NULL
detected_features JSONB                            -- array of strings
debug_data      JSONB                              -- debug_all from AI (nullable, non-critical)
analysis_status VARCHAR(20) NOT NULL CHECK (analysis_status IN ('SUCCESS','FAILED','TIMEOUT'))
error_message   TEXT                               -- populated on failure
created_at      TIMESTAMPTZ NOT NULL DEFAULT now()

UNIQUE(incident_id)                                -- one analysis per incident (for MVP)
```

#### `assignments`
```sql
id              UUID PRIMARY KEY DEFAULT gen_random_uuid()
incident_id     UUID NOT NULL REFERENCES incidents(id)
department_id   UUID NOT NULL REFERENCES departments(id)
division_id     UUID NOT NULL REFERENCES divisions(id)
team_id         UUID NOT NULL REFERENCES teams(id)
assigned_by     UUID NOT NULL REFERENCES users(id)
assigned_at     TIMESTAMPTZ NOT NULL DEFAULT now()
notes           TEXT
active          BOOLEAN DEFAULT true               -- false when reassigned
```

#### `incident_status_history`
```sql
id              UUID PRIMARY KEY DEFAULT gen_random_uuid()
incident_id     UUID NOT NULL REFERENCES incidents(id)
old_status      VARCHAR(30)
new_status      VARCHAR(30) NOT NULL
changed_by      UUID REFERENCES users(id)          -- null for system transitions
remarks         TEXT
created_at      TIMESTAMPTZ NOT NULL DEFAULT now()
```

#### `resolution_evidence`
```sql
id              UUID PRIMARY KEY DEFAULT gen_random_uuid()
incident_id     UUID NOT NULL REFERENCES incidents(id)
officer_id      UUID NOT NULL REFERENCES users(id)
image_storage_key VARCHAR(500)                     -- reference to object storage
description     TEXT
created_at      TIMESTAMPTZ NOT NULL DEFAULT now()
```

#### `notifications`
```sql
id              UUID PRIMARY KEY DEFAULT gen_random_uuid()
recipient_id    UUID NOT NULL REFERENCES users(id)
incident_id     UUID REFERENCES incidents(id)
type            VARCHAR(50) NOT NULL               -- e.g., 'INCIDENT_ASSIGNED','INCIDENT_RESOLVED'
title           VARCHAR(255) NOT NULL
message         TEXT NOT NULL
read            BOOLEAN DEFAULT false
delivered       BOOLEAN DEFAULT false
delivery_channel VARCHAR(20) DEFAULT 'IN_APP'      -- IN_APP, EMAIL
created_at      TIMESTAMPTZ NOT NULL DEFAULT now()
read_at         TIMESTAMPTZ
```

#### `audit_events`
```sql
id              UUID PRIMARY KEY DEFAULT gen_random_uuid()
actor_id        UUID REFERENCES users(id)
action          VARCHAR(100) NOT NULL              -- e.g., 'CATEGORY_OVERRIDE','PRIORITY_CHANGE'
resource_type   VARCHAR(50) NOT NULL               -- e.g., 'INCIDENT','USER','DEPARTMENT'
resource_id     UUID NOT NULL
old_value       JSONB
new_value       JSONB
ip_address      VARCHAR(45)
created_at      TIMESTAMPTZ NOT NULL DEFAULT now()
```

---

## 4. Entity Relationships

| Relationship | Cardinality | Foreign Key |
|---|---|---|
| User → Incident | 1:N | `incidents.citizen_id` → `users.id` |
| Incident → IncidentImage | 1:N | `incident_images.incident_id` → `incidents.id` |
| Incident → AiAnalysis | 1:1 | `ai_analyses.incident_id` → `incidents.id` (UNIQUE) |
| Incident → Assignment | 1:N | `assignments.incident_id` → `incidents.id` |
| Incident → StatusHistory | 1:N | `incident_status_history.incident_id` → `incidents.id` |
| Incident → ResolutionEvidence | 1:N | `resolution_evidence.incident_id` → `incidents.id` |
| Incident → Notification | 1:N | `notifications.incident_id` → `incidents.id` |
| Department → Division | 1:N | `divisions.department_id` → `departments.id` |
| Division → Team | 1:N | `teams.division_id` → `divisions.id` |
| Assignment → Department | N:1 | `assignments.department_id` → `departments.id` |
| Assignment → Division | N:1 | `assignments.division_id` → `divisions.id` |
| Assignment → Team | N:1 | `assignments.team_id` → `teams.id` |
| Assignment → User (operator) | N:1 | `assignments.assigned_by` → `users.id` |
| User → Notification | 1:N | `notifications.recipient_id` → `users.id` |
| User → AuditEvent | 1:N | `audit_events.actor_id` → `users.id` |

---

## 5. PostgreSQL + PostGIS Design

### 5.1 Extension Setup

```sql
CREATE EXTENSION IF NOT EXISTS postgis;
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";
CREATE EXTENSION IF NOT EXISTS pgcrypto;
```

### 5.2 Spatial Column Design

The `incidents` table stores location as a PostGIS `GEOMETRY(Point, 4326)` column using the WGS84 coordinate reference system (SRID 4326), which matches GPS coordinates (latitude/longitude).

### 5.3 Spatial Index

```sql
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
```

### 5.4 Example Spatial Queries

```sql
-- Incidents within 500m of a point
SELECT * FROM incidents
WHERE ST_DWithin(
    location::geography,
    ST_SetSRID(ST_MakePoint(:longitude, :latitude), 4326)::geography,
    500  -- meters
);

-- Incidents within a bounding box (map viewport)
SELECT * FROM incidents
WHERE location && ST_MakeEnvelope(:minLon, :minLat, :maxLon, :maxLat, 4326);

-- Incident density by grid cell (heatmap)
SELECT
    ST_SnapToGrid(location, 0.01) as grid_point,
    COUNT(*) as incident_count
FROM incidents
GROUP BY grid_point;
```

### 5.5 JPA/Hibernate Integration

Use Hibernate Spatial with `org.locationtech.jts.geom.Point` for the Java entity:

```java
@Column(columnDefinition = "geometry(Point, 4326)", nullable = false)
private Point location;
```

Dependencies: `hibernate-spatial`, `jts-core`.

---

## 6. Incident State Machine

### 6.1 States

| State | Description | Entry Condition |
|---|---|---|
| `SUBMITTED` | Citizen has submitted; awaiting AI processing | Incident creation |
| `AI_ANALYSIS` | AI service is processing the image | Backend triggers AI call |
| `AWAITING_REVIEW` | AI completed successfully (confidence ≥ 0.55); awaiting operator | AI returns valid result with sufficient confidence |
| `MANUAL_REVIEW` | AI failed/uncertain/low confidence; requires manual classification | AI failure, timeout, or confidence < 0.55 |
| `ASSIGNED` | Operator has routed to department/team | Operator assigns |
| `IN_PROGRESS` | Field officer has started work | Officer starts work |
| `RESOLVED` | Officer has marked as resolved | Officer resolves with evidence |
| `CITIZEN_VERIFICATION` | Awaiting citizen confirmation | System transition after resolve |
| `CLOSED` | Citizen confirmed resolution | Citizen verifies CONFIRMED |
| `REOPENED` | Citizen rejected resolution | Citizen verifies REJECTED |

### 6.2 Transition Diagram

```
                              ┌─────────────────────────────────┐
                              │                                 │
SUBMITTED ──▶ AI_ANALYSIS ──┬─▶ AWAITING_REVIEW ──▶ ASSIGNED ──▶ IN_PROGRESS
                            │                                      │
                            └─▶ MANUAL_REVIEW ─────┘              │
                                                                    ▼
                                                                RESOLVED
                                                                    │
                                                                    ▼
                                                         CITIZEN_VERIFICATION
                                                           │              │
                                                           ▼              ▼
                                                        CLOSED        REOPENED
                                                                        │
                                                                        ▼
                                                                   ASSIGNED
                                                                   (re-enters
                                                                    workflow)
```

### 6.3 Valid Transitions Matrix

| From \ To | SUBMITTED | AI_ANALYSIS | AWAITING_REVIEW | MANUAL_REVIEW | ASSIGNED | IN_PROGRESS | RESOLVED | CITIZEN_VERIFICATION | CLOSED | REOPENED |
|---|---|---|---|---|---|---|---|---|---|---|
| SUBMITTED | — | ✅ | — | — | — | — | — | — | — | — |
| AI_ANALYSIS | — | — | ✅ | ✅ | — | — | — | — | — | — |
| AWAITING_REVIEW | — | — | — | — | ✅ | — | — | — | — | — |
| MANUAL_REVIEW | — | — | ✅ | — | ✅ | — | — | — | — | — |
| ASSIGNED | — | — | — | — | — | ✅ | — | — | — | — |
| IN_PROGRESS | — | — | — | — | — | — | ✅ | — | — | — |
| RESOLVED | — | — | — | — | — | — | — | ✅ | — | — |
| CITIZEN_VERIFICATION | — | — | — | — | — | — | — | — | ✅ | ✅ |
| CLOSED | — | — | — | — | — | — | — | — | — | — |
| REOPENED | — | — | — | — | ✅ | — | — | — | — | — |

### 6.4 Transition Actors

| Transition | Actor | Trigger |
|---|---|---|
| SUBMITTED → AI_ANALYSIS | System | Automatic after incident creation |
| AI_ANALYSIS → AWAITING_REVIEW | System | AI returns successful result |
| AI_ANALYSIS → MANUAL_REVIEW | System | AI fails, times out, or confidence < 0.55 |
| MANUAL_REVIEW → AWAITING_REVIEW | Operator | Operator manually classifies |
| MANUAL_REVIEW → ASSIGNED | Operator | Operator classifies and assigns in one step |
| AWAITING_REVIEW → ASSIGNED | Operator | Operator assigns incident |
| ASSIGNED → IN_PROGRESS | Field Officer | Officer starts work |
| IN_PROGRESS → RESOLVED | Field Officer | Officer submits resolution evidence |
| RESOLVED → CITIZEN_VERIFICATION | System | Automatic after resolution |
| CITIZEN_VERIFICATION → CLOSED | Citizen | Citizen confirms resolution |
| CITIZEN_VERIFICATION → REOPENED | Citizen | Citizen rejects resolution |
| REOPENED → ASSIGNED | Operator | Operator re-assigns |

### 6.5 Implementation Strategy

Use a state machine validation service:

```java
public class IncidentStateMachine {
    private static final Map<IncidentStatus, Set<IncidentStatus>> VALID_TRANSITIONS;

    public boolean canTransition(IncidentStatus from, IncidentStatus to) {
        return VALID_TRANSITIONS.getOrDefault(from, Set.of()).contains(to);
    }

    public void validateTransition(IncidentStatus from, IncidentStatus to) {
        if (!canTransition(from, to)) {
            throw new InvalidStateTransitionException(from, to);
        }
    }
}
```

Every status change must:
1. Validate the transition
2. Update `incidents.status` and `incidents.updated_at`
3. Insert a row into `incident_status_history`
4. Create an `audit_events` record
5. Trigger relevant notifications

---

## 7. Authentication and Authorization

### 7.1 Authentication Flow

```
Citizen/Operator/Officer
        │
   POST /auth/login
   { email, password }
        │
        ▼
   Spring Security
   validates credentials
        │
        ▼
   JWT Token Pair
   { accessToken (15m), refreshToken (7d) }
        │
        ▼
   Client stores tokens
        │
   Authorization: Bearer <accessToken>
        │
        ▼
   JwtAuthenticationFilter
   extracts + validates token
        │
        ▼
   SecurityContext populated
   with UserDetails + role
```

### 7.2 JWT Structure

```json
{
  "sub": "user-uuid",
  "role": "OPERATOR",
  "name": "Jane Operator",
  "iat": 1234567890,
  "exp": 1234568790
}
```

### 7.3 Role-Based Access Control (RBAC)

| Endpoint Pattern | CITIZEN | OPERATOR | FIELD_OFFICER | ADMIN |
|---|---|---|---|---|
| `POST /auth/register` | ✅ (public) | — | — | — |
| `POST /auth/login` | ✅ (public) | ✅ (public) | ✅ (public) | ✅ (public) |
| `POST /auth/refresh` | ✅ | ✅ | ✅ | ✅ |
| `POST /incidents` | ✅ | — | — | — |
| `GET /incidents` (own) | ✅ | — | — | — |
| `GET /incidents/{id}` | ✅ (own only) | ✅ | ✅ (assigned only) | ✅ |
| `POST /incidents/{id}/verify` | ✅ (own only) | — | — | — |
| `POST /incidents/{id}/reopen` | ✅ (own only) | — | — | — |
| `GET /admin/incidents` | — | ✅ | — | ✅ |
| `GET /admin/incidents/{id}` | — | ✅ | — | ✅ |
| `PATCH /admin/incidents/{id}/category` | — | ✅ | — | ✅ |
| `PATCH /admin/incidents/{id}/priority` | — | ✅ | — | ✅ |
| `POST /admin/incidents/{id}/assign` | — | ✅ | — | ✅ |
| `GET /officer/incidents` | — | — | ✅ | ✅ |
| `POST /incidents/{id}/start` | — | — | ✅ | ✅ |
| `POST /incidents/{id}/resolve` | — | — | ✅ | ✅ |
| `GET /analytics/*` | — | ✅ | — | ✅ |
| Admin CRUD (users, depts, etc.) | — | — | — | ✅ |

### 7.4 Spring Security Configuration

```
- Public endpoints: /auth/register, /auth/login
- Authenticated endpoints: everything else
- Role checks: method-level @PreAuthorize or URL-pattern-level
- CORS: configured for frontend origin
- CSRF: disabled (stateless JWT)
- Session: STATELESS
```

### 7.5 Password Security

- Hashing: BCrypt with strength 12
- No plaintext storage
- No password recovery via API in MVP (manual admin reset)

---

## 8. REST API Contract

> **See `docs/api-contract.md` for the complete, canonical API contract.**

This section provides a summary. The API contract resolves conflicts identified in `docs/integration-issues.md`.

### API Prefix

The backend uses `/api/v1/` as the prefix. This was confirmed by the frontend team (CONFLICT-001 resolved). The frontend will send all requests to `/api/v1/...`.

---

## 9. Frontend-Backend Integration

### 9.1 Communication Pattern

| Aspect | Design |
|---|---|
| Protocol | HTTPS |
| Data Format | JSON (`application/json`) for most endpoints |
| File Upload | `multipart/form-data` for image uploads |
| Authentication | `Authorization: Bearer <jwt>` header |
| Pagination | Offset-based: `?page=0&size=20` |
| Sorting | `?sort=createdAt,desc` |
| Filtering | Query parameters: `?status=ASSIGNED&category=POTHOLE&priority=HIGH` |
| Error Format | Consistent error response DTO |
| CORS | Configured for frontend origin |

### 9.2 Image Serving

The backend serves images through a dedicated endpoint rather than direct object storage URLs:

```
GET /api/v1/images/{storageKey}
```

This allows:
- Access control (only authorized users see images)
- URL abstraction (storage backend can change)
- Cache headers

### 9.3 Real-Time Updates (MVP)

For the MVP, the frontend uses polling for status updates. WebSocket/SSE can be added in Phase 2.

### 9.4 Error Response Format

All errors follow a consistent structure:

```json
{
  "timestamp": "2026-08-21T12:00:00Z",
  "status": 400,
  "error": "Bad Request",
  "code": "INVALID_IMAGE_FORMAT",
  "message": "Only JPEG, PNG, and WebP images are accepted",
  "path": "/api/v1/incidents"
}
```

### 9.5 Pagination Response Format

```json
{
  "content": [...],
  "page": 0,
  "size": 20,
  "totalElements": 184,
  "totalPages": 10,
  "first": true,
  "last": false
}
```

---

## 10. FastAPI AI Integration

### 10.1 AI Service Details

| Aspect | Value |
|---|---|
| Base URL | `https://citypulse-ml.onrender.com` |
| Health Check | `GET /health` |
| Analysis Endpoint | `POST /analyze` |
| Content Type | `multipart/form-data` |
| Request Field | `file` = image binary |
| Expected Latency | 5–10 seconds |

### 10.2 AI Response Contract

```json
{
  "category": "DAMAGED_SIDEWALK",
  "confidence": 0.937,
  "severity": 4.8,
  "severity_label": "MEDIUM",
  "detected_features": ["pavement_cracking", "pedestrian_hazard"],
  "model_version": "citypulse-cls-v1",
  "debug_all": []
}
```

The AI model returns exactly these categories:

```
BROKEN_STREETLIGHT, DAMAGED_SIDEWALK, FALLEN_TREE,
GARBAGE, POTHOLE, WATERLOGGING
```

No category mapping is required. These values are used directly as the system category.

### 10.3 Backend AI Integration Flow

```
1. Incident created → status = SUBMITTED
2. Backend reads primary image from storage
3. Backend sends image to AI service (async)
4. Status updated to AI_ANALYSIS
5. AI response received:
   a. SUCCESS (confidence >= 0.55):
      - Store AiAnalysis record (analysis_status = SUCCESS)
      - Set incident.category = AI category (direct, no mapping)
      - Set incident.severity = AI severity
      - Status → AWAITING_REVIEW
   b. LOW CONFIDENCE (confidence < 0.55):
      - Store AiAnalysis record (analysis_status = SUCCESS)
      - Set incident.category = AI top prediction (tentative)
      - Set incident.severity = AI severity
      - Status → MANUAL_REVIEW
      - Operator sees top 2 predictions for decision support
   c. FAILURE/TIMEOUT:
      - Store AiAnalysis with status=FAILED/TIMEOUT
      - Status → MANUAL_REVIEW
```

### 10.4 AI Categories

The confirmed AI model output categories are exactly:

| AI Output | System Category | Notes |
|---|---|---|
| `BROKEN_STREETLIGHT` | `BROKEN_STREETLIGHT` | Direct use |
| `DAMAGED_SIDEWALK` | `DAMAGED_SIDEWALK` | Direct use |
| `FALLEN_TREE` | `FALLEN_TREE` | Direct use |
| `GARBAGE` | `GARBAGE` | Direct use |
| `POTHOLE` | `POTHOLE` | Direct use |
| `WATERLOGGING` | `WATERLOGGING` | Direct use |

No mapping is required. The AI model does NOT return `GARBAGE_DUMPING` — that was a stale reference from an earlier model version (CONFLICT-002 resolved).

The PRD lists additional categories (`ILLEGAL_DUMPING`, `SEWAGE_OVERFLOW`, `OTHER`, `UNKNOWN`) that the current AI model does not produce. These are available for operator manual category override only.

### 10.5 AI Client Configuration

```yaml
citypulse:
  ai:
    base-url: https://citypulse-ml.onrender.com
    connect-timeout: 5s
    read-timeout: 30s
    retry-max-attempts: 0       # fail fast for MVP
    confidence-threshold: 0.55  # below this → MANUAL_REVIEW
```

### 10.6 AI Failure Handling

| Failure Type | HTTP Status | Backend Action |
|---|---|---|
| Connection refused | N/A | Log error; status → MANUAL_REVIEW |
| Timeout (>30s) | N/A | Log error; status → MANUAL_REVIEW |
| 4xx error | 400-499 | Log error; status → MANUAL_REVIEW |
| 5xx error | 500-599 | Log error; status → MANUAL_REVIEW |
| Invalid JSON response | N/A | Log error; status → MANUAL_REVIEW |
| Low confidence (< 0.55) | 200 | Store result; status → MANUAL_REVIEW; expose top 2 predictions |
| Success | 200 | Store result; status → AWAITING_REVIEW |

The incident is **never lost**. AI failure is a degradation, not a rejection.

### 10.7 `debug_all` Handling

- Store in `ai_analyses.debug_data` as JSONB (nullable)
- Do not use for any business logic
- Do not expose through standard REST endpoints
- Available through admin diagnostic queries if needed

---

## 11. Image Storage Strategy

### 11.1 Architecture

```
Frontend ──multipart/form-data──▶ Backend ──▶ StorageService ──▶ Storage Layer
                                     │
                                     ├─ Validate (MIME, size, integrity)
                                     ├─ Generate storage key
                                     ├─ Store binary
                                     └─ Save metadata in incident_images table
```

### 11.2 Storage Abstraction

```java
public interface StorageService {
    String store(MultipartFile file, String prefix);
    Resource retrieve(String storageKey);
    void delete(String storageKey);
    boolean exists(String storageKey);
}
```

Two implementations:
- `LocalFileStorageService` — for MVP/development (stores in configurable directory)
- `S3StorageService` — for production (stores in S3-compatible bucket)

### 11.3 Storage Key Format

```
incidents/{incident-id}/primary/{uuid}.{ext}
incidents/{incident-id}/additional/{uuid}.{ext}
incidents/{incident-id}/resolution/{uuid}.{ext}
```

### 11.4 Validation Rules

| Check | Constraint |
|---|---|
| MIME type | `image/jpeg`, `image/png`, `image/webp` only |
| File extension | `.jpg`, `.jpeg`, `.png`, `.webp` only |
| File size | Max 10 MB per image |
| MIME vs extension | Must match |
| Magic bytes | Validate file header matches declared MIME type |

### 11.5 Image Flow for AI Analysis

1. Citizen uploads image as `multipart/form-data`
2. Backend validates and stores via `StorageService`
3. Metadata saved to `incident_images` table
4. When triggering AI analysis, backend reads the PRIMARY image from storage
5. Backend forwards the image binary to the AI service as `multipart/form-data` with field name `file`

---

## 12. Notification Architecture

### 12.1 Event-Driven Design

```
Status Change / Action
        │
        ▼
NotificationService.notify(event)
        │
        ├─ Determine recipients
        ├─ Build notification content
        ├─ Persist to notifications table
        └─ Deliver via channel (in-app for MVP)
```

### 12.2 Notification Events

| Event | Recipients | Trigger |
|---|---|---|
| `INCIDENT_SUBMITTED` | Citizen (confirmation) | Incident creation |
| `AI_ANALYSIS_COMPLETE` | Operator (optional) | AI returns result |
| `INCIDENT_ASSIGNED` | Citizen (optional), Field Officer | Operator assigns |
| `WORK_STARTED` | Citizen, Operator | Officer starts work |
| `INCIDENT_RESOLVED` | Citizen, Operator, Field Officer | Officer resolves |
| `INCIDENT_REOPENED` | Citizen, Operator, Field Officer | Citizen rejects |
| `INCIDENT_CLOSED` | Citizen, Operator | Citizen confirms |

### 12.3 MVP Delivery

For the MVP, notifications are:
- **In-app only**: Stored in the `notifications` table, queried by the frontend via polling
- **Email**: Optional, configurable, via Spring Mail (can be added without architectural changes)

### 12.4 Notification API

```
GET /api/v1/notifications          -- list for current user
GET /api/v1/notifications/unread   -- count of unread
PATCH /api/v1/notifications/{id}   -- mark as read
```

---

## 13. Audit Logging

### 13.1 Audit Events

| Action | Resource Type | old_value | new_value |
|---|---|---|---|
| `USER_LOGIN` | USER | — | `{ "ip": "..." }` |
| `INCIDENT_CREATED` | INCIDENT | — | `{ "incidentNumber": "..." }` |
| `CATEGORY_OVERRIDE` | INCIDENT | `{ "category": "POTHOLE" }` | `{ "category": "WATERLOGGING", "reason": "..." }` |
| `PRIORITY_CHANGE` | INCIDENT | `{ "priority": "MEDIUM" }` | `{ "priority": "CRITICAL", "reason": "..." }` |
| `STATUS_CHANGE` | INCIDENT | `{ "status": "ASSIGNED" }` | `{ "status": "IN_PROGRESS" }` |
| `INCIDENT_ASSIGNED` | INCIDENT | — | `{ "departmentId": "...", "teamId": "..." }` |
| `RESOLUTION_SUBMITTED` | INCIDENT | — | `{ "hasImage": true }` |
| `INCIDENT_REOPENED` | INCIDENT | `{ "status": "CITIZEN_VERIFICATION" }` | `{ "status": "REOPENED", "reason": "..." }` |
| `USER_CREATED` | USER | — | `{ "role": "CITIZEN" }` |
| `DEPARTMENT_MODIFIED` | DEPARTMENT | `{ "name": "old" }` | `{ "name": "new" }` |

### 13.2 Implementation

Use a cross-cutting `AuditService` injected into service classes:

```java
@Service
public class AuditService {
    public void log(UUID actorId, String action, String resourceType,
                    UUID resourceId, Object oldValue, Object newValue);
}
```

Audit logging should be **synchronous** within the transaction to ensure consistency. If performance becomes a concern, it can be moved to async in Phase 2.

---

## 14. Analytics

### 14.1 Analytics Endpoints

| Endpoint | Data |
|---|---|
| `GET /api/v1/analytics/overview` | Total, open, critical, overdue, avg resolution time |
| `GET /api/v1/analytics/categories` | Incident count per category |
| `GET /api/v1/analytics/severity` | Severity distribution |
| `GET /api/v1/analytics/locations` | Geographic incident distribution |
| `GET /api/v1/analytics/resolution-time` | Resolution time statistics |

### 14.2 Implementation Strategy

For the MVP, analytics are computed on-demand from the incident tables using aggregate queries. No pre-computed materialized views for MVP.

If performance becomes an issue:
1. Add materialized views with scheduled refresh
2. Add a dedicated analytics schema with denormalized tables
3. Consider a time-series database for temporal analytics

### 14.3 Example Overview Query

```sql
SELECT
    COUNT(*) as total_incidents,
    COUNT(*) FILTER (WHERE status NOT IN ('CLOSED','RESOLVED')) as open_incidents,
    COUNT(*) FILTER (WHERE priority = 'CRITICAL' AND status NOT IN ('CLOSED')) as critical_incidents,
    COUNT(*) FILTER (WHERE status = 'ASSIGNED'
        AND created_at < now() - interval '72 hours') as overdue_incidents,
    AVG(EXTRACT(EPOCH FROM (
        (SELECT MIN(created_at) FROM incident_status_history h
         WHERE h.incident_id = i.id AND h.new_status = 'RESOLVED')
        - i.created_at
    )) / 3600) as avg_resolution_hours
FROM incidents i;
```

---

## 15. Error Handling

### 15.1 Global Exception Handler

Use `@ControllerAdvice` with `@ExceptionHandler` for consistent error responses.

### 15.2 Error Categories

| HTTP Status | Code | When |
|---|---|---|
| 400 | `VALIDATION_ERROR` | Request body validation failure |
| 400 | `INVALID_IMAGE_FORMAT` | Unsupported MIME type or corrupted image |
| 400 | `IMAGE_TOO_LARGE` | File exceeds 10MB |
| 400 | `INVALID_COORDINATES` | Lat/lng out of range |
| 400 | `INVALID_STATE_TRANSITION` | Illegal status change attempted |
| 400 | `INVALID_ASSIGNMENT_HIERARCHY` | Division not in department, team not in division |
| 401 | `UNAUTHORIZED` | Missing or invalid JWT |
| 403 | `FORBIDDEN` | Valid JWT but insufficient role/permissions |
| 403 | `ACCESS_DENIED` | Citizen trying to access another citizen's incident |
| 404 | `RESOURCE_NOT_FOUND` | Incident, user, department etc. not found |
| 409 | `DUPLICATE_EMAIL` | Registration with existing email |
| 413 | `PAYLOAD_TOO_LARGE` | Overall request body too large |
| 422 | `AI_ANALYSIS_FAILED` | AI service error (informational, incident still persisted) |
| 500 | `INTERNAL_ERROR` | Unexpected server error |

### 15.3 Error Response DTO

```json
{
  "timestamp": "2026-08-21T12:00:00Z",
  "status": 400,
  "error": "Bad Request",
  "code": "INVALID_IMAGE_FORMAT",
  "message": "Only JPEG, PNG, and WebP images are accepted. Received: application/pdf",
  "path": "/api/v1/incidents",
  "details": {}
}
```

### 15.4 Validation Error Response

```json
{
  "timestamp": "2026-08-21T12:00:00Z",
  "status": 400,
  "error": "Bad Request",
  "code": "VALIDATION_ERROR",
  "message": "Request validation failed",
  "path": "/api/v1/incidents",
  "details": {
    "fieldErrors": [
      { "field": "latitude", "message": "must be between -90 and 90" },
      { "field": "image", "message": "must not be null" }
    ]
  }
}
```

---

## 16. Security

### 16.1 Transport Security

- All communication over HTTPS (TLS 1.2+)
- HTTP → HTTPS redirect
- HSTS headers

### 16.2 Authentication Security

- JWT with RS256 or HS256 signing
- Access token TTL: 15 minutes
- Refresh token TTL: 7 days
- Refresh tokens stored server-side (revocable)
- Token blacklist for logout

### 16.3 Input Validation

- Bean Validation (Jakarta `@Valid`) on all DTOs
- Custom validators for coordinates, file types
- SQL injection prevention via JPA parameterized queries
- XSS prevention via response sanitization
- File upload validation (magic bytes, not just extension)

### 16.4 Authorization

- Method-level `@PreAuthorize` annotations
- Resource-level ownership checks (citizens can only see own incidents)
- Field officer can only access assigned incidents
- Admin has full access

### 16.5 File Upload Security

- Validate MIME type against magic bytes (not just Content-Type header)
- Strip EXIF data from images (privacy: GPS, device info)
- Generate new filenames (prevent path traversal)
- Store outside web root
- Serve through controller with access checks

### 16.6 Rate Limiting

- Login endpoint: 5 attempts per 15 minutes per IP
- Incident creation: 10 per hour per user
- General API: 100 requests per minute per user

### 16.7 CORS Configuration

```java
@Bean
public CorsFilter corsFilter() {
    // Allow frontend origin only
    // Allow GET, POST, PATCH, DELETE
    // Allow Authorization, Content-Type headers
    // Max age: 3600s
}
```

### 16.8 Security Headers

```
X-Content-Type-Options: nosniff
X-Frame-Options: DENY
X-XSS-Protection: 1; mode=block
Content-Security-Policy: default-src 'self'
Strict-Transport-Security: max-age=31536000
```

---

## 17. Testing Strategy

### 17.1 Test Pyramid

```
         ╱╲
        ╱  ╲       E2E Tests (few)
       ╱────╲      API/Integration Tests
      ╱──────╲     Service/Unit Tests (many)
     ╱────────╲    Repository Tests
    ╱──────────╲
```

### 17.2 Unit Tests

| Layer | Focus | Tools |
|---|---|---|
| Service | Business logic, state machine, mapping | JUnit 5, Mockito |
| Mapper | DTO ↔ Entity conversion | JUnit 5 |
| Validator | Custom validation logic | JUnit 5 |
| State Machine | All transition paths | JUnit 5 |

Key unit test areas:
- `IncidentStateMachine` — test every valid and invalid transition
- `AiResponseHandler` — test confidence threshold logic (>= 0.55 → AWAITING_REVIEW, < 0.55 → MANUAL_REVIEW)
- `IncidentService` — test creation, update, state transitions
- `AssignmentService` — test hierarchy validation (department → division → team)
- JWT token generation and parsing

### 17.3 Integration Tests

| Test | Focus | Tools |
|---|---|---|
| Repository | JPA queries, PostGIS spatial queries | `@DataJpaTest`, Testcontainers (PostgreSQL + PostGIS) |
| Controller | HTTP request/response, security, validation | `@WebMvcTest`, MockMvc |
| AI Client | HTTP integration with AI service | WireMock |
| Full Slice | End-to-end workflow | `@SpringBootTest`, Testcontainers |

Key integration test areas:
- PostGIS spatial queries (radius search, bounding box)
- JWT authentication flow
- Role-based access control
- Multipart file upload
- AI service integration (success, failure, timeout) via WireMock
- Incident lifecycle: creation → AI → review → assign → resolve → verify → close

### 17.4 Test Infrastructure

- **Testcontainers**: PostgreSQL 15 + PostGIS for database tests
- **WireMock**: Mock AI service for integration tests
- **H2 with limitations**: NOT recommended for spatial tests (no PostGIS)
- **Test fixtures**: Factory methods for creating test entities with valid state

### 17.5 Test Coverage Targets

| Area | Minimum Coverage |
|---|---|
| State machine | 100% transitions |
| Service layer | 80% line coverage |
| Security (auth/authz) | 100% role combinations |
| AI integration | All failure scenarios |
| Spatial queries | Core query patterns |

### 17.6 Test Data

```java
public class TestFixtures {
    public static User citizen() { ... }
    public static User operator() { ... }
    public static User fieldOfficer() { ... }
    public static Incident submittedIncident() { ... }
    public static Incident assignedIncident() { ... }
    public static AiAnalysis successfulAnalysis() { ... }
    public static AiAnalysis failedAnalysis() { ... }
}
```
