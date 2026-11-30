# 项目协作约定

- 本项目为 Spring Boot + Vue + MySQL 的高校学生健康管理系统，工作目录即仓库根目录。
- 用户指定的远程仓库为 `https://gitee.com/wengziheng/campushealth.git`，使用本机 `wengziheng` 的 Git 凭据，主分支为 `main`。
- 用户已授权：后续项目修改完成并验证后，应提交并推送到这个仓库。按完整、可验证的修改批次提交，不要只改本地而遗漏推送。不要强制推送或覆盖他人提交。
- 初始学生使用六位组员：翁子衡、徐锦康、冯靖宸、刘勇志、王子煜、陈键；班级为统本软件2406班。未提供的真实学号、联系方式、生日等不得编造。初始健康资料明确属于课程测试数据。
- 业务状态由后端和 MySQL 管理。不得恢复浏览器 localStorage 假登录、任意角色切换或整库本地持久化。
- DeepSeek 由服务端调用，仅使用本地 `.env.local` 或环境变量中的密钥。密钥、随机数据库密码、数据库文件、SQL 备份、运行日志及登录会话均不得提交到 Git。
- 新的数据库变更使用新的 Flyway migration；已执行的 migration 不要修改。
- 业务逻辑或权限变更应执行 `node scripts/test-backend.mjs`；界面或前后端交互变更执行 `node scripts/test-ui.mjs`。浏览器测试使用隔离数据库。不要将测试数据写入用户实际业务库。
- 提交前执行 `node scripts/check-secrets.mjs`；完整数据库备份和恢复使用根目录 BAT 或 launcher 的相应子命令。
- 一键启动入口为 `一键启动.bat`，核心脚本在 `scripts/`。项目默认仅监听本机。
