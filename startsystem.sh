#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
FRONTEND_DIR="$ROOT/DeepShield Frontend Implementation"
BACKEND_DIR="$ROOT/deepshield-backend"

frontend_runner=""
backend_runner=""

if command -v npm >/dev/null 2>&1; then
  frontend_runner="npm run dev"
elif command -v pnpm >/dev/null 2>&1; then
  frontend_runner="pnpm dev"
else
  echo "Error: Node package manager not found. Install npm or pnpm to start the frontend." >&2
  exit 1
fi

if command -v mvn >/dev/null 2>&1; then
  backend_runner="mvn spring-boot:run"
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

# Kill any stale processes on the ports we need before starting
echo "Clearing ports 8080 and 8443..."
lsof -ti :8080 | xargs kill -9 2>/dev/null || true
lsof -ti :8443 | xargs kill -9 2>/dev/null || true
sleep 1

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

cleanup() {
  printf "\nStopping frontend and backend...\n"
  if [ "$frontend_pid" -ne 0 ]; then
    kill "$frontend_pid" 2>/dev/null || true
  fi
  if [ "$backend_pid" -ne 0 ]; then
    kill "$backend_pid" 2>/dev/null || true
  fi
  wait 2>/dev/null || true
}

trap 'cleanup; exit 0' SIGINT SIGTERM

echo "Starting backend in '$BACKEND_DIR'..."
bash -lc "cd \"$BACKEND_DIR\" && $backend_runner" &
backend_pid=$!

echo "Starting frontend in '$FRONTEND_DIR'..."
bash -lc "cd \"$FRONTEND_DIR\" && $frontend_runner" &
frontend_pid=$!

wait
