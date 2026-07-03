#!/bin/bash

RED='\033[0;31m'; GREEN='\033[0;32m'; YELLOW='\033[1;33m'; NC='\033[0m'
info()  { echo -e "${GREEN}[INFO]${NC} $1"; }
warn()  { echo -e "${YELLOW}[WARN]${NC} $1"; }
error() { echo -e "${RED}[ERROR]${NC} $1"; exit 1; }

PROJECT_DIR="$(cd "$(dirname "$0")" && pwd)"
cd "$PROJECT_DIR"

stop_process() {
  local name=$1 pid_file=$2

  if [ ! -f "$pid_file" ]; then
    warn "$name PID file ($pid_file) not found, skipping"
    return
  fi

  local pid
  pid=$(cat "$pid_file" 2>/dev/null)
  if [ -z "$pid" ]; then
    warn "$name PID file is empty, skipping"
    return
  fi

  if ! kill -0 "$pid" 2>/dev/null; then
    info "$name (PID $pid) is not running"
    rm -f "$pid_file"
    return
  fi

  info "Stopping $name (PID $pid)..."
  kill -TERM "$pid" 2>/dev/null || true

  for i in $(seq 1 10); do
    if ! kill -0 "$pid" 2>/dev/null; then
      info "$name stopped gracefully"
      rm -f "$pid_file"
      return
    fi
    sleep 1
  done

  warn "$name did not stop after 10s, sending SIGKILL..."
  kill -KILL "$pid" 2>/dev/null || true
  sleep 1

  if ! kill -0 "$pid" 2>/dev/null; then
    info "$name killed"
    rm -f "$pid_file"
  else
    error "Failed to stop $name (PID $pid)"
  fi
}

info "=== Dify Shutdown ==="
stop_process "Backend"  "backend.pid"
stop_process "Frontend" "frontend.pid"
info "All services stopped"
