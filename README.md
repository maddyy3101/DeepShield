# DeepShield

DeepShield is a full-stack deepfake-forensics application. Investigators upload video evidence, the Spring Boot API delegates inference to the local FastAPI model service, and the result includes a DFDC classifier verdict, Grad-CAM heatmaps, frame scores, artifact signals, and a PDF report.

## Architecture

```text
React/Vite frontend :8443
          │ REST API
Spring Boot backend :8080 (or an available fallback port)
          │ multipart HTTP
FastAPI inference   :8000
          │
  DFDC EfficientNet-B7 checkpoint + Grad-CAM assets
```

| Layer | Technologies |
|---|---|
| Frontend | React 19, TypeScript, Vite 8, Tailwind CSS 4, Zustand, Axios |
| Backend | Spring Boot 3.3, Java 21+, Spring Security/JWT, JPA, Maven |
| Inference | Python 3.11, FastAPI, PyTorch, timm, MTCNN, Decord/FFmpeg |
| Local database | H2 in-memory by default; configure an external database for persistence |

## End-to-end request flow

The normal investigator workflow is intentionally synchronous from the browser's point of view while the UI polls inference progress:

```text
1. User registers/logs in
2. Browser stores access + refresh tokens in sessionStorage
3. User selects a video and uploads it to Spring Boot
4. Spring validates the extension, hashes the bytes, stores the file, and creates a video record
5. Browser creates a request ID and polls /api/videos/{id}/progress?requestId={requestId}
6. Browser asks Spring to analyze the stored video
7. Spring sends the file to FastAPI as multipart field videoFile
8. FastAPI samples frames, detects faces, runs DFDC inference, and renders Grad-CAM assets
9. FastAPI returns verdict, frame scores, heatmap paths, artifacts, and metrics
10. Spring persists the analysis, artifacts, heatmap metadata, status, and audit event
11. Spring returns the saved analysis response
12. Browser navigates to the report and requests its images from the authenticated backend
```

### 1. Authentication

`POST /api/auth/register` accepts `INVESTIGATOR` and `ANALYST`, hashes the password, and returns an access token plus refresh token. An omitted role defaults to `INVESTIGATOR`. Supplying `ADMIN` or an unknown role returns HTTP `400`. The bootstrap configuration creates the admin account.

`POST /api/auth/login` validates the email, password, and active status. Successful logins create an audit entry. The frontend attaches the access token to every API request. If a request receives `401`, the Axios interceptor attempts one refresh using the refresh token; if refresh fails, the browser clears the session and redirects to login.

Access tokens expire after 15 minutes. Refresh tokens expire after seven days and rotate on each refresh. The client stores both replacement tokens. Reuse of a revoked refresh token revokes the account's other refresh tokens, as does changing or resetting the password. Logout revokes the presented refresh token. Password reset tokens expire after one hour, and the local flow stores them in the database pending email delivery.

### 2. Upload

The frontend sends `multipart/form-data` with field name `file` to `/api/videos/upload`. The backend:

- rejects empty files;
- accepts only `mp4`, `avi`, `mov`, and `mkv` extensions;
- computes a SHA-256 hash;
- rejects duplicate hashes;
- stores the file under `VIDEO_DIR/<sha256><extension>`;
- associates it with the authenticated user;
- creates an audit event;
- returns the video ID used by the analysis request.

The upload progress callback represents browser-to-backend transfer progress. It is separate from model-analysis progress.

### 3. Analysis request and progress

The browser generates a UUID request ID and passes it as `X-Inference-Request-Id` to `POST /api/videos/{id}/analyze`. Spring forwards that same value to FastAPI. FastAPI stores progress in an in-memory map and updates it at these stages:

| Approx. percent | Stage |
|---:|---|
| 1 | Receiving upload inside FastAPI |
| 10 | Extracting frames |
| 30 | Detecting faces |
| 45 | Computing frequency features |
| 60 | Running DFDC classifier |
| 80 | Generating Grad-CAM heatmaps |
| 95 | Compiling result |
| 100 | Complete or Failed |

The frontend polls `GET /api/videos/{id}/progress?requestId={requestId}` every 500 ms while analysis is running. The backend checks case access and forwards the request with its case-scoped ID. A typical response looks like this.

```json
{"percent": 80, "stage": "Generating Grad-CAM heatmaps"}
```

The progress map is process-local and is not a durable job queue. Restarting FastAPI removes historical progress entries.

### 4. Backend orchestration and persistence

`AnalysisService` marks the video `PROCESSING`, calls `InferenceClient`, and uses a five-minute read timeout. The client retries according to the configured retry count. On success, the backend:

1. converts the model verdict to `REAL` or `FAKE`;
2. records confidence, processing time, model version, and serialized metrics;
3. stores one `Artifact` row for each returned artifact key;
4. stores one `Heatmap` row per returned image path;
5. stores the frame score in the heatmap description as JSON, for example `{"score":0.992}`;
6. marks the video `COMPLETED`;
7. records an `ANALYSIS` audit event;
8. returns the saved analysis through the response mappers.

If inference fails, the video is marked `FAILED`, the exception is propagated, and no mock result is created. The global exception handler maps known failures to a useful HTTP response and logs unexpected stack traces to the backend log.

### 5. Report and frame views

The report page reads `/api/videos/{id}/analysis` and renders:

- the binary verdict and confidence gauge;
- model version and processing time;
- manipulation attribution based on the highest detected artifact signal;
- all artifact cards, including clean signals;
- Grad-CAM heatmap overlay and split-slider views;
- links to frame-by-frame analysis and PDF generation.

The frame page reads saved frame scores and loads heatmaps and original crops through `GET /api/analysis/{analysisId}/heatmaps/{index}`. The index starts at zero and follows the `heatmaps` array in the analysis response. Add `?original=true` for the matching original crop.

### Downloading and verifying PDF reports

Select **Download PDF report** on either report page after a video or photo analysis completes.
The authenticated endpoint is `GET /api/reports/{analysisId}/pdf`. Use the `id` returned by
`GET /api/videos/{videoId}/analysis`. An unknown analysis ID returns 404.

The A4 report includes the verdict and model confidence, the evidence file's SHA-256 and metadata,
recorded technical parameters, selected frame or face scores, and up to eight Grad-CAM overlays.
Video reports include auxiliary visual indicators. The report also includes methodology and
limitations, the case audit history as of generation, and a review block for an examiner.
The verdict is a model estimate. The PDF is unsigned.

The first download stores `report-<analysisId>.pdf` under `app.storage.report-dir`
(`REPORT_DIR`, default `./uploads/reports`) and records its generation time, SHA-256, and byte count
in the database. Later downloads return the same bytes while the stored file passes verification.
The next download regenerates a missing or damaged file.

| Response header | Value |
| --- | --- |
| `Content-Type` | `application/pdf` |
| `Content-Length` | PDF size in bytes |
| `Content-Disposition` | `attachment; filename="DeepShield-Report-<short-id>-<yyyyMMdd>.pdf"`, using the UTC generation date |
| `Cache-Control` | `no-store` |
| `X-Content-Type-Options` | `nosniff` |
| `X-Report-SHA256` | Hexadecimal SHA-256 of the downloaded PDF |

Compare the first column from `sha256sum file.pdf` (or `shasum -a 256 file.pdf` on macOS) with
the `X-Report-SHA256` response header. The SHA-256 printed inside the report identifies the
uploaded evidence file.

## Quick start

### Prerequisites

- Java 21 or newer
- Maven 3.9 or newer
- Node.js 20.19+ (or Node.js 22.12+) and npm
- Python 3.11
- FFmpeg available on `PATH`
- macOS users: the inference service can use Apple MPS when available; CPU inference is supported

### One-command startup

```bash
./startsystem.sh
```

The launcher starts all three services concurrently, installs frontend packages when needed, waits for health checks, and stops child services when you press `Ctrl+C`.

| Service | URL |
|---|---|
| Frontend | http://localhost:8443 |
| Backend API | http://localhost:8080 (or the port printed by the launcher) |
| Inference API | http://localhost:8000 |
| Backend health | `/actuator/health` |
| Inference health | `/health` |
| Swagger UI | `/swagger-ui.html` on the backend URL in the default profile |

If port 8080 is already occupied, `startsystem.sh` uses an available fallback backend port and automatically points the frontend proxy at it. Runtime logs are written to `.tmp/logs/`.

### Manual startup

Install and start inference first:

```bash
cd deepshield-inference
python3.11 -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
uvicorn app.main:app --host "${INFERENCE_HOST:-127.0.0.1}" --port 8000
```

Then start the backend:

```bash
cd deepshield-backend
INFERENCE_URL=http://localhost:8000 mvn spring-boot:run
```

Finally start the frontend in another terminal:

```bash
cd "DeepShield Frontend Implementation"
npm install
VITE_API_BASE_URL=/ VITE_BACKEND_URL=http://localhost:8080 npm run dev
```

See [`deepshield-inference/README.md`](deepshield-inference/README.md) for the DFDC checkpoint setup.

## Model and inference behavior

The intended checkpoint is:

```text
deepshield-inference/weights/final_999_DeepFakeClassifier_tf_efficientnet_b7_ns_0_23
```

It is loaded from the Seferbekov DFDC solution checkpoint. When present, the trained DFDC EfficientNet-B7 classifier head supplies the binary REAL/FAKE prediction and per-frame manipulation scores. Grad-CAM overlays and the matching original face crops are generated under `deepshield-inference/heatmaps/` and served at `/heatmaps/...`.

The frequency, temporal, and named artifact branches are not trained classifiers in this repository. Their displayed values are deterministic visual signals derived from the analyzed frames and are labeled as signal scores in the UI. They must not be represented as independently validated artifact-classifier confidence until those heads are trained and evaluated.

There is no mock-analysis fallback in the backend. If inference is unavailable or cannot decode a file, the analysis request fails and the backend logs the underlying exception.

Video uploads support `.mp4`, `.avi`, `.mov`, and `.mkv` with a default 2 GB limit. Photo uploads support JPG (`.jpg`, `.jpeg`) and PNG (`.png`) up to 50 MB and 50 megapixels.

### Photo detection

Upload photos through the existing backend route `POST /api/videos/upload` using multipart field `file`. The upload and media responses include `mediaType` (`IMAGE` or `VIDEO`). The backend sends images to inference at `POST /api/analyze-image` using multipart field `imageFile`. Its response carries the verdict, confidence, per-face fake probabilities and Grad-CAM image paths. `GET /health` exposes `dfdcHeadLoaded` so callers can confirm the trained head is available.

Photo detection uses the pretrained DFDC face classifier and Grad-CAM. The highest face score determines the verdict across up to five eligible faces, ordered by face size. The on-screen photo report includes lighting, face-edge contrast, and high-frequency detail measured from the analyzed face crops. These visual measurements are separate from the classifier verdict. Blink and head-pose changes require a video sequence. Opening an older photo report calculates and saves missing measurements from the stored upload while keeping the original verdict and heatmaps. If the metrics endpoint is unavailable, the report can display measurements calculated in the browser from the saved original crops. The backend and inference service are used to save those measurements. The PDF focuses its photo findings on per-face scores and available visual evidence.

| Inference setting | Default | Purpose |
| --- | --- | --- |
| `IMAGE_FAKE_THRESHOLD` | `0.5` | Minimum fake probability for a FAKE verdict |
| `IMAGE_INPUT_SIZE` | `224` | Width and height of the classifier's face input |
| `MIN_FACE_PX` | `48` | Minimum short side of a detected face, in original image pixels |

Run the inference tests in the Python 3.11 virtual environment, and run the backend and frontend checks from their project directories.

```bash
# deepshield-inference/
python -m pip install -r requirements-dev.txt
python -m pytest

# deepshield-backend/
mvn -q test

# DeepShield Frontend Implementation/
VITE_USE_MOCK_API=false npm run build
npx tsc --noEmit
```

### Evaluating photo detection

Place labeled photos in the ignored `deepshield-inference/eval_images/` directory.

```text
eval_images/
  real/
  manipulated/
  generated/
```

From `deepshield-inference/`, run the evaluator with the same DFDC checkpoint used by the service. It writes per-file scores and skipped-file reasons to CSV and prints metrics for scored photos and the number of skipped photos.

```bash
for size in 224 380; do
  for threshold in 0.3 0.5 0.7; do
    IMAGE_INPUT_SIZE="$size" IMAGE_FAKE_THRESHOLD="$threshold" \
      python scripts/eval_images.py eval_images --output "eval_images/results-${size}-${threshold}.csv"
  done
done
```

### Inference internals

FastAPI creates one `VideoPipeline` at application startup:

1. Selects `cuda`, then Apple `mps`, then CPU.
2. Loads the EfficientNet-B7 DFDC checkpoint.
3. Creates an MTCNN detector on CPU.
4. Uses 224×224 normalized RGB face crops.
5. Samples at most eight evenly stepped video frames for local inference cost control.
6. Chooses the largest valid detected face per sampled frame and adds a 20% crop margin.
7. Computes high-frequency DCT energy from 8×8 blocks.
8. Runs the trained DFDC spatial classifier head for each crop.
9. Averages frame fake logits for the final binary verdict.
10. Converts each frame logit through sigmoid to obtain the persisted frame score.
11. Selects up to five highest-scoring frames for Grad-CAM.
12. Backpropagates the fake logit through `conv_head` and saves an overlay plus original face crop for each selected frame.

The returned `metrics` map includes `framesAnalyzed`, `facesDetected`, `backboneSource`, `binaryHeadSource`, `artifactScores`, `frameScores`, `modelSignal`, and `headsUntrained`. These fields are useful for audit/debugging and should be retained with exported evidence.

### Artifact signal semantics

The named artifacts currently use deterministic signals rather than separately trained classifiers:

| Signal | Current source |
|---|---|
| Lighting | Mean luminance deviation of analyzed crops |
| Face blending | Weighted high-frequency and temporal variation signal |
| Eye blink | Variation across frame model scores |
| Head pose | Luminance variation across analyzed crops |
| Frequency/FFT | Normalized DCT high-frequency energy |

These signals are useful for UI explanation and triage, but are not a substitute for a validated artifact-classification model. The trained DFDC binary score is the authoritative model output currently available.

## Configuration

The backend and inference service read these environment variables at startup. Defaults are for local development.

| Variable | Default | Purpose |
|---|---|---|
| `SERVER_PORT` | `8080` | Backend HTTP port |
| `INFERENCE_URL` | `http://localhost:8000` | FastAPI service URL |
| `INFERENCE_API_KEY` | Unset | Shared backend and inference key sent as `X-Internal-Key` on analysis, metrics, and progress |
| `INFERENCE_HOST` | `0.0.0.0` in the launcher and container | Inference bind address. Bind to a private interface in production |
| `INFERENCE_CORS_ORIGINS` | `http://localhost:8443` | Comma-separated browser origins allowed by FastAPI |
| `INFERENCE_HEATMAP_DIR` | Inference service's `heatmaps/` directory | Where inference writes PNGs |
| `VITE_BACKEND_URL` | `http://localhost:8080` | Vite development proxy target |
| `VITE_PORT` | `8443` | Frontend development port |
| `DB_URL` | H2 in-memory | JDBC URL |
| `DB_USERNAME` / `DB_PASSWORD` | `sa` / empty | Database credentials |
| `JWT_SECRET` | Temporary signing key with no active profile | Signing secret of at least 32 UTF-8 bytes. Required with an active Spring profile |
| `MAX_UPLOAD_SIZE` | `2GB` | Multipart upload limit |
| `VIDEO_DIR` | `./uploads/videos` | Stored video files |
| `REPORT_DIR` | `./uploads/reports` | Generated PDFs |
| `HEATMAP_DIR` | `../deepshield-inference/heatmaps` when run from `deepshield-backend/` | Backend path to the same storage as `INFERENCE_HEATMAP_DIR` |
| `BOOTSTRAP_ADMIN_ENABLED` | `true` | Run bootstrap admin creation |
| `BOOTSTRAP_ADMIN_EMAIL` | `admin@deepshield.io` | Bootstrap admin email |
| `BOOTSTRAP_ADMIN_PASSWORD` | `Admin@123` in the default profile | Enabled bootstrap requires a nonblank, non-default password with an active profile |
| `CORS_ORIGINS` | `http://localhost:8443,http://localhost:5173,http://localhost:3000` | Explicit backend CORS allowlist |
| `CORS_ALLOW_LOCALHOST` (`app.cors.allow-localhost`) | `true` in the default profile, `false` in `local-postgres` | Add browser origins on localhost and 127.0.0.1 beyond the explicit allowlist |
| `RATE_LIMIT_REQUESTS_PER_MINUTE` (`app.rate-limit.requests-per-minute`) | `20` | Per-IP, per-path limit for login, refresh, logout, and uploads |
| `RATE_LIMIT_SENSITIVE_REQUESTS_PER_MINUTE` (`app.rate-limit.sensitive-requests-per-minute`) | `5` | Per-IP registration and password reset limits, plus a per-IP, per-email login limit |

Additional launcher variables:

| Variable | Default | Purpose |
|---|---|---|
| `BACKEND_PORT` | `SERVER_PORT` or `8080` | Preferred backend port |
| `FRONTEND_PORT` | `8443` | Frontend port used by `startsystem.sh` |
| `INFERENCE_PORT` | `8000` | Inference port used by `startsystem.sh` |
| `VITE_USE_MOCK_API` | `false` | Must remain false for real backend calls |

Restart Vite after changing `VITE_API_BASE_URL`, `VITE_BACKEND_URL`, or `VITE_PORT`.

The default H2 database uses `create-drop`, so local users and analysis records are reset when the backend stops. With no profile and no `JWT_SECRET`, the backend logs a warning and generates an in-memory key. Tokens signed with that key expire on restart. The backend also warns when the public demo password is enabled. Set the same `INFERENCE_API_KEY` on both services to require it on inference requests. When the key is absent, both services warn and inference compute routes accept requests from reachable clients. Use a private shared volume for image storage if the services run in separate containers.

Rate limits use the servlet remote address. Behind a reverse proxy, configure `server.forward-headers-strategy` deliberately and have the trusted proxy strip client-supplied forwarding headers before setting its own.

## API overview

Protected endpoints require `Authorization: Bearer <access-token>`. Missing, expired, or invalid authentication returns `401`. A role denial returns `403`. Both responses include `timestamp` and `message`. Invalid login credentials return `400`.

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/api/auth/register` | Register an investigator/analyst |
| POST | `/api/auth/login` | Log in and obtain JWT tokens |
| POST | `/api/auth/refresh` | Rotate an access and refresh token pair |
| POST | `/api/auth/logout` | Revoke `{ "refreshToken": "…" }`. Unknown and already revoked tokens also return `200` |
| POST | `/api/auth/forgot-password` | Request a password reset |
| POST | `/api/auth/reset-password` | Complete a password reset |
| GET | `/api/auth/profile` | Current user profile (auth service endpoint) |
| GET | `/api/users/me` | Current user profile |
| PUT | `/api/users/me` | Update profile |
| PUT | `/api/users/change-password` | Change password |
| POST | `/api/videos/upload` | Upload evidence (`file` multipart field) |
| GET | `/api/videos` | List the current user's video and photo evidence |
| GET | `/api/videos/{id}` | Get evidence metadata, including `mediaType` |
| POST | `/api/videos/{id}/analyze` | Run real inference; accepts `X-Inference-Request-Id` |
| GET | `/api/videos/{id}/progress?requestId=…` | Poll analysis progress with the same request ID |
| GET | `/api/videos/{id}/analysis` | Retrieve the saved analysis |
| DELETE | `/api/videos/{id}` | Delete a video |
| GET | `/api/reports/{analysisId}/pdf` | Download the PDF report |
| GET | `/api/analysis/{analysisId}/heatmaps/{index}` | Load an overlay PNG. Set `original=true` for the original crop |
| GET | `/api/admin/dashboard` | Admin dashboard statistics |
| GET | `/api/admin/videos` | Admin video list |
| GET | `/api/admin/audit-log` | Admin audit history |

The inference service accepts `X-Internal-Key` on its compute and progress endpoints when a key is configured. `/health` remains public.

| Method | Endpoint | Purpose |
|---|---|---|
| GET | `/health` | Model version and `dfdcHeadLoaded` |
| GET | `/api/progress/{requestId}` | Analysis progress |
| POST | `/api/analyze` | Video inference (`videoFile` multipart field) |
| POST | `/api/analyze-image` | Photo inference (`imageFile` multipart field) |
| POST | `/api/image-metrics` | Photo measurements (`imageFile` multipart field) |

### Example API sequence

Register and save the returned access token:

```bash
curl -X POST http://localhost:8080/api/auth/register \
  -H 'Content-Type: application/json' \
  -d '{"name":"Investigator","email":"investigator@example.com","password":"password123","role":"INVESTIGATOR"}'
```

Upload evidence:

```bash
curl -X POST http://localhost:8080/api/videos/upload \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  -F 'file=@sample.mp4'
```

Start analysis:

```bash
curl -X POST http://localhost:8080/api/videos/$VIDEO_ID/analyze \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  -H "X-Inference-Request-Id: $REQUEST_ID"
```

Poll progress through the backend using the request ID from the analysis call.

```bash
curl -G "http://localhost:8080/api/videos/$VIDEO_ID/progress" \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  --data-urlencode "requestId=$REQUEST_ID"
```

The analysis response includes `videoId`, `prediction`, `confidence`, `processingTime`, `modelVersion`, `artifacts`, and `heatmaps`. The backend response intentionally returns persisted heatmap metadata rather than embedding image bytes.

## Roles

| Capability | ADMIN | INVESTIGATOR | ANALYST |
|---|:---:|:---:|:---:|
| Upload video | Yes | Yes | Yes |
| Trigger analysis | Yes | Yes | Yes |
| Delete video | Yes | Yes | No |
| Admin dashboard/users/audit | Yes | No | No |

Case routes, analysis progress, PDFs, and report images are accessible to the uploader or an administrator. A case request from a different user with the required role returns `404`. Deleted cases return `404` on case and report routes. `/api/videos` lists the caller's cases. The admin listing exposes cases across accounts.

## Persistence model

The principal entities and relationships are:

```text
User 1 ── * Video 1 ── 0..1 AnalysisResult
AnalysisResult 1 ── * Artifact
AnalysisResult 1 ── * Heatmap
User 1 ── * RefreshToken
User 1 ── * PasswordResetToken
User 1 ── * AuditLog
```

`Video.fileHash` is unique and prevents duplicate evidence uploads. `AnalysisResult` is one-to-one with a video. Artifacts store type, detected state, signal score, and remarks. Heatmaps store frame number, inference-relative image path, and serialized frame score description. Audit events record login, upload, analysis, delete, and report-download activity.

The `local-postgres` profile enables Flyway and uses Hibernate `ddl-auto: validate`. It disables Swagger UI and OpenAPI docs. The migrations create the initial schema (V1), password reset tokens (V2), the text analysis metrics column (V3), the media type column (V4), and report integrity metadata (V5).

### Verify PostgreSQL on a fresh database

```bash
docker run --rm -d --name deepshield-postgres \
  -e POSTGRES_USER=deepshield -e POSTGRES_PASSWORD=deepshield \
  -e POSTGRES_DB=deepshield -p 127.0.0.1:5432:5432 postgres:16

cd deepshield-backend
export JWT_SECRET="$(openssl rand -hex 32)"
BOOTSTRAP_ADMIN_ENABLED=false mvn spring-boot:run -Dspring-boot.run.profiles=local-postgres
```

Use a stable signing secret across restarts and supply `BOOTSTRAP_ADMIN_PASSWORD` if bootstrap is enabled. Override `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD` for another PostgreSQL instance. A fresh startup applies V1–V5. From another terminal, inspect the migrated columns.

```bash
docker exec deepshield-postgres psql -U deepshield -d deepshield \
  -c '\d analysis_results' -c '\d videos'
```

## Frontend route map

| Route | Purpose |
|---|---|
| `/` | Public landing page |
| `/technology` | Architecture explanation |
| `/documentation` | Product documentation |
| `/faq` | Frequently asked questions |
| `/get-started` | Account-type selection |
| `/login` | Investigator/analyst login |
| `/login-individual` | Individual-user login |
| `/admin/login` | Administrator login |
| `/app/dashboard` | Investigator dashboard |
| `/app/new-analysis` | Investigator upload and analysis flow |
| `/app/cases` | Investigator case list |
| `/app/cases/:id` | Saved analysis report |
| `/app/cases/:id/frames` | Frame-by-frame heatmap analysis |
| `/app/profile` | Profile and password settings |
| `/individual/home` | Individual-user home |
| `/individual/analysis` | Individual upload and analysis flow |
| `/individual/reports` | Individual reports |
| `/admin/dashboard` | Administrator dashboard |
| `/admin/users` | User administration |
| `/admin/cases` | Cross-user case administration |
| `/admin/audit-log` | Audit history |

The investigator navigation always includes Dashboard, New Analysis, My Cases, and Profile. The New Analysis card and navigation link are intentionally available to investigators.

## Tests and builds

Backend tests:

```bash
cd deepshield-backend
mvn test
```

Frontend production build:

```bash
cd "DeepShield Frontend Implementation"
npm run build
```

Python syntax check:

```bash
cd deepshield-inference
.venv/bin/python -m compileall -q app
```

JaCoCo reports are generated at `deepshield-backend/target/site/jacoco/index.html`.

## Project structure

```text
Source Files/
├── DeepShield Frontend Implementation/  # React/Vite application
├── deepshield-backend/                  # Spring Boot API and persistence
├── deepshield-inference/                # FastAPI model service
├── startsystem.sh                       # Concurrent local launcher
└── README.md
```

## Troubleshooting

- **Analysis service unavailable:** confirm `curl http://localhost:8000/health`, inspect `.tmp/logs/inference.log`, and verify the uploaded file is a supported video format.
- **Unexpected server error:** inspect `.tmp/logs/backend.log`; unhandled backend exceptions are logged with their stack trace.
- **Broken heatmaps:** confirm `HEATMAP_DIR` points to the same directory as `INFERENCE_HEATMAP_DIR` and the backend can read the saved PNG files.
- **Frontend cannot reach the API:** check the printed backend port and set `VITE_BACKEND_URL` to that port before starting Vite.
- **Git sync failures:** verify the remote is `https://github.com/maddyy3101/DeepShield.git` and that DNS/network access to `github.com` is available.

### Diagnostic commands

```bash
# Check service health
curl http://localhost:8000/health
curl http://localhost:8080/actuator/health

# Inspect the most recent runtime messages
tail -n 100 .tmp/logs/inference.log
tail -n 100 .tmp/logs/backend.log
tail -n 100 .tmp/logs/frontend.log

# Confirm the real inference checkpoint is present
ls -lh deepshield-inference/weights/final_999_DeepFakeClassifier_tf_efficientnet_b7_ns_0_23

# Confirm the frontend is not using mock mode
echo "$VITE_USE_MOCK_API"
```

Common failure causes:

- **Port conflict:** use the URLs printed by `startsystem.sh`; the backend may use a fallback port.
- **HTTP 422 from inference:** the video could not be decoded or no face was found in sampled frames.
- **HTTP 503 from backend:** FastAPI is not reachable, the request timed out, or inference failed after retries.
- **HTTP 500 from backend:** inspect the stack trace in `.tmp/logs/backend.log`; do not replace the result with mock data.
- **Missing/broken image:** keep port 8000 reachable from the browser and verify the `heatmaps/<request-id>/...` asset exists.
- **No persistent cases after restart:** this is expected with the default H2 `create-drop` configuration.
- **Serif font in browser:** hard refresh after rebuilding; the frontend includes an explicit fallback for the Space Grotesk utility and system sans-serif fonts.
