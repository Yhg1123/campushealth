# 验证记录

> 以下内容为本地实际运行结果，可配合课堂演示复现。演示时建议再补充 Swagger 页面、测试结果和数据库表的截图。

## 1. 运行环境

| 项目 | 版本/说明 |
|---|---|
| 操作系统 | Windows |
| JDK | 17.0.12 |
| Spring Boot | 3.4.4 |
| MyBatis-Plus | 3.5.12 |
| MySQL | 8.0.42 |
| 自动化测试数据库 | H2（MySQL 兼容模式） |

## 2. 自动化测试

执行命令：

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-17'
.\mvnw.cmd test
```

结果：

```text
Tests run: 6, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

覆盖的测试场景：

1. 创建问卷（嵌套题目、选项）并查询详情、分页列表、修改基础信息。
2. 草稿状态下题目和选项的新增、修改、删除、整体替换。
3. 选项重复、文本题设置选项等参数/业务校验。
4. 状态流转、空问卷不可发布、发布后禁止修改题目和选项、禁止删除问卷。
5. 草稿或已关闭问卷不可提交。
6. 提交多题型答卷、查询作答详情和记录列表、必答题缺失、选项不属于当前题目、同一题目重复作答、多选重复选项等异常场景。
7. OpenAPI 文档接口可访问。

## 3. MySQL 8 冒烟验证

使用临时 MySQL 8.0.42 实例（端口 3307）启动应用，确认：

- 启动时自动执行 `src/main/resources/db/schema.sql`，成功创建 `questionnaire`、`question`、`question_option`、`answer_record`、`answer_item` 五张表。
- `GET /v3/api-docs` 返回 HTTP 200，Swagger/OpenAPI 文档正常生成。
- 执行 `scripts/demo.ps1` 完整跑通：创建问卷 → 查询详情 → 发布 → 提交答卷 → 查询记录列表和详情。
- 演示数据结果：1 份问卷、4 道题、6 个选项、1 条作答记录、5 条答案明细（多选题保存两条明细）。

## 4. 课堂演示建议

1. 启动 MySQL 和应用，打开 <http://localhost:8080/swagger-ui.html>。
2. 在 Swagger 中创建问卷，展示嵌套的题目和选项。
3. 发布问卷。
4. 提交一份含单选、多选、文本、评分题的答卷。
5. 查询作答记录详情，展示答案按题目分组。
6. 再调用一次修改已发布题目或提交草稿问卷的接口，展示 400 校验和统一返回体。
7. 运行 `.\mvnw.cmd test`，展示 6 个测试全部通过。
