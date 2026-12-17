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
