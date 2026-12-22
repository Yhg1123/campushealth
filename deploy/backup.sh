#!/usr/bin/env bash
# 【数据备份】生成服务器备份并按保留策略管理历史文件。
set -euo pipefail
umask 077
install -d -m 700 /var/backups/campus-health
destination="/var/backups/campus-health/campus_health_$(date -u +%Y%m%dT%H%M%SZ).sql.gz"
while test -e "$destination" || test -e "${destination}.tmp"; do destination="/var/backups/campus-health/campus_health_$(date -u +%Y%m%dT%H%M%SZ)_${RANDOM}.sql.gz"; done
mysqldump --single-transaction --routines --triggers --set-gtid-purged=OFF campus_health | gzip > "${destination}.tmp"
mv -- "${destination}.tmp" "$destination"
python3 /usr/local/lib/campus-health/media-archive.py backup "${destination%.sql.gz}.media.tar.gz"
find /var/backups/campus-health -maxdepth 1 -type f -name 'campus_health_*.sql.gz' -mtime +14 -delete
find /var/backups/campus-health -maxdepth 1 -type f -name 'campus_health_*.media.tar.gz' -mtime +14 -delete
echo "$destination"
