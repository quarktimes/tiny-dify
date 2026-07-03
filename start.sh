#!/bin/bash
set -e

RED='\033[0;31m'; GREEN='\033[0;32m'; YELLOW='\033[1;33m'; NC='\033[0m'
info()  { echo -e "${GREEN}[INFO]${NC} $1"; }
warn()  { echo -e "${YELLOW}[WARN]${NC} $1"; }
error() { echo -e "${RED}[ERROR]${NC} $1"; exit 1; }

PROJECT_DIR="$(cd "$(dirname "$0")" && pwd)"
cd "$PROJECT_DIR"

cleanup() {
  if [ -n "$BACKEND_PID" ]; then
    kill "$BACKEND_PID" 2>/dev/null || true
  fi
  if [ -n "$FRONTEND_PID" ]; then
    kill "$FRONTEND_PID" 2>/dev/null || true
  fi
  rm -f backend.pid frontend.pid
}
trap cleanup EXIT

info "=== Dify Startup ==="

# ---- Check MySQL ----
info "Checking MySQL..."
if command -v mysql &>/dev/null; then
  mysql -u root -pAbcdef123456@168 -e "SELECT 1" &>/dev/null || error "MySQL connection failed"
else
  error "mysql client not found"
fi

# ---- Check Redis ----
info "Checking Redis..."
if command -v redis-cli &>/dev/null; then
  redis-cli ping &>/dev/null || error "Redis connection failed"
elif command -v docker &>/dev/null; then
  REDIS_CONTAINER=$(docker ps --filter "ancestor=redis" --format "{{.Names}}" 2>/dev/null | head -1)
  if [ -z "$REDIS_CONTAINER" ]; then
    REDIS_CONTAINER=$(docker ps --filter "name=redis" --format "{{.Names}}" 2>/dev/null | head -1)
  fi
  if [ -n "$REDIS_CONTAINER" ]; then
    docker exec "$REDIS_CONTAINER" redis-cli ping &>/dev/null || error "Redis in container $REDIS_CONTAINER is not responding"
  else
    error "No running Redis container found. Start Redis first"
  fi
else
  error "redis-cli not found and Docker is not available"
fi

# ---- Build backend ----
info "Building backend..."
mvn clean package -DskipTests -q || error "Backend build failed"

# ---- Start backend ----
info "Starting backend (port 8080)..."
JAR=$(ls dify-app/target/dify-app-*.jar 2>/dev/null | head -1)
if [ -z "$JAR" ]; then
  error "Backend JAR not found"
fi
java -jar "$JAR" > backend.log 2>&1 &
BACKEND_PID=$!
echo $BACKEND_PID > backend.pid
info "Backend PID: $BACKEND_PID"

# ---- Poll health check ----
info "Waiting for backend..."
for i in $(seq 1 30); do
  if curl -s http://localhost:8080/api/v1/health 2>/dev/null | grep -q "Dify is running"; then
    info "Backend is ready!"
    break
  fi
  if [ "$i" -eq 30 ]; then
    error "Backend did not start within 30s. Check backend.log"
  fi
  sleep 1
done

# ---- Start frontend ----
info "Starting frontend (port 3000)..."
cd dify-web
npm run dev > ../frontend.log 2>&1 &
FRONTEND_PID=$!
echo $FRONTEND_PID > ../frontend.pid
cd ..
info "Frontend PID: $FRONTEND_PID"
info "Frontend log: frontend.log"

tail -f frontend.log &
TAIL_PID=$!
wait $FRONTEND_PID
kill $TAIL_PID 2>/dev/null || true
