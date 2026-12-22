// 【前端】【预置资料】统一示例记录在界面上的来源文字，只处理收到的工作台数据。
// 【前端】功能模块 · 预置资料的界面文案。只处理工作台响应，不改数据库、备份或业务状态。
const labels = new Map([
  ['西安综合医院（演示）', '西安综合医院'],
  ['根据问卷中睡眠与运动相关答案生成，仅用于展示评估与追溯流程。', '根据问卷中的睡眠和运动回答计算，仅供参考。'],
  ['生活习惯教学规则', '生活习惯参考规则'],
  ['按演示问卷的已保存答案生成生活习惯参考分值。', '根据已保存的问卷答案计算生活习惯参考分值。'],
  ['资料不足时提示补充；保留已命中的教学规则说明。', '资料不足时提示补充，并保留已触发的规则说明。'],
  ['课程示例排班；请以管理员确认后的体检指引为准。', '请以管理员确认后的体检指引为准。'],
  ['课程模拟：展示已满额状态。', ''],
  ['课程模拟：演示已归档问诊后的院外进一步咨询流程，不代表实际诊疗建议。', '预置转诊记录，不代表实际诊疗建议。'],
  ['模拟资料仅供查看信息结构。真实转诊须由医生结合实际情况填写就诊安排。', '具体就诊安排请以医生意见为准。'],
  ['系统生成的课程模拟回答及审核示例，未经医生实际审核，不代表本人健康情况。', '未经医生审核'],
  ['安装多轮模拟问诊资料', '载入预置问诊记录'],
  ['初始化六位组员测试资料', '初始化学生资料'],
  ['安装校园服务流程模拟资料', '载入预置服务记录'],
  ['安装课程模拟问卷与评估', '载入预置问卷与评估'],
])

export const displayLabel = value => labels.get(value) ?? value

function formatFields(row, ...fields) {
  for (const field of fields) {
    if (labels.has(row?.[field])) row[field] = displayLabel(row[field])
  }
}

function presetText(value) {
  if (!value) return value
  return displayLabel(value)
    .replace(/^(?:课程模拟回答|课程模拟情景|课程模拟|模拟回复|课程测试数据|系统整理的案例资料)：\s*/, '')
    .replace(/；不代表组员实际情况。$/, '')
    .replace(/^课程模拟 · AI候诊示例（预置内容）\s*/, '')
    .replace(/^课程模拟交接示例（预置内容，非实时AI生成）\s*/, '')
    .replace(/^课程模拟记录，非真实诊疗。\s*/, '')
    .replace('沟通主题：课程模拟 · ', '沟通主题：')
    .replace('系统生成的课程模拟摘要，示范校园健康咨询后的归档流程，未经医生实际诊疗。', '预置问诊摘要，未经医生核实。')
    .replace('模拟咨询与归档记录，供查看完整服务历程，不代表真实病历。', '预置问诊记录，不代表本人健康情况。')
    .replace('演示学生的体检检查记录。', '基础体检记录。')
    .replace('不根据通用示例自行调整', '请勿自行调整')
    .replace('不只依赖在线示例', '不只依赖线上回复')
}

const presetTitle = value => (value || '').replace(/^(?:课程模拟|案例资料|测试数据)\s*·\s*/, '').replace(/\s*[（(]模拟[)）]$/, '')

// 旧档案没有统一的来源字段。按系统提供的来源标记识别，不按医生正文中的普通词语判断。
function formatRecord(record) {
  const preset = record.isSimulated || record.values?.isSimulated || record.operator === '系统模拟（课程示例）'
    || /^(?:课程模拟|案例资料|测试数据)\s*·/.test(record.title) || /^(?:课程测试数据|系统整理的案例资料)：/.test(record.summary)
  formatFields(record.values?.hospital, 'name')
  if (!preset) return
  record.isSimulated = true
  record.title = presetTitle(record.title)
  if (record.type === '转诊建议') record.summary = '预置转诊记录，具体安排请以医生意见为准。'
  else if (record.type === '问卷评估') record.summary = '系统预置评估，不代表本人健康情况。'
  else record.summary = presetText(record.summary)
  formatFields(record.values, 'instructions', 'reason')
}

function formatSurvey(survey) {
  if (survey?.description) survey.description = survey.description.replace('示例记录均为课程模拟，不代表组员真实健康情况。', '')
}

export function formatWorkspaceCopy(data) {
  for (const hospital of data.hospitals || []) formatFields(hospital, 'name')
  for (const user of data.users || []) formatFields(user, 'department')
  for (const slot of data.schedules || []) formatFields(slot, 'notes')
  for (const item of data.appointments || []) formatFields(item.guide, 'hospitalName', 'notes')
  for (const item of data.referrals || []) {
    formatFields(item.hospitalSnapshot, 'name')
    if (item.isSimulated) formatFields(item, 'reason', 'instructions')
  }
  for (const record of data.records || []) formatRecord(record)
  for (const c of data.consultations || []) {
    if (!c.isSimulated) continue
    c.subject = presetTitle(c.subject)
    if (c.description?.startsWith('预置多轮沟通示例') || c.description?.startsWith('模拟沟通资料，')) c.description = '预置问诊，不代表本人健康情况。'
    c.summary = presetText(c.summary)
    if (c.aiBrief?.example) c.aiBrief.text = presetText(c.aiBrief.text)
    for (const m of c.messages || []) m.content = presetText(m.content)
  }
  for (const survey of data.surveys || []) formatSurvey(survey)
  for (const s of data.submissions || []) {
    formatSurvey(s.surveySnapshot)
    if (!s.isSimulated) continue
    formatFields(s, 'comment')
    for (const [id, answer] of Object.entries(s.answers || {})) {
      if (typeof answer === 'string') s.answers[id] = presetText(answer)
    }
  }
  for (const rule of data.rules || []) formatFields(rule, 'name', 'description')
  for (const a of data.assessments || []) {
    formatSurvey(a.surveySnapshot)
    if (a.rule) a.rule = a.rule.replace(/^生活习惯教学规则(?= |$)/, '生活习惯参考规则')
    if (a.isSimulated) a.explanation = presetText(a.explanation)
    if (a.explanation) a.explanation = a.explanation.replace('仅供教学演示', '仅供健康管理参考')
    if (a.risk) a.risk = a.risk.replace('此分数仅供教学演示。', '此分数仅供健康管理参考。')
    formatFields(a.ruleSnapshot?.reminderRule, 'name', 'description')
  }
  for (const log of data.logs || []) formatFields(log, 'action')
}
