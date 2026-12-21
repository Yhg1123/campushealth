import {addDays} from './booking-utils.mjs'

// 测量日期不得早于预约日期或晚于今天，与体检结果保存接口的日期范围一致。
export function examPhase(appointment, schedule, today) {
  if (appointment.status === '已完成') return 'archived'
  if (appointment.status !== '已确认' || appointment.isSimulated || !schedule?.date) return ''
  return appointment.arrivedAt ? 'ready' : schedule.date > today ? 'upcoming' : 'arrival'
}

// Display the saved appointment arrangement; cancellation follows the live schedule,
// matching the server rule even if an administrator later changes that schedule.
export function appointmentWindow(appointment={}, guide={}, schedule={}, today='', time='') {
  const active=['待确认','已确认'].includes(appointment.status)
  const examDate=schedule?.date||guide.date
  const end=schedule?.end||guide.end
  const ended=!!examDate&&!!today&&(examDate<today||(examDate===today&&!!time&&!!end&&end.slice(0,5)<=time.slice(0,5)))
  const cancelDeadline=examDate?`${addDays(examDate,-1)} 18:00:00`:''
  const clock=time.length===5?time+':00':time
  const pastDeadline=!!cancelDeadline&&!!today&&!!clock&&`${today} ${clock}`>cancelDeadline
  const canCancel=active&&!appointment.arrivedAt&&!ended&&(appointment.status==='待确认'||(!!cancelDeadline&&!pastDeadline))
  return {active,ended,upcoming:active&&!appointment.arrivedAt&&!ended&&!!guide.date,canCancel,cancelDeadline,
    cancellationClosed:!appointment.arrivedAt&&!ended&&appointment.status==='已确认'&&pastDeadline}
}
