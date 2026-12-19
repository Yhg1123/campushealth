# 健康问卷模块基础开发（Spring Boot）

对应任务卡片：**健康问卷模块基础开发**  
任务描述：实现问卷、题目、选项及回答记录的数据模型与基础接口。

这是一个可独立运行的 Spring Boot 后端模块，聚焦“问卷—题目—选项—作答记录”四类核心数据，提供完整的基础接口、建表脚本、测试和演示材料，可直接作为课程作业/小组项目的交付物，也便于迁入团队现有工程。

## 技术栈

| 项目 | 版本 |
|---|---|
| Java | 17 |
| Spring Boot | 3.4.4 |
| MyBatis-Plus | 3.5.12 |
| 数据库 | MySQL 8（测试使用 H2 MySQL 模式） |
| 缓存 | Redis（已发布问卷详情） |
| 对象存储 | MinIO（问卷封面图片） |
| 接口文档 | Springdoc OpenAPI / Swagger UI |
| 构建工具 | Maven Wrapper |

## 已实现内容（对应老师检查点）

- **数据模型**：`questionnaire`、`question`、`question_option`、`answer_record`、`answer_item` 五张表，含外键、索引和级联策略；作业二新增 `questionnaire_cover` 封面元数据表。
- **基础接口**：问卷、题目、选项的增删改查，问卷发布/关闭，提交答卷，查询作答记录列表和详情。
- **Redis**：`GET /api/questionnaires/{id}/published` 缓存已发布问卷详情，TTL 10 分钟；修改/发布/关闭/删除时清缓存；Redis 不可用时回退 MySQL。
- **MinIO**：`POST/GET/DELETE /api/questionnaires/{id}/cover` 上传、读取、删除问卷封面；MySQL 只保存对象 key。
- **前端**：`/questionnaire-demo.html` 演示新建问卷、上传封面、发布、学生填写和 Redis 读取。
- **业务校验**：题型枚举、必答题校验、选项归属校验、单选/多选/文本/评分规则、状态流转规则、发布前校验。
- **统一规范**：统一返回体 `Result`、分页返回 `PageResult`、全局异常处理、参数校验。
- **测试**：MockMvc 接口级集成测试 + Redis/MinIO 单元测试，共 13 个测试。
- **文档与演示**：Swagger、`.http` 请求文件、Postman 集合、PowerShell 一键演示脚本、ER 图和设计说明；作业二说明见 `docs/作业二-模块报告.md`。

## 目录结构

```text
health-questionnaire/
├─ src/main/java/com/example/questionnaire/
│  ├─ controller/     # 问卷、题目、选项、作答记录接口
│  ├─ service/        # 业务逻辑与校验
│  ├─ mapper/         # MyBatis-Plus Mapper
│  ├─ entity/         # 五张表对应的实体
│  ├─ dto/            # 请求参数与校验注解
│  ├─ vo/             # 返回给前端的数据结构
│  ├─ enums/          # 问卷状态、题型枚举
│  ├─ common/         # 统一返回、分页、异常处理
│  └─ config/         # 分页插件、OpenAPI 配置
├─ src/main/resources/
│  ├─ application.yml
│  └─ db/schema.sql   # MySQL 建表脚本
├─ src/test/          # H2 测试配置与接口测试
├─ docs/
│  ├─ design.md       # ER 图、数据字典、业务规则、答辩说明
│  ├─ verification.md # 本地测试与 MySQL 冒烟验证记录
│  ├─ api.http        # IDEA/VS Code 可直接发送的接口示例
│  └─ health-questionnaire.postman_collection.json
├─ scripts/demo.ps1   # 一键演示：创建 → 发布 → 提交 → 查询
├─ docker-compose.yml # 本地 MySQL
└─ pom.xml
```

## 快速启动

### 1. 准备环境

- JDK 17 或以上。终端执行 `java -version` 确认；如果默认仍是 JDK 8，请先切换 `JAVA_HOME`。
- MySQL 8。本文以 Docker 为例，也可以使用本机已安装的 MySQL。
- Redis（默认 `localhost:6379`，环境变量 `REDIS_HOST` / `REDIS_PORT` 可覆盖）。
- MinIO（默认 `http://localhost:9000`，`minioadmin/minioadmin`；环境变量 `MINIO_ENDPOINT`、`MINIO_ACCESS_KEY`、`MINIO_SECRET_KEY`、`MINIO_BUCKET` 可覆盖）。
- 没有 Redis/MinIO 时模块仍可启动：缓存自动回退 MySQL，只有封面接口不可用。

Windows PowerShell 示例：

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-17'
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
```

### 2. 启动 MySQL

```powershell
docker compose up -d
```

默认创建数据库 `health_questionnaire`，账号 `root`，密码 `root`。  
应用启动时也会自动执行 `src/main/resources/db/schema.sql` 建表（`CREATE TABLE IF NOT EXISTS`，可重复执行）。

如果电脑上已经安装了 MySQL（例如 Windows 服务 `MySQL80`），不需要 Docker。先确认 root 密码，然后通过环境变量启动即可。应用会尝试自动创建 `health_questionnaire` 数据库；如果账号没有建库权限，可先手动创建：

```sql
CREATE DATABASE IF NOT EXISTS health_questionnaire
  DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

连接信息通过环境变量设置，默认值如下：

| 环境变量 | 默认值 |
|---|---|
| `DB_HOST` | `localhost` |
| `DB_PORT` | `3306` |
| `DB_NAME` | `health_questionnaire` |
| `DB_USERNAME` | `root` |
| `DB_PASSWORD` | `root` |

例如使用本机 MySQL 且密码不是默认值时：

```powershell
$env:DB_PASSWORD = '<你的MySQL密码>'
.\mvnw.cmd spring-boot:run
```

### 3. 启动应用

```powershell
.\mvnw.cmd spring-boot:run
```

Linux/macOS：

```bash
./mvnw spring-boot:run
```

启动后访问：

- Swagger UI：<http://localhost:8080/swagger-ui.html>
- OpenAPI JSON：<http://localhost:8080/v3/api-docs>

### 4. 运行测试

```powershell
.\mvnw.cmd test
```

测试使用 H2（MySQL 兼容模式）自动建表和清库，不依赖本机 MySQL。

### 5. 一键演示

应用启动后执行：

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\demo.ps1
```

脚本会自动完成：创建带 4 道题的问卷 → 发布 → 提交答卷 → 查询作答记录列表和详情，并打印关键结果。也可以直接使用 Swagger UI 手动演示。

## 接口清单

### 问卷

| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/api/questionnaires` | 创建问卷，可同时创建题目和选项 |
| GET | `/api/questionnaires?page=1&size=10&status=&keyword=` | 分页查询，支持状态筛选和标题模糊查询 |
| GET | `/api/questionnaires/{id}` | 查询详情，含题目和选项 |
| PUT | `/api/questionnaires/{id}` | 修改标题、描述 |
| PATCH | `/api/questionnaires/{id}/status` | 状态流转：0 草稿 → 1 已发布 → 2 已关闭 |
| DELETE | `/api/questionnaires/{id}` | 删除问卷（仅草稿） |

### 题目

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/questionnaires/{questionnaireId}/questions` | 题目列表（含选项） |
| GET | `/api/questionnaires/{questionnaireId}/questions/{questionId}` | 题目详情 |
| POST | `/api/questionnaires/{questionnaireId}/questions` | 新增题目 |
| PUT | `/api/questionnaires/{questionnaireId}/questions/{questionId}` | 修改题目并整体替换选项 |
| DELETE | `/api/questionnaires/{questionnaireId}/questions/{questionId}` | 删除题目及其选项 |

### 选项

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/questionnaires/{questionnaireId}/questions/{questionId}/options` | 选项列表 |
| POST | `/api/questionnaires/{questionnaireId}/questions/{questionId}/options` | 新增选项 |
| PUT | `/api/questionnaires/{questionnaireId}/questions/{questionId}/options/{optionId}` | 修改选项 |
| DELETE | `/api/questionnaires/{questionnaireId}/questions/{questionId}/options/{optionId}` | 删除选项 |

### 作答记录

| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/api/questionnaires/{questionnaireId}/submissions` | 提交答卷（仅已发布问卷） |
| GET | `/api/questionnaires/{questionnaireId}/submissions?page=1&size=10` | 分页查询该问卷的作答记录 |
| GET | `/api/submissions/{recordId}` | 查询单次作答详情（按题目分组） |

### 请求与返回示例

创建问卷（可嵌套创建题目和选项）：

```json
{
  "title": "健康生活方式问卷",
  "description": "用于演示",
  "questions": [
    {
      "title": "您平均每天睡眠时长是多少？",
      "type": "SINGLE",
      "required": true,
      "sortOrder": 1,
      "options": [
        {"content": "少于6小时"},
        {"content": "6-8小时"},
        {"content": "8小时以上"}
      ]
    },
    {
      "title": "您平时有哪些运动习惯？",
      "type": "MULTIPLE",
      "required": true,
      "options": [
        {"content": "跑步"},
        {"content": "游泳"},
        {"content": "基本不运动"}
      ]
    },
    {
      "title": "您对健康管理还有什么建议？",
      "type": "TEXT",
      "required": false
    }
  ]
}
```

提交答卷：

```json
{
  "respondent": "刘勇志",
  "answers": [
    {
      "questionId": 1,
      "optionIds": [2]
    },
    {
      "questionId": 2,
      "optionIds": [4, 5]
    },
    {
      "questionId": 3,
      "textAnswer": "保证充足睡眠并坚持运动"
    }
  ]
}
```

统一返回格式：

```json
{
  "code": 0,
  "message": "success",
  "data": {}
}
```

`code = 0` 表示成功；失败时返回 HTTP 400/404/409/500 和对应 `code`、`message`。

## 数据模型与业务规则摘要

五张表的关系：

- 一个问卷包含多道题目；
- 一道题目包含多个选项（仅选择题）；
- 一份问卷对应多条作答记录；
- 一次作答记录对应多条答案明细；
- 单选题/多选题的答案保存所选选项 id，文本题/评分题的答案保存在 `text_answer`。

关键规则：

1. 新问卷为草稿状态；状态只能 `0 草稿 → 1 已发布 → 2 已关闭`，不能回退。
2. 只有草稿状态可以增删改题目和选项，避免已发布问卷的题目结构被改动导致历史答卷无法解释。
3. `SINGLE`/`MULTIPLE` 至少两个选项；`TEXT`/`RATING` 不能有选项；同一题目下选项内容不能重复。
4. 只有已发布问卷可以提交答案；必答题必须作答；选项必须属于对应题目；单选恰好选一个，多选至少选一个且不能重复；评分题填 1~5 的整数。
5. 问卷、题目、选项、作答记录均支持按 id 查询，列表接口支持分页。

更完整的 ER 图、数据字典、设计理由和答辩问答见 [docs/design.md](docs/design.md)。

## 测试覆盖

- 创建问卷（含嵌套题目/选项）并查询详情、列表、修改标题。
- 草稿下题目和选项的新增、修改、删除以及整体替换选项。
- 重复选项、文本题设置选项等校验。
- 状态流转、空问卷不能发布、发布后不能修改题目/选项/删除问卷。
- 草稿不能提交、已关闭不能提交。
- 正常提交多题型答卷、查询作答记录详情和分页列表。
- 必答题缺失、选项不属于当前题目、同一题目重复作答、多选重复选项等异常场景。
- OpenAPI 文档接口可正常访问。

## 交付清单（可直接对照检查）

| 交付物 | 位置 |
|---|---|
| 可运行代码 | 本工程，运行 `mvnw spring-boot:run` |
| 数据模型/建表脚本 | `src/main/resources/db/schema.sql` |
| ER 图与设计说明 | `docs/design.md` |
| 接口文档 | Swagger UI、`docs/api.http`、Postman 集合 |
| 测试代码与测试结果 | `src/test/`，执行 `mvnw test` 截图/保存日志；已有记录见 `docs/verification.md` |
| 演示流程 | `scripts/demo.ps1` 或 Swagger UI |
| 答辩材料 | `docs/design.md` 中的设计理由与问答 |

建议把工程压缩包、数据库脚本、Swagger 截图、测试通过截图、演示录屏（或运行截图）作为附件上传到任务卡片，并在评论区写清仓库分支和启动方式。

## 与团队工程合并时的注意事项

- 本工程包名为 `com.example.questionnaire`，合并时可整体迁移到团队工程的包名下。
- 本工程使用 Java 17 + Spring Boot 3.4 + MyBatis-Plus 3.5。如果团队工程是 Spring Boot 2.x / Java 8，需要将 `jakarta.*` 改回 `javax.*`、更换 MyBatis-Plus starter 版本后再合并。
- 当前为基础版本，未接入登录鉴权、问卷统计、导出和题目逻辑跳转。若团队已有 Spring Security/JWT，可以在 Controller 层补充权限校验；作答人字段 `respondent` 可替换为登录用户 id。
- 如果团队使用统一的返回体、分页对象或异常处理，替换 `common` 包下的对应类即可。
