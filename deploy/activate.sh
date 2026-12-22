#!/usr/bin/env bash
# 【服务部署】激活新版本并核对服务运行状态，供 deploy-server.mjs 调用。
set -euo pipefail
exec 9>/etc/campus-health/deploy.lock
flock -n 9 || { echo 'Another deployment is running.'; exit 1; }
release=${1:?release required}
[[ "$release" =~ ^[0-9TZ-]+_[a-f0-9]+$ ]] || { echo 'Invalid release id.'; exit 1; }
directory="/opt/campus-health/releases/$release"
test "$(realpath "$directory")" = "$directory"
test -f "$directory/server.jar"
cd "$directory"
# 验收入口 · 系统最终版本检查与项目发布整理
sha256sum -c SHA256SUMS
tables=$(mysql -NBe "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='campus_health'")
if test "$tables" -eq 0; then
  test "${2:-}" = bootstrap || { echo 'Empty database: run with --bootstrap-data for the first deployment.'; exit 1; }
  if ! gzip -dc "/opt/campus-health/incoming/$release.sql.gz" | mysql campus_health 2>/var/log/campus-health-import.log; then
    echo 'Initial import failed; inspect the private server import log.'; exit 1
  fi
  rm -- "/opt/campus-health/incoming/$release.sql.gz"
  echo 'Initial business database imported without local login sessions.'
else
  test "${2:-}" != bootstrap || { echo 'Refusing to replace an existing business database.'; exit 1; }
fi
install -d -m 755 /usr/local/lib/campus-health
install -m 755 "$directory/deploy/media-archive.py" /usr/local/lib/campus-health/media-archive.py
install -m 755 "$directory/deploy/backup.sh" /usr/local/sbin/campus-health-backup
install -m 755 "$directory/deploy/restore.sh" /usr/local/sbin/campus-health-restore
/usr/local/sbin/campus-health-backup
previous=$(readlink -f /opt/campus-health/current || true)
install -m 644 "$directory/deploy/campus-health.service" /etc/systemd/system/campus-health.service
install -m 644 "$directory/deploy/campus-health-backup.service" /etc/systemd/system/campus-health-backup.service
install -m 644 "$directory/deploy/campus-health-backup.timer" /etc/systemd/system/campus-health-backup.timer
if ! test -f /etc/nginx/sites-available/campus-health || { test -n "$previous" && cmp -s /etc/nginx/sites-available/campus-health "$previous/deploy/nginx.conf" && cmp -s /etc/nginx/snippets/campus-health-api.conf "$previous/deploy/nginx-api.conf"; }; then
  install -m 644 "$directory/deploy/nginx.conf" /etc/nginx/sites-available/campus-health
  install -m 644 "$directory/deploy/nginx-api.conf" /etc/nginx/snippets/campus-health-api.conf
  if test -L /etc/nginx/sites-enabled/default; then unlink /etc/nginx/sites-enabled/default; fi
  ln -sfn /etc/nginx/sites-available/campus-health /etc/nginx/sites-enabled/campus-health
fi
nginx -t
systemctl stop campus-health 2>/dev/null || true
if test -e /opt/campus-health/current && ! test -L /opt/campus-health/current; then echo 'Refusing to replace a foreign current directory.'; exit 1; fi
ln -sfn "$directory" /opt/campus-health/current
systemctl daemon-reload
systemctl enable campus-health campus-health-backup.timer >/dev/null
systemctl start campus-health campus-health-backup.timer
ready=false
for attempt in $(seq 1 120); do
  if curl -fsS --max-time 2 http://127.0.0.1:8080/api/health > /dev/null 2>&1; then ready=true; break; fi
  sleep 1
done
if test "$ready" != true; then
  echo 'Backend health check failed; rolling back the code link. Database backup retained.'
  systemctl stop campus-health
  if test -n "$previous" && [[ "$previous" == /opt/campus-health/releases/* ]] && test -f "$previous/server.jar"; then
    ln -sfn "$previous" /opt/campus-health/current
    systemctl start campus-health
  fi
  exit 1
fi
systemctl reload nginx
proxy_ready=false
for attempt in $(seq 1 20); do
  if curl -fsS --max-time 2 http://127.0.0.1/api/health > /dev/null 2>&1; then proxy_ready=true; break; fi
  sleep 1
done
test "$proxy_ready" = true || { echo 'Nginx proxy health check failed; inspect the server configuration.'; exit 1; }
curl -fsS http://127.0.0.1/api/health
printf '\nRelease activated: %s\n' "$release"
python3 "$directory/deploy/prune-releases.py"
