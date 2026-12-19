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
5. Browser creates a request ID and starts polling /api/progress/{requestId}
6. Browser asks Spring to analyze the stored video
7. Spring sends the file to FastAPI as multipart field videoFile
8. FastAPI samples frames, detects faces, runs DFDC inference, and renders Grad-CAM assets
9. FastAPI returns verdict, frame scores, heatmap paths, artifacts, and metrics
10. Spring persists the analysis, artifacts, heatmap metadata, status, and audit event
11. Spring returns the saved analysis response
12. Browser navigates to the report and loads heatmaps directly from FastAPI
```

### 1. Authentication

`POST /api/auth/register` creates a user, assigns the requested role, hashes the password with the backend password encoder, and returns an access token plus refresh token. A missing or unrecognized registration role defaults to `INVESTIGATOR`.

`POST /api/auth/login` validates the email, password, and active status. Successful logins create an audit entry. The frontend attaches the access token to every API request. If a request receives `401`, the Axios interceptor attempts one refresh using the refresh token; if refresh fails, the browser clears the session and redirects to login.

Access tokens are JWTs. Refresh tokens are stored server-side, expire according to `app.jwt.refresh-expiration`, and are revoked when used. Password reset tokens are also stored server-side and expire after one hour. The local reset flow stores the token in the database; production deployments should connect this flow to an email provider.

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

The frontend polls `GET http://localhost:8000/api/progress/{requestId}` every 500 ms while the analysis request is running. A progress response has the shape:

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

The frame page never generates scores or images in the browser. It reads persisted heatmap rows, parses each saved frame score, and loads images from `VITE_INFERENCE_URL`. For a heatmap path ending in `frame_0037.png`, the matching original face crop is loaded from `frame_0037_original.png`.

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
| Swagger UI | `/swagger-ui.html` on the backend URL |

If port 8080 is already occupied, `startsystem.sh` uses an available fallback backend port and automatically points the frontend proxy at it. Runtime logs are written to `.tmp/logs/`.

### Manual startup

Install and start inference first:

```bash
cd deepshield-inference
python3.11 -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
uvicorn app.main:app --host 0.0.0.0 --port 8000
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
VITE_BACKEND_URL=http://localhost:8080 npm run dev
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

Backend settings are configured through environment variables. Defaults are suitable for local development.

| Variable | Default | Purpose |
|---|---|---|
| `SERVER_PORT` | `8080` | Backend HTTP port |
| `INFERENCE_URL` | `http://localhost:8000` | FastAPI service URL |
| `VITE_BACKEND_URL` | `http://localhost:8080` | Vite development proxy target |
| `VITE_PORT` | `8443` | Frontend development port |
| `DB_URL` | H2 in-memory | JDBC URL |
| `DB_USERNAME` / `DB_PASSWORD` | `sa` / empty | Database credentials |
| `JWT_SECRET` | development key | JWT signing secret; replace in production |
| `MAX_UPLOAD_SIZE` | `2GB` | Multipart upload limit |
| `VIDEO_DIR` | `./uploads/videos` | Stored video files |
| `REPORT_DIR` | `./uploads/reports` | Generated PDFs |
| `HEATMAP_DIR` | `./uploads/heatmaps` | Backend heatmap storage |
| `BOOTSTRAP_ADMIN_ENABLED` | `true` | Create the development admin account |
| `BOOTSTRAP_ADMIN_EMAIL` | `admin@deepshield.io` | Development admin email |
| `BOOTSTRAP_ADMIN_PASSWORD` | `Admin@123` | Development admin password |

Additional launcher variables:

| Variable | Default | Purpose |
|---|---|---|
| `BACKEND_PORT` | `SERVER_PORT` or `8080` | Preferred backend port |
| `FRONTEND_PORT` | `8443` | Frontend port used by `startsystem.sh` |
| `INFERENCE_PORT` | `8000` | Inference port used by `startsystem.sh` |
| `VITE_USE_MOCK_API` | `false` | Must remain false for real backend calls |

Frontend environment variables are read at Vite startup, not at browser runtime. Restart Vite after changing `VITE_BACKEND_URL`, `VITE_PORT`, or `VITE_INFERENCE_URL`.

The default H2 database uses `create-drop`, so local users and analysis records are reset when the backend stops. Use a persistent database and disable the bootstrap administrator outside development.

## API overview

All protected endpoints require `Authorization: Bearer <access-token>`.

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/api/auth/register` | Register an investigator/analyst |
| POST | `/api/auth/login` | Log in and obtain JWT tokens |
| POST | `/api/auth/refresh` | Refresh an access token |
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
| GET | `/api/videos/{id}/analysis` | Retrieve the saved analysis |
| DELETE | `/api/videos/{id}` | Delete a video |
| GET | `/api/reports/{analysisId}/pdf` | Download the PDF report |
| GET | `/api/admin/dashboard` | Admin dashboard statistics |
| GET | `/api/admin/videos` | Admin video list |
| GET | `/api/admin/audit-log` | Admin audit history |

The inference service exposes:

| Method | Endpoint | Purpose |
|---|---|---|
| GET | `/health` | Model/service health |
| GET | `/api/progress/{requestId}` | Analysis progress |
| POST | `/api/analyze` | Video inference (`videoFile` multipart field) |
| POST | `/api/analyze-image` | Photo inference (`imageFile` multipart field) |
| GET | `/health` | Model version and `dfdcHeadLoaded` |
| GET | `/heatmaps/{requestId}/{file}` | Generated overlay/original image |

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

Poll progress directly from FastAPI:

```bash
curl http://localhost:8000/api/progress/$REQUEST_ID
```

The analysis response includes `videoId`, `prediction`, `confidence`, `processingTime`, `modelVersion`, `artifacts`, and `heatmaps`. The backend response intentionally returns persisted heatmap metadata rather than embedding image bytes.

## Roles

| Capability | ADMIN | INVESTIGATOR | ANALYST |
|---|:---:|:---:|:---:|
| Upload video | Yes | Yes | Yes |
| Trigger analysis | Yes | Yes | Yes |
| Delete video | Yes | Yes | No |
| Admin dashboard/users/audit | Yes | No | No |

Role checks are enforced by Spring Security at the controller boundary. Ownership filtering is applied to normal user video lists; administrator endpoints expose cross-user data only to administrators.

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

The default H2 `create-drop` configuration is intentionally development-only. The backend currently has Flyway disabled in local configuration; persistent deployments need a real migration/database strategy before production use.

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
- **Broken heatmaps:** keep the inference service running and open the image URL from the `heatmapImages` response under `http://localhost:8000/heatmaps/...`.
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
