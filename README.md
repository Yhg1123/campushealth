# 高校学生健康管理系统

基于 **Spring Boot 3 + MyBatis-Plus + MySQL 8 + Vue 3** 的前后端分离项目，对应《基于 Spring Boot+Vue 的高校学生健康管理系统设计与实现》项目任务书实现。

系统面向 **管理员 / 高校学生 / 医生** 三类角色，覆盖健康档案、体检预约、健康问诊、健康评级、病情预测、问卷调查等业务，实现学生健康数据的采集、监测、分析与预警。

---

## 一、技术栈

| 层次 | 技术选型 |
| --- | --- |
| 后端框架 | Spring Boot 3.3.4、Spring MVC、Jakarta Validation |
| 持久层 | MyBatis-Plus 3.5.7（MyBatis 增强，保留原生 MyBatis 能力） |
| 数据库 | MySQL 8.0（utf8mb4） |
| 缓存 | Redis 6/7（Spring Cache 注解式缓存 + 令牌黑名单 + 登录日志） |
| 对象存储 | MinIO（minio-java 8.5.12，存储体检报告/问诊图片/轮播图，不可用时降级本地磁盘） |
| 并发 | 自定义 ThreadPoolTaskExecutor + CompletableFuture 并行聚合 + `@Async` 异步日志 |
| 鉴权 | JWT（jjwt 0.12）+ 自定义角色拦截器 + BCrypt 密码加密 |
| 测试 | JUnit 5 + Mockito（46 条单元测试）+ Bash 接口回归（124 条用例） |
| 前端框架 | Vue 3.5（组合式 API）、Vue Router 4、Element Plus 2.8 |
| 构建工具 | Maven 3.9（后端）、Vite 5（前端） |
| 图表 | ECharts 5 |
| 运行环境 | JDK 21、Node 18+、MySQL 8、Redis 6+、MinIO、Windows 7 及以上 / Linux |

## 二、目录结构

```
University Student Health Management System/
├── backend/                         后端 Spring Boot 工程
│   ├── pom.xml
│   └── src/main/
│       ├── java/com/campus/health/
│       │   ├── HealthApplication.java   启动类
│       │   ├── common/                  统一返回、异常、登录上下文、角色注解
│       │   ├── config/                  Web/CORS/JWT/MyBatis-Plus/Jackson 配置
│       │   ├── controller/              16 个 REST 控制器
│       │   ├── dto/                     请求参数对象
│       │   ├── entity/                  16 张表实体（含 BaseEntity 公共字段）
│       │   ├── mapper/                  MyBatis-Plus Mapper
│       │   ├── service/                 业务层（含评级算法、预测规则、缓存与并行统计）
│       │   ├── storage/                 对象存储抽象（MinIO / 本地磁盘双实现）
│       │   ├── util/                    JWT 工具
│       │   └── vo/                      出参视图对象
│       └── resources/
│           ├── application.yml          数据源、Redis、MinIO、JWT、线程池等配置
│           └── static/upload/           上传文件目录（仅本地存储模式使用）
│   └── src/test/java/com/campus/health/ 单元测试（46 条：算法/鉴权/缓存/存储/并发统计）
├── frontend/                        前端 Vue3 工程
│   ├── package.json / vite.config.js / index.html
│   ├── public/banners/              首页轮播图素材
│   └── src/
│       ├── api/                     按模块拆分的接口封装（auth/basic/user/health/service/survey）
│       ├── components/CrudView.vue  通用增删改查页面组件
│       ├── layout/index.vue         按角色动态生成菜单的后台框架
│       ├── router/index.js          路由 + 角色守卫
│       ├── store/user.js            登录态
│       ├── utils/                   request 拦截器、本地令牌
│       └── views/                   login / dashboard / admin / student / doctor
├── sql/health_management.sql        建库建表 + 演示数据（一键初始化）
├── deploy/                          服务器部署配置
│   ├── nginx.conf                   静态托管 + /api 反向代理 + /files 对象存储反代
│   ├── start-backend.sh / stop-backend.sh   后端启停脚本（无 systemd 环境）
│   ├── start-minio.sh                MinIO 启动脚本
│   ├── health-backend.service       systemd 服务单元（正式服务器）
│   └── api-test.sh                  接口自动化测试脚本（124 条用例）
├── docs/系统设计说明.md              数据表结构、接口清单、核心算法说明
├── docs/技术方案-Redis与MinIO.md     缓存与对象存储设计、并发改造、部署与实测数据
├── docs/需求对照表.md                实训项目 8 项要求逐条对照与验收证据
├── docs/系统测试报告.md              功能/接口/权限/异常/性能测试结果
├── docs/部署说明.md                  服务器部署与运行环境配置
├── docs/联调验证记录.md              完整联调结果与已修复问题清单
├── start-backend.bat / start-frontend.bat  一键启动脚本
└── README.md
```

## 三、功能与角色权限

| 模块 | 管理员 | 高校学生 | 医生 |
| --- | :---: | :---: | :---: |
| 轮播图管理 | 增删改查 | 首页查看 | — |
| 管理员信息 | 增删改查、重置密码 | — | — |
| 高校学生信息 | 增删改查、重置密码 | 查看/完善本人资料 | 查看（问诊用） |
| 医生信息 | 增删改查 | 选择问诊医生 | — |
| 医院信息 | 增删改查 | 预约时选择 | — |
| 体检类型 | 增删改查（上下架） | 选择套餐 | — |
| 体检预约 | 查询、审核、取消、删除 | 发起预约、查看、取消 | 审核、标记完成 |
| 健康档案 | 增删改查（自动算 BMI） | 查看本人档案 | 录入、查看 |
| 健康评级 | 查看、重算 | 查看本人评级 | 查看 |
| 健康问诊 | 查看全部、删除 | 发起问诊、查看会话 | 接诊、回复、写诊断结论 |
| 病情预测 | 查看、删除、高风险预警 | 症状自测、查看历史 | 查看高风险 |
| 问卷调查 | 新建/编辑问卷（题目+选项）、发布/关闭、删除 | 填写问卷 | — |
| 问卷回答 | 查看、审核 | 查看本人回答与点评 | 审核并给出健康点评 |

## 四、快速启动

### 1. 准备数据库

```bash
# 方式一：命令行导入（会新建 health_management 库并写入演示数据）
mysql -uroot -p < sql/health_management.sql

# 方式二：用 Navicat / MySQL Workbench 打开 sql/health_management.sql 后整体执行
```

导入后修改 `backend/src/main/resources/application.yml` 中的数据库账号密码：

```yaml
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/health_management?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true
    username: root
    password: 你的密码      # ← 改成自己本机 MySQL 密码（也可用环境变量 MYSQL_USER / MYSQL_PASSWORD 覆盖）
```

### 2. 准备中间件（Redis + MinIO）

```bash
# Redis：缓存、令牌黑名单、登录日志（不装也能跑，但缓存与"退出即失效"不生效）
redis-server                      # Windows 可用 Memurai / WSL / Docker

# MinIO：对象存储（图片、体检报告 PDF）
# 注意：官方 dl.min.io 已归档社区版二进制（返回 410），可用镜像站
curl -sL -o minio https://dl.min.io/server/minio/release/linux-amd64/minio   # 已失效，见下行
curl -sL -o minio https://dl.minio.org.cn/server/minio/release/linux-amd64/minio
chmod +x minio && ./minio server ./data --address :9000 --console-address :9001
```

默认账号 `minioadmin / Minio@2026`，控制台 `http://localhost:9001`。系统启动时会自动创建 `health` 桶并设置只读访问策略。

**两种降级方式**（保证"每台电脑都能跑起来"）：

- 没有 Redis：登录/业务不受影响，只是没有缓存加速、退出登录仅前端清令牌；
- 没有 MinIO：把 `application.yml` 的 `health.storage.type` 改为 `local`（或用环境变量 `STORAGE_TYPE=local`），图片自动落到本地 `./upload/`，前端访问路径由 `/files/` 变为 `/upload/`。

### 3. 启动后端

```bash
cd backend
# IDEA：直接运行 HealthApplication
# 命令行：
mvn spring-boot:run
# 或打包后运行
mvn clean package -DskipTests
java -jar target/health-management-1.0.0.jar
```

后端地址：`http://localhost:8088/api`（`/api` 为 context-path，已在配置中固定）。

### 4. 运行单元测试

```bash
cd backend
mvn test        # 46 条用例：评级算法、预测规则、JWT、登录鉴权、令牌黑名单、文件存储、缓存键、并行统计
```

### 5. 启动前端

```bash
cd frontend
npm install            # 国内可加 --registry=https://registry.npmmirror.com
npm run dev            # 开发模式，自动打开 http://localhost:5173
npm run build          # 生产构建，输出 dist/
```

Vite 已配置 `/api` 代理到 `http://localhost:8088`、`/files` 代理到 `http://localhost:9000`，前端无需改动跨域配置；`server.host: true` 已开启，同一局域网的手机/同学电脑可直接用 `http://本机IP:5173` 访问。

### 6. 演示账号（初始密码统一为 `123456`）

| 角色 | 账号 | 说明 |
| --- | --- | --- |
| 管理员 | `admin` | 全部功能 |
| 高校学生 | `2021001`、`2021002`… | 账号与学号一致，共 5 个演示学生 |
| 医生 | `doctor01`、`doctor02`、`doctor03` | 内科 / 心理科 / 骨科 |

## 五、接口约定

统一响应结构：

```json
{ "code": 200, "message": "操作成功", "data": {} }
```

- `code`：200 成功、400 参数错误、401 未登录/登录失效、403 无权限、500 业务或系统异常
- 除 `/auth/login`、`/upload/**` 外，所有接口需在请求头携带 `Authorization: Bearer <token>`
- 分页接口统一入参 `pageNum`、`pageSize`，返回 MyBatis-Plus 的 `records / total / current / size`

主要接口一览（完整清单见 `docs/系统设计说明.md`）：

| 模块 | 接口前缀 | 说明 |
| --- | --- | --- |
| 鉴权 | `/auth` | 登录、当前用户、修改密码、退出 |
| 轮播图 | `/banner` | 列表、分页、增删改 |
| 管理员/学生/医生 | `/admin`、`/student`、`/doctor` | 分页、增删改、重置密码、本人资料 |
| 医院/体检类型 | `/hospital`、`/checkup-type` | 列表、分页、增删改 |
| 体检预约 | `/appointment` | 分页、预约、取消、审核 |
| 健康档案 | `/health-record` | 分页、本人档案、增删改、重算评级 |
| 健康评级 | `/health-rating` | 分页、本人评级、最新评级 |
| 健康问诊 | `/consultation` | 分页、发起、详情、接诊、回复、结束 |
| 病情预测 | `/prediction` | 试算、预测入库、分页、高风险 |
| 问卷 | `/questionnaire`、`/survey-answer` | 问卷管理、学生作答、审核 |
| 统计 | `/stats` | 管理端看板、学生端看板 |
| 文件 | `/file/upload` | 图片上传 |

## 六、设计要点

**1. 健康评级算法（`HealthRatingService#evaluate`）**

五项指标加权满分 100：BMI 30 分、血压 25 分、心率 20 分、血糖 15 分、视力 10 分。按得分划分 A（≥85，优秀）、B（≥70，良好）、C（≥55，一般）、D（<55，需关注），同时生成针对异常指标的个性化建议。体检档案保存时自动重算，保证「档案—评级」始终一致。

**2. 病情预测模型（`PredictionService`）**

内置 10 类常见校园疾病与症状关键词库，按命中关键词数量计算匹配度（上限 95%），并按命中数与危险词（剧烈、高烧、昏迷、出血等）判定低/中/高风险，输出疑似病种、建议科室与处置建议，高风险记录自动进入管理端预警列表。

**3. 权限控制**

登录成功后签发 JWT（含 id、角色、姓名），`JwtInterceptor` 校验令牌并把用户放入 ThreadLocal；控制器用 `@RequireRole` 标注可访问角色，学生端接口在服务层强制以自身 id 过滤，避免越权查看他人数据。

**4. 前后端分工**

后端只做数据与规则，前端按角色动态生成菜单（路由 `meta.roles` 驱动），通用 CRUD 页面复用 `components/CrudView.vue`，减少重复代码；列表页的关联名称（学生姓名、套餐名、医院名）由后端批量装配为 VO，避免前端多次请求。

**5. Redis 缓存（`config/RedisConfig`）**

用 Spring Cache 注解把「读多写少」的数据放进 Redis：管理端看板 60 秒、轮播图 5 分钟、体检类型/医院字典 10 分钟；缓存键统一前缀 `health:cache:`，字典类在增删改时用 `@CacheEvict` 主动失效。看板的「刷新数据」按钮带 `refresh=true`，服务端先清缓存再重算，兼顾实时性与数据库压力。缓存值用带类型信息的 JSON 序列化，`redis-cli` 里可直接肉眼查看。

**6. JWT 退出登录黑名单（`TokenBlacklistService`）**

JWT 无状态、签发后无法作废，因此令牌里写入唯一 `jti`；退出登录时把 `jti` 写入 Redis 并设 TTL = 令牌剩余有效期（过期自动清理），拦截器每次校验先查黑名单。实测退出后旧令牌立即返回 401；Redis 不可用时自动降级为不校验，不影响登录本身。

**7. MinIO 对象存储（`storage/` 包）**

`ObjectStorageService` 抽象出上传/删除，`MinioObjectStorage` 与 `LocalObjectStorage` 两个实现按 `health.storage.type` 选择，MinIO 不可达时自动降级本地磁盘并打 WARN 日志。启动时自动建 `health` 桶并设置只读策略；访问路径 `/files/对象键` 由 Nginx 反代到 MinIO，前端与业务表里只存相对路径，换存储/换域名都不用改数据。

**8. 并发编程（`config/AsyncConfig`）**

看板原本 25 次串行 COUNT，现按指标组拆成多个任务用 `CompletableFuture` 在线程池（core 4 / max 16 / 队列 200，`CallerRunsPolicy` 不丢任务）并行聚合；登录日志用 `@Async` 异步写 Redis List（LTRIM 保留最近 200 条），不阻塞登录响应。实测看板接口命中缓存 31 ms、未命中 62 ms。

## 七、常见问题

1. **启动报「数据库访问失败」**：确认 MySQL 已启动、`application.yml` 账号密码正确、`health_management` 库已导入。
2. **前端 401 跳回登录页**：令牌默认 12 小时过期，重新登录即可；如需调整修改 `health.jwt.expire-hours`。
3. **上传图片无法显示**：MinIO 模式下图片在对象存储中，由 `/files/**` 访问；本地模式下落在后端运行目录 `upload/`，由 `/upload/**` 访问。两者都要求后端与 Nginx（或 Vite 代理）正常运行。
4. **启动日志出现「MinIO 初始化失败，文件上传将降级为本地存储」**：MinIO 未启动或账号密码不对，按 `deploy/start-minio.sh` 启动即可，业务不受影响。
5. **Redis 连不上**：`spring.data.redis.*` 配置与环境变量 `REDIS_HOST/REDIS_PORT` 检查一下；Redis 不通时缓存与黑名单失效，但登录、业务接口仍可用。
6. **端口冲突**：后端端口在 `application.yml` 的 `server.port`，前端在 `vite.config.js` 的 `server.port` 与 `proxy` 中同步修改。
7. **`npm run build` 提示 rollup 原生模块被系统策略阻止**：属于个别机器的应用控制策略限制，可在允许 Node 原生模块的环境下构建，或使用 `npm run dev` 进行开发调试。

## 八、测试与部署

**测试**：`deploy/api-test.sh` 覆盖功能、接口、权限、异常、缓存与对象存储共 124 条用例，在服务器上一条命令即可回归：

```bash
BASE=http://127.0.0.1:8085/api bash deploy/api-test.sh
```

实测 124/124 全部通过（详见 `docs/系统测试报告.md`）：权限矩阵 11 项、异常场景 11 项、Redis 缓存与令牌黑名单 11 项、MinIO 上传链路 5 项；单机 2 核 4G 下轮播图接口 688 req/s、统计看板（命中缓存）约 30 ms/次。单元测试 `mvn test` 46 条全绿。

**部署**：已在 Ubuntu 22.04 + JDK 21 + MySQL 8 + Redis 6 + MinIO + Nginx 环境完成部署，Nginx 托管前端静态资源，`/api` 反代后端 8088、`/files` 反代 MinIO 9000。完整步骤、目录规划、环境变量与上线检查清单见 `docs/部署说明.md`；`deploy/` 下提供 `nginx.conf`、后端与 MinIO 启停脚本、systemd 服务单元。

## 八·补、界面设计与交互优化

界面层按「整体布局 → 公共组件 → 导航菜单 → 三类工作台」四步完成重构，设计变量集中在 `frontend/src/assets/styles.css`（主色 `#2f7ae5`、侧栏深海军蓝渐变、12px 卡片圆角、三档阴影），同时覆盖 Element Plus 的主色梯度与圆角，业务页面无需逐页改样式：

- **布局**：240px 可折叠侧栏（品牌区 + 角色视角条 + 分组导航 + 版本条）+ 64px 磨砂顶栏（折叠、面包屑、刷新、全屏、用户菜单）+ 内容区页面切换动效；`<992px` 侧栏转为抽屉。
- **导航**：完全由 `router` 的 `meta.roles / meta.group / meta.icon` 驱动，按角色过滤与分组，首页标题随角色变化。
- **公共组件**：新增 `PageHeader`、`StatCard`、`ChartCard`、`StatusTag`，重写 `CrudView`（记录数、刷新、带图标搜索、序号列、空状态、弹窗与上传交互），13 个管理页零改动即可生效。
- **工作台**：管理员（指标卡 + 三张图表 + 高风险预警 + 待处理事项 + 系统信息条）、学生（问候 Hero + 评级圆环 + 轮播 + 体检指标区间条 + 快捷入口 + 我的预约）、医生（待接诊队列一键接诊 + 进行中会话 + 问卷审核）。

细节与验证结果见 `docs/界面设计说明.md`。

## 九、可扩展方向

- 接入真实智能问诊/预测模型（替换 `PredictionService` 的规则库）
- 增加体检报告 PDF 上传与解析、健康趋势图表
- 微信小程序端、消息推送（预约提醒、审核结果通知）
- 数据导出（Excel 报表）、操作日志与审计

## 十、版本与发布信息

**当前版本：v1.0.0（2026-12-18）**，代码分支 `cj`，远端 `ssh://git@ssh.github.com:443/Yhg1123/campushealth.git`。

发布状态：已通过最终版本检查（页面 10 条路由、业务接口 14 个、三角色登录、缓存与异常处理全部正常），可交付演示。检查明细见 `docs/最终版本检查记录.md`。

现场答辩请按 `docs/现场演示指引.md` 的 8 分钟动线走，演示前先跑该文档第一节的三条检查命令。

### 文档索引

| 文档 | 内容 |
| --- | --- |
| `docs/系统设计说明.md` | 需求分析、架构设计、数据模型、接口清单 |
| `docs/界面设计说明.md` | 布局、设计变量、公共组件、三类工作台界面 |
| `docs/技术方案-Redis与MinIO.md` | Redis 缓存与 MinIO 对象存储的技术选型与实现 |
| `docs/需求对照表.md` | 任务书要求与实现位置的逐条对照 |
| `docs/系统测试报告.md` | 功能、接口、权限、异常、性能测试结论（124 条用例） |
| `docs/联调验证记录.md` | 前后端联调过程与接口整合、异常处理验证 |
| `docs/界面兼容性与交互测试记录.md` | 6 档分辨率兼容测试 + 12 条交互用例 + 问题分类 |
| `docs/部署说明.md` | 部署步骤、目录规划、环境变量、上线检查清单 |
| `docs/部署与运行环境验证.md` | 服务器实际部署与运行环境验证数据 |
| `docs/最终版本检查记录.md` | 发布前的整体检查结论与版本对应关系 |
| `docs/现场演示指引.md` | 演示动线、话术、应急处理 |
| `docs/开发迭代记录.md` | 分支策略与各阶段迭代记录 |

### 本地/服务器快速启动

```bash
# 服务器（Linux）
mysql -uroot -p < sql/health_management.sql          # 初始化数据库
bash deploy/start-backend.sh                          # 启动后端，8088
sudo nginx -c /opt/health/deploy/nginx.conf           # 启动 Nginx，8085

# 本地开发（Windows）
start-backend.bat                                     # 后端 8088
start-frontend.bat                                    # 前端 5173
```
