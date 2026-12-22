// 【前端】【体检预约】组织医生端预约列表和待处理操作，供预约管理页面使用。
import {examTask} from './appointment-utils.mjs'
import {computed} from 'vue'
import {state,currentUser,scheduleFor,DEMO_DAY} from './store'
import {checkupGuide} from './checkup-guide.mjs'
import {scheduleEnded} from './booking-utils.mjs'

// 医生工作台的数字、预约预览和完整列表共用同一套预约范围与状态判断。
export function useDoctorAppointments(){
  const today=computed(()=>state.serverDate||DEMO_DAY)
  const entries=computed(()=>{
   const users=new Map(state.users.map(u=>[u.id,u]))
   return state.appointments.flatMap(a=>{
    const s=scheduleFor(a.scheduleId)
    const task=examTask(a,s,currentUser.value.id)
    if(a.isSimulated||!s||(!task&&(s.hospitalId!==currentUser.value.hospitalId||
      (s.doctorId&&s.doctorId!==currentUser.value.id)||(!s.doctorId&&a.status==='待确认')||
      (a.arrivedBy&&a.arrivedBy!==currentUser.value.id))))return []
    const guide=checkupGuide(state,s,a)
    const student=users.get(a.studentId)||{}
    const pending=a.status==='待确认',confirmed=a.status==='已确认'
    const stage=pending?'pending':confirmed?(a.arrivedAt?(task?.waiting?'submitted':'ready'):'awaiting'):'history'
    const label=confirmed?(a.arrivedAt?(task?.label||'待录入'):a.checkedInAt?'已报到':'待体检'):a.status
    const ended=scheduleEnded(s,today.value,state.serverTime)
    return [{a,s,guide,student,stage,label,task,ended,order:s.date+s.start,
     canArrive:stage==='awaiting'&&s.date===today.value&&!ended}]
   }).sort((x,y)=> Number(x.stage==='history')-Number(y.stage==='history')||
     (x.stage==='history'?y.order.localeCompare(x.order):x.order.localeCompare(y.order))||
     x.a.appointmentNumber.localeCompare(y.a.appointmentNumber))
  })
  const matches=(row,key)=>key==='all'||row.stage===key||row.a.status===key||(key==='today'&&row.s.date===today.value&&row.a.status==='已确认')
  const count=key=>entries.value.filter(row=>matches(row,key)).length
  return {entries,matches,count}
}
