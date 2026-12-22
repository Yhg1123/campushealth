#!/usr/bin/env bash
# 【服务部署】准备服务器运行目录、依赖和系统服务。
set -euo pipefail
test "$(id -u)" = 0 || { echo 'Provisioning requires root.'; exit 1; }
install -d -m 700 /etc/campus-health /opt/campus-health/incoming /var/backups/campus-health
install -d -m 755 /opt/campus-health/releases
if id campushealth >/dev/null 2>&1; then install -d -o campushealth -g campushealth -m 750 /var/lib/campus-health/media; fi
if ! test -f /etc/campus-health/provisioned; then
  export DEBIAN_FRONTEND=noninteractive
  echo 'Installing Java 21, MySQL 8 and Nginx...'
  apt-get update -qq
  apt-get install -y -qq openjdk-21-jre-headless mysql-server nginx curl ca-certificates > /var/log/campus-health-install.log 2>&1 || { echo 'Package installation failed; inspect /var/log/campus-health-install.log.'; exit 1; }
  id campushealth >/dev/null 2>&1 || useradd --system --home-dir /var/lib/campus-health --shell /usr/sbin/nologin campushealth
  install -d -o campushealth -g campushealth -m 750 /var/lib/campus-health
  cat > /etc/mysql/mysql.conf.d/99-campus-health.cnf <<'MYSQL'
[mysqld]
bind-address=127.0.0.1
mysqlx-bind-address=127.0.0.1
skip-name-resolve
innodb_buffer_pool_size=128M
innodb_log_buffer_size=16M
max_connections=60
table_open_cache=256
performance_schema=OFF
MYSQL
  systemctl enable mysql nginx >/dev/null
  systemctl restart mysql
  if ! swapon --show=NAME --noheadings | grep -q .; then
    if ! test -e /campus-health.swap; then
      fallocate -l 2G /campus-health.swap
      chmod 600 /campus-health.swap
      mkswap /campus-health.swap >/dev/null
    fi
    swapon /campus-health.swap
    grep -q '^/campus-health.swap ' /etc/fstab || printf '/campus-health.swap none swap sw 0 0\n' >> /etc/fstab
  fi
  touch /etc/campus-health/provisioned
fi
systemctl is-active --quiet mysql
java -version 2>&1 | head -n 1
echo 'Server dependencies are ready.'
