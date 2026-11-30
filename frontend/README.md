# 校园健康前端

Vue 3 + Vite，包含学生、医生和管理员 25 个工作页面。当前版本通过 /api 调用 Spring Boot，使用服务端会话和 MySQL 数据，浏览器不再保存整库业务资料。

完整项目请在根目录双击 `一键启动.bat`；本目录的 `启动前端.cmd` 也会调用完整项目启动入口。初始账号和运行说明见根目录 README。

## 开发

```powershell
npm install
npm run dev
npm run build
npm test
```

开发服务器默认把 /api 代理到 127.0.0.1:8080。完整生产构建由本地 Node 预览服务器代理到实际启动的 API 端口。

## 结构

- src/App.vue：真实登录、导航、账户操作和异步对话框。
- src/api.mjs：同源 API、CSRF 令牌、超时及错误处理。
- src/server-store.js：服务端工作空间、业务命令和定期同步。
- src/store.js：统一导出入口。
- src/pages/：三类角色页面。
- src/components/：档案、数据导出、分页、状态与图标。
- src/seed.js：六位组员的课程测试初始资料源，供后端 seed.json 生成；运行页面不使用此文件代替数据库。
- tests/：静态服务与数据工具单元测试、完整服务端 UI 回归脚本。

完整浏览器回归请在根目录执行 node scripts/test-ui.mjs，脚本使用独立测试数据库。DeepSeek 真实调用的可选检查为 frontend/tests/ai-live.cjs，会调用已配置服务并产生 API 用量。
