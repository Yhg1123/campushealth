// 问卷编辑与填写辅助函数。
// 保存草稿时题目按数组顺序提交，后端按同样的顺序写入 questionnaire_questions.sort_order。
export function moveQuestion(questions, index, offset) {
  if (!Array.isArray(questions) || !Number.isInteger(index) || !Number.isInteger(offset) || offset === 0) {
    return false
  }
  const target = index + offset
  if (index < 0 || index >= questions.length || target < 0 || target >= questions.length) {
    return false
  }
  const [question] = questions.splice(index, 1)
  questions.splice(target, 0, question)
  return true
}

export function isAnswered(value) {
  if (Array.isArray(value)) {
    return value.length > 0
  }
  return String(value ?? '').trim().length > 0
}

export function missingRequiredQuestions(questions, answers = {}) {
  if (!Array.isArray(questions)) {
    return []
  }
  return questions.filter(question => question?.required && !isAnswered(answers?.[question.id]))
}

export function returnedSubmissionForVersion(submissions, surveyId, version) {
  if (!Array.isArray(submissions)) {
    return null
  }
  const latest = submissions
    .map((submission, index) => ({ submission, index }))
    .filter(({ submission }) => submission && submission.surveyId === surveyId && submission.version === version && !submission.isSimulated)
    .sort((a, b) => String(b.submission.createdAt || '').localeCompare(String(a.submission.createdAt || '')) ||
      a.index - b.index)[0]?.submission
  return latest?.status === '已退回' ? latest : null
}

export function answersForQuestions(questions, submission) {
  const previous = submission?.answers || {}
  const answers = {}
  for (const question of questions || []) {
    const value = previous[question.id]
    answers[question.id] = question.type === '多选'
      ? (Array.isArray(value) ? [...value] : [])
      : (value == null ? '' : String(value))
  }
  return answers
}

export function surveySeriesVersions(surveys, survey) {
  const series = survey?.seriesCode || survey?.id
  if (!Array.isArray(surveys) || !series) {
    return []
  }
  return surveys
    .filter(item => (item.seriesCode || item.id) === series)
    .sort((a, b) => Number(b.version) - Number(a.version) ||
      String(b.id || '').localeCompare(String(a.id || '')))
}

export function returnedAssessmentSubmission(submissions) {
  if (!Array.isArray(submissions)) {
    return null
  }
  const checked = new Set()
  for (const submission of submissions) {
    if (!submission || submission.isSimulated) {
      continue
    }
    const key = `${submission.surveyId}:${submission.version}`
    if (checked.has(key)) {
      continue
    }
    checked.add(key)
    const returned = returnedSubmissionForVersion(submissions, submission.surveyId, submission.version)
    if (returned?.surveySnapshot?.assessmentEnabled) {
      return returned
    }
  }
  return null
}
