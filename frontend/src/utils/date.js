import dayjs from 'dayjs'

export const DATE_FMT = 'YYYY-MM-DD'
export const DATETIME_FMT = 'YYYY-MM-DD HH:mm:ss'

/** 格式化日期，空值统一返回空串，避免页面出现 Invalid Date */
export function formatDate(value, fmt = DATE_FMT) {
  if (!value) return ''
  const d = dayjs(value)
  return d.isValid() ? d.format(fmt) : ''
}

export function formatDateTime(value) {
  return formatDate(value, DATETIME_FMT)
}

export function today() {
  return dayjs().format(DATE_FMT)
}

export function daysFromNow(n) {
  return dayjs().add(n, 'day').format(DATE_FMT)
}

/** 选择未来日期（预约、体检安排）时的快捷项 */
export function futureShortcuts() {
  return [
    { text: '今天', value: () => dayjs().toDate() },
    { text: '明天', value: () => dayjs().add(1, 'day').toDate() },
    { text: '三天后', value: () => dayjs().add(3, 'day').toDate() },
    { text: '一周后', value: () => dayjs().add(7, 'day').toDate() }
  ]
}

/** 选择历史区间（统计、记录查询）时的快捷项 */
export function pastShortcuts() {
  return [
    { text: '最近 7 天', value: () => [dayjs().subtract(6, 'day').toDate(), dayjs().toDate()] },
    { text: '最近 30 天', value: () => [dayjs().subtract(29, 'day').toDate(), dayjs().toDate()] },
    { text: '本月', value: () => [dayjs().startOf('month').toDate(), dayjs().toDate()] },
    { text: '上月', value: () => [dayjs().subtract(1, 'month').startOf('month').toDate(), dayjs().subtract(1, 'month').endOf('month').toDate()] }
  ]
}

/** 禁止选择今天之前的日期（预约类表单使用） */
export function disabledPastDate(date) {
  return dayjs(date).isBefore(dayjs().startOf('day'))
}

/** 日期区间转查询参数，后端未传值时不下发空字段 */
export function rangeToParams(range, startKey = 'startDate', endKey = 'endDate') {
  if (!Array.isArray(range) || range.length !== 2) return {}
  return {
    [startKey]: formatDate(range[0]),
    [endKey]: formatDate(range[1])
  }
}

/** 相对时间：3 分钟前 / 2 小时前，超过 7 天显示日期 */
export function fromNow(value) {
  if (!value) return ''
  const d = dayjs(value)
  if (!d.isValid()) return ''
  const diff = dayjs().diff(d, 'minute')
  if (diff < 1) return '刚刚'
  if (diff < 60) return `${diff} 分钟前`
  if (diff < 60 * 24) return `${Math.floor(diff / 60)} 小时前`
  if (diff < 60 * 24 * 7) return `${Math.floor(diff / (60 * 24))} 天前`
  return d.format(DATE_FMT)
}
