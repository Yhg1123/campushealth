// 【前端】【体检预约】判断取消与改期时间窗、体检阶段及当前医生负责的任务。
import {addDays, slotState} from './booking-utils.mjs'

// 测量日期不得早于预约日期或晚于今天，与体检结果保存接口的日期范围一致。
export function examPhase(appointment, schedule, today) {
  if (appointment.status === '已完成') return 'archived'
  if (appointment.status !== '已确认' || appointment.isSimulated || !schedule?.date) return ''
  return appointment.arrivedAt ? 'ready' : schedule.date > today ? 'upcoming' : 'arrival'
}

// 组员只能在组长核验到场后接收任务，提交后从本人的待办中移出。
export function examMember(schedule,doctorId){
  return schedule?.team?.members.find(m=>m.doctorId===doctorId)
}

export function examTask(a,s,doctorId){
  const member=examMember(s,doctorId)
  if(!member)return null
  const submitted=a.submittedDoctors||[]
  const done=submitted.includes(doctorId)
  const review=done&&s.doctorId===doctorId&&s.team.members.every(m=>submitted.includes(m.doctorId))
  return {
    waiting:done&&!review,
    label:a.needsCorrection?'待修正':review?'待汇总':done?'已提交':'待录入',
    action:a.needsCorrection?'修正本人项目':review?'审核并归档':done?'查看进度':a.hasExamDraft?'继续分项录入':'录入本人项目',
    description:s.team.name+' · '+member.labels.join('、')
  }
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
  const canReschedule=canCancel&&!appointment.isSimulated&&!appointment.checkedInAt
  return {active,ended,upcoming:active&&!appointment.arrivedAt&&!ended&&!!guide.date,canCancel,canReschedule,cancelDeadline,
    cancellationClosed:!appointment.arrivedAt&&!ended&&appointment.status==='已确认'&&pastDeadline}
}

export function rescheduleChoices(original, slots, appointments, today, time) {
  if (!original) return []
  const others=appointments.filter(a=>a.id!==original.id)
  const current=original.slot
  if (!current) return []
  return slots.filter(s=>s.hospitalId===current.hospitalId && s.typeId===current.typeId &&
    (s.date!==current.date || s.start!==current.start) &&
    (s.date>today || (s.date===today && s.start>time.slice(0,5))) &&
    slotState(s,others,today,time)==='available')
}

// 旧记录可能缺少部分时间。现场核验可跳过手机报到，不能据此补造报到时间。
export function appointmentSteps(a) {
  const done=a.status==='已完成'
  const stopped=['已取消','已拒绝','已过期','未到检','已改期'].includes(a.status)
  const confirmed=a.confirmedAt || a.checkedInAt || a.arrivedAt || ['已确认','未到检','已完成'].includes(a.status)
  const steps=[]
  function add(label,at,passed,optional=false) {
    if (passed) steps.push({label,at,state:'done'})
    else if (!stopped) steps.push({label,state:optional?'optional':steps.some(s=>s.state==='next')?'waiting':'next'})
  }
  add(a.previousAppointmentId?'改期提交':'提交预约',a.createdAt,true)
  add('确认预约',a.confirmedAt,confirmed)
  if (a.checkedInAt || (!a.arrivedAt && !done)) add('学生报到',a.checkedInAt,a.checkedInAt,true)
  add('到场核验',a.arrivedAt,a.arrivedAt||done)
  add('报告归档',a.archivedAt,done)
  if (stopped) steps.push({label:a.status,at:a.closedAt,state:'closed'})
  return steps
}
