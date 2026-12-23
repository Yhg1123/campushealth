# 冯靖宸负责模块 - 提取说明

这个文件夹是从完整项目 `E:\idea java\campushealth`（GitHub `Yhg1123/campushealth`，`dev` 分支）中，按 `docs/module-code-index.md` 和source标签提取出来的**个人负责模块source副本**。

- `source\` 按原项目目录结构存放，方便直接用 IDEA 打开查看。
- 这是source提取包，单独不能启动；**要演示请用完整项目**，双击下面 `run-demo\start-demo.bat` 即可（它会调用完整项目 `.runtime` 里的启动脚本）。
- 提取日期：2026-12-23；完整项目版本：`dev` 分支 `cec3926`。

## 我负责的模块与核心文件

| 模块 | 前端 | 后端 | 测试/入口 |
| --- | --- | --- | --- |
| 【在线问诊】 | `source\frontend\src\components\ConsultationWorkspace.vue`、`ConsultationHeader.vue`、`ConsultationFacts.vue`、`PhraseTextarea.vue`、`frontend\src\use-conversation.js`、`server-store.js`（第 94 行起） | `ConsultationService.java`、`BusinessController.java`（第 69 行起）、`WorkspaceService.java`（第 106 行起） | `scripts\test-backend.mjs`、`frontend\tests\conversation-reading-flow.cjs`、`consultation-facts.test.mjs` |
| 【智能候诊】 | `ConsultationWorkspace.vue`（第 147 行进度）、`ConsultationHeader.vue`、`AiReplyProgress.vue`、`AiReplyText.vue`、`frontend\src\ai-reply-layout.mjs`、`server-store.js`（第 141 行） | `ConsultationAssistant.java`、`AiService.java`、`AiController.java`、`AiReplyStream.java`、`AiHttpClient.java`、`AssistantProgress.java` | `backend\src\test\...\AiReplyStreamTest.java`、`scripts\test-assistant.mjs`、`test-assistant-progress.mjs`、`frontend\tests\assistant-flow.cjs`、`ai-progress-flow.cjs` |
| 【体检登记】 | `ExamEntry.vue`、`ExamFindings.vue`、`CheckupGuide.vue`、`frontend\src\checkup-guide.mjs`、`checkup.css` | `ExamMeasurements.java`、`CheckupGuide.java`、`AppointmentService.java`（第 159、229、246、295、346、361、365 行相关方法）、`BusinessController.java`（第 49 行起） | `ExamMeasurementsTest.java`、`scripts\test-ui.mjs` / `frontend\tests\e2e-server.cjs`（第 457 行起） |
| 【医生签到】 | `DoctorAttendance.vue`、`DoctorAvailability.vue`、`DoctorVisitStatus.vue`、`frontend\src\doctor-attendance.js`、`attendance.css` | `DoctorAttendance.java`、`DoctorAttendanceController.java`、`DoctorPresence.java` | `DoctorAttendanceTest.java`、`scripts\test-attendance.mjs`、`frontend\tests\attendance-flow.cjs` |
| 【院外转诊】 | `server-store.js`（第 105 行 `createReferral`）、`DoctorPages.vue`（已结束问诊操作） | `ReferralService.java`、`BusinessController.java`（第 81 行）、`WorkspaceService.java`（第 207 行） | `ReferralServiceTest.java`、`scripts\test-backend.mjs` |

> 说明：`DoctorPages.vue`、`StudentPages.vue`、`server-store.js`、`BusinessController.java`、`WorkspaceService.java`、`AppointmentService.java` 是公共/共享文件，里面同时包含其他组员的代码，本包只作为你负责部分的上下文保留。
> 数据库相关迁移放到了 `source\backend\src\main\resources\db\migration\`：`V1`、`V7`、`V9`、`V12`、`V14`、`V20`、`V22`、`V24`。

## 怎么给老师演示

**启动演示环境**：双击 `run-demo\start-demo.bat`，浏览器会自动打开 `http://127.0.0.1:5173/`。环境使用隔离测试数据库，不会动线上或真实数据。停止时双击 `run-demo\stop-demo.bat`。

演示账号（密码都是 `Campus@2026`）：
- 医生：`DEMO-D001`（也可以 `DEMO-D002`）
- 学生：`DEMO-S001`（还有 `S002`~`S006`）
- 管理员：`DEMO-A001`

推荐演示顺序：

1. **在线问诊 + 智能候诊**：学生 `DEMO-S001` 登录 → 发起问诊 → 勾选“智能候诊”（若页面显示）→ 提交；医生 `DEMO-D001` 登录 → 医生工作台“待接诊” → 点击“接诊此问诊” → 查看学生咨询内容 + 智能候诊回复 → 在“医生回复内容”输入并发送 → 可点“智能摘要草稿”生成交接摘要 → 填归档意见后“结束问诊”。可顺便展示长消息展开、搜索历史消息、保留未发送草稿。
2. **体检登记**：管理员 `DEMO-A001` 准备体检排班/预约 → 学生端预约并报到 → 医生 `DEMO-D001` 在体检待办中核验到场 → 在 `ExamEntry.vue` 对应页面录入分项结果 → 保存/提交分项 → 医生汇总并归档 → 学生端健康档案可见体检结果。
3. **医生签到**：医生登录后侧栏“医生签到/在岗状态” → “签到并开始接诊” → 暂离/恢复在线 → 签退；学生端选择医生时能看到在岗状态。
4. **院外转诊**：医生在工作台打开已结束问诊 → 选择转诊机构并填写转诊建议 → 学生在健康档案/问诊记录里看到转诊记录。

## IDEA 打开

用 IDEA 打开 `E:\idea java\campushealth`（完整可运行项目）查看和调试；本文件夹里的 `source` 目录也可以用 IDEA 作为普通source目录打开，用于快速浏览和讲解。代码中可以用全局搜索关键词定位你的模块：

- `【在线问诊】`
- `【智能候诊】`
- `【体检登记】`
- `【医生签到】`
- `【院外转诊】`

逐文件对应关系可看 `source\docs\module-code-index.md`。
