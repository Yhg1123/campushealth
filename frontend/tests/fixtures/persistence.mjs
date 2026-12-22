// 【前端测试】【数据备份】单元测试使用的备份格式和数据校验夹具，生产业务由后端保存。
export const STORAGE_KEY = 'campus-health-demo-v1'
export const BACKUP_FORMAT = 'campus-health-demo-backup'
export const MAX_BACKUP_SIZE = 10 * 1024 * 1024
const collections = ['users', 'hospitals', 'examTypes', 'schedules', 'appointments', 'consultations', 'records', 'surveys', 'submissions', 'assessments', 'rules', 'banners', 'logs']
const isObject = value => value !== null && typeof value === 'object' && !Array.isArray(value)
const requireValue = (condition, message) => { if (!condition) throw Error(message) }
const text = (value, label) => requireValue(typeof value === 'string' && !!value.trim(), `备份中的${label}不完整。`)
const oneOf = (value, options, label) => requireValue(options.includes(value), `备份中的${label}无效。`)
const date = (value, label) => {
  requireValue(typeof value === 'string' && /^\d{4}-\d{2}-\d{2}$/.test(value) && !Number.isNaN(Date.parse(value + 'T12:00:00Z')) && new Date(value + 'T12:00:00Z').toISOString().slice(0, 10) === value, `备份中的${label}无效。`)
}

function checkTree(value, depth = 0) {
  requireValue(depth <= 16, '备份层级过深。')
  if (typeof value === 'string') requireValue(value.length <= 20000, '备份中存在过长文本。')
  if (Array.isArray(value)) requireValue(value.length <= 50000, '备份记录过多。')
  if (value && typeof value === 'object') {
    for (const [key, child] of Object.entries(value)) {
      requireValue(!['__proto__', 'prototype', 'constructor'].includes(key), '备份中存在无效字段。')
      checkTree(child, depth + 1)
    }
  }
}

export function validateQuestions(questions) {
  requireValue(Array.isArray(questions) && questions.length > 0, '备份中的问卷题目缺失。')
  const ids = new Set()
  for (const q of questions) {
    requireValue(isObject(q), '备份中的题目格式无效。'); text(q.id, '题目编号')
    requireValue(!ids.has(q.id), '备份中的题目编号重复。'); ids.add(q.id)
    requireValue(typeof q.title === 'string' && typeof q.required === 'boolean', '备份中的题目格式无效。')
    oneOf(q.type, ['单选', '多选', '文本'], '题型')
    requireValue(Array.isArray(q.options) && q.options.every(o => typeof o === 'string'), '备份中的题目选项无效。')
  }
}

export function validateData(data) {
  requireValue(isObject(data), '备份中缺少演示数据。'); checkTree(data)
  requireValue(Object.keys(data).every(key => key === 'profile' || collections.includes(key)), '备份中存在不支持的数据分类。')
  requireValue(isObject(data.profile) && data.profile.id === 'S001', '备份中的学生资料无效。')
  for (const key of ['name', 'studentNo', 'className', 'phone', 'gender', 'birth', 'allergy', 'emergency']) requireValue(typeof data.profile[key] === 'string', '备份中的学生资料字段不完整。')
  for (const key of collections) {
    requireValue(Array.isArray(data[key]), `备份缺少 ${key} 数据。`)
    const ids = new Set()
    for (const item of data[key]) {
      requireValue(isObject(item), `备份中的 ${key} 记录格式无效。`); text(item.id, `${key} 编号`)
      requireValue(!ids.has(item.id), `备份中的 ${key} 编号重复。`); ids.add(item.id)
    }
  }
  const has = (key, id) => data[key].some(item => item.id === id)
  const student = id => requireValue(data.users.some(u => u.id === id && u.role === '学生'), '备份中的学生关联不存在。')
  for (const [id, role] of [['S001', '学生'], ['D001', '医生'], ['A001', '管理员']]) requireValue(data.users.some(u => u.id === id && u.role === role), '备份缺少必要的演示身份。')
  requireValue(data.users.find(u => u.id === 'A001').enabled === true, '演示管理员必须保持启用。')
  const numbers = new Set()
  for (const user of data.users) {
    for (const key of ['name', 'number', 'department', 'phone']) text(user[key], '账号' + key)
    oneOf(user.role, ['学生', '医生', '管理员'], '账号角色')
    requireValue(typeof user.enabled === 'boolean', '备份中的账号状态无效。')
    requireValue(!numbers.has(user.number), '备份中的学号或工号重复。'); numbers.add(user.number)
  }
  for (const [key, fields] of [['hospitals', ['name', 'address', 'phone', 'hours']], ['examTypes', ['name', 'description', 'preparation']], ['rules', ['name', 'type', 'description']], ['banners', ['title', 'subtitle', 'theme']]]) {
    for (const item of data[key]) {
      fields.forEach(field => text(item[field], key + field))
      requireValue(typeof item.enabled === 'boolean', `备份中的 ${key} 启停状态无效。`)
    }
  }
  for (const item of data.examTypes) requireValue(Number.isFinite(item.duration) && item.duration >= 5 && item.duration <= 300, '备份中的体检时长无效。')
  for (const item of data.rules) requireValue(Number.isInteger(item.version) && item.version > 0, '备份中的规则版本无效。')
  for (const item of data.banners) {
    oneOf(item.theme, ['teal', 'blue'], '首页主题')
    requireValue(Number.isInteger(item.sort) && item.sort > 0 && item.sort <= 20, '备份中的首页顺序无效。')
  }
  for (const s of data.schedules) {
    requireValue(has('hospitals', s.hospitalId) && has('examTypes', s.typeId), '备份中的排班关联不存在。'); date(s.date, '排班日期')
    requireValue([s.start, s.end].every(t => typeof t === 'string' && /^([01]\d|2[0-3]):[0-5]\d$/.test(t)) && s.start < s.end, '备份中的排班时间无效。')
    requireValue(Number.isInteger(s.capacity) && s.capacity >= 1 && s.capacity <= 500 && Number.isInteger(s.reserved) && s.reserved >= 0 && s.reserved <= s.capacity, '备份中的排班名额无效。')
    oneOf(s.status, ['开放', '关闭'], '排班状态')
    requireValue(s.reserved >= data.appointments.filter(a => a.scheduleId === s.id && ['待确认', '已确认'].includes(a.status)).length, '排班名额与有效预约数不一致。')
  }
  for (const a of data.appointments) {
    student(a.studentId); requireValue(has('schedules', a.scheduleId), '备份中的预约排班不存在。')
    oneOf(a.status, ['待确认', '已确认', '已取消', '已完成'], '预约状态'); text(a.createdAt, '预约时间')
    requireValue(typeof a.reason === 'string', '备份中的预约处理原因缺失。')
  }
  const bookings = new Set()
  for (const a of data.appointments.filter(a => ['待确认', '已确认'].includes(a.status))) {
    const key = a.studentId + ':' + a.scheduleId
    requireValue(!bookings.has(key), '备份中存在重复的有效预约。'); bookings.add(key)
  }
  for (const c of data.consultations) {
    student(c.studentId); text(c.subject, '问诊标题'); text(c.description, '问诊描述'); text(c.createdAt, '问诊时间')
    oneOf(c.status, ['待接诊', '进行中', '已结束', '已撤销'], '问诊状态')
    if (c.doctorId) requireValue(data.users.some(u => u.id === c.doctorId && u.role === '医生'), '备份中的负责医生不存在。')
    if (['进行中', '已结束'].includes(c.status)) text(c.doctorId, '负责医生')
    requireValue(Array.isArray(c.messages), '备份中的问诊消息无效。')
    c.messages.forEach(m => { requireValue(isObject(m), '备份中的消息格式无效。'); oneOf(m.sender, ['学生', '医生'], '消息发送者'); text(m.content, '消息正文'); text(m.at, '消息时间') })
  }
  for (const s of data.surveys) {
    text(s.title, '问卷名称'); requireValue(typeof s.description === 'string', '备份中的问卷说明无效。')
    requireValue(Number.isInteger(s.version) && s.version > 0, '备份中的问卷版本无效。')
    oneOf(s.status, ['草稿', '已发布', '已关闭'], '问卷状态'); date(s.start, '问卷开始日期'); date(s.end, '问卷截止日期')
    requireValue(s.start <= s.end, '备份中的问卷填写日期无效。')
    requireValue(data.users.some(u => u.id === s.reviewerId && u.role === '医生'), '备份中的问卷审核医生不存在。')
    validateQuestions(s.questions)
  }
  for (const s of data.submissions) {
    student(s.studentId); requireValue(has('surveys', s.surveyId), '备份中的来源问卷不存在。')
    requireValue(Number.isInteger(s.version) && s.version > 0 && isObject(s.answers), '备份中的问卷回答无效。')
    for (const answer of Object.values(s.answers)) requireValue(typeof answer === 'string' || (Array.isArray(answer) && answer.every(v => typeof v === 'string')), '备份中的问卷答案格式无效。')
    oneOf(s.status, ['待审核', '已通过', '已退回'], '问卷审核状态'); text(s.createdAt, '问卷提交时间')
    requireValue(typeof s.comment === 'string', '备份中的问卷审核意见格式无效。')
    if (s.questionSnapshot !== undefined) validateQuestions(s.questionSnapshot)
    if (s.surveySnapshot !== undefined) {
      requireValue(isObject(s.surveySnapshot) && typeof s.surveySnapshot.assessmentEnabled === 'boolean' && s.surveySnapshot.version === s.version, '备份中的问卷元数据快照无效。')
      text(s.surveySnapshot.title, '问卷名称快照')
      requireValue(data.users.some(u => u.id === s.surveySnapshot.reviewerId && u.role === '医生'), '备份中的问卷审核医生快照无效。')
    }
  }
  for (const r of data.records) {
    student(r.studentId); date(r.date, '健康档案日期')
    for (const key of ['type', 'title', 'sourceId', 'operator', 'summary']) text(r[key], '健康档案' + key)
    if (r.values !== undefined) {
      requireValue(isObject(r.values), '备份中的体检数值无效。')
      for (const key of ['height', 'weight', 'systolic', 'diastolic']) requireValue(Number.isFinite(Number(r.values[key])) && Number(r.values[key]) > 0, '备份中的体检数值无效。')
    }
  }
  for (const a of data.assessments) {
    student(a.studentId); requireValue(has('submissions', a.submissionId), '备份中的评估来源提交不存在。'); date(a.date, '评估日期')
    requireValue(a.score === null || (Number.isFinite(a.score) && a.score >= 0 && a.score <= 100), '备份中的评估分值无效。')
    for (const key of ['level', 'rule', 'risk', 'explanation', 'status']) text(a[key], '评估' + key)
  }
  for (const l of data.logs) for (const key of ['action', 'target', 'operator', 'at', 'result']) text(l[key], '日志' + key)
  return data
}

export function normalizeData(data) {
  const copy = JSON.parse(JSON.stringify(validateData(data)))
  const legacyRule = copy.rules.find(rule => rule.id === 'R001' && rule.version === 1 && rule.name === '生活习惯教学规则')
  if (legacyRule && legacyRule.scoringMethod === undefined) legacyRule.scoringMethod = 'option-index-v1'
  for (const submission of copy.submissions) {
    const survey = copy.surveys.find(s => s.id === submission.surveyId)
    // A different published version must never supply historical questions.
    if (survey.version === submission.version) {
      submission.questionSnapshot ||= JSON.parse(JSON.stringify(survey.questions))
      submission.surveySnapshot ||= { title: survey.title, assessmentEnabled: !!survey.assessmentEnabled, reviewerId: survey.reviewerId, version: submission.version }
    }
  }
  return copy
}

export function parseBackup(source) {
  requireValue(typeof source === 'string' && new TextEncoder().encode(source).length <= MAX_BACKUP_SIZE, '备份文件不能超过 10 MB。')
  let payload
  try { payload = JSON.parse(source.replace(/^\uFEFF/, '')) } catch { throw Error('文件不是有效的 JSON 备份。') }
  requireValue(payload?.format === BACKUP_FORMAT && payload.version === 1, '请选择本系统导出的演示数据备份（版本 1）。')
  return { ...payload, data: normalizeData(payload.data) }
}

export function createBackup(data, demoDay) {
  return JSON.stringify({ format: BACKUP_FORMAT, version: 1, exportedAt: new Date().toISOString(), demoDay, data: validateData(data) }, null, 2)
}
