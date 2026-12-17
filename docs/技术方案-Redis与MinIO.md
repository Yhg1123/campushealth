# Redis 缓存 / MinIO 对象存储 / 并发编程 技术方案

> 对应实训要求第 3 条（Java 并发编程、Redis 缓存、MinIO 对象存储）与第 4 条（单元测试）。
> 本轮已完成开发、单元测试、部署与实测，本文档可作为答辩讲解提纲。

## 一、整体结构

```
前端 Vue3 ──/api──> Nginx(8085) ──> Spring Boot(8088) ──> MySQL 8（业务数据）
                        │                  │
                        │                  ├──> Redis（缓存 / 令牌黑名单 / 登录日志）
                        └──/files──> MinIO(9000)（图片、体检报告 PDF）
```

三个中间件都做了**可降级**设计：Redis 不通 → 缓存与黑名单失效但业务可用；MinIO 不通 → 自动落本地磁盘（`./upload/`）；本机没有任何中间件也能跑通全流程，方便"每人电脑上都能运行"这条要求。

## 二、Redis 缓存

### 1. 缓存空间与 TTL（`config/RedisConfig`）

| 缓存名 | Key 示例 | TTL | 选择理由 |
| --- | --- | --- | --- |
| `dashboard` | `health:cache:dashboard::admin` | 60 秒 | 看板由 25 次 COUNT 聚合，代价高，但需要接近实时 |
| `dashboard` | `health:cache:dashboard::student:1` | 60 秒 | 学生个人看板，按学号区分 key |
| `banner` | `health:cache:banner::enabled` | 5 分钟 | 首页轮播图，读多写极少 |
| `checkupType` | `health:cache:checkupType::enabled` | 10 分钟 | 体检套餐字典，预约页频繁读取 |
| `hospital` | `health:cache:hospital::enabled` | 10 分钟 | 医院字典，预约页下拉使用 |

实现要点：

- `RedisCacheConfiguration` 统一前缀 `health:cache:`，键用 `StringRedisSerializer`，值用带类型信息的 `GenericJackson2JsonRedisSerializer`（`redis-cli get` 能直接看懂内容）；
- 字典类缓存用 `@Cacheable(sync = true)` 防缓存击穿，写操作在 Service 层重写 `save/updateById/removeById` 并加 `@CacheEvict(allEntries = true)`，改完立即生效；
- `disableCachingNullValues()` 避免缓存穿透留下空值；
- 看板"刷新数据"按钮带 `refresh=true`，`StatsController` 先 `cache.clear()` 再重算，管理端可主动拿到最新数据。

### 2. 令牌黑名单（`TokenBlacklistService`）

JWT 是无状态的，签发后服务端无法撤销。方案：

1. 签发时写入 `jti`（UUID），解析时带回 `LoginUser.tokenId`；
2. 退出登录 `POST /auth/logout` 时把 `health:token:blacklist:{jti}` 写入 Redis，TTL = 令牌剩余有效期（由 `JwtUtil#remainingSeconds` 计算），过期自动清理，不会堆积；
3. `JwtInterceptor` 每次校验先查黑名单，命中直接 401。

实测：退出后旧令牌访问 `/auth/current` 与 `/stats/student` 均返回 401；Redis 中可见键 `health:token:blacklist:f868dd98-...`，TTL 43199 秒（12 小时减已用时间）。

### 3. 登录日志（`LoginLogService`）

登录成功/失败都写一条 JSON 到 Redis List `health:log:login`（`LPUSH` + `LTRIM 0 199`，只留最近 200 条），写入用 `@Async` 丢给业务线程池，不阻塞登录响应；管理端 `GET /stats/login-logs?limit=20` 可查（仅 ADMIN）。

## 三、MinIO 对象存储

### 1. 分层设计

```
FileController  →  FileService（选实现、降级）
                     └── ObjectStorageService（接口）
                           ├── MinioObjectStorage   （type=minio，默认）
                           └── LocalObjectStorage   （type=local，降级/无中间件环境）
```

- `StorageSupport` 放纯函数：扩展名白名单（jpg/jpeg/png/gif/webp/bmp/pdf）、对象键生成 `folder/yyyyMMdd/uuid.ext`、URL 反解对象键、Content-Type 推断。抽出来的目的是**可单测**，也顺手挡住了 `../` 路径穿越与非图片文件。
- `MinioObjectStorage` 启动时 `@PostConstruct` 建桶（`health`）并设置只读桶策略（只允许 `s3:GetObject`，禁止匿名写入）；上传用流式 `putObject`，不落临时文件。
- 访问路径统一为 `/files/对象键`，由 Nginx 反代到 `127.0.0.1:9000/health/`；数据库里只存相对路径，换域名、换存储都不用洗数据。

### 2. 实测链路

```
POST /api/file/upload?folder=banner  (Bearer token)
→ {"code":200,"data":{"storage":"minio","url":"/files/banner/20261217/247e6dd9....png"}}
GET  http://127.0.0.1:8085/files/banner/20261217/247e6dd9....png  → 200 image/png（871 B，与原文件一致）
磁盘落盘：/opt/health/minio/data/health/banner/20261217/247e6dd9....png
```

非图片（`.txt`）、可执行文件、空文件、超大文件均被拒绝；未登录上传返回 401。

### 3. 生产建议（答辩可提的改进点）

当前桶策略是"匿名只读"，适合校内演示。若存体检报告等敏感文件，应改为私有桶 + 预签名 URL（`getPresignedObjectUrl`，有效期 10 分钟），并在前端点开时才换取地址。

## 四、Java 并发编程

### 1. 线程池（`config/AsyncConfig`）

| 参数 | 值 | 说明 |
| --- | --- | --- |
| core / max | 4 / 16 | 2 核 4G 机器够用，避免线程过多反而拖慢 |
| queue | 200 | 统计与日志任务都是短任务，队列不宜过大 |
| 拒绝策略 | `CallerRunsPolicy` | 队列满时回退调用线程执行，任务不丢（统计、日志都不能丢） |
| 优雅停机 | `waitForTasksToCompleteOnShutdown` + 10s | 发布重启时不丢在途任务 |
| 线程名前缀 | `health-async-` | 日志里可直接看出是业务线程池 |

### 2. 看板并行聚合（`StatsService`）

改造前：`dashboard()` 里 25 次 COUNT **串行**执行（6 个总量 + 3 个待办 + 5 个预约状态 + 4 个问诊状态 + 7 天趋势）。

改造后：按指标组拆成 `CompletableFuture`，状态分布与 7 天趋势再各自并行，最后 `join` 合并；`@Cacheable` 命中时连数据库都不查。

实测（云主机 2 核 4G，MySQL 本地）：

| 场景 | 耗时 |
| --- | --- |
| 首次请求（连接池与 JIT 预热） | 620 ms |
| 命中 Redis 缓存 | **31 ms** |
| `refresh=true`（清缓存 + 25 次查询并行重算） | **62 ms** |

### 3. 异步日志

`LoginLogService#recordAsync` 标注 `@Async("healthExecutor")`，由 `AuthService` 调用；日志序列化与 Redis 写入都在业务线程池完成，登录接口不用等落库。

## 五、单元测试与系统测试

**单元测试（46 条，`mvn test` 全绿）**

| 测试类 | 条数 | 覆盖点 |
| --- | --- | --- |
| `HealthRatingServiceEvaluateTest` | 7 | 五项指标加权、A/B/C/D 阈值、BMI 换算、血压格式容错、视力取较差眼 |
| `PredictionServiceAnalyzeTest` | 6 | 关键词匹配、危险词升级、无匹配兜底、概率封顶 95%、空症状拒绝 |
| `AuthServiceTest` | 8 | 三角色登录、密码错误、账号停用、非法角色、退出登录写黑名单 |
| `JwtUtilTest` | 6 | 签发/解析、jti 唯一、篡改拦截、换密钥失效、过期、剩余有效期 |
| `TokenBlacklistServiceTest` | 4 | TTL 写入、空值不写、命中判断、Redis 故障降级 |
| `FileServiceTest` | 6 | MinIO 优先、降级本地、空文件、非法目录、删除幂等 |
| `StorageSupportTest` | 6 | 扩展名/白名单/路径穿越、对象键唯一性、URL 反解、Content-Type |
| `StatsServiceTest` | 3 | 真实线程池下并行聚合的数值与分布顺序、查询次数、学生维度 |

**接口回归（124 条，`deploy/api-test.sh` 100% 通过）**：新增第 12 组 16 条，覆盖缓存一致性、强制刷新、越权访问看板与日志、退出后令牌失效、非法文件拒绝、MinIO 上传与回读。

## 六、部署要点

```bash
# 1. Redis
sudo apt-get install -y redis-server && sudo service redis-server start
redis-cli ping      # PONG

# 2. MinIO（官方 dl.min.io 已归档，返回 410，用镜像站）
sudo mkdir -p /opt/health/minio/bin /opt/health/minio/data
sudo curl -sL -o /opt/health/minio/bin/minio https://dl.minio.org.cn/server/minio/release/linux-amd64/minio
sudo chmod +x /opt/health/minio/bin/minio
sudo bash /opt/health/deploy/start-minio.sh     # API :9000，控制台 :9001

# 3. 后端（脚本内已导出 REDIS_* / MINIO_* 环境变量）
sudo bash /opt/health/deploy/start-backend.sh
# 启动日志应出现：MinIO 已就绪：endpoint=http://127.0.0.1:9000, bucket=health

# 4. Nginx（新增 /files/ 反代 MinIO）
sudo nginx -t -c /opt/health/deploy/nginx.conf && sudo nginx -c /opt/health/deploy/nginx.conf
```

环境变量一览（都可用 `application.yml` 默认值，不改也能跑）：

| 变量 | 默认 | 说明 |
| --- | --- | --- |
| `REDIS_HOST` / `REDIS_PORT` / `REDIS_PASSWORD` | 127.0.0.1 / 6379 / 空 | Redis 连接 |
| `STORAGE_TYPE` | minio | `minio` 或 `local` |
| `MINIO_ENDPOINT` | http://127.0.0.1:9000 | MinIO 地址 |
| `MINIO_ACCESS_KEY` / `MINIO_SECRET_KEY` | minioadmin / Minio@2026 | 账号 |
| `MINIO_BUCKET` | health | 桶名（启动自动创建） |
| `STORAGE_PUBLIC_PREFIX` | /files/ | 对外访问前缀 |
