function dateValue(value) {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(value)) throw new Error('日期格式不正确')
  const date = new Date(value + 'T12:00:00Z')
  if (!Number.isFinite(date.getTime()) || date.toISOString().slice(0, 10) !== value) throw new Error('日期不存在')
  return date
}
export function addDays(value, count) {
  const date = dateValue(value)
  date.setUTCDate(date.getUTCDate() + count)
  return date.toISOString().slice(0, 10)
}
export function dateLabel(value) {
  const date = dateValue(value)
  return `${date.getUTCMonth() + 1}月${date.getUTCDate()}日`
}
export function weekday(value) { return ['周日','周一','周二','周三','周四','周五','周六'][dateValue(value).getUTCDay()] }
export function remaining(schedule) { return Math.max(0, schedule.capacity - schedule.reserved) }
export function slotState(schedule, appointments, today, time = '') {
  if (schedule.status !== '开放') return 'closed'
  if (appointments.some(a => a.scheduleId === schedule.id && ['待确认','已确认'].includes(a.status))) return 'booked'
  if (schedule.date < today || (schedule.date === today && time && schedule.end.slice(0,5) <= time.slice(0,5))) return 'ended'
  return remaining(schedule) ? 'available' : 'full'
}

// 功能模块 · 校内体检排班。移动端找医生和体检日历共用开放范围与排序规则。
export function openCampusSchedules({schedules,hospitals,examTypes,users},today) {
  const departments=new Set(hospitals.filter(h=>h.enabled&&h.kind!=='external').map(h=>h.id))
  const types=new Set(examTypes.filter(t=>t.enabled).map(t=>t.id))
  const members=new Map(users.filter(u=>u.enabled).map(u=>[u.id,u.hospitalId]))
  return schedules.filter(s=>s.status==='开放'&&s.date>=today&&departments.has(s.hospitalId)&&types.has(s.typeId)
    &&(!s.doctorId||members.get(s.doctorId)===s.hospitalId))
    .sort((a,b)=>a.date.localeCompare(b.date)||a.start.localeCompare(b.start))
}
