# 项目协作约定

- 本项目为 Spring Boot + Vue + MySQL 的高校学生健康管理系统，工作目录即仓库根目录。
- 用户指定的远程仓库为 `https://gitee.com/wengziheng/campushealth.git`，使用本机 `wengziheng` 的 Git 凭据，主分支为 `main`。
- 用户已授权：后续项目修改完成并验证后，应提交并推送到这个仓库。按完整、可验证的修改批次提交，不要只改本地而遗漏推送。不要强制推送或覆盖他人提交。
- 初始学生使用六位组员：翁子衡、徐锦康、冯靖宸、刘勇志、王子煜、陈键；班级为统本软件2406班。未提供的真实学号、联系方式、生日等不得编造。初始健康资料明确属于课程测试数据。
- 本机后续维护过的账号以业务数据库为准，不得用初始化示例重置。用户已将翁子衡原学生账号改为医生，管理员账号独立保留；真实登录口令只存本机数据库，不得写入源码或 Git。
- 业务状态由后端和 MySQL 管理。不得恢复浏览器 localStorage 假登录、任意角色切换或整库本地持久化。
- DeepSeek 由服务端调用，仅使用本地 `.env.local` 或环境变量中的密钥。密钥、随机数据库密码、数据库文件、SQL 备份、运行日志及登录会话均不得提交到 Git。
- 新的数据库变更使用新的 Flyway migration；已执行的 migration 不要修改。
- 业务逻辑或权限变更应执行 `node scripts/test-backend.mjs`；界面或前后端交互变更执行 `node scripts/test-ui.mjs`。浏览器测试使用隔离数据库。不要将测试数据写入用户实际业务库。
- 提交前执行 `node scripts/check-secrets.mjs`；完整数据库备份和恢复使用根目录 BAT 或 launcher 的相应子命令。
- 一键启动入口为 `一键启动.bat`，核心脚本在 `scripts/`。项目默认仅监听本机。
- 线上服务器为用户授权的阿里云 Ubuntu 22.04，公网 IP `123.56.236.57`，SSH 用户 `root`，本机密钥 `C:/Users/86178/.ssh/_fjccampus.pem`。连接配置保存在忽略的 `.runtime/deploy-target.json`，密钥内容不得进入源码、日志或发布包。
- 用户已授权后续验证通过的修改：提交并推送 Gitee 后，使用 `node scripts/deploy-server.mjs` 更新这台服务器，并检查部署结果。`--bootstrap-data` 仅限首次部署到空数据库；不得重复全量导入覆盖服务器业务数据。
- 部署后线上 MySQL 是服务器实际业务的数据源。线上账号、口令、角色、预约和健康资料不得用本地初始化数据重置；业务数据修改应针对用户正在使用的数据库核实。
- 线上目录为 `/opt/campus-health/current`，运行服务为 `campus-health.service`，环境与密钥在 `/etc/campus-health/service.env`，数据库备份在 `/var/backups/campus-health`。Nginx 使用公网80端口，Java8080与MySQL3306仅监听本机；HTTPS待域名或证书配置后启用。
