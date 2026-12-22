// 【前端】【在线问诊】从医生确认的结构化内容生成归档文字，供病历预览与保存复用。
// 【前端】功能模块 · 问诊归档。仅拼接医生本次核实的项目，不从聊天或个人资料推断病史。
const historyChoices = ['有', '无', '不清楚']
export const factGroups = [
  {key:'duration', label:'持续时间', choices:['不足1天','1–3天','4–7天','8–14天','超过14天','其他'],
    expand:'其他', detail:'其他持续时间', example:'例如 3 小时或约 2 个月', limit:50},
  {key:'change', label:'症状变化', choices:['缓解','无明显变化','加重','反复']},
  {key:'history', label:'既往病史', choices:historyChoices, expand:'有',
    detail:'既往病史说明', example:'填写病名、确诊或治疗时间', limit:300},
  {key:'allergy', label:'过敏史', choices:historyChoices, expand:'有',
    detail:'过敏史说明', example:'填写过敏原和出现过的反应', limit:300},
  {key:'medication', label:'近期用药', choices:historyChoices, expand:'有',
    detail:'近期用药说明', example:'填写药名、用量及使用时间', limit:300}
]

export const summaryLimit = 4000

export function describeFacts(facts) {
  const lines = []
  for (const group of factGroups) {
    const answer = facts[group.key]
    if (!answer?.choice) continue
    const value = answer.choice === group.expand ? answer.detail.trim() : answer.choice
    if (value) lines.push(group.label + '：' + value)
  }
  return lines.join('\n')
}

export function archiveSummary(facts, note) {
  for (const group of factGroups) {
    const answer = facts[group.key]
    if (group.expand && answer?.choice === group.expand && !answer.detail.trim()) {
      throw new Error('请填写' + group.detail)
    }
  }
  if (!note.trim()) throw new Error('请填写病历摘要与处理意见')
  const text = [describeFacts(facts), note.trim()].filter(Boolean).join('\n')
  if (text.length > summaryLimit) throw new Error('归档内容超过 4000 字，请精简后再提交。')
  return text
}
