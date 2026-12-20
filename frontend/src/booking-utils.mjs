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
  if (appointments.some(a => a.scheduleId === schedule.id && a.status === '已完成' && !a.isSimulated)) return 'completed'
  if (schedule.date < today || (schedule.date === today && time && schedule.end.slice(0,5) <= time.slice(0,5))) return 'ended'
  return remaining(schedule) ? 'available' : 'full'
}

export function schedulePeriod(start) {
  return start<'12:00'?'morning':start<'18:00'?'afternoon':'evening'
}
