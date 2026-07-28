# Copilot instructions for DeepShield repository

Purpose: quick reference for Copilot-powered sessions so automated agents and assistants can work effectively here.

---

## Build, test, and lint commands

Backend (deepshield-backend, Java / Maven / Spring Boot):
- Build artifact: cd deepshield-backend && mvn clean package
- Run locally (dev): cd deepshield-backend && mvn spring-boot:run
- Run in containers: cd deepshield-backend && docker-compose up --build
- Tests (full): cd deepshield-backend && mvn test
- Run a single test: cd deepshield-backend && mvn -Dtest=MyTest test
  - (supporting method selection) cd deepshield-backend && mvn -Dtest=MyTest#testMethod test
- Coverage/reporting: Maven jacoco plugin runs during test phase (pom.xml)

Frontend ("DeepShield Frontend Implementation", React + Vite + Tailwind):
- Dev (preview server already provided by Figma Make): npm run dev  (Vite host)
  - Per AGENTS.md the Vite dev server may already be running on $PORT (default 8443).
- Build: npm run build
- Preview: npm run preview
- Format: npm run format (oxfmt)
- There is no test or lint script in package.json; add tests/linting if needed.

Helper script (root):
- startsystem.sh starts backend and frontend (installs frontend deps if needed), kills stale ports 8080/8443.

---

## High-level architecture (big picture)

- Frontend: React 19 + Vite 8 + TypeScript + Tailwind CSS v4. Entrypoints: `src/main.tsx` -> `src/App.tsx`. Uses Zustand for state, Axios for API calls. The frontend is treated as an immutable API consumer (see DeepShield_Backend_Integration_Master_Spec.md).

- Backend: Spring Boot 3 (Java 21). Key modules follow package layout (controller, service, repository, dto, entity, mapper, security, config, exception, util, integration). Main responsibilities:
  - Authentication & authorization (JWT, refresh tokens, role model: ADMIN/INVESTIGATOR/ANALYST).
  - Video upload/storage (video files and derived artifacts: heatmaps, reports).
  - Delegation to an external inference service (FastAPI) via configured `app.inference.base-url`.
  - Persistence: PostgreSQL (configured via application.yml), Flyway for migrations.
  - Reports: PDF generation (openpdf) and artifact storage.
  - API docs: OpenAPI/Swagger available at `/swagger-ui.html`.

- Integration contract: frontend ↔ backend contracts are authoritative. See DeepShield_Backend_Integration_Master_Spec.md for endpoint list and strict DTO rules.

---

## Key conventions and repository rules

- DTO parity: Backend DTOs must mirror the frontend structures exactly (field names, enums, and expected values). Do not rename or remove fields expected by the frontend.

- API contract (summary): The master spec lists all required endpoints (auth, users, videos, analysis, dashboard, reports, audit). Treat that file as the first source of truth when implementing/changing the backend API.

- Inference integration: The backend calls an inference server at `app.inference.base-url` (`application.yml` default http://localhost:8000). The inference endpoint expected by the spec: POST /api/analyze with multipart videoFile and the response described in the spec. The application.yml contains timeouts and retry settings—respect them.

- Environment-driven config: Important keys are in `deepshield-backend/src/main/resources/application.yml` (DB_URL, DB_USERNAME, DB_PASSWORD, JWT_SECRET, VIDEO_DIR, REPORT_DIR, INFERENCE_URL, SERVER_PORT, CORS_ORIGINS). Use environment variables in production.

- Storage layout: default storage dirs (relative to backend): ./uploads/videos, ./uploads/reports, ./uploads/heatmaps — keep paths consistent with application.yml.

- Security: Use roles exactly as described in the master spec; capability matrix is authoritative (who can upload/analyze/delete/admin).

- Do not change the frontend: The DeepShield_Backend_Integration_Master_Spec.md explicitly requires adapting the backend until the frontend works without modification. Avoid modifications to React, routing, Zustand, TypeScript, Tailwind, or UI.

- OpenAPI: The backend includes `openapi.yaml`. Use it when generating client models or verifying contracts.

- Dev server note: Frontend dev server may already be running (Figma Make). Do not rebind its port without checking the environment.

---

## Files and docs to consult first

- deepshield-backend/README.md — backend quick run notes and swagger info.
- DeepShield_Backend_Integration_Master_Spec.md — strict backend implementation rules and endpoint contract (READ THIS before changing APIs).
- deepshield-backend/pom.xml — build/test plugins, jacoco config, dependencies (MapStruct, Lombok, Spring Boot starters).
- deepshield-backend/src/main/resources/application.yml — runtime defaults and important env variables.
- DeepShield Frontend Implementation/AGENTS.md and CLAUDE.md — frontend-specific agent guidance (dev server, project structure, styling rules). These must be respected for UI compatibility.
- startsystem.sh — convenient dev helper to start both services and manage ports.

---

## Existing AI/assistant configs to incorporate

- DeepShield Frontend Implementation/AGENTS.md — frontend agent rules and the note that the Vite dev server may already be running (used by automated agents).
- DeepShield Frontend Implementation/CLAUDE.md — imported instructions for frontend work.
- DeepShield_Backend_Integration_Master_Spec.md — strict backend rules for any automated agent working on compatibility.
- deepshield-backend/openapi.yaml — API contract that helps automated clients.

When authoring automation prompts or generating code, reference those files and follow their rules exactly.

---

## Quick troubleshooting commands

- Check backend logs (when running with mvn): tail -f <app logs printed to console> or use docker logs when containerized.
- Start both services locally (convenience): from repo root ./startsystem.sh
- If ports conflict: ports used are 8080 (backend) and 8443 (frontend preview by Figma Make by default).

---

## Where to add more automation hints

- If adding test runners or linters, update this file with their commands and a small example to run a single test or a focused lint pass.
- If adding Playwright / end-to-end tests, add scripts in the frontend package.json and document the single-test invocation.

---

If changes to this file are requested, prefer small, surgical updates that reference the authoritative files listed above rather than rewriting the repository guidance.

Created by Copilot helper: summarized build/test commands, architecture, conventions, and locations of existing assistant configs.
