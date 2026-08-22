# CityPulse — Cross-Document Integration Issues & Conflicts

**Source Documents:**
- `CityPulse_PRD.md` (PRD)
- `frontend-api-contract.md` (Frontend Contract)
- `ai-contract.md` (AI Contract)

**Date:** 2026-08-21
**Last Updated:** 2026-08-21 — Confirmed decisions from frontend and AI teams applied.

---

## CONFLICT-001: API Path Prefix — `/v1` versus `/api/v1`

**Status: ✅ RESOLVED**

| Document | Path Prefix | Example |
|---|---|---|
| PRD (Section 17) | `/api/v1/` | `POST /api/v1/auth/register`, `GET /api/v1/incidents/{id}` |
| Frontend Contract | `/v1/` | `POST /v1/auth/login`, `GET /v1/incidents` |
| AI Contract | No REST prefix (uses absolute URL) | `POST https://citypulse-ml.onrender.com/analyze` |

### Resolution

**Confirmed by frontend team:** The backend API prefix is `/api/v1`. The frontend will be updated to use `/api/v1/` for all requests.

---

## CONFLICT-002: Incident Category Naming — `GARBAGE_DUMPING` vs `GARBAGE`

**Status: ✅ RESOLVED**

### Original Conflict

The original AI contract mentioned a mapping rule `GARBAGE_DUMPING -> GARBAGE`, creating uncertainty about the AI model's actual output categories and required backend mapping.

### Resolution

**Confirmed by AI team:** The current AI model does NOT return `GARBAGE_DUMPING`. This was a stale reference from an earlier model version. The current AI model output categories are exactly:

```
BROKEN_STREETLIGHT
DAMAGED_SIDEWALK
FALLEN_TREE
GARBAGE
POTHOLE
WATERLOGGING
```

No category mapping is required. The AI output categories are used directly as the system canonical categories. The backend must not invent additional categories or mappings.

> **Note:** The PRD lists additional categories (`ILLEGAL_DUMPING`, `SEWAGE_OVERFLOW`, `OTHER`, `UNKNOWN`) that the current AI model does not produce. These may be added by operators via manual category override, or introduced when the AI model is expanded in the future. The operator category override dropdown should include these PRD-defined categories for manual classification use.

---

## CONFLICT-003: The `debug_all` Field

**Status: ✅ RESOLVED**

| Document | Mentions `debug_all`? | Guidance |
|---|---|---|
| PRD | No | Not mentioned anywhere |
| Frontend Contract | No | Not mentioned anywhere |
| AI Contract | Yes | Present in response JSON; described as "optional diagnostic metadata"; "The backend must not depend on debug_all for core workflow" |

### Resolution

**Confirmed by AI team:** `debug_all` is diagnostic metadata only. The backend:
- Must store it in `ai_analyses.debug_data` as JSONB (nullable)
- Must not use it for any business logic or core workflow
- Must not expose it through standard REST endpoints
- May make it available through admin diagnostic queries if needed

---

## CONFLICT-004: AI Severity vs. Operational Priority

**Status: ✅ RESOLVED**

### Original Conflict

The frontend contract's description for the priority PATCH endpoint said "Manually override the **AI-assigned priority**" — this incorrectly implied the AI assigns a "priority" when it actually assigns a severity score.

### Resolution

**Confirmed by AI team and frontend team:** AI severity is separate from operational priority. The backend maintains two distinct concepts:

1. **AI Severity** — `severity` (float 0–10) and `severity_label` (string: CRITICAL, HIGH, MEDIUM, LOW) — from AI, immutable after analysis
2. **Operational Priority** — `priority` (enum: CRITICAL, HIGH, MEDIUM, LOW) — set by operator, mutable

The priority PATCH endpoint sets/overrides **operational priority**, not AI severity. The frontend will display these as separate fields.

---

## CONFLICT-005: AI Category vs. Final Operator Category

**Status: ✅ RESOLVED**

### Resolution

**Confirmed:** The AI predicted category (`ai_analyses.predicted_category`) is immutable. The incident's effective category (`incidents.category`) is initially set from the AI prediction and may be overridden by an operator. The `PATCH .../category` endpoint updates `incidents.category` and creates an audit record, while `ai_analyses.predicted_category` remains unchanged.

---

## CONFLICT-006: AI Failure Handling

**Status: 🟡 PARTIALLY RESOLVED**

| Document | Behavior |
|---|---|
| PRD (FR-014) | AI status becomes `FAILED`; incident enters `MANUAL_REVIEW` |
| PRD (Section 20 — Error Handling) | AI Timeout → status `MANUAL_REVIEW`; AI Invalid Response → log failure, move to manual review |
| PRD (Section 11 — State Model) | Shows `AI_ANALYSIS → MANUAL_REVIEW → AWAITING_REVIEW` path |
| Frontend Contract | No mention of AI failure states or fallback behavior |
| AI Contract | No mention of error response format |

### Confirmed Behavior

When AI confidence is below 0.55:
- Store the AI analysis (analysis_status = SUCCESS)
- Incident status becomes `MANUAL_REVIEW`
- The operator should be able to see the top 2 predictions from the AI

When AI confidence is >= 0.55:
- Store the AI analysis (analysis_status = SUCCESS)
- Incident status becomes `AWAITING_REVIEW`

### Still Unresolved

- AI service error response format (HTTP status codes + body on failure)
- Backend timeout for AI calls (recommended: 30 seconds)
- Retry policy (recommended: 0 retries for MVP)
- Frontend display for `MANUAL_REVIEW` status incidents

---

## CONFLICT-007: Image Upload Requirements

**Status: 🟡 PARTIALLY RESOLVED**

Several ambiguities remain:

1. **File size limit**: Not specified anywhere. Backend needs a concrete limit (recommended: 10MB per image).
2. **Accepted MIME types**: Not specified. Backend needs an explicit whitelist (recommended: `image/jpeg`, `image/png`, `image/webp`).
3. **Single vs. multiple images at creation**: Frontend contract only sends a single `image` field.
4. **Resolution evidence images**: Frontend contract has no resolve endpoint.

---

## CONFLICT-008: Missing Endpoints in Frontend Contract

**Status: 🟡 ACKNOWLEDGED**

The following PRD-specified endpoints have no frontend contract equivalent. The backend implements them per PRD:

| PRD Endpoint | Purpose | Missing from Frontend? |
|---|---|---|
| `POST /api/v1/auth/register` | Citizen registration | ✅ Missing |
| `POST /api/v1/auth/refresh` | Token refresh | ✅ Missing |
| `POST /api/v1/incidents/{id}/reopen` | Citizen reopens incident | ✅ Missing |
| `POST /api/v1/incidents/{id}/resolve` | Field officer resolves | ✅ Missing |
| `GET /api/v1/analytics/severity` | Severity distribution | ✅ Missing |
| `GET /api/v1/analytics/locations` | Geographic analytics | ✅ Missing |
| `GET /api/v1/analytics/resolution-time` | Resolution time stats | ✅ Missing |
| `POST /internal/v1/analyze` | Internal AI trigger | N/A (internal) |

---

## CONFLICT-009: Authentication Scope

**Status: 🟡 ACKNOWLEDGED**

The frontend contract only specifies login. The backend implements register, login, and refresh per PRD.

---

## CONFLICT-010: Assignment Endpoint — Names vs. IDs

**Status: ✅ RESOLVED**

### Resolution

**Confirmed by frontend team:** Assignment requests will use entity IDs:

```json
{
  "departmentId": "uuid",
  "divisionId": "uuid",
  "teamId": "uuid"
}
```

The frontend will populate these from dropdown menus backed by entity lookup endpoints.

---

## CONFLICT-011: Missing Entity Management Endpoints

**Status: 🟡 ACKNOWLEDGED**

The backend must implement entity lookup endpoints for the assignment workflow:

- `GET /api/v1/admin/departments`
- `GET /api/v1/admin/departments/{id}/divisions`
- `GET /api/v1/admin/divisions/{id}/teams`

---

## CONFLICT-012: Citizen Incident List — Endpoint Shape

**Status: ✅ RESOLVED**

Uses `GET /api/v1/incidents` with implicit scoping via JWT. The admin list is at `/api/v1/admin/incidents`, so no collision.

---

## CONFLICT-013: Verify Endpoint — Response Shape

**Status: ✅ RESOLVED**

The backend accepts `CONFIRMED` and `REJECTED` as enum values per the frontend contract.

---

## Summary

| Priority | Conflict | Status |
|---|---|---|
| ~~🔴 Blocking~~ | CONFLICT-001: `/v1` vs `/api/v1` | ✅ Resolved — `/api/v1` confirmed |
| ~~🔴 Blocking~~ | CONFLICT-002: `GARBAGE_DUMPING` mapping | ✅ Resolved — AI does not return `GARBAGE_DUMPING`; 6 categories confirmed |
| ~~🔴 Blocking~~ | CONFLICT-010: Names vs IDs in assignment | ✅ Resolved — IDs confirmed |
| ~~🟡 Important~~ | CONFLICT-004: Severity vs Priority | ✅ Resolved — Two distinct fields confirmed |
| ~~🟢 Minor~~ | CONFLICT-005: AI category immutability | ✅ Resolved — Immutable AI prediction confirmed |
| 🟡 Important | CONFLICT-006: AI failure handling | Partially resolved — confidence behavior confirmed; error format still TBD |
| 🟡 Important | CONFLICT-007: Image upload limits | Still needs concrete limits |
| 🟡 Acknowledged | CONFLICT-008: Missing frontend endpoints | Backend implements per PRD |
| 🟡 Acknowledged | CONFLICT-009: Missing register/refresh | Backend implements per PRD |
| 🟡 Acknowledged | CONFLICT-011: Missing entity CRUD endpoints | Backend implements for assignment workflow |
| ✅ Resolved | CONFLICT-012: `/my` vs implicit scoping | Implicit JWT scoping |
| ✅ Resolved | CONFLICT-013: Verify enum values | Frontend values accepted |

**All blocking conflicts are now resolved.** Implementation can proceed.
