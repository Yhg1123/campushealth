# 登录轮播的 Redis 缓存

登录页 LoginPage.vue 进入时请求 GET /api/login-banners。PosterImageController 通过 LoginBannerCache 读取匿名访客可见的 JSON 列表。浏览器响应仍是 no-store，X-Banner-Cache 可为 MISS、HIT 或 BYPASS。JSON 不含账号、会话、健康数据或图片二进制。

服务器通过 Ubuntu 软件包 redis-server 运行 Redis。专用实例只绑定 127.0.0.1:6379，启用 protected-mode 和随机密码，maxmemory 24mb、allkeys-lru，关闭 RDB 自动快照和 AOF。配置文件 /etc/redis/campus.conf 由 redis.conf 最后 include，权限 root:redis 0640。后端 /etc/campus-health/service.env 配置 CAMPUS_REDIS_PORT 和 CAMPUS_REDIS_PASSWORD，权限 0600。凭据不得进入仓库。未配置端口时直接查库。不要让隔离环境复用生产 Redis。

## 失效和回退

- 键为 campus:login-banners:日期:代号。日期使用业务时区，跨日重新按展示期选取。GET 未命中时调用 PosterService.loginList(false) 并以 SETEX 写入 60 秒。
- 管理端新增、修改、启用或停用登录海报后，AdminService 在事务提交后切换代号并删除旧键。进行中的旧查询即使稍后返回，也无法污染新代号。该机制针对当前单 Java 实例；横向扩容前需共享版本或广播失效。
- Redis 不可用时回源 MySQL。GET /api/login-banners/images/{id} 仍独立查询 MySQL 验证图片是否公开，再通过 PosterStorage 读取私有桶。管理列表和已登录用户的数据不经过此缓存。

## 核对

在浏览器网络面板查看 login-banners 的响应头。过期后第一次为 MISS，立即刷新应为 HIT。轮播自动翻页只切换浏览器已有数据。隔离测试先设置独立的 CAMPUS_REDIS_PORT 和可选密码，再运行 node scripts/test-backend.mjs。scripts/test-posters.mjs 覆盖发布、重复读取、停用、撤回图片。未开启 Redis 时原接口仍可使用。
