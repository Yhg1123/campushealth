# 用户认证与权限管理

统本软件2406班　翁子衡　[个人报告](./翁子衡-用户认证与权限管理模块设计与实现.docx)

## 业务范围与代码入口

学生注册后可直接登录，医生与管理员申请须经审核。后端从有效会话和启用中的账号读取角色。账号停用后，原会话无法继续访问受保护接口。修改密码后需重新登录。

| 功能 | 前端 | 后端 |
| --- | --- | --- |
| 注册、登录及超限提示 | [登录页](../../frontend/src/components/LoginPage.vue)、[倒计时](../../frontend/src/account-security.mjs) | [认证服务](../../backend/src/main/java/cn/campushealth/AuthService.java)、[账号查询](../../backend/src/main/java/cn/campushealth/UserMapper.java)、[登录计数](../../backend/src/main/java/cn/campushealth/LoginGuard.java) |
| 会话、人员管理与注册审核 | [请求封装](../../frontend/src/api.mjs)、[人员管理](../../frontend/src/pages/AdminPages.vue) | [请求拦截](../../backend/src/main/java/cn/campushealth/WebConfig.java)、[账号管理](../../backend/src/main/java/cn/campushealth/AdminService.java) |
| 操作日志归档 | [日期选择、生成和下载](../../frontend/src/components/AuditArchives.vue) | [归档接口](../../backend/src/main/java/cn/campushealth/AuditArchiveController.java)、[权限与文件生成](../../backend/src/main/java/cn/campushealth/AuditArchiveService.java)、[对象存储](../../backend/src/main/java/cn/campushealth/MinioAuditStore.java) |

### Redis 登录计数

登录接口 `POST /api/auth/login` 在校验密码前申请一次登录机会。服务端将来源地址与规范化后的账号拼接并计算摘要，计数键为 `campus:<项目标识>:login:<摘要>`。Lua 脚本在第一次请求时将有效期设为 60 秒，前八次允许验证，超限时返回 429。响应头 `Retry-After` 与响应体 `retryAfter` 表示相同的剩余秒数。

登录成功后删除计数键。显式启用 Redis 后若无法连接，接口返回 503。未启用 Redis 时，计数仅在当前服务进程内有效。用户、密码摘要和会话由 MySQL 管理。

[登录时序图](./登录认证.png) · [PlantUML 源文件](./登录认证.puml)

### MinIO 操作日志归档

管理员在“操作日志”页选择日期。服务端校验管理员身份及初始密码状态，写请求另行校验防伪令牌。系统按北京时间从当日零点查询到次日零点之前，按日志编号排序。每次将五列数据写入私有桶的独立对象 `audit/<项目或测试实例>/<日期>/<UUID>.csv`，保留原有文件。浏览器只通过应用接口下载。

| 请求 | 处理结果 |
| --- | --- |
| `GET /api/admin/audit-archives?date=YYYY-MM-DD` | 返回启用状态和该日文件列表 |
| `POST /api/admin/audit-archives?date=YYYY-MM-DD` | 保存成功后登记操作日志，返回文件编号及记录数 |
| `GET /api/admin/audit-archives/{date}/{file}` | 校验日期和 UUID 后返回 CSV 附件 |

归档仅包含日志编号、操作时间、操作人编号、操作类型和处理结果。无记录、超过 10,000 条或文件超过 16 MiB 时不生成文件。未启用 MinIO 时列表返回 `enabled=false`，生成归档返回 503。

[归档时序图](./操作日志归档.png) · [PlantUML 源文件](./操作日志归档.puml)

## 单元测试

| 测试文件 | 主要断言 | 通过数 |
| --- | --- | --- |
| [LoginGuardTest](../../backend/src/test/java/cn/campushealth/LoginGuardTest.java) | 账号规范化、来源隔离、窗口上限、成功清除、等待时间与服务异常 | 4 |
| [AuditArchiveServiceTest](../../backend/src/test/java/cn/campushealth/AuditArchiveServiceTest.java) | 越权拦截、日期与编号、未配置存储、空记录、字段转义、写入顺序 | 6 |
| [account-security.test.mjs](../../frontend/tests/account-security.test.mjs) | 无效等待时间、账号切换、倒计时到期、路径格式 | 4 |

从仓库根目录执行以下命令。单元测试无需连接 Redis、MinIO 或业务数据库。

```powershell
$maven = node --input-type=module -e "import {maven} from './scripts/build.mjs';console.log(await maven())" | Select-Object -Last 1
& $maven -f backend/pom.xml "-Dtest=LoginGuardTest,AuditArchiveServiceTest" test
node --test frontend/tests/account-security.test.mjs
```

## 隔离环境验证

使用 JDK 21、Maven、Node.js 24、MySQL 8 命令行工具及 Docker Compose。浏览器检查依赖 Playwright 与 Chromium。以下 PowerShell 命令在新终端中执行，生成的凭据只在本次测试使用。若本机已安装 Playwright，可将 `PLAYWRIGHT_MODULE` 指向该模块，将 `CHROMIUM_EXECUTABLE` 指向浏览器程序。

```powershell
npm --prefix frontend install --no-save --package-lock=false playwright
& ./frontend/node_modules/.bin/playwright.cmd install chromium

$env:CAMPUS_ISOLATED_MYSQL = 'true'
$env:CAMPUS_REDIS_ENABLED = 'true'
$env:SPRING_DATA_REDIS_HOST = '127.0.0.1'
$env:SPRING_DATA_REDIS_PORT = '16379'
$env:SPRING_DATA_REDIS_PASSWORD = [guid]::NewGuid().ToString('N')
$env:CAMPUS_MINIO_ENABLED = 'true'
$env:CAMPUS_MINIO_ENDPOINT = 'http://127.0.0.1:19000'
$env:CAMPUS_MINIO_BUCKET = 'campus-audit'
$env:CAMPUS_MINIO_ACCESS_KEY = [guid]::NewGuid().ToString('N').Substring(0,16)
$env:CAMPUS_MINIO_SECRET_KEY = [guid]::NewGuid().ToString('N')

docker compose -p campus-wzh-check -f compose.wzh.yml up -d
node scripts/test-backend.mjs
node scripts/test-ui.mjs
```

[接口检查](../../scripts/test-backend.mjs)验证第九次登录请求、归档权限、下载表头及数据行数。[浏览器检查](../../frontend/tests/e2e-server.cjs)验证手机登录倒计时、切换账号及管理员生成与下载文件。启用两个开关才能覆盖实际中间件路径。两个测试脚本各自创建并清理随机测试库。

在同一终端中停止本次独立测试进程和容器。以下命令保留测试卷。再次启动已存在的测试容器时沿用同一组凭据。

```powershell
node scripts/database.mjs stop
docker compose -p campus-wzh-check -f compose.wzh.yml down
```

[本机验证配置](../../compose.wzh.yml)仅绑定回环地址，使用本机测试账号及私有桶。实际部署应单独配置服务账号、存储权限和连接参数。
