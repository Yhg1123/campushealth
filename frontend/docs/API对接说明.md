# 已实现接口

基址为 /api。同源网页通过本地代理连接 Spring Boot。成功响应直接返回业务 JSON；错误响应带有 code、message，HTTP 状态对应 400、401、403、404、409、429 或外部服务错误。

登录后服务器设置 HttpOnly、SameSite=Strict 的会话 Cookie，数据库只保存会话令牌摘要。GET /auth/me 返回当前用户与 csrfToken；后续写请求带 X-CSRF-Token。权限由服务器校验，客户端提交角色或学生编号不会改变登录身份。

| 方法 | 路径 | 用途 |
| --- | --- | --- |
| GET | /health | 数据库及服务就绪状态 |
| POST | /auth/login | username、password、可选 role 登录 |
| POST | /auth/register | name、department（班级）、username、password、confirmPassword 注册学生并建立会话 |
| GET | /auth/me | 当前用户与 CSRF 令牌 |
| POST | /auth/logout | 退出当前会话 |
| POST | /auth/password | currentPassword、newPassword 改密并使旧会话失效 |
| GET | /workspace | 按真实角色和数据范围返回页面工作空间 |
| PUT | /profile | 学生维护本人姓名、电话及基本资料 |
| GET | /health-records/{studentId} | 具有授权关系的学生健康档案 |
| POST | /appointments | scheduleId 创建预约，学生来自当前会话 |
| POST | /appointments/{id}/confirm | 管理员确认；携带 version |
| POST | /appointments/{id}/cancel | 本人或管理员取消；reason、version |
| POST | /appointments/{id}/result | 本院医生录入测量值、日期、摘要、version |
| POST | /consultations | subject、content 发起问诊 |
| POST | /consultations/{id}/accept | 医生唯一接诊 |
| POST | /consultations/{id}/messages | 本人或负责医生追加 content |
| POST | /consultations/{id}/withdraw | 学生撤销待接诊问诊 |
| POST | /consultations/{id}/close | 负责医生填写 summary，结束并归档 |
| POST | /surveys | 管理员保存草稿或创建新版本 |
| POST | /surveys/{id}/publish | 发布冻结并关闭同系列旧版本 |
| POST | /surveys/{id}/close | 关闭发布问卷 |
| POST | /surveys/{id}/submissions | version、answers 提交当前学生回答 |
| POST | /submissions/{id}/review | 指定医生 approve、comment 审核 |
| POST | /admin/{kind} | 管理员新增基础资料 |
| PUT | /admin/{kind}/{id} | 编辑资料；账号、医院、类型、排班携带 version |
| POST | /admin/{kind}/{id}/status | enabled 与相应 version 启停资料 |
| POST | /admin/users/{id}/password | 管理员设置新的初始 password |
| GET | /admin/export | 导出脱敏业务 JSON |
| GET | /ai/status | 是否配置 DeepSeek 及模型名 |
| POST | /ai/consultations/{id}/draft | 负责医生生成问诊摘要草稿 |
| POST | /ai/assessments/{id}/explanation | 在本人或授权范围内解读教学评估 |

注册接口允许未登录访问，成功返回 user 和 csrfToken 并设置会话 Cookie。角色固定为 student，拒绝自授医生或管理员权限；账号唯一约束覆盖并发注册，重复返回 409。创建用户、个人档案与会话在同一事务完成。每个来源地址 10 分钟最多尝试 20 次，超出返回 429；新学生工作空间只包含本人空白健康资料。

kind 支持 users、hospitals、types、schedules、rules、banners。排班通过编辑接口设置开放/关闭；规则修改保存新版本。医院、类型、排班和账号的历史引用会保留。

工作空间中的 serverDate 与 serverTime 由同一上海时区时刻生成，分别为 YYYY-MM-DD 和 HH:mm:ss。预约日期与时段卡片使用该时钟识别已过期安排；实际提交仍由服务端校验可用状态、结束时间、重复预约及剩余容量。

预约占额、取消释放、接诊、结束归档、问卷提交及审核在事务中执行。数据库唯一约束和行锁处理重复操作；客户端过期版本返回 409 后应重新读取工作空间。

后端由 Flyway 自动迁移 MySQL schema，初始资料只在空数据库中插入。MyBatis 负责登录账号查询，Spring JDBC 与事务服务承担业务读写。认证会话、密码哈希和 API 密钥均不在工作空间响应中返回。
