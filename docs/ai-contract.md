# CityPulse — AI Service Contract

**Service:** CityPulse ML  
**Technology:** FastAPI / Python  
**Base URL:** `https://citypulse-ml.onrender.com`  
**Consumer:** CityPulse Spring Boot Backend  
**Status:** Finalized

## 1. Purpose

The CityPulse AI service analyzes an uploaded civic-issue image and returns the predicted incident category, confidence, severity, severity label, detected features, model version, and diagnostic prediction data.

The Spring Boot backend is the only component that communicates directly with the AI service. The frontend must not communicate directly with the AI service.

```text
React Frontend
      |
      v
Spring Boot Backend
      |
      v
CityPulse AI Service
      |
      v
Spring Boot Backend
      |
      v
PostgreSQL
```

## 2. Endpoints

### Health Check

```http
GET /health
```

Full URL:

```text
https://citypulse-ml.onrender.com/health
```

### Image Analysis

```http
POST /analyze
```

Full URL:

```text
https://citypulse-ml.onrender.com/analyze
```

Request content type:

```http
Content-Type: multipart/form-data
```

Request field:

```text
file
```

The `file` field contains the incident image.

## 3. AI Response

A successful analysis returns JSON similar to:

```json
{
  "category": "DAMAGED_SIDEWALK",
  "confidence": 0.937,
  "severity": 4.8,
  "severity_label": "MEDIUM",
  "detected_features": [
    "pavement_cracking",
    "pedestrian_hazard"
  ],
  "model_version": "citypulse-cls-v1",
  "debug_all": [
    {
      "category": "DAMAGED_SIDEWALK",
      "confidence": 0.937
    },
    {
      "category": "WATERLOGGING",
      "confidence": 0.027
    },
    {
      "category": "BROKEN_STREETLIGHT",
      "confidence": 0.015
    }
  ]
}
```

| Field | Type | Required | Description |
|---|---|---|---|
| `category` | String | Yes | Primary AI-predicted category |
| `confidence` | Number | Yes | Confidence of the primary prediction, from 0 to 1 |
| `severity` | Number | Yes | AI severity score |
| `severity_label` | String | Yes | Human-readable severity label |
| `detected_features` | Array<String> | Yes | Visual features detected by the model |
| `model_version` | String | Yes | AI model version |
| `debug_all` | Array<Object> | Optional | Diagnostic prediction information |

## 4. AI Categories

The current AI model returns exactly these six categories:

```text
BROKEN_STREETLIGHT
DAMAGED_SIDEWALK
FALLEN_TREE
GARBAGE
POTHOLE
WATERLOGGING
```

The backend must not assume additional AI categories.

The current AI model does **not** return:

```text
GARBAGE_DUMPING
```

The current model uses:

```text
GARBAGE
```

for garbage-related incidents.

No category mapping is required. The backend must not invent additional AI category mappings.

## 5. Confidence Threshold

The confirmed AI confidence threshold is:

```text
0.55
```

### Confidence >= 0.55

If `confidence >= 0.55`, the backend should:

1. Store the AI analysis.
2. Store the primary predicted category.
3. Store the confidence.
4. Store the severity.
5. Store the severity label.
6. Store detected features.
7. Store the model version.
8. Store `debug_all` if provided.
9. Set the incident status to `AWAITING_REVIEW`.

### Confidence < 0.55

If `confidence < 0.55`, the AI result is considered uncertain.

The backend must:

1. Store the AI analysis.
2. Preserve the primary AI prediction.
3. Preserve the confidence.
4. Preserve the severity information.
5. Preserve `debug_all`.
6. Set the incident status to `MANUAL_REVIEW`.
7. Make the top 2 AI predictions available to the operator.

The top 2 predictions are obtained from `debug_all`.

## 6. Top 2 Predictions

The top 2 predictions are candidate predictions for operator review. They are **not** two incident categories.

The backend must maintain one primary AI prediction.

Example:

```text
Primary AI prediction:
POTHOLE
confidence:
0.43

Additional candidates:
POTHOLE       0.43
WATERLOGGING  0.31
```

The backend must not create multiple incidents or assign multiple primary categories.

```text
AI prediction
      |
      v
confidence < 0.55
      |
      v
MANUAL_REVIEW
      |
      v
Operator sees top 2 candidates
      |
      v
Operator confirms/corrects category
```

## 7. Debug Data

The AI response may contain:

```text
debug_all
```

`debug_all` is diagnostic metadata.

The backend may persist it in:

```text
ai_analyses.debug_data
```

as PostgreSQL JSONB.

The backend must not depend on `debug_all` for the normal high-confidence workflow or use it as the source of truth for the incident category.

The backend should not expose raw `debug_all` through standard citizen-facing REST APIs.

For operator/admin incident details, the backend may derive:

```json
{
  "aiCandidates": [
    {
      "category": "POTHOLE",
      "confidence": 0.43
    },
    {
      "category": "WATERLOGGING",
      "confidence": 0.31
    }
  ]
}
```

The raw `debug_all` remains internal diagnostic data.

## 8. AI Severity

The AI provides:

```text
severity
severity_label
```

AI severity is separate from operational priority.

Operational priority is backend/operator-controlled:

```text
CRITICAL
HIGH
MEDIUM
LOW
```

The backend must not treat AI severity as operational priority.

## 9. AI Category vs Final Incident Category

The backend must preserve the original AI prediction separately from the effective incident category.

Example:

```text
AI prediction:
POTHOLE

Final incident category:
WATERLOGGING
```

Maintain:

```text
ai_analyses.predicted_category
```

separately from:

```text
incidents.category
```

The original AI prediction must remain immutable. The effective incident category may be changed by an authorized operator.

## 10. AI Analysis Database Record

Recommended fields:

```text
id
incident_id
model_version
predicted_category
confidence
severity
severity_label
detected_features
debug_data
analysis_status
error_message
created_at
```

Recommended analysis statuses:

```text
SUCCESS
FAILED
TIMEOUT
```

AI-result fields that are unavailable because of a failure or timeout must be allowed to remain null:

```text
model_version
predicted_category
confidence
severity
severity_label
detected_features
debug_data
```

The following fields must remain usable for recording a failure:

```text
incident_id
analysis_status
error_message
created_at
```

## 11. AI Failure Handling

AI failure must never cause the incident itself to be deleted.

If the AI service cannot be reached, times out, returns an HTTP error, returns malformed JSON, returns missing required fields, or returns an unrecognized category:

1. Preserve the incident.
2. Record the AI failure.
3. Record the failure type/message.
4. Set the appropriate analysis status.
5. Set the incident status to `MANUAL_REVIEW`.

The incident remains available for operator review.

## 12. AI Response Validation

Before treating an AI response as successful, validate:

```text
category != null
confidence != null
severity != null
severity_label != null
model_version != null
```

Confidence:

```text
0.0 <= confidence <= 1.0
```

Severity:

```text
0.0 <= severity <= 10.0
```

Category must be one of:

```text
BROKEN_STREETLIGHT
DAMAGED_SIDEWALK
FALLEN_TREE
GARBAGE
POTHOLE
WATERLOGGING
```

If validation fails:

```text
analysis_status = FAILED
incident status = MANUAL_REVIEW
```

## 13. Backend-to-AI Request Flow

```text
1. Citizen submits incident image.
2. Backend validates the image.
3. Backend stores the image.
4. Backend creates the incident.
5. Incident status = SUBMITTED.
6. Backend triggers AI analysis.
7. Incident status = AI_ANALYSIS.
8. Backend sends the image to POST /analyze.
9. AI returns JSON.
10. Backend validates the AI response.
11. Backend stores AiAnalysis.
12. Backend updates incident category/severity when appropriate.
13. Backend evaluates confidence.
14. Backend sets AWAITING_REVIEW or MANUAL_REVIEW.
15. Backend records status history.
16. Backend creates appropriate audit/notification events.
```

## 14. AI Client Responsibility

The Spring Boot backend should isolate communication with the AI service behind a dedicated client.

Recommended structure:

```text
ai/
├── client/
│   └── AiClient
├── dto/
│   ├── AiAnalysisResponse
│   └── AiDebugPrediction
├── service/
│   └── AiAnalysisService
├── entity/
│   └── AiAnalysis
└── repository/
    └── AiAnalysisRepository
```

The rest of the application should not directly communicate with the FastAPI service.

## 15. Backend AI Configuration

The AI service URL must be configurable through an environment variable.

```yaml
citypulse:
  ai:
    base-url: ${AI_SERVICE_URL:https://citypulse-ml.onrender.com}
    connect-timeout: 5s
    read-timeout: 30s
    confidence-threshold: 0.55
```

Do not hardcode secrets or environment-specific configuration in Java source code.

## 16. Retry Policy

For the MVP:

```text
retry-max-attempts: 0
```

The backend should not automatically retry failed AI requests.

If the AI service is unavailable, the incident should proceed to:

```text
MANUAL_REVIEW
```

## 17. Security Boundary

The frontend must never directly call:

```text
https://citypulse-ml.onrender.com/analyze
```

Correct architecture:

```text
React Frontend
      |
      v
Spring Boot Backend
      |
      v
FastAPI AI Service
```

Spring Boot is responsible for validation, incident management, AI communication, AI response validation, persistence, failure handling, confidence-threshold logic, and manual review.

## 18. AI-Related Incident Workflow

```text
SUBMITTED
    |
    v
AI_ANALYSIS
    |
    +-----------------------------+
    |                             |
    v                             v
AI SUCCESS                   AI FAILURE/TIMEOUT
    |                             |
    v                             v
Confidence Check             MANUAL_REVIEW
    |
    +-------------------------+
    |                         |
    v                         v
>= 0.55                    < 0.55
    |                         |
    v                         v
AWAITING_REVIEW          MANUAL_REVIEW
                              |
                              v
                       Operator sees top 2
```

## 19. Current AI Contract Summary

```text
AI BASE URL
https://citypulse-ml.onrender.com

HEALTH
GET /health

ANALYZE
POST /analyze

REQUEST
multipart/form-data
field = file

AI CATEGORIES
BROKEN_STREETLIGHT
DAMAGED_SIDEWALK
FALLEN_TREE
GARBAGE
POTHOLE
WATERLOGGING

CONFIDENCE THRESHOLD
0.55

CONFIDENCE >= 0.55
→ AWAITING_REVIEW

CONFIDENCE < 0.55
→ MANUAL_REVIEW
→ operator sees top 2 predictions

AI FAILURE
→ MANUAL_REVIEW

AI TIMEOUT
→ MANUAL_REVIEW

DEBUG FIELD
debug_all

DEBUG STORAGE
ai_analyses.debug_data
PostgreSQL JSONB

AI SEVERITY
Separate from operational priority

AI CATEGORY
Separate from final incident category

GARBAGE_DUMPING
Not a current AI model output
```

## 20. Contract Change Rule

If the AI team changes endpoint paths, request fields, response fields, AI categories, confidence threshold, severity format, model version format, or failure behavior, this document must be updated before modifying the backend implementation.

The backend must not silently invent or assume new AI behavior.
