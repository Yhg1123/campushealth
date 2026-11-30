# GitHub 参考记录

查阅日期：2026 年 11 月 29 日。按本项目的学生、医生、管理员三个角色筛选参考内容，页面截图来自本地实现。

| 仓库 | 实际查阅的文件 | 可用于本项目的设计经验 |
| --- | --- | --- |
| [RuoYi-Vue3](https://github.com/yangzongzhuan/RuoYi-Vue3) | [人员管理页面](https://github.com/yangzongzhuan/RuoYi-Vue3/blob/master/src/views/system/user/index.vue)、[请求处理](https://github.com/yangzongzhuan/RuoYi-Vue3/blob/master/src/utils/request.js)、LICENSE | 筛选区与列表分离；筛选后重置页码；表单必填校验；启停用反馈；保护当前管理账号；接口错误分类与重复提交防护。 |
| [vue-pure-admin](https://github.com/pure-admin/vue-pure-admin) | [布局组件](https://github.com/pure-admin/vue-pure-admin/blob/main/src/layout/index.vue)、README、LICENSE | 导航与页面内容分离；手机端使用抽屉导航；缩放时控制侧栏；保持当前模块定位。 |
| [mental_health_cos](https://github.com/Fankekeke/mental_health_cos) | frontend/package.json、[学生问卷入口](https://github.com/Fankekeke/mental_health_cos/blob/main/frontend/src/views/student/record/RecordAdd.vue)、[排班列表](https://github.com/Fankekeke/mental_health_cos/blob/main/frontend/src/views/manage/schedule/Schedule.vue) | 区分学生与服务人员视图；进入答题前展示问卷状态与说明；列表筛选和详情查看；明确提交结果。 |

本次采用通用的页面与交互设计经验，保留本项目既定领域模型、状态机、数据库设计和 Vue 3 技术栈，未将上述仓库的业务源码或截图复制进交付项目。同类心理健康仓库采用 Vue 2 与教师角色，不能直接等同于本项目的医生、体检和健康档案流程。RuoYi-Vue3 与 vue-pure-admin 的 LICENSE 为 MIT；若后续直接复用其代码，需要随所复用代码保留相应版权与许可声明。

本地实现中的对应位置：

- 人员、医院、排班等管理：`src/pages/AdminPages.vue`。
- 分页与筛选联动：`src/components/DataPager.vue` 及各页面查询状态。
- 三角色导航、移动端抽屉、通用表单和反馈：`src/App.vue`。
- 预约状态、唯一负责医生、病历归档、答案快照等项目特定行为：`src/store.js` 与角色页面。
