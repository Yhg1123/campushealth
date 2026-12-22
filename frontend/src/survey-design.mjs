// 【前端】【健康问卷】提供问卷模板、题目编辑、选项计分与发布前校验。
export const dimensions = {
  sleep: '睡眠与作息', activity: '活动与久坐', nutrition: '饮食与规律', recovery: '压力与恢复'
}
export const fourDimensions = survey => survey.assessmentEnabled && survey.assessmentMethod === 'campus-lifestyle-v1'
export const isScored = (survey, q) => fourDimensions(survey) && q.type === '单选' && !!q.scoring

export function missingDimensions(survey) {
  const covered = new Set(survey.questions.filter(q => isScored(survey, q)).map(q => q.scoring.dimension))
  return Object.keys(dimensions).filter(key => !covered.has(key))
}

export function makeQuestion(id, type, source) {
  if (source) return { ...JSON.parse(JSON.stringify(source)), id }
  return { id, type, title: '', required: true, options: type === '文本' ? [] : ['', ''] }
}

export function moveQuestion(questions, from, to) {
  if (from < 0 || from >= questions.length || to < 0 || to >= questions.length || from === to) return
  questions.splice(to, 0, questions.splice(from, 1)[0])
}

// 支持从表格或文档按行粘贴。去除空行时同步移动对应分值，保留已填写的选项。
export function appendOptions(question, text) {
  const incoming = text.split(/\r?\n/).map(line => line.trim()).filter(Boolean)
  if (!incoming.length) return '请每行填写一个选项。'
  const existing = question.options.map((value,index) => ({ value: value.trim(), index })).filter(row => row.value)
  const options = [...existing.map(row => row.value), ...incoming]
  if (options.length > 12) return '每题最多 12 个选项，请减少粘贴的行数。'
  if (options.some(o => o.length > 200)) return '每个选项最多 200 个字。'
  if (new Set(options).size !== options.length) return '有重复选项，请检查后再添加。'
  if (options.length === 1) options.push('')
  if (question.scoring) {
    const previous = question.scoring.scores
    question.scoring.scores = options.map((_,i) => i < existing.length ? previous[existing[i].index] : 50)
  }
  question.options = options
  return ''
}

// 校验结果定位到具体题目与输入框，预览和保存使用相同的内容。
export function checkSurvey(survey, doctors, preview = false) {
  if (!survey.title.trim()) return { field: 'title', message: '请填写问卷名称。' }
  if (!preview) {
    if (!survey.start || !survey.end || survey.start > survey.end)
      return { field: survey.start ? 'end' : 'start', message: '请设置有效的填写起止日期。' }
    if (!doctors.some(d => d.id === survey.reviewerId)) return { field: 'reviewer', message: '请选择在用的审核医生。' }
  }
  if (!survey.questions.length) return { field: 'types', message: '请选择题型，至少添加一道题。' }
  if (survey.questions.length > 50) return { field: 'types', message: '每份问卷最多 50 道题。' }
  for (const [index,q] of survey.questions.entries()) {
    const issue = (field, reason) => ({ index, field, message: '第 ' + (index+1) + ' 题' + reason })
    if (!q.title.trim()) return issue('prompt', '缺少题干。')
    if (q.type === '文本') continue
    if (q.options.length < 2 || q.options.length > 12) return issue('prompt', '需要 2 至 12 个选项。')
    const seen = new Set()
    for (const [j,value] of q.options.entries()) {
      const option = value.trim()
      if (!option || seen.has(option)) return issue('option'+j, '的选项 ' + (j+1) + (option ? ' 与前面的选项重复。' : ' 还没有填写。'))
      seen.add(option)
      if (isScored(survey,q)) {
        const score = q.scoring.scores[j]
        if (!Number.isFinite(score) || score < 0 || score > 100) return issue('score'+j, '的分值应在 0 到 100 之间。')
      }
    }
  }
  if (!preview && fourDimensions(survey)) {
    const missing = missingDimensions(survey)
    if (missing.length) return { field: 'method', message: '请为以下维度设置必答单选题：' + missing.map(k => dimensions[k]).join('、') + '。' }
  }
  return null
}

export function surveyPayload(survey) {
  return {
    ...survey, title: survey.title.trim(),
    assessmentMethod: fourDimensions(survey) ? 'campus-lifestyle-v1' : 'legacy',
    questions: survey.questions.map(q => {
      const scored = isScored(survey,q)
      return {
        id:q.id, type:q.type, title:q.title.trim(), required:scored || q.required,
        options: q.type === '文本' ? [] : q.options.map(option => option.trim()),
        ...(scored ? { scoring:{ dimension:q.scoring.dimension, scores:[...q.scoring.scores] } } : {})
      }
    })
  }
}
