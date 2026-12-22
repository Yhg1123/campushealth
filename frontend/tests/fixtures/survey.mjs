// 【前端测试】【健康问卷】单元测试构造答卷和评估样本的辅助函数。
export function createSubmission(survey, answers, { id, studentId, createdAt, day }) {
  if (!survey || survey.status !== '已发布' || survey.start > day || survey.end < day) throw Error('问卷已关闭或不在填写时间内，请返回列表重新选择。')
  const clean = {}
  for (const question of survey.questions) {
    const value = answers[question.id]
    if (question.type === '多选') {
      if (!Array.isArray(value) || value.some(a => !question.options.includes(a)) || new Set(value).size !== value.length) throw Error(`请重新选择：${question.title}`)
      if (question.required && !value.length) throw Error(`请完成必答题：${question.title}`)
      clean[question.id] = [...value]
    } else {
      if (typeof value !== 'string') throw Error(`请重新填写：${question.title}`)
      if (question.required && !value.trim()) throw Error(`请完成必答题：${question.title}`)
      if (question.type === '单选' && value && !question.options.includes(value)) throw Error(`答案不属于当前版本：${question.title}`)
      if (value.length > 2000) throw Error(`答案过长：${question.title}`)
      clean[question.id] = value.trim()
    }
  }
  return { id, studentId, surveyId: survey.id, version: survey.version, status: '待审核', createdAt, comment: '', answers: clean,
    questionSnapshot: JSON.parse(JSON.stringify(survey.questions)),
    surveySnapshot: { title: survey.title, assessmentEnabled: !!survey.assessmentEnabled, reviewerId: survey.reviewerId, version: survey.version } }
}

export function buildAssessment(submission, rule, { id, day }) {
  const metadata = submission.surveySnapshot
  const questions = submission.questionSnapshot
  if (!metadata || !questions) throw Error('该历史提交未保存完整问卷快照，无法审核生成评估。')
  const scored = metadata.assessmentEnabled && rule?.enabled && rule.scoringMethod === 'option-index-v1'
    ? questions.filter(q => q.type === '单选').slice(0, 2) : []
  let score = null
  if (scored.length && scored.every(q => q.options.length >= 2 && q.options.includes(submission.answers[q.id]))) {
    score = Math.round(scored.reduce((sum, q) => sum + q.options.indexOf(submission.answers[q.id]) / (q.options.length - 1), 0) / scored.length * 100)
  }
  const ruleName = rule ? `${rule.name} V${rule.version}` : '无可用教学评级规则'
  return { id, studentId: submission.studentId, submissionId: submission.id, date: day, score,
    level: score === null ? '资料待补充' : score >= 80 ? '习惯较稳定' : '持续关注', rule: ruleName,
    risk: score === null ? '未生成分值：问卷未启用评分、答案不完整或缺少可用教学规则。' : '建议关注规律作息与日常运动，结合自身情况逐步改善。',
    explanation: score === null ? '只保存审核与来源记录，未将缺失答案计算为零分。' : '使用提交时的题目与答案快照，将前两道单选题的选项序号分别按各题选项数量归一化后取均值，仅为教学演示，不对应临床量表。',
    status: '已归档', inputSnapshot: JSON.parse(JSON.stringify(submission.answers)), questionSnapshot: JSON.parse(JSON.stringify(questions)),
    ruleSnapshot: rule ? JSON.parse(JSON.stringify(rule)) : null }
}
