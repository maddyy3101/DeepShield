# DeepShield Backend

Spring Boot 3 / Java 21 orchestration API for deepfake forensic workflows. It stores videos and hashes, delegates detection to FastAPI, persists the result, and emits a PDF investigation report.

## Run

```bash
mvn clean package
docker-compose up --build
```

The API is at `http://localhost:8080`; interactive documentation is at `/swagger-ui.html`. Configure credentials and storage through the environment variables documented in `application.yml`. Create the first account with `POST /api/auth/register`, then use its bearer token for protected endpoints.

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
