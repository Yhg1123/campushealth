#!/usr/bin/env bash
PID_FILE=/opt/health/logs/backend.pid
if [ -f "$PID_FILE" ]; then
  kill "$(cat $PID_FILE)" 2>/dev/null && echo "backend stopped" || echo "process not found"
  rm -f "$PID_FILE"
else
  pkill -f health-management-1.0.0.jar && echo "backend stopped by pkill" || echo "backend not running"
fi
