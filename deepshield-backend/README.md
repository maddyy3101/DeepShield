# DeepShield Backend

Spring Boot 3 / Java 21 orchestration API for deepfake forensic workflows. It stores videos and hashes, delegates detection to FastAPI, persists the result, and emits a PDF investigation report.

## Run

```bash
mvn clean package
docker-compose up --build
```

The API is at `http://localhost:8080`; interactive documentation is at `/swagger-ui.html`. Configure credentials and storage through the environment variables documented in `application.yml`.

## Development administrator

On startup, the default development configuration creates this administrator when the account does not already exist:

- Email: `admin@deepshield.io`
- Password: `Admin@123`

Override these through `BOOTSTRAP_ADMIN_EMAIL` and `BOOTSTRAP_ADMIN_PASSWORD`, or set `BOOTSTRAP_ADMIN_ENABLED=false` outside local development. Do not use the default password in a deployed environment.

## Data model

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

The FastAPI service must expose `POST /api/analyze`, accept multipart `videoFile`, and return the response described in the project specification.
