#!/usr/bin/env bash
# 【数据备份】恢复指定备份，配合服务器端的停启与校验流程。
set -euo pipefail
umask 077
name=${1:?server backup filename required}
[[ "$name" =~ ^campus_health_[0-9]{8}T[0-9]{6}Z(_[0-9]{1,5})?\.sql\.gz$ ]] || { echo 'Invalid backup filename.'; exit 1; }
file="/var/backups/campus-health/$name"
test -f "$file" && ! test -L "$file" && test "$(realpath "$file")" = "$file"
gzip -t "$file"
media="${file%.sql.gz}.media.tar.gz"
python3 /usr/local/lib/campus-health/media-archive.py check "$media"
if test "${2:-}" = --check; then echo 'Server backup is valid; no database was changed.'; exit 0; fi
exec 9>/etc/campus-health/deploy.lock
flock -n 9 || { echo 'Deployment or restore is already running.'; exit 1; }
test -f /etc/campus-health/service.env
systemctl stop campus-health
trap 'systemctl start campus-health' EXIT
before=$(/usr/local/sbin/campus-health-backup)
python3 /usr/local/lib/campus-health/media-archive.py restore "$media"
if ! gzip -dc "$file" | mysql campus_health 2>/var/log/campus-health-restore.log; then
  gzip -dc "$before" | mysql campus_health
  echo 'Restore failed; the database from immediately before this operation has been restored.'
  exit 1
fi
mysql campus_health -e 'DELETE FROM auth_sessions; UPDATE doctor_presence SET is_available=FALSE;'
systemctl start campus-health
ready=false
for attempt in $(seq 1 120); do
  if curl -fsS --max-time 2 http://127.0.0.1:8080/api/health >/dev/null 2>&1; then ready=true; break; fi
  sleep 1
done
if test "$ready" != true; then
  systemctl stop campus-health
  gzip -dc "$before" | mysql campus_health
  echo 'Restored data did not pass the health check; previous data has been restored.'
  exit 1
fi
echo 'Server database restore completed.'
