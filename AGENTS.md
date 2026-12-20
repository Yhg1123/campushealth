# 项目协作约定

- 本项目为 Spring Boot + Vue + MySQL 的高校学生健康管理系统，工作目录即仓库根目录。
- 主仓库为 GitHub 私有仓库 `https://github.com/Yhg1123/campushealth.git`，本机远程名为 `origin`，使用 `Yhg1123` 的 Git 凭据。主分支为 `main`，开发分支为 `dev`。
- 用户已授权后续修改完成并验证后，按完整、可验证的批次提交，只推送至 GitHub 对应分支。保留原 Gitee 远程 `gitee`，默认不向其推送。不要强制推送或覆盖他人提交。
- 提交标题使用中文。
- 初始学生使用六位组员：翁子衡、徐锦康、冯靖宸、刘勇志、王子煜、陈键；班级为统本软件2406班。未提供的真实学号、联系方式、生日等不得编造。初始健康资料明确属于课程测试数据。
- 已维护的账号以服务器业务数据库为准，不得用初始化示例重置。用户已将翁子衡原学生账号改为医生，管理员账号独立保留；登录口令仅以哈希保存在业务数据库，不得写入源码或Git。
- 业务状态由后端和 MySQL 管理。不得恢复浏览器 localStorage 假登录、任意角色切换或整库本地持久化。
- DeepSeek由服务器读取私有环境配置调用；线上密钥在 `/etc/campus-health/service.env`，本机 `.env.local` 仅供隔离开发。密钥、随机数据库密码、数据库文件、SQL备份、运行日志及登录会话均不得提交到Git。
- 新的数据库变更使用新的 Flyway migration；已执行的 migration 不要修改。
- 业务逻辑或权限变更应执行 `node scripts/test-backend.mjs`；界面或前后端交互变更执行 `node scripts/test-ui.mjs`。浏览器测试使用隔离数据库。不要将测试数据写入用户实际业务库。
- 提交前执行 `node scripts/check-secrets.mjs`；完整数据库备份和恢复使用根目录 BAT 或 launcher 的相应子命令。
- 一键入口为本机的 `一键启动.bat`，默认打开线上系统；`scripts/server-tools.mjs` 管理线上访问、备份和恢复。不要默认启动旧的本机业务库，旧库只作迁移前存档；隔离测试可继续使用独立测试库。
- 线上服务器为用户授权的阿里云 Ubuntu 22.04，公网 IP `123.56.236.57`，SSH 使用 `2222` 端口，用户 `root`，本机密钥 `C:/Users/86178/.ssh/_fjccampus.pem`。连接配置保存在忽略的 `.runtime/deploy-target.json`，密钥内容不得进入源码、日志或发布包。
- 日常修改推送至 GitHub 后即完成。用户另行要求上线时，使用 `node scripts/deploy-server.mjs` 更新服务器并检查部署结果。`--bootstrap-data` 仅限首次部署到空数据库，不得重复全量导入覆盖服务器业务数据。
- 部署后线上 MySQL 是服务器实际业务的数据源。线上账号、口令、角色、预约和健康资料不得用本地初始化数据重置；业务数据修改应针对用户正在使用的数据库核实。
- 线上目录为 `/opt/campus-health/current`，运行服务为 `campus-health.service`，环境与密钥在 `/etc/campus-health/service.env`，数据库备份在 `/var/backups/campus-health`。校园健康入口为 `https://123.56.236.57:8443/`，由 Nginx 的 `campus-health-https` 配置提供。80 端口保留证书续签、本机健康检查和跳转。443 属于另一套系统。Java 8080 与 MySQL 3306 仅监听本机。
- BAT、源码、node_modules、本机缓存及本机备份留在本机，不进入服务器发布包。服务器只保留运行产物、必要运维配置及素材；发布成功后仅保留当前版和上一版代码，清理已用上传包，保留按策略生成的数据库备份。
