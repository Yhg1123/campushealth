# 活动海报与登录轮播图的 MinIO 存储

线上使用独立的 campus-minio.service，与后端分开管理。单机单盘部署没有跨机容灾能力。当前使用 bitnamilegacy/minio:2025.7.23-debian-12-r0 中的 Linux amd64 minio 和 mc。仅供本机访问，不开放控制台或公网端口。生产长期使用前应评估受维护的替代版本。

## 重建环境

1. 创建无登录权限的系统用户和组 campusminio。将对应的可执行文件安装至 /usr/local/bin/campus-minio 和 /usr/local/bin/campus-mc。以 root 身份在 /etc/campus-health/minio.env 配置随机生成的 MINIO_ROOT_USER 和 MINIO_ROOT_PASSWORD，文件权限 0600。
2. 将 campus-minio.service 放入 /etc/systemd/system，执行 systemctl daemon-reload 和 systemctl enable --now campus-minio。检查 curl -fsS http://127.0.0.1:9000/minio/health/ready 以及 systemctl show campus-minio -p MemoryCurrent -p NRestarts。
3. 使用 mc 管理员别名创建私有桶 campus-health，区域 us-east-1。创建专用应用用户，仅绑定 poster-policy.json。不要向 Java 服务提供管理员密钥。使用管理账号将 /var/lib/campus-health/media/posters/ 下的历史 JPG 复制到桶内 posters/ 前缀，逐个下载与原文件比对。不要直接修改 MinIO 数据目录。
4. 在权限为 0600 的 /etc/campus-health/service.env 配置 CAMPUS_MINIO_ENDPOINT=http://127.0.0.1:9000、CAMPUS_MINIO_BUCKET=campus-health、CAMPUS_MINIO_ACCESS_KEY 和 CAMPUS_MINIO_SECRET_KEY。后两项取自应用用户。重启 campus-health 后检查健康接口及海报读取。所有凭据仅存于服务器私有配置。
5. 本机未设置 MinIO 变量时使用原有文件目录。隔离验证可先创建独立测试桶，设置四项环境变量后执行 node scripts/test-backend.mjs。禁止复用线上桶。

## 备份和故障处理

应用对每个上传成功的对象保留一份同名 JPG 供媒体备份。读取失败时回退到副本，写入失败时返回 503。数据库回滚会尝试清理新对象。恢复数据库与媒体归档后，应将恢复的图片重新同步至对应私有桶并核验内容。备份不包含 MinIO 账号或策略。紧急回退可移除应用的四项 MinIO 变量并重启后端，继续使用本地副本。重新启用前先补齐缺失对象。
