// 【前端】【健康画像】结合四维结果、本人自述、近期跟进和已归档体检数据选择动作与体型。
// 画像只解释选中的评估。姿态是界面提示，不改变评估分数或医生复核结果。
const habits = [
  ['sleep', 'sleep', '需要休息', '调整作息'],
  ['activity', 'stretch', '起身活动', '舒展一下'],
  ['nutrition', 'meals', '规律进餐', '留意三餐'],
  ['recovery', 'stress', '放松一下', '缓解压力']
]
const symptoms = [
  ['head', '头部不适', /(?:头部?|脑袋)(?:有点|很|隐隐)?(?:痛|疼|晕|不适|不舒服)/],
  ['abdomen', '腹部不适', /(?:腹部?|胃部?|肚子)(?:有点|很|隐隐)?(?:痛|疼|胀|不适|不舒服)|恶心|反胃/],
  ['knee', '膝腿不适', /(?:膝盖?|腿部?|脚踝?|关节)(?:有点|很|隐隐)?(?:酸|痛|疼|不适|不舒服|扭伤)|崴脚/],
  ['tired', '需要休息', /疲惫|疲劳|乏力|很累|困倦|睡眠不足|没(?:有)?睡好/],
  ['stress', '放松一下', /压力(?:有点|比较|非常|很|太|好)?大|紧张|焦虑|烦躁|心烦/]
]

function reportedPose(text, source) {
  for (const phrase of (text || '').split(/[，,。；;！？!?\n]|但是|不过|但|只是|而是/)) {
    for (const [pose,label,pattern] of symptoms) {
      const match = pattern.exec(phrase)
      if (!match) continue
      // 否定词作用于后面的描述，区分“没有头痛”和“头痛没有缓解”。
      const before = phrase.slice(0,match.index).trimEnd()
      const after = phrase.slice(match.index+match[0].length).trimStart()
      if (/没|无|未出现|未感到|否认|不再|不怎么|不太|并不|不$/.test(before)) continue
      if (/^(?:症状)?(?:目前|现在|现)?(?:已经|已)?(?:基本|完全|彻底)?(?:缓解|好(?:了|转|$)|恢复|消失|消退|不疼了|不痛了|没了|没有了)/.test(after)) continue
      return {pose,label,source,tone:'attention'}
    }
  }
}

function currentReport(today, followups, concern) {
  // 服务端按时间倒序返回，跟进只使用最近七个自然日内最新的一条。
  const recent = followups.find(f => {
    const days = (Date.parse(today) - Date.parse(f.createdAt?.slice(0, 10))) / 86400000
    return days >= 0 && days < 7
  })
  if (recent) {
    const source = '最近跟进 · ' + recent.trend
    if (recent.trend === '好转') return {pose:'recover', label:'逐渐好转', source, tone:'positive'}
    const report = reportedPose(recent.note, source)
    if (report) return report
    if (recent.trend === '加重') return {pose:'tired', label:'留意变化', source, tone:'attention'}
  }
  return reportedPose(concern, '当前个人自述')
}

const validScore = n => Number.isFinite(n) && n >= 0 && n <= 100

// 【前端】【健康画像】选择当前记录适用的姿态，避免把本人近期描述带入历史或预置记录。
export function portraitState(assessment, {current=false, today, followups=[], concern} = {}) {
  const {score, dimensions=[], isSimulated, ruleSnapshot} = assessment
  const live = current && !isSimulated
  if (live) {
    const report = currentReport(today, followups, concern)
    if (report) return {...report, highlights:[]}
  }
  const source = isSimulated ? '预置评估' : live ? '本次评估' : '历史评估'
  const ranked = habits.map(([id, pose, attention, adjust]) => {
    const d = dimensions.find(item => item.id === id)
    return {id, pose, attention, adjust, score:d?.score, label:d?.label}
  })
  if (!validScore(score) || ranked.some(d => !validScore(d.score))) {
    return {pose:'rest', label:'资料待补充', tone:'neutral', source, highlights:[]}
  }
  // 稳定排序与四维问卷顺序一致。同分时保留并列关注项，不让动画不断跳换。
  const first = ranked.sort((a,b) => a.score - b.score)[0]
  const {stable=80, adjust=60} = ruleSnapshot?.thresholds || {}
  if (first.score >= stable && score >= stable) {
    return {pose:'rest', label:'习惯稳定', tone:'positive', source:source+' · 四项均稳定', highlights:[]}
  }
  const priority = first.score < adjust || score < adjust
  return {
    pose:first.pose, label:priority ? first.attention : first.adjust, tone:priority ? 'attention' : 'adjust',
    source:source+' · '+first.label+' '+first.score+' 分',
    highlights:ranked.filter(d => d.score === first.score).map(d => d.id)
  }
}

// 比例仅供三维显示，限制缩放以免夸张体型。与风险计算一样排除早期未标记的课程体检。
// 【前端】【健康画像】根据可用的体检测量确定人物比例，资料不足时使用默认体型。
export function portraitBuild(assessment, current, records, appointments, today) {
  if (assessment.isSimulated) return null
  const cutoff = current ? today : assessment.date
  const reviewed = Date.parse(assessment.reviewedAt?.replace(' ', 'T') + '+08:00') / 1000
  const exams = new Set(appointments.filter(a => a.studentId === assessment.studentId &&
    a.status === '已完成' && a.isSimulated === false && a.id !== 'YY20261118001').map(a => a.id))
  const record = records.filter(r => {
    if (r.type !== '体检结果' || r.studentId !== assessment.studentId || !exams.has(r.sourceId) ||
        r.isSimulated || r.values?.isSimulated || !r.date || r.date > cutoff) return false
    if (!(r.reportedAt > 0) || (!current && (!Number.isFinite(reviewed) || r.reportedAt > reviewed))) return false
    const {height, weight} = r.values || {}
    return Number.isFinite(height) && height > 0 && Number.isFinite(weight) && weight > 0
  }).sort((a,b) => b.date.localeCompare(a.date) || b.reportedAt - a.reportedAt)[0]
  if (!record) return null
  const {height, weight} = record.values
  const clamp = (x, min, max) => Math.max(min, Math.min(x, max))
  return {
    date:record.date,
    height:clamp(1 + (height - 170) / 360, .94, 1.035),
    width:clamp(Math.sqrt(weight / 60) * 170 / height, .92, 1.08)
  }
}
