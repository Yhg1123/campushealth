// 【前端】【体检排班】共用的时段筛选、余号判断和排序规则，供日历与手机找医生使用。
function dateValue(value) {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(value)) throw new Error('日期格式不正确')
  const date = new Date(value + 'T12:00:00Z')
  if (!Number.isFinite(date.getTime()) || date.toISOString().slice(0, 10) !== value) throw new Error('日期不存在')
  return date
}
export function validBookingDate(value, today) {
  if (!value || value < today || value > '9999-12-25') return false
  try { dateValue(value); return true } catch { return false }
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
// 与服务端一致，两个时段首尾相接时不算冲突。预置记录不占用学生本人的时间。
export function overlappingAppointment(schedule, appointments) {
  return appointments.find(a => {
    if (a.isSimulated || !['待确认','已确认','已完成'].includes(a.status)) return false
    const other = a.slot || a.guide
    return other?.date === schedule.date && other.start?.slice(0,5) < schedule.end.slice(0,5)
      && schedule.start.slice(0,5) < other.end?.slice(0,5)
  })
}
export function slotState(schedule, appointments, today, time = '') {
  if (schedule.status !== '开放') return 'closed'
  if (appointments.some(a => !a.isSimulated && a.scheduleId === schedule.id && a.status === '已完成')) return 'completed'
  if (appointments.some(a => !a.isSimulated && a.scheduleId === schedule.id && ['待确认','已确认'].includes(a.status))) return 'booked'
  if (scheduleEnded(schedule,today,time)) return 'ended'
  if (!remaining(schedule)) return 'full'
  return overlappingAppointment(schedule, appointments) ? 'conflict' : 'available'
}

// 【前端】功能模块 · 校内体检排班。移动端找医生和体检日历共用开放范围与排序规则。
export function scheduleEnded(slot,today,time='') {
  return slot.date<today || (slot.date===today && !!time && slot.end.slice(0,5)<=time.slice(0,5))
}
export const schedulePeriod=start=>start<'12:00'?'morning':start<'18:00'?'afternoon':'evening'

export function openCampusSchedules({schedules,hospitals,examTypes,users,serverTime},today) {
  const departments=new Set(hospitals.filter(h=>h.enabled&&h.kind!=='external').map(h=>h.id))
  const types=new Set(examTypes.filter(t=>t.enabled).map(t=>t.id))
  const members=new Map(users.filter(u=>u.enabled).map(u=>[u.id,u.hospitalId]))
  return schedules.filter(s=>s.status==='开放'&&!scheduleEnded(s,today,serverTime)&&departments.has(s.hospitalId)&&types.has(s.typeId)
    &&(!s.doctorId||members.get(s.doctorId)===s.hospitalId))
    .sort((a,b)=>a.date.localeCompare(b.date)||a.start.localeCompare(b.start))
}
