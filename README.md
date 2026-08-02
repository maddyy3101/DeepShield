# DeepShield

A full-stack deepfake forensic analysis platform. Investigators upload video evidence, the system runs AI-powered detection via a FastAPI inference service, and generates PDF investigation reports with heatmaps and frame-level artifacts.

---

## Architecture

```
┌─────────────────────┐        ┌──────────────────────┐        ┌─────────────────────┐
│   React Frontend    │  HTTP  │  Spring Boot Backend  │  HTTP  │  FastAPI Inference  │
│   (Vite / TS)       │◄──────►│  (Java 21 / REST API) │◄──────►│  (AI/ML Detection)  │
└─────────────────────┘        └──────────────────────┘        └─────────────────────┘
                                          │
                                          ▼
                                   ┌─────────────┐
                                   │  PostgreSQL  │
                                   └─────────────┘
```

| Component | Stack |
|---|---|
| Frontend | React 19, TypeScript, Vite, Tailwind CSS, Zustand, Axios |
| Backend | Spring Boot 3.3, Java 21, Spring Security, JPA, Flyway |
| Database | PostgreSQL 16 (H2 in-memory for local dev) |
| Inference | FastAPI (external service, mock fallback included) |

---

## Quick Start

### Prerequisites

- Java 21+
- Maven 3.9+
- Node.js 20+ with npm or pnpm
- Docker & Docker Compose (optional, for containerised setup)

### One-command startup

```bash
./startsystem.sh
```

This script installs frontend dependencies if needed, starts the backend on port `8080` and the frontend on port `8443`, waits for both to become healthy, and prints the URLs.

| Service | URL |
|---|---|
| Frontend | http://localhost:8443 |
| Backend API | http://localhost:8080 |
| Swagger UI | http://localhost:8080/swagger-ui.html |
| Health check | http://localhost:8080/actuator/health |

### Manual startup

**Backend**
```bash
cd deepshield-backend
mvn spring-boot:run
```

**Frontend**
```bash
cd "DeepShield Frontend Implementation"
npm install
npm run dev
```

**Inference service**
```bash
cd deepshield-inference
python3.11 -m venv .venv && source .venv/bin/activate
pip install -r requirements.txt
uvicorn app.main:app --reload
```

See [`deepshield-inference/README.md`](deepshield-inference/README.md) for the required DFDC backbone checkpoint download and its pretrained/untrained scope.

### Docker Compose

```bash
cd deepshield-backend
docker-compose up --build
```

This starts PostgreSQL and the backend together. The frontend must still be started manually.

---

## Configuration

All backend settings are driven by environment variables with sensible defaults for local development.

| Variable | Default | Description |
|---|---|---|
| `DB_URL` | H2 in-memory | JDBC connection string |
| `DB_USERNAME` | `sa` | Database username |
| `DB_PASSWORD` | _(empty)_ | Database password |
| `JWT_SECRET` | _(dev key)_ | HS256 signing secret (min 32 bytes in production) |
| `INFERENCE_URL` | `http://localhost:8000` | FastAPI inference service base URL |
| `CORS_ORIGINS` | `http://localhost:5173,...` | Comma-separated allowed origins |
| `MAX_UPLOAD_SIZE` | `2GB` | Maximum video upload size |
| `VIDEO_DIR` | `./uploads/videos` | Local video storage path |
| `REPORT_DIR` | `./uploads/reports` | Generated PDF report path |
| `HEATMAP_DIR` | `./uploads/heatmaps` | Heatmap image storage path |
| `BOOTSTRAP_ADMIN_ENABLED` | `true` | Seed default admin on startup |
| `BOOTSTRAP_ADMIN_EMAIL` | `admin@deepshield.io` | Default admin email |
| `BOOTSTRAP_ADMIN_PASSWORD` | `Admin@123` | Default admin password |
| `RATE_LIMIT_REQUESTS_PER_MINUTE` | `20` | Per-IP rate limit |

> **Production note:** Set `BOOTSTRAP_ADMIN_ENABLED=false` and supply a strong `JWT_SECRET` before deploying.

---

## Default Admin Account

On first startup a default administrator is created automatically:

- Email: `admin@deepshield.io`
- Password: `Admin@123`

---

## API Overview

| Method | Path | Description |
|---|---|---|
| POST | `/api/auth/register` | Register a new investigator |
| POST | `/api/auth/login` | Authenticate and receive JWT |
| POST | `/api/auth/refresh` | Refresh access token |
| POST | `/api/auth/request-password-reset` | Request password reset email |
| POST | `/api/auth/reset-password` | Reset password via token |
| GET | `/api/users/me` | Get current user profile |
| PUT | `/api/users/me` | Update profile |
| PUT | `/api/users/change-password` | Change password |
| GET | `/api/admin/users` | List all users (admin only) |
| POST | `/api/videos/upload` | Upload a video for analysis |
| GET | `/api/videos` | List uploaded videos |
| GET | `/api/videos/{id}` | Get video details |
| DELETE | `/api/videos/{id}` | Delete a video |
| POST | `/api/analysis/{videoId}` | Trigger deepfake analysis |
| GET | `/api/analysis/{id}` | Get analysis result |
| GET | `/api/analysis/video/{videoId}` | Get analysis for a video |
| GET | `/api/dashboard` | Dashboard statistics |
| GET | `/api/reports/{analysisId}/pdf` | Download PDF investigation report |
| GET | `/api/admin/audit-log` | View audit log (admin only) |

Full interactive documentation is available at `/swagger-ui.html` when the backend is running.

---

## Roles & Permissions

| Capability | ADMIN | INVESTIGATOR | ANALYST |
|---|:---:|:---:|:---:|
| Upload video | ✔ | ✔ | ✔ |
| Delete video | ✔ | ✔ | ✘ |
| Trigger analysis | ✔ | ✘ | ✔ |
| Admin panel | ✔ | ✘ | ✘ |

---

## Data Model

```mermaid
erDiagram
  USERS ||--o{ VIDEOS : uploads
  ROLES ||--o{ USERS : assigns
  VIDEOS ||--o| ANALYSIS_RESULTS : produces
  ANALYSIS_RESULTS ||--o{ ARTIFACTS : contains
  ANALYSIS_RESULTS ||--o{ HEATMAPS : contains
  USERS ||--o{ REFRESH_TOKENS : owns
  USERS ||--o{ AUDIT_LOGS : creates
```

---

## Inference Service

The backend calls `POST /api/analyze` on the configured `INFERENCE_URL`, sending the video as multipart form data. If the inference service is unreachable, the backend returns a deterministic mock analysis so the frontend remains fully functional during development.

---

## Running Tests

```bash
cd deepshield-backend
mvn test
```

Coverage reports are generated by JaCoCo at `target/site/jacoco/index.html`.

---

## Project Structure

```
Source Files/
├── DeepShield Frontend Implementation/   # React/Vite frontend
│   └── src/
│       ├── api/          # Axios client and mock adapter
│       ├── components/   # Shared UI components and nav guards
│       ├── hooks/        # Custom React hooks
│       ├── pages/        # Route-level page components
│       ├── store/        # Zustand auth store
│       └── types/        # TypeScript API types
├── deepshield-backend/                   # Spring Boot backend
│   └── src/main/java/com/deepshield/
│       ├── controller/   # REST controllers
│       ├── service/      # Business logic
│       ├── repository/   # JPA repositories
│       ├── entity/       # JPA entities
│       ├── dto/          # Request/response DTOs
│       ├── security/     # JWT filter, rate limiter
│       ├── client/       # FastAPI inference client
│       └── report/       # PDF report generation
└── startsystem.sh                        # One-command startup script
```
