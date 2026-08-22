# CityPulse — Canonical REST API Contract

**Derived From:** `CityPulse_PRD.md`, `frontend-api-contract.md`, `ai-contract.md`
**Conflict Resolutions:** See `docs/integration-issues.md`
**Date:** 2026-08-21
**Status:** Architecture Analysis — No Implementation

---

## Conventions

### Base URL

```
{scheme}://{host}/api/v1
```

The backend API prefix is `/api/v1`. Confirmed by the frontend team (CONFLICT-001 resolved).

### Content Types

| Scenario | Content-Type |
|---|---|
| Standard requests/responses | `application/json` |
| Image upload | `multipart/form-data` |
| Image retrieval | `image/jpeg`, `image/png`, `image/webp` |

### Authentication

All endpoints except `POST /auth/register` and `POST /auth/login` require:

```
Authorization: Bearer <accessToken>
```

### Pagination

List endpoints support pagination via query parameters:

```
?page=0&size=20&sort=createdAt,desc
```

Response wrapper:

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

### Error Response

All errors return:

```json
{
  "timestamp": "2026-08-21T12:00:00Z",
  "status": 400,
  "error": "Bad Request",
  "code": "VALIDATION_ERROR",
  "message": "Human-readable description",
  "path": "/api/v1/incidents",
  "details": {}
}
```

---

## 1. Authentication

### `POST /api/v1/auth/register`

**Access:** Public
**Purpose:** Register a new citizen account.

**Request:**
```json
{
  "name": "Ravi Kumar",
  "email": "ravi@example.com",
  "phone": "+919876543210",
  "password": "securePassword123"
}
```

**Response (201 Created):**
```json
{
  "userId": "uuid",
  "name": "Ravi Kumar",
  "email": "ravi@example.com",
  "role": "CITIZEN",
  "createdAt": "2026-08-21T12:00:00Z"
}
```

**Errors:** `409 DUPLICATE_EMAIL`, `400 VALIDATION_ERROR`

> 📌 **Note:** This endpoint is missing from the frontend contract (CONFLICT-008). Backend implements per PRD.

---

### `POST /api/v1/auth/login`

**Access:** Public
**Purpose:** Authenticate a user and receive JWT tokens.

**Request:**
```json
{
  "email": "ravi@example.com",
  "password": "securePassword123"
}
```

**Response (200 OK):**
```json
{
  "accessToken": "jwt_string",
  "refreshToken": "jwt_string",
  "user": {
    "userId": "uuid",
    "name": "Ravi Kumar",
    "role": "CITIZEN"
  }
}
```

**Errors:** `401 INVALID_CREDENTIALS`

---

### `POST /api/v1/auth/refresh`

**Access:** Authenticated
**Purpose:** Refresh an expired access token.

**Request:**
```json
{
  "refreshToken": "jwt_string"
}
```

**Response (200 OK):**
```json
{
  "accessToken": "new_jwt_string",
  "refreshToken": "new_jwt_string"
}
```

**Errors:** `401 INVALID_TOKEN`

> 📌 **Note:** This endpoint is missing from the frontend contract (CONFLICT-009). Backend implements per PRD.

---

## 2. Citizen Endpoints

### `POST /api/v1/incidents`

**Access:** CITIZEN
**Purpose:** Submit a new civic incident.
**Content-Type:** `multipart/form-data`

**Request Fields:**

| Field | Type | Required | Description |
|---|---|---|---|
| `image` | File | ✅ | Primary incident image (JPEG, PNG, WebP; max 10MB) |
| `latitude` | number | ✅ | GPS latitude (-90 to 90) |
| `longitude` | number | ✅ | GPS longitude (-180 to 180) |
| `accuracy` | number | Optional | GPS accuracy in meters |
| `description` | string | Optional | Citizen description of the issue |
| `category` | string | Optional | Citizen's suggested category |

**Response (201 Created):**
```json
{
  "incidentId": "uuid",
  "incidentNumber": "CP-2026-001042",
  "status": "SUBMITTED",
  "category": null,
  "description": "Large pothole on Main Street",
  "latitude": 18.5204,
  "longitude": 73.8567,
  "imageUrl": "/api/v1/images/{storageKey}",
  "createdAt": "2026-08-21T12:00:00Z"
}
```

**Errors:** `400 INVALID_IMAGE_FORMAT`, `400 IMAGE_TOO_LARGE`, `400 INVALID_COORDINATES`, `400 VALIDATION_ERROR`

**Backend Behavior:**
1. Validate image (MIME, size, magic bytes)
2. Validate coordinates
3. Store image via StorageService
4. Create incident record (status = `SUBMITTED`)
5. Generate incident number (`CP-{year}-{sequence}`)
6. Trigger AI analysis asynchronously
7. Return incident to citizen immediately

---

### `GET /api/v1/incidents`

**Access:** CITIZEN
**Purpose:** List incidents reported by the authenticated citizen.
**Query Params:** `?page=0&size=20&status=RESOLVED`

**Response (200 OK):**
```json
{
  "content": [
    {
      "incidentId": "uuid",
      "incidentNumber": "CP-2026-001042",
      "category": "POTHOLE",
      "status": "ASSIGNED",
      "priority": "HIGH",
      "imageUrl": "/api/v1/images/{storageKey}",
      "latitude": 18.5204,
      "longitude": 73.8567,
      "createdAt": "2026-08-21T12:00:00Z",
      "updatedAt": "2026-08-21T14:00:00Z"
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 5,
  "totalPages": 1
}
```

> 📌 **CONFLICT-012 Resolution:** Uses `/incidents` (not `/incidents/my`) with implicit scoping via JWT. Admin list is at `/admin/incidents`, so no collision.

---

### `GET /api/v1/incidents/{incidentId}`

**Access:** CITIZEN (own only), OPERATOR, FIELD_OFFICER (assigned only), ADMIN
**Purpose:** Get incident details including timeline.

**Response (200 OK):**
```json
{
  "incidentId": "uuid",
  "incidentNumber": "CP-2026-001042",
  "category": "POTHOLE",
  "status": "IN_PROGRESS",
  "priority": "HIGH",
  "severity": 8.7,
  "description": "Large pothole on Main Street",
  "latitude": 18.5204,
  "longitude": 73.8567,
  "accuracy": 12.5,
  "imageUrl": "/api/v1/images/{storageKey}",
  "additionalImages": [],
  "createdAt": "2026-08-21T12:00:00Z",
  "updatedAt": "2026-08-21T16:00:00Z",
  "timeline": [
    {
      "status": "SUBMITTED",
      "timestamp": "2026-08-21T12:00:00Z",
      "actor": "Citizen"
    },
    {
      "status": "AI_ANALYSIS",
      "timestamp": "2026-08-21T12:00:01Z",
      "actor": "System"
    },
    {
      "status": "AWAITING_REVIEW",
      "timestamp": "2026-08-21T12:00:08Z",
      "actor": "System",
      "details": "AI classification: POTHOLE (96%)"
    },
    {
      "status": "ASSIGNED",
      "timestamp": "2026-08-21T14:00:00Z",
      "actor": "Operator Jane",
      "details": "Assigned to Road Maintenance > South Zone > Road Team B"
    }
  ]
}
```

**Errors:** `404 RESOURCE_NOT_FOUND`, `403 ACCESS_DENIED`

---

### `POST /api/v1/incidents/{incidentId}/verify`

**Access:** CITIZEN (own only, when status = `CITIZEN_VERIFICATION`)
**Purpose:** Citizen confirms or rejects the resolution.

**Request:**
```json
{
  "outcome": "CONFIRMED"
}
```

Valid values: `CONFIRMED`, `REJECTED`

**Response (200 OK):**
```json
{
  "incidentId": "uuid",
  "status": "CLOSED",
  "verifiedAt": "2026-08-21T18:00:00Z"
}
```

**Behavior:**
- `CONFIRMED` → status becomes `CLOSED`
- `REJECTED` → status becomes `REOPENED`

**Errors:** `400 INVALID_STATE_TRANSITION`, `403 ACCESS_DENIED`

---

### `POST /api/v1/incidents/{incidentId}/reopen`

**Access:** CITIZEN (own only, when status = `CITIZEN_VERIFICATION`)
**Purpose:** Citizen reopens an incident with a reason.

**Request:**
```json
{
  "reason": "The pothole has not been filled properly"
}
```

**Response (200 OK):**
```json
{
  "incidentId": "uuid",
  "status": "REOPENED",
  "reopenedAt": "2026-08-21T18:00:00Z"
}
```

> 📌 **Note:** Missing from frontend contract (CONFLICT-008). The `/verify` endpoint with `outcome: "REJECTED"` may serve this purpose alternatively. Backend should support both paths.

**Errors:** `400 INVALID_STATE_TRANSITION`, `403 ACCESS_DENIED`

---

## 3. Operator / Admin Endpoints

### `GET /api/v1/admin/incidents`

**Access:** OPERATOR, ADMIN
**Purpose:** Master incident list for the operator dashboard queue.
**Query Params:** `?status=AWAITING_REVIEW&category=POTHOLE&priority=HIGH&search=CP-2026&page=0&size=20&sort=createdAt,desc`

**Response (200 OK):**
```json
{
  "content": [
    {
      "incidentId": "uuid",
      "incidentNumber": "CP-2026-001042",
      "category": "POTHOLE",
      "aiCategory": "POTHOLE",
      "aiConfidence": 0.96,
      "status": "AWAITING_REVIEW",
      "priority": null,
      "severity": 8.7,
      "latitude": 18.5204,
      "longitude": 73.8567,
      "imageUrl": "/api/v1/images/{storageKey}",
      "createdAt": "2026-08-21T12:00:00Z"
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 184,
  "totalPages": 10
}
```

---

### `GET /api/v1/admin/incidents/{incidentId}`

**Access:** OPERATOR, ADMIN
**Purpose:** Full incident details including AI analysis.

**Response (200 OK):**
```json
{
  "incidentId": "uuid",
  "incidentNumber": "CP-2026-001042",
  "citizenName": "Ravi Kumar",
  "description": "Large pothole on Main Street",
  "category": "POTHOLE",
  "status": "AWAITING_REVIEW",
  "priority": null,
  "severity": 8.7,
  "latitude": 18.5204,
  "longitude": 73.8567,
  "accuracy": 12.5,
  "imageUrl": "/api/v1/images/{storageKey}",
  "additionalImages": [],
  "createdAt": "2026-08-21T12:00:00Z",
  "updatedAt": "2026-08-21T12:00:08Z",
  "aiAnalysis": {
    "predictedCategory": "POTHOLE",
    "confidence": 0.96,
    "severity": 8.7,
    "severityLabel": "CRITICAL",
    "detectedFeatures": [
      "large_surface_damage",
      "standing_water"
    ],
    "modelVersion": "citypulse-cls-v1",
    "analysisStatus": "SUCCESS",
    "analyzedAt": "2026-08-21T12:00:08Z"
  },
  "assignment": null,
  "resolutionEvidence": null,
  "timeline": [...]
}
```

> 📌 **CONFLICT-004 Resolution:** The response clearly separates:
> - `severity` (float, from AI) — the AI's severity estimate
> - `severityLabel` (string, from AI) — human-readable severity label
> - `priority` (enum, from operator) — the operational priority (null until operator sets it)
>
> The `aiAnalysis` block preserves the immutable AI output. The top-level `category` and `priority` are the effective/operational values.

---

### `PATCH /api/v1/admin/incidents/{incidentId}/category`

**Access:** OPERATOR, ADMIN
**Purpose:** Override the effective incident category.

**Request:**
```json
{
  "category": "WATERLOGGING",
  "reason": "On closer inspection, this is waterlogging, not a pothole"
}
```

> 📌 **CONFLICT-002 Resolved:** The `category` value here uses the **system category** enum. The current AI model produces exactly: `BROKEN_STREETLIGHT`, `DAMAGED_SIDEWALK`, `FALLEN_TREE`, `GARBAGE`, `POTHOLE`, `WATERLOGGING`. The operator may also select PRD-defined categories for manual classification: `ILLEGAL_DUMPING`, `SEWAGE_OVERFLOW`, `OTHER`, `UNKNOWN`.
>
> The AI does NOT return `GARBAGE_DUMPING`. No category mapping is required.

**Response (200 OK):**
```json
{
  "incidentId": "uuid",
  "category": "WATERLOGGING",
  "previousCategory": "POTHOLE",
  "overriddenBy": "Operator Jane",
  "overriddenAt": "2026-08-21T14:30:00Z"
}
```

**Behavior:**
1. Updates `incidents.category`
2. Creates audit event with old/new category, reason, operator ID
3. Does NOT modify `ai_analyses.predicted_category` (immutable)

**Errors:** `400 INVALID_CATEGORY`, `404 RESOURCE_NOT_FOUND`

---

### `PATCH /api/v1/admin/incidents/{incidentId}/priority`

**Access:** OPERATOR, ADMIN
**Purpose:** Set or override operational priority.

**Request:**
```json
{
  "priority": "CRITICAL",
  "reason": "Location presents immediate public safety concern"
}
```

Valid values: `CRITICAL`, `HIGH`, `MEDIUM`, `LOW`

**Response (200 OK):**
```json
{
  "incidentId": "uuid",
  "priority": "CRITICAL",
  "previousPriority": null,
  "severity": 6.4,
  "overriddenBy": "Operator Jane",
  "overriddenAt": "2026-08-21T14:35:00Z"
}
```

> 📌 **CONFLICT-004 Resolution:** This endpoint sets **operational priority** (not "AI priority"). The response includes the AI `severity` for context, making the distinction clear. The frontend contract's description of "override AI-assigned priority" is misleading — the AI assigns a severity score, not a priority.

**Behavior:**
1. Updates `incidents.priority`
2. Creates audit event with old/new priority, reason, operator ID

---

### `POST /api/v1/admin/incidents/{incidentId}/assign`

**Access:** OPERATOR, ADMIN
**Purpose:** Route and assign an incident to a department/division/team.

**Request:**
```json
{
  "departmentId": "uuid",
  "divisionId": "uuid",
  "teamId": "uuid",
  "notes": "Assign to Road Team B for expedited repair"
}
```

> **CONFLICT-010 Resolved:** This contract uses entity **IDs** (UUIDs), NOT string names. Confirmed by the frontend team. The frontend will populate these from dropdown menus backed by entity lookup endpoints.

**Response (200 OK):**
```json
{
  "incidentId": "uuid",
  "status": "ASSIGNED",
  "assignment": {
    "assignmentId": "uuid",
    "department": { "id": "uuid", "name": "Road Maintenance" },
    "division": { "id": "uuid", "name": "South Zone" },
    "team": { "id": "uuid", "name": "Road Team B" },
    "assignedBy": "Operator Jane",
    "assignedAt": "2026-08-21T15:00:00Z",
    "notes": "Assign to Road Team B for expedited repair"
  }
}
```

**Behavior:**
1. Validate hierarchy: division ∈ department, team ∈ division
2. Create `assignments` record
3. Update `incidents.status` → `ASSIGNED`
4. Create status history entry
5. Create audit event
6. Send notification to field officer

**Errors:** `400 INVALID_ASSIGNMENT_HIERARCHY`, `404 RESOURCE_NOT_FOUND`

---

## 4. Entity Lookup Endpoints

> 📌 **CONFLICT-011:** These endpoints are not in the frontend contract or PRD API section, but are required for the assignment workflow.

### `GET /api/v1/admin/departments`

**Access:** OPERATOR, ADMIN
**Response:** Array of `{ "id": "uuid", "name": "Road Maintenance", "active": true }`

### `GET /api/v1/admin/departments/{departmentId}/divisions`

**Access:** OPERATOR, ADMIN
**Response:** Array of `{ "id": "uuid", "name": "South Zone", "zone": "South", "active": true }`

### `GET /api/v1/admin/divisions/{divisionId}/teams`

**Access:** OPERATOR, ADMIN
**Response:** Array of `{ "id": "uuid", "name": "Road Team B", "active": true }`

---

## 5. Field Officer Endpoints

### `GET /api/v1/officer/incidents`

**Access:** FIELD_OFFICER
**Purpose:** List active incidents assigned to the authenticated officer's team.
**Query Params:** `?status=ASSIGNED,IN_PROGRESS`

**Response (200 OK):**
```json
{
  "content": [
    {
      "incidentId": "uuid",
      "incidentNumber": "CP-2026-001042",
      "category": "POTHOLE",
      "priority": "HIGH",
      "status": "ASSIGNED",
      "imageUrl": "/api/v1/images/{storageKey}",
      "description": "Large pothole on Main Street",
      "latitude": 18.5204,
      "longitude": 73.8567,
      "assignedAt": "2026-08-21T15:00:00Z"
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 3,
  "totalPages": 1
}
```

---

### `POST /api/v1/incidents/{incidentId}/start`

**Access:** FIELD_OFFICER (assigned only)
**Purpose:** Mark that field work has started.

**Response (200 OK):**
```json
{
  "incidentId": "uuid",
  "status": "IN_PROGRESS",
  "startedAt": "2026-08-21T16:00:00Z"
}
```

**Errors:** `400 INVALID_STATE_TRANSITION` (if not in `ASSIGNED` status), `403 ACCESS_DENIED`

---

### `POST /api/v1/incidents/{incidentId}/resolve`

**Access:** FIELD_OFFICER (assigned only)
**Content-Type:** `multipart/form-data`
**Purpose:** Submit resolution evidence and mark as resolved.

**Request Fields:**

| Field | Type | Required | Description |
|---|---|---|---|
| `image` | File | Optional | Resolution evidence photo |
| `description` | string | Optional | Resolution description |

**Response (200 OK):**
```json
{
  "incidentId": "uuid",
  "status": "CITIZEN_VERIFICATION",
  "resolvedAt": "2026-08-21T17:00:00Z"
}
```

**Behavior:**
1. Record `RESOLVED` status transition in `incident_status_history`
2. Store resolution evidence (image + description)
3. Immediately transition to `CITIZEN_VERIFICATION` (system automatic)
4. Set `incidents.status` = `CITIZEN_VERIFICATION` (the current state returned to the client)
5. Notify citizen for verification

> 📌 **Note:** Missing from frontend contract (CONFLICT-008). Backend implements per PRD (FR-026, FR-027).

---

## 6. Analytics Endpoints

### `GET /api/v1/analytics/overview`

**Access:** OPERATOR, ADMIN
**Purpose:** Dashboard KPI summary.

**Response (200 OK):**
```json
{
  "totalIncidents": 184,
  "openIncidents": 126,
  "criticalIncidents": 12,
  "overdueIncidents": 9,
  "avgResolutionHours": 31.4,
  "resolvedLast24h": 8,
  "submittedLast24h": 15
}
```

---

### `GET /api/v1/analytics/categories`

**Access:** OPERATOR, ADMIN
**Purpose:** Incident distribution by category.

**Response (200 OK):**
```json
{
  "categories": {
    "POTHOLE": 48,
    "GARBAGE": 37,
    "WATERLOGGING": 22,
    "BROKEN_STREETLIGHT": 18,
    "DAMAGED_SIDEWALK": 9,
    "FALLEN_TREE": 4
  }
}
```

> 📌 **Note:** The current AI model produces exactly 6 categories. Additional categories (operator-assigned via manual override) may also appear here.

---

### `GET /api/v1/analytics/severity`

**Access:** OPERATOR, ADMIN
**Purpose:** Severity distribution.

**Response (200 OK):**
```json
{
  "distribution": {
    "CRITICAL": 12,
    "HIGH": 45,
    "MEDIUM": 87,
    "LOW": 40
  },
  "averageSeverity": 5.2
}
```

---

### `GET /api/v1/analytics/locations`

**Access:** OPERATOR, ADMIN
**Purpose:** Geographic incident distribution for heatmap.

**Query Params:** `?bounds=minLat,minLng,maxLat,maxLng` (optional)

**Response (200 OK):**
```json
{
  "clusters": [
    {
      "latitude": 18.52,
      "longitude": 73.85,
      "count": 14,
      "dominantCategory": "POTHOLE"
    }
  ]
}
```

---

### `GET /api/v1/analytics/resolution-time`

**Access:** OPERATOR, ADMIN
**Purpose:** Resolution time statistics.

**Response (200 OK):**
```json
{
  "averageHours": 31.4,
  "medianHours": 24.0,
  "byPriority": {
    "CRITICAL": 8.2,
    "HIGH": 18.5,
    "MEDIUM": 36.1,
    "LOW": 72.3
  }
}
```

---

## 7. Image Endpoints

### `GET /api/v1/images/{storageKey}`

**Access:** Authenticated
**Purpose:** Retrieve an image binary.

**Response:** Image binary with appropriate `Content-Type` header and cache headers.

**Errors:** `404 RESOURCE_NOT_FOUND`, `403 ACCESS_DENIED`

---

## 8. Notification Endpoints

### `GET /api/v1/notifications`

**Access:** Authenticated
**Purpose:** List notifications for current user.
**Query Params:** `?read=false&page=0&size=20`

**Response (200 OK):**
```json
{
  "content": [
    {
      "notificationId": "uuid",
      "type": "INCIDENT_RESOLVED",
      "title": "Incident Resolved",
      "message": "Your reported pothole (CP-2026-001042) has been resolved.",
      "incidentId": "uuid",
      "read": false,
      "createdAt": "2026-08-21T17:00:00Z"
    }
  ]
}
```

### `GET /api/v1/notifications/unread/count`

**Access:** Authenticated
**Response:** `{ "count": 3 }`

### `PATCH /api/v1/notifications/{notificationId}/read`

**Access:** Authenticated (own only)
**Response:** `204 No Content`

---

## 9. Internal / Backend-to-AI Endpoints

These are NOT exposed to the frontend.

### `POST {ai-base-url}/analyze`

**Called by:** Spring Boot backend → FastAPI AI service
**Content-Type:** `multipart/form-data`

**Request:**
| Field | Type |
|---|---|
| `file` | Image binary |

**Response (200 OK):**
```json
{
  "category": "POTHOLE",
  "confidence": 0.96,
  "severity": 8.7,
  "severity_label": "CRITICAL",
  "detected_features": ["large_surface_damage", "standing_water"],
  "model_version": "citypulse-cls-v1",
  "debug_all": []
}
```

**Backend Processing:**
1. Store all fields in `ai_analyses` table
2. Store `debug_all` in `ai_analyses.debug_data` (JSONB, nullable) — diagnostic only
3. Copy category directly to `incidents.category` (no mapping required)
4. Copy severity to `incidents.severity`
5. If confidence >= 0.55: status → `AWAITING_REVIEW`
6. If confidence < 0.55: status → `MANUAL_REVIEW`; expose top 2 predictions to operator

### `GET {ai-base-url}/health`

**Called by:** Backend health checks
**Response:** `200 OK`

---

## Appendix A: Enum Values

### Incident Status

```
SUBMITTED, AI_ANALYSIS, AWAITING_REVIEW, MANUAL_REVIEW,
ASSIGNED, IN_PROGRESS, RESOLVED, CITIZEN_VERIFICATION,
CLOSED, REOPENED
```

### Incident Category (System)

AI-produced categories (confirmed):
```
BROKEN_STREETLIGHT, DAMAGED_SIDEWALK, FALLEN_TREE,
GARBAGE, POTHOLE, WATERLOGGING
```

Additional categories (operator manual override only):
```
ILLEGAL_DUMPING, SEWAGE_OVERFLOW, OTHER, UNKNOWN
```

### Operational Priority

```
CRITICAL, HIGH, MEDIUM, LOW
```

### AI Severity Label

```
CRITICAL, HIGH, MEDIUM, LOW
```

### User Role

```
CITIZEN, OPERATOR, FIELD_OFFICER, ADMIN
```

### Verification Outcome

```
CONFIRMED, REJECTED
```

### AI Analysis Status

```
SUCCESS, FAILED, TIMEOUT
```

---

## Appendix B: AI Category Reference

The current AI model produces exactly 6 categories:

| AI Model Output | Used Directly As |
|---|---|
| `BROKEN_STREETLIGHT` | `BROKEN_STREETLIGHT` |
| `DAMAGED_SIDEWALK` | `DAMAGED_SIDEWALK` |
| `FALLEN_TREE` | `FALLEN_TREE` |
| `GARBAGE` | `GARBAGE` |
| `POTHOLE` | `POTHOLE` |
| `WATERLOGGING` | `WATERLOGGING` |

No category mapping is required. The AI model does NOT return `GARBAGE_DUMPING` — that was a stale reference from an earlier model version (CONFLICT-002 resolved).

Confidence threshold: **0.55**
- confidence >= 0.55 → `AWAITING_REVIEW`
- confidence < 0.55 → `MANUAL_REVIEW` (operator sees top 2 predictions)
