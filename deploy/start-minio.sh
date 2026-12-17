#!/usr/bin/env bash
# 启动 MinIO 对象存储（单机模式，Linux 服务器用）
set -e
MINIO_HOME=/opt/health/minio
LOG_DIR=/opt/health/logs
PID_FILE=$LOG_DIR/minio.pid
BIN=$MINIO_HOME/bin/minio

if [ ! -x "$BIN" ]; then
  echo "未找到 MinIO 可执行文件：$BIN"
  echo "下载地址（官方社区版归档镜像）：https://dl.minio.org.cn/server/minio/release/linux-amd64/minio"
  echo "  curl -sL -o $BIN https://dl.minio.org.cn/server/minio/release/linux-amd64/minio && chmod +x $BIN"
  exit 1
fi

if [ -f "$PID_FILE" ] && kill -0 "$(cat $PID_FILE)" 2>/dev/null; then
  echo "minio already running: pid $(cat $PID_FILE)"; exit 0
fi

mkdir -p "$MINIO_HOME/data" "$LOG_DIR"
export MINIO_ROOT_USER="${MINIO_ROOT_USER:-minioadmin}"
export MINIO_ROOT_PASSWORD="${MINIO_ROOT_PASSWORD:-Minio@2026}"

nohup "$BIN" server "$MINIO_HOME/data" \
  --address ":9000" --console-address ":9001" \
  >> "$LOG_DIR/minio.log" 2>&1 &
echo $! > "$PID_FILE"
echo "minio started: pid $(cat $PID_FILE), api :9000, console :9001"
