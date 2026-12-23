// 【前端】【移动端】定义学生和医生底部导航，根据医生和排班生成预约跳转参数。
import {slotState} from '../booking-utils.mjs'

// 【前端】功能模块 · 移动端服务导航。只描述页面和参数，由各端负责路由。
export const tabs = {
  student: [
    // 【前端】【首页】学生底栏首页对应健康首页，体检页也可进入找医生。
    ['overview','首页','home'], ['appointments','体检','calendar',['doctors']],
    // 【前端】【问诊】学生打开健康问诊，医生打开问诊处理。
    // 【前端】【档案】学生底栏归集健康档案、健康问卷、健康评估和病情预测。
    ['consultations','问诊','chat'], ['records','档案','folder',['surveys','assessments','predictions']],
    // 【前端】【我的】手机端账号页，学生可进入个人资料，医生可进入签到与签退。
    ['account','我的','user',['profile']]
  ],
  doctor: [
    // 【前端】【工作台】手机端医生概览，问诊入口进入问诊处理。
    ['overview','工作台','home'], ['consultations','问诊','chat'],
    // 【前端】【审核】医生在问卷审核和风险复核之间切换，体检页另含结果录入和档案。
    // 【前端】【体检】医生底栏归集体检预约、体检结果录入和授权健康档案。
    ['review','审核','clipboard',['predictions']], ['appointments','体检','calendar',['results','records']],
    ['account','我的','user',['attendance']]
  ]
}

export function bookingQuery(doctor, slot) {
  return {doctor:doctor.id,hospital:doctor.hospitalId,...(slot?{schedule:slot.id}:{})}
}

// 线下签到和预约余号相互独立。按完整开放排班找最近时段，不依赖医生名片中的前三条摘要。
export function doctorChoices({doctors,schedules,appointments,today,time,hospital,search='',onlyDuty,onlyBookable}) {
  const byDoctor = new Map()
  for (const slot of schedules) {
    if (!slot.doctorId || slotState(slot,appointments,today,time)!=='available') continue
    if (!byDoctor.has(slot.doctorId)) byDoctor.set(slot.doctorId,[])
    byDoctor.get(slot.doctorId).push(slot)
  }
  const query=search.trim().toLowerCase()
  return doctors.filter(d=>(!hospital||d.hospitalId===hospital)&&(!onlyDuty||d.onDuty))
    .map(doctor=>{
      const slots=(byDoctor.get(doctor.id)||[]).filter(s=>s.hospitalId===doctor.hospitalId)
      return {doctor,slots}
    })
    .filter(({doctor:d,slots})=>(!onlyBookable||slots.length)&&
      [d.name,d.hospitalName,d.externalHospitalName,d.onDuty?d.visit?.location:'',...slots.map(s=>s.checkinLocation)].join(' ').toLowerCase().includes(query))
    .sort((a,b)=>Number(b.doctor.onDuty)-Number(a.doctor.onDuty) ||
      Number(!!b.slots.length)-Number(!!a.slots.length) ||
      (a.slots[0]?.date||'').localeCompare(b.slots[0]?.date||'') ||
      (a.slots[0]?.start||'').localeCompare(b.slots[0]?.start||'') ||
      a.doctor.name.localeCompare(b.doctor.name,'zh-CN'))
}
