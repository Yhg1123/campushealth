// 【前端】【健康评估】为历史趋势选择可比较的评估，避免跨规则或跨来源混算。
// 【前端】功能模块 · 健康评级与风险预测。只比较同一学生、同一计分口径、同一数据来源的历史记录。
function seriesKey(a) {
  const scoring=(a.questionSnapshot||[]).filter(q=>q.scoring).map(q=>[q.id,q.options,q.scoring])
  return JSON.stringify([a.surveySnapshot?.seriesCode||a.surveySnapshot?.title||a.rule,a.ruleSnapshot?.scoringMethod||'legacy',scoring])
}
export function comparableHistory(entries,selected) {
  if(!selected)return []
  const key=seriesKey(selected)
  return entries.filter(a=>a.studentId===selected.studentId && !!a.isSimulated===!!selected.isSimulated &&
    a.score!=null && seriesKey(a)===key)
    .sort((a,b)=>a.date.localeCompare(b.date)||(a.reviewedAt||'').localeCompare(b.reviewedAt||'')||a.id.localeCompare(b.id))
}
export function scoreChange(history,selected) {
  const index=history.findIndex(a=>a.id===selected?.id)
  if(index<=0)return ''
  const diff=selected.score-history[index-1].score
  return diff===0?'与上次同类评估持平':'较上次同类评估'+(diff>0?'上升':'下降')+Math.abs(diff)+' 分'
}
