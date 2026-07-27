# DeepShield Backend Integration Master Specification

> **Purpose:** This document is intended for autonomous coding agents such as Amazon Q, GitHub Copilot Agent, Claude Code, or Cursor.

## Mission

The React frontend is **production-ready and immutable**.

The backend MUST be adapted until the frontend functions end-to-end without requiring **any frontend changes**.

## Non-Negotiable Rules

1. Never modify React, TypeScript, Tailwind, routing, Zustand, Axios, or UI.
2. Backend APIs are the compatibility layer.
3. If an endpoint, DTO, enum, or service differs from the frontend contract, change the backend.
4. The application is complete only when every frontend page works against the backend.

---

# Repository Architecture

```
deepshield-backend/
 ├── controller/
 ├── service/
 ├── repository/
 ├── dto/
 ├── entity/
 ├── mapper/
 ├── security/
 ├── config/
 ├── exception/
 ├── util/
 └── integration/
```

## Implementation Order

### Phase 1
- Configure CORS
- JWT
- Refresh Token
- Security
- Global Exception Handler

### Phase 2
- Authentication
- User Profile

### Phase 3
- Video Upload
- Storage
- SHA-256 hashing

### Phase 4
- Analysis
- FastAPI integration
- Mock fallback

### Phase 5
- Dashboard
- Reports
- Audit Log

### Phase 6
- Validation
- Integration testing
- Performance improvements

---

# Endpoint Contract

Implement every endpoint expected by the frontend.

## Auth

- POST /auth/register
- POST /auth/login
- POST /auth/refresh
- POST /auth/request-password-reset
- POST /auth/reset-password

## User

- GET /users/me
- PUT /users/me
- PUT /users/change-password
- GET /admin/users

## Videos

- POST /videos/upload
- GET /videos
- GET /videos/{id}
- DELETE /videos/{id}

## Analysis

- POST /analysis/{videoId}
- GET /analysis/{id}
- GET /analysis/video/{videoId}

## Dashboard

- GET /dashboard

## Reports

- GET /reports/{analysisId}/pdf

## Audit

- GET /admin/audit-log

---

# DTO Rules

Mirror the frontend exactly.

Never rename fields.

Never remove fields.

Return enums exactly as expected by the frontend.

---

# Security

Roles:

- ADMIN
- INVESTIGATOR
- ANALYST

Capabilities:

| Capability | ADMIN | INVESTIGATOR | ANALYST |
|---|---|---|---|
| Upload | ✔ | ✔ | ✔ |
| Delete | ✔ | ✔ | ✘ |
| Analyze | ✔ | ✘ | ✔ |
| Admin | ✔ | ✘ | ✘ |

---

# FastAPI

If inference server is available:

- invoke it.

If unavailable:

- return deterministic mock analysis.

The frontend must continue functioning.

---

# Acceptance Criteria

The task is NOT complete until every page functions:

- Login
- Register
- Dashboard
- Upload
- Analysis
- My Cases
- Frame Viewer
- Reports
- Profile
- Admin Dashboard
- Users
- Audit Log

No mocked frontend interactions should remain.

---

# Final Instruction

Treat the frontend as a signed API contract.

The backend must evolve until the existing frontend works without modification.

Do not finish early.

Continue implementing until every API call from the frontend succeeds.
