#!/usr/bin/env bash
# 启动后端（生产/测试环境用 nohup 常驻；正式服务器建议改用 health-backend.service）
set -e
APP_HOME=/opt/health
export MYSQL_USER="${MYSQL_USER:-health}"
export MYSQL_PASSWORD="${MYSQL_PASSWORD:-Health@2026}"
export HEALTH_JWT_SECRET="${HEALTH_JWT_SECRET:-campus-health-management-system-jwt-secret-key-2024}"

# ---------- Redis 缓存 ----------
export REDIS_HOST="${REDIS_HOST:-127.0.0.1}"
export REDIS_PORT="${REDIS_PORT:-6379}"
export REDIS_PASSWORD="${REDIS_PASSWORD:-}"
export REDIS_DATABASE="${REDIS_DATABASE:-0}"

# ---------- MinIO 对象存储 ----------
export STORAGE_TYPE="${STORAGE_TYPE:-minio}"
export STORAGE_PUBLIC_PREFIX="${STORAGE_PUBLIC_PREFIX:-/files/}"
export MINIO_ENDPOINT="${MINIO_ENDPOINT:-http://127.0.0.1:9000}"
export MINIO_ACCESS_KEY="${MINIO_ACCESS_KEY:-minioadmin}"
export MINIO_SECRET_KEY="${MINIO_SECRET_KEY:-Minio@2026}"
export MINIO_BUCKET="${MINIO_BUCKET:-health}"

JAVA_BIN=/usr/lib/jvm/java-21-openjdk-amd64/bin/java
PID_FILE=$APP_HOME/logs/backend.pid
if [ -f "$PID_FILE" ] && kill -0 "$(cat $PID_FILE)" 2>/dev/null; then
  echo "backend already running: pid $(cat $PID_FILE)"; exit 0
fi
cd "$APP_HOME"
nohup "$JAVA_BIN" -Xms256m -Xmx512m -jar "$APP_HOME/backend/health-management-1.0.0.jar" \
  >> "$APP_HOME/logs/app.log" 2>&1 &
echo $! > "$PID_FILE"
echo "backend started: pid $(cat $PID_FILE), port 8088 (storage=$STORAGE_TYPE, redis=$REDIS_HOST:$REDIS_PORT)"
