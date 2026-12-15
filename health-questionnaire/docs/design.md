# 健康问卷模块设计说明

## 1. 需求范围

对应任务卡片“健康问卷模块基础开发”：

> 实现问卷、题目、选项及回答记录的数据模型与基础接口。

本模块只负责后端数据模型和基础接口，不包含前端页面、统计报表、登录鉴权、导出、逻辑跳题等扩展功能。目标是做到：

- 数据模型关系清晰，能通过外键保证基本一致性；
- 通过接口完成“建问卷 → 配题和选项 → 发布 → 提交 → 查询作答记录”的完整闭环；
- 有可执行的建表脚本、自动化测试和可现场演示的材料。

## 2. ER 图

```mermaid
erDiagram
    questionnaire ||--o{ question : "包含"
    question ||--o{ question_option : "拥有"
    questionnaire ||--o{ answer_record : "收到"
    answer_record ||--o{ answer_item : "由...组成"
    question ||--o{ answer_item : "被回答"
    question_option ||--o{ answer_item : "被选择"

    questionnaire {
        bigint id PK
        varchar title
        varchar description
        tinyint status
        datetime created_at
        datetime updated_at
    }
    question {
        bigint id PK
        bigint questionnaire_id FK
        varchar type
        varchar title
        tinyint is_required
        int sort_order
    }
    question_option {
        bigint id PK
        bigint question_id FK
        varchar content
        int sort_order
    }
    answer_record {
        bigint id PK
        bigint questionnaire_id FK
        varchar respondent
        datetime submitted_at
    }
    answer_item {
        bigint id PK
        bigint record_id FK
        bigint question_id FK
        bigint option_id FK
        varchar text_answer
    }
```

## 3. 数据字典

### 3.1 questionnaire（问卷）

| 字段 | 类型 | 约束/说明 |
|---|---|---|
| id | BIGINT | 主键，自增 |
| title | VARCHAR(200) | 非空，问卷标题 |
| description | VARCHAR(2000) | 问卷描述，可空 |
| status | TINYINT | 非空，默认 0：0 草稿、1 已发布、2 已关闭 |
| created_at | DATETIME | 创建时间 |
| updated_at | DATETIME | 更新时间 |

索引：`status`、`created_at`。

### 3.2 question（题目）

| 字段 | 类型 | 约束/说明 |
|---|---|---|
| id | BIGINT | 主键，自增 |
| questionnaire_id | BIGINT | 外键，所属问卷；删除问卷时级联删除 |
| type | VARCHAR(20) | 非空：SINGLE、MULTIPLE、TEXT、RATING |
| title | VARCHAR(500) | 非空，题干 |
| is_required | TINYINT(1) | 非空，默认 0，是否必答 |
| sort_order | INT | 非空，默认 0，题目排序 |

索引：`(questionnaire_id, sort_order)`。

### 3.3 question_option（选项）

| 字段 | 类型 | 约束/说明 |
|---|---|---|
| id | BIGINT | 主键，自增 |
| question_id | BIGINT | 外键，所属题目；删除题目时级联删除 |
| content | VARCHAR(500) | 非空，选项内容 |
| sort_order | INT | 非空，默认 0，选项排序 |

索引：`(question_id, sort_order)`。  
说明：表名使用 `question_option` 而不是 `option`，避免与数据库保留字冲突。

### 3.4 answer_record（一次作答记录/一份答卷）

| 字段 | 类型 | 约束/说明 |
|---|---|---|
| id | BIGINT | 主键，自增 |
| questionnaire_id | BIGINT | 外键，所属问卷 |
| respondent | VARCHAR(100) | 作答人标识，可空（基础版本支持匿名） |
| submitted_at | DATETIME | 提交时间 |

索引：`(questionnaire_id, submitted_at)`。  
删除问卷时不级联删除作答记录（`ON DELETE RESTRICT`），避免误删历史数据；业务层也只允许删除草稿问卷。

### 3.5 answer_item（答案明细）

| 字段 | 类型 | 约束/说明 |
|---|---|---|
| id | BIGINT | 主键，自增 |
| record_id | BIGINT | 外键，所属作答记录；删除作答记录时级联删除 |
| question_id | BIGINT | 外键，题目 |
| option_id | BIGINT | 所选选项，可空；单选题/多选题使用 |
| text_answer | VARCHAR(1000) | 文本答案，可空；简答题/评分题使用 |

索引：`record_id`、`question_id`、`option_id`。

## 4. 设计理由（答辩重点）

### 4.1 为什么把作答记录拆成 answer_record 和 answer_item？

- 一次提交是一个整体，需要记录提交时间、作答人、属于哪份问卷，放在 `answer_record`。
- 一次提交包含多道题的答案，每道题的答案是一条 `answer_item`，符合“一次作答 1:N 答案明细”。
- 如果把每道题的答案直接塞进一张表，提交时间和作答人会重复存储，也不方便查询“一次提交的完整内容”。
- 拆开之后，提交接口可以放在一个事务中：先插入 `answer_record`，再批量插入 `answer_item`，要么全部成功，要么全部失败。

### 4.2 多选题怎么保存？

多选每选中一个选项插入一条 `answer_item`。例如选了 A、B 两个选项，就在 `answer_item` 中存两条记录，`option_id` 分别为 A 和 B，`record_id`、`question_id` 相同。  
查询详情时按 `question_id` 分组，就能还原成题目下的多个选中项。这样做可以继续使用选项表和选项外键，保证每个选择都能被校验和统计，比把选项 id 拼成字符串更规范。

### 4.3 为什么发布后不能修改题目和选项？

答卷一提交就会引用 `question_id` 和 `option_id`。如果允许修改已发布问卷的题目结构，历史答卷的含义可能发生变化，比如删除选项、改题干、改题型。因此当前策略是：

- 只有草稿状态可以增删改题目和选项；
- 发布前校验每道选择题至少两个选项、文本/评分题没有选项；
- 已发布问卷只允许关闭，不允许回退到草稿。

这是一个“基础版本”的取舍。如果以后需要支持发布后改题，可以引入问卷版本号（发布快照），让每份答卷关联具体版本。

### 4.4 怎么保证答案与题目、选项匹配？

- 提交时先查出该问卷的全部题目，建立 `questionId -> Question` 映射；
- 校验每条答案的 `questionId` 必须属于当前问卷；
- 校验 `optionId` 对应的选项必须属于该题目；
- 按题型分别校验：单选恰好一个选项、多选至少一个且不重复、文本必填且不能选选项、评分填 1~5 的整数；
- 所有必答题必须出现在答案里；
- 以上都在同一个 `@Transactional` 方法中完成，任何一步失败都不会写入数据。

### 4.5 删除数据时如何处理？

- 删除题目：先删该题全部选项，再删题目（数据库也配置了级联）；
- 删除问卷：仅草稿可删，先删题目选项、题目，再删问卷；
- 作答记录关联问卷使用 `RESTRICT`，避免误删有作答记录的问卷；
- 答案明细关联作答记录使用 `CASCADE`，删除一次作答记录时明细一起删除。

## 5. 状态流转

```mermaid
stateDiagram-v2
    [*] --> DRAFT : 创建问卷
    DRAFT --> PUBLISHED : 发布（至少一道题且题目合法）
    PUBLISHED --> CLOSED : 关闭
    DRAFT --> [*] : 删除
    CLOSED --> CLOSED
```

当前实现不允许 `PUBLISHED -> DRAFT`、`CLOSED -> PUBLISHED` 等回退操作。

## 6. 校验规则清单

| 对象 | 规则 |
|---|---|
| 问卷 | 标题非空且不超过 200 字符；描述不超过 2000 字符；分页 size 1~100 |
| 状态 | 只能是 0/1/2；只允许草稿→发布、发布→关闭 |
| 发布 | 至少一道题；选择题至少两个选项；非选择题不能有选项 |
| 题目 | 题干非空且不超过 500 字符；题型只能是 4 种枚举值 |
| 选项 | 内容非空且不超过 500 字符；同一题目下不能重复；只有选择题可以维护选项 |
| 作答 | 只有已发布问卷可以提交；答案非空；同一题目不能重复提交答案 |
| 答案 | 必答题必须作答；选项必须属于当前题目；单选 1 个、多选至少 1 个且不重复；文本题必填且不超过 1000 字符；评分题 1~5 整数 |
| 分页 | 页码 ≥ 1，每页 1~100 条 |

## 7. 统一返回与异常

成功：

```json
{
  "code": 0,
  "message": "success",
  "data": {}
}
```

失败：HTTP 状态码与业务 `code` 同步，例如：

```json
{
  "code": 400,
  "message": "必答题未作答：您平均每天睡眠时长是多少？"
}
```

异常统一由 `GlobalExceptionHandler` 处理：

- 业务异常 `BusinessException`：400/404/409/500；
- Bean Validation 参数异常：400；
- 请求体格式错误：400；
- 唯一键冲突：409；
- 其他未预期异常：500，并记录日志。

## 8. 可能被老师追问的问题

**问：为什么用五张表，不是“问卷、题目、选项、回答记录”四张？**  
答：回答记录本身是“一次提交”，里面包含多道题的答案，需要再拆一层答案明细。四张表如果把整份答案塞成 JSON，查询和校验都不方便，也不利于统计某个选项被选了多少次。

**问：多选题答了多个选项，一条 answer_item 放不下怎么办？**  
答：多选每个选项一条明细，同一 `record_id` + `question_id` 下有多条记录；查询时按题目聚合。

**问：如果两个人同时提交会怎样？**  
答：每个人生成独立的 `answer_record`，互不影响；`answer_record.id` 自增主键区分记录。当前基础版本没有做提交幂等，后续可按“问卷 + 用户 + 幂等 token”加唯一约束。

**问：没有登录，怎么知道谁答的？**  
答：基础版本通过可选的 `respondent` 保存昵称或匿名标识。接入登录后，可以改成从 JWT/Session 中取用户 id，并将该字段设置为非空，或者保留匿名提交的 token。

**问：分页是怎么做的？**  
答：使用 MyBatis-Plus 的 `Page` 和 `PaginationInnerInterceptor` 分页插件，数据库执行 count 和 limit，返回统一 `PageResult`。

**问：怎么保证提交的多条数据不会写一半？**  
答：提交方法标注 `@Transactional`，插入作答记录和所有答案明细在同一个事务里，任一条校验或插入失败都会回滚。

**问：如果以后要做问卷统计、导出或逻辑跳题怎么办？**  
答：统计可以基于 `answer_record` + `answer_item` + `question_option` 聚合；导出可以基于相同数据生成 Excel；逻辑跳题需要在题目上加跳转规则字段，并在提交校验和前端渲染时共同处理，属于下一阶段扩展。

## 9. 已知边界与后续扩展

- 未接入登录鉴权，未做接口权限分级。
- 未做问卷版本快照，发布后禁止修改题目结构。
- 未做防重复提交/幂等控制。
- 未做问卷统计、导出、图片/附件题型、逻辑跳题。
- 评分题当前用 `text_answer` 保存 1~5 的整数字符串，后续可以增加分数字段或题型配置。
- 未做软删除和操作审计。
