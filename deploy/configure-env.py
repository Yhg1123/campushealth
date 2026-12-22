#!/usr/bin/env python3
# 【服务部署】读取允许更新的环境配置并写入服务端配置文件。
"""Receive allowed settings on stdin; never echo credentials or SQL failures."""
import json, os, re, secrets, subprocess, sys
from pathlib import Path

incoming = json.load(sys.stdin)
path = Path('/etc/campus-health/service.env')
settings = {}
if path.exists():
    for line in path.read_text().splitlines():
        if '=' in line and not line.startswith('#'):
            key, value = line.split('=', 1)
            settings[key] = value
else:
    result = subprocess.run(['mysql', '-NBe', "SELECT COUNT(*) FROM mysql.user WHERE user='campus_health'"], capture_output=True, text=True, check=True)
    if int(result.stdout):
        raise SystemExit('Existing database account found without service.env; restore its configuration before continuing.')
    password = secrets.token_hex(32)
    sql = "CREATE DATABASE IF NOT EXISTS campus_health CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci; CREATE USER 'campus_health'@'127.0.0.1' IDENTIFIED BY '" + password + "'; GRANT ALL PRIVILEGES ON campus_health.* TO 'campus_health'@'127.0.0.1';"
    result = subprocess.run(['mysql'], input=sql, capture_output=True, text=True)
    if result.returncode:
        raise SystemExit('Database account creation failed; credentials were not printed.')
    settings = {
        'CAMPUS_API_PORT': '8080',
        'CAMPUS_DB_URL': 'jdbc:mysql://127.0.0.1:3306/campus_health?useUnicode=true&characterEncoding=UTF-8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true',
        'CAMPUS_DB_USER': 'campus_health', 'CAMPUS_DB_PASSWORD': password,
        'CAMPUS_COOKIE_SECURE': 'false', 'CAMPUS_PROJECT_ID': incoming['projectId'],
        'CAMPUS_HEALTH_INSTANCE': 'ecs-' + secrets.token_hex(12),
        'CAMPUS_INITIAL_PASSWORD': secrets.token_hex(24),
        'CAMPUS_AI_TEST_MODE': 'false',
    }
for key in ('DEEPSEEK_API_KEY', 'DEEPSEEK_BASE_URL', 'DEEPSEEK_MODEL'):
    value = incoming.get(key, '')
    if value and not settings.get(key):
        if '\n' in value or '\r' in value or not re.fullmatch(r'[^\s"\x27\\]+', value):
            raise SystemExit('Invalid environment setting: ' + key)
        settings[key] = value
settings['CAMPUS_AI_TEST_MODE'] = 'false'
settings.setdefault('CAMPUS_MEDIA_ROOT', '/var/lib/campus-health/media')
temporary = path.with_suffix('.tmp')
fd = os.open(temporary, os.O_WRONLY | os.O_CREAT | os.O_TRUNC, 0o600)
with os.fdopen(fd, 'w') as stream:
    stream.write(''.join(key + '=' + value + '\n' for key, value in settings.items()))
os.replace(temporary, path)
os.chmod(path, 0o600)
print('Server configuration saved; AI configured: ' + str(bool(settings.get('DEEPSEEK_API_KEY'))))
