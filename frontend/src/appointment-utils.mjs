import {addDays} from './booking-utils.mjs'

// 测量日期不得早于预约日期或晚于今天，与体检结果保存接口的日期范围一致。
export function examPhase(appointment, schedule, today) {
  if (appointment.status === '已完成') return 'archived'
  if (appointment.status !== '已确认' || appointment.isSimulated || !schedule?.date) return ''
  return schedule.date > today ? 'upcoming' : 'ready'
}

// Display the saved appointment arrangement; cancellation follows the live schedule,
// matching the server rule even if an administrator later changes that schedule.
export function appointmentWindow(appointment={}, guide={}, schedule={}, today='', time='') {
  const active=['待确认','已确认'].includes(appointment.status)
  const ended=!!guide.date&&!!today&&(guide.date<today||(guide.date===today&&!!time&&!!guide.end&&guide.end.slice(0,5)<=time.slice(0,5)))
  const examDate=schedule?.date||guide.date
  const cancelDeadline=examDate?`${addDays(examDate,-1)} 18:00:00`:''
  const clock=time.length===5?time+':00':time
  const pastDeadline=!!cancelDeadline&&!!today&&!!clock&&`${today} ${clock}`>cancelDeadline
  const canCancel=active&&(appointment.status==='待确认'||(!!cancelDeadline&&!pastDeadline))
  return {active,ended,upcoming:active&&!ended&&!!guide.date,canCancel,cancelDeadline,
    cancellationClosed:appointment.status==='已确认'&&pastDeadline}
}

export function appointmentProgress(appointment) {
  const {status,createdAt,confirmedAt,cancelledAt,completedAt}=appointment
  const steps=[{label:'已提交',at:createdAt}]
  if(status==='待确认') steps.push({label:'待确认',pending:true})
  if(confirmedAt||status==='已确认'||status==='已完成') steps.push({label:'已确认',at:confirmedAt})
  if(status==='已取消') steps.push({label:'已取消',at:cancelledAt})
  if(status==='已完成') steps.push({label:'已完成',at:completedAt})
  return steps
}
