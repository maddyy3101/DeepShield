#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
FRONTEND_DIR="$ROOT/DeepShield Frontend Implementation"
BACKEND_DIR="$ROOT/deepshield-backend"
INFERENCE_DIR="$ROOT/deepshield-inference"
LOG_DIR="$ROOT/.tmp/logs"
BACKEND_LOG="$LOG_DIR/backend.log"
FRONTEND_LOG="$LOG_DIR/frontend.log"
INFERENCE_LOG="$LOG_DIR/inference.log"
# The backend's default VIDEO_DIR is relative to BACKEND_DIR. Mirror that
# resolution here so cleanup affects exactly the same files the backend writes.
if [[ -n "${VIDEO_DIR:-}" && "${VIDEO_DIR}" = /* ]]; then
  RUNTIME_VIDEO_DIR="$VIDEO_DIR"
elif [[ -n "${VIDEO_DIR:-}" ]]; then
  RUNTIME_VIDEO_DIR="$BACKEND_DIR/$VIDEO_DIR"
else
  RUNTIME_VIDEO_DIR="$BACKEND_DIR/uploads/videos"
fi

mkdir -p "$ROOT/.tmp" "$LOG_DIR"
export TMPDIR="$ROOT/.tmp"

pick_backend_port() {
  local candidate="${BACKEND_PORT:-${SERVER_PORT:-8080}}"
  if [[ "$candidate" != "8080" ]]; then
    echo "$candidate"
    return 0
  fi

  if ! lsof -iTCP:8080 -sTCP:LISTEN >/dev/null 2>&1; then
    echo "8080"
    return 0
  fi

  echo "18080"
}

kill_port_processes() {
  local port="$1"
  local pids
  pids="$(lsof -ti tcp:"$port" 2>/dev/null || true)"
  if [[ -n "$pids" ]]; then
    echo "$pids" | xargs kill -9 2>/dev/null || true
  fi
}

cleanup_uploaded_videos() {
  if [[ ! -d "$RUNTIME_VIDEO_DIR" ]]; then
    return 0
  fi

  local count
  count="$(find "$RUNTIME_VIDEO_DIR" -type f -print | wc -l | tr -d '[:space:]')"
  if [[ "$count" -gt 0 ]]; then
    # VideoService writes uploaded evidence as regular files in this directory.
    # Do not remove the directory itself: that keeps the configured storage
    # location ready for the next runtime and avoids touching reports/heatmaps.
    find "$RUNTIME_VIDEO_DIR" -type f -delete
    echo "Removed $count uploaded video file(s)."
  fi
}

cleanup() {
  echo "Stopping services..."
  if [[ -n "${backend_pid:-}" ]] && kill -0 "$backend_pid" 2>/dev/null; then
    pkill -P "$backend_pid" 2>/dev/null || true
    kill -9 "$backend_pid" 2>/dev/null || true
  fi
  if [[ -n "${frontend_pid:-}" ]] && kill -0 "$frontend_pid" 2>/dev/null; then
    pkill -P "$frontend_pid" 2>/dev/null || true
    kill -9 "$frontend_pid" 2>/dev/null || true
  fi
  if [[ -n "${inference_pid:-}" ]] && kill -0 "$inference_pid" 2>/dev/null; then
    pkill -P "$inference_pid" 2>/dev/null || true
    kill -9 "$inference_pid" 2>/dev/null || true
  fi
  kill_port_processes 8080
  kill_port_processes 8443
  kill_port_processes 8000
  kill_port_processes "${backend_port:-8080}"
  kill_port_processes "${frontend_port:-8443}"
  kill_port_processes "${inference_port:-8000}"
  : >"${BACKEND_LOG:-$LOG_DIR/backend.log}"
  : >"${FRONTEND_LOG:-$LOG_DIR/frontend.log}"
  : >"${INFERENCE_LOG:-$LOG_DIR/inference.log}"
  cleanup_uploaded_videos
  echo "Runtime logs reset."
}

wait_for_http() {
  local name="$1"
  local url="$2"
  local timeout="${3:-60}"
  local start_time
  start_time="$(date +%s)"

  while true; do
    if curl -fsS "$url" >/dev/null 2>&1; then
      echo "$name OK"
      return 0
    fi

    if (( $(date +%s) - start_time >= timeout )); then
      echo "$name FAILED"
      return 1
    fi

    sleep 1
  done
}

backend_port="$(pick_backend_port)"
frontend_port="${FRONTEND_PORT:-8443}"
inference_port="${INFERENCE_PORT:-8000}"
export BACKEND_PORT="$backend_port"
export SERVER_PORT="$backend_port"
export VITE_API_BASE_URL="${VITE_API_BASE_URL:-/}"
export VITE_BACKEND_URL="${VITE_BACKEND_URL:-http://localhost:${backend_port}}"
export VITE_USE_MOCK_API="${VITE_USE_MOCK_API:-false}"
export VITE_PORT="$frontend_port"
export INFERENCE_URL="${INFERENCE_URL:-http://localhost:${inference_port}}"
export INFERENCE_HEATMAP_DIR="${INFERENCE_HEATMAP_DIR:-${HEATMAP_DIR:-$INFERENCE_DIR/heatmaps}}"
export HEATMAP_DIR="${HEATMAP_DIR:-$INFERENCE_HEATMAP_DIR}"

frontend_runner=""
backend_runner=""
inference_runner=""

if command -v npm >/dev/null 2>&1; then
  frontend_runner="npm run dev"
elif command -v pnpm >/dev/null 2>&1; then
  frontend_runner="pnpm dev"
else
  echo "Error: Node package manager not found. Install npm or pnpm to start the frontend." >&2
  exit 1
fi

if command -v mvn >/dev/null 2>&1; then
  # Compile into a fresh runtime directory so the launcher cannot reuse stale IDE bytecode.
  if ! backend_build_dir="$(mktemp -d "$ROOT/.tmp/backend-build.XXXXXXXX")"; then
    echo "Error: could not create the backend build directory."
    exit 1
  fi
  printf -v backend_runner 'mvn -Ddeepshield.build.directory=%q spring-boot:run' "$backend_build_dir"
elif command -v docker-compose >/dev/null 2>&1; then
  backend_runner="docker-compose up --build"
elif command -v docker >/dev/null 2>&1 && docker compose version >/dev/null 2>&1; then
  backend_runner="docker compose up --build"
else
  echo "Error: Maven or Docker Compose is required to start the backend." >&2
  exit 1
fi

if [ ! -d "$FRONTEND_DIR" ]; then
  echo "Error: frontend directory not found: $FRONTEND_DIR" >&2
  exit 1
fi

if [ ! -d "$BACKEND_DIR" ]; then
  echo "Error: backend directory not found: $BACKEND_DIR" >&2
  exit 1
fi

if [ ! -d "$INFERENCE_DIR" ]; then
  echo "Error: inference directory not found: $INFERENCE_DIR" >&2
  exit 1
fi

if [ -x "$INFERENCE_DIR/.venv/bin/uvicorn" ]; then
  inference_runner=".venv/bin/uvicorn"
elif command -v uvicorn >/dev/null 2>&1; then
  inference_runner="uvicorn"
else
  echo "Error: inference dependencies are missing. Run: cd deepshield-inference && python3.11 -m venv .venv && .venv/bin/pip install -r requirements.txt" >&2
  exit 1
fi

trap 'cleanup; exit 0' SIGINT SIGTERM

reset_logs() {
  : >"${BACKEND_LOG:-$LOG_DIR/backend.log}"
  : >"${FRONTEND_LOG:-$LOG_DIR/frontend.log}"
  : >"${INFERENCE_LOG:-$LOG_DIR/inference.log}"
}

reset_logs

# Kill any stale processes on the ports we need before starting
kill_port_processes 8080
kill_port_processes 8443
kill_port_processes 8000
kill_port_processes "$backend_port"
kill_port_processes "$frontend_port"
kill_port_processes "$inference_port"

if [ ! -d "$FRONTEND_DIR/node_modules" ]; then
  echo "Installing frontend dependencies in '$FRONTEND_DIR'..."
  if command -v npm >/dev/null 2>&1; then
    npm install --prefix "$FRONTEND_DIR"
  else
    pnpm install --prefix "$FRONTEND_DIR"
  fi
fi

cd "$ROOT"

frontend_pid=0
backend_pid=0
inference_pid=0

echo "Starting backend on port ${backend_port}"
# Export inside the child shell. Prefixing a command held in a variable does
# not create a shell assignment after expansion, so the previous version
# silently ignored SERVER_PORT and caused the health check to probe the wrong
# backend port.
bash -lc "cd \"$BACKEND_DIR\" && export SERVER_PORT=\"$backend_port\" && $backend_runner" >"$BACKEND_LOG" 2>&1 &
backend_pid=$!

echo "Starting inference service on port ${inference_port}"
bash -lc 'cd "$1" && exec "$2" app.main:app --host "${INFERENCE_HOST:-0.0.0.0}" --port "$3"' \
  bash "$INFERENCE_DIR" "$inference_runner" "$inference_port" >"$INFERENCE_LOG" 2>&1 &
inference_pid=$!

echo "Starting frontend on port ${frontend_port}"
bash -lc "cd \"$FRONTEND_DIR\" && export VITE_PORT=\"$frontend_port\" && $frontend_runner" >"$FRONTEND_LOG" 2>&1 &
frontend_pid=$!

if ! wait_for_http "Backend" "http://localhost:${backend_port}/actuator/health" 90; then
  echo "Backend failed to become healthy. See $BACKEND_LOG"
  cleanup
  exit 1
fi

if ! wait_for_http "Inference service" "http://localhost:${inference_port}/health" 180; then
  echo "Inference service failed to become healthy. See $INFERENCE_LOG"
  cleanup
  exit 1
fi

if ! wait_for_http "Frontend" "http://localhost:${frontend_port}/" 90; then
  echo "Frontend failed to become healthy. See $FRONTEND_LOG"
  cleanup
  exit 1
fi

echo "All OK"
echo "Frontend: http://localhost:${frontend_port}"
echo "Backend: http://localhost:${backend_port}"
echo "Inference: http://localhost:${inference_port}"

wait "$backend_pid" "$frontend_pid" "$inference_pid"
