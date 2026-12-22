<script setup>
// 【前端】【体检登记】展示预约对应的报到地点、检查前准备及服务流程。
import {computed} from 'vue'
import UiIcon from './UiIcon.vue'
import StatusTag from './StatusTag.vue'
import AppointmentProgress from './AppointmentProgress.vue'
import DoctorVisitStatus from './DoctorVisitStatus.vue'
import {state,scheduleFor,navigate,role,DEMO_DAY} from '../store'
import {checkupGuide} from '../checkup-guide.mjs'
import {appointmentWindow} from '../appointment-utils.mjs'
const props=defineProps({appointment:Object,schedule:Object,preview:Boolean})
const slot=computed(()=>props.schedule||scheduleFor(props.appointment?.scheduleId))
const guide=computed(()=>checkupGuide(state,slot.value,props.appointment))
const timing=computed(()=>appointmentWindow(props.appointment,guide.value,slot.value,state.serverDate||DEMO_DAY,state.serverTime||''))
const heading=computed(()=>{
 const a=props.appointment
 if(!a)return ''
 if(a.status==='已完成')return '体检已完成，检查结果已归档'
 if(a.status==='未到检')return '本次预约未到检，名额已释放'
 if(a.status==='已改期')return '本次预约已改期'
 if(a.status==='已过期')return '预约已过期，名额已释放'
 if(a.status==='已拒绝')return '本次预约已拒绝'
 if(a.status==='已取消')return '本次预约已取消，无需按此安排到场'
 if(a.arrivedAt)return '已核验到场，等待检查结果'
 if(timing.value.ended)return '本次预约时段已结束'
 if(a.checkedInAt)return '学生已报到，等待医生核验'
 if(a.status==='待确认')return role.value==='student'?'预约已提交，请等待确认':'预约待确认'
 return role.value==='student'?'预约已确认，请按约定时间到场':'预约已确认，待现场核验'
})
const steps=computed(()=>(guide.value.serviceFlow||'提交预约并等待确认\n按预约地点报到\n按照现场指引完成检查\n在健康档案查看结果').replaceAll('等待管理员确认','等待负责医生或管理员确认').split(/\r?\n/).map(s=>s.trim()).filter(Boolean))
const record=computed(()=>state.records.find(r=>r.sourceId===props.appointment?.id&&r.type==='体检结果'))
function viewResult(){navigate('records',{student:props.appointment.studentId,source:props.appointment.id})}
</script>
<template>
 <section class="panel checkup-guide" aria-label="体检服务指引">
  <div class="panel-head"><div><span class="guide-eyebrow">到场准备</span><h2>{{preview?'本次体检服务安排':role==='student'?'我的体检指引':'体检服务指引'}}</h2><p>{{appointment?'预约编号 '+appointment.appointmentNumber:'预约前先了解安排'}}<span v-if="appointment"> · {{appointment.guide?'预约时保存的服务说明':'按现行服务说明展示'}}</span></p></div><span v-if="appointment?.isSimulated" class="simulation-pill">预置记录</span><StatusTag v-if="appointment" :value="appointment.status"/><span v-else class="soft-icon"><UiIcon name="hospital"/></span></div>
  <div v-if="appointment" class="guide-status" :class="{cancelled:['已取消','已拒绝','已过期','未到检','已改期'].includes(appointment.status)}" role="status"><UiIcon :name="appointment.status==='已完成'?'check':'info'" :size="18"/><div><strong>{{heading}}</strong>
    <p v-if="appointment.reason">{{appointment.reason}}</p>
    <p v-else-if="appointment.status==='已确认'&&appointment.arrivedAt">到场核验时间 {{appointment.arrivedAt}}</p>
    <p v-else-if="role==='student'&&appointment.status==='待确认'">请在预约确认后前往。时段结束仍未确认的预约会自动过期。</p>
    <p v-else-if="role==='student'&&appointment.status==='已确认'">携带身份凭证，到报到地点核验预约信息。</p>
  </div></div>
  <AppointmentProgress v-if="appointment" :appointment="appointment"/>
  <section class="team-plan" v-if="guide.team">
    <h3>{{guide.team.name}} · {{guide.team.members.length}} 位医生</h3>
    <p v-for="m in guide.team.members" :key="m.doctorId">
      <strong>{{m.doctorName}}{{m.doctorId===guide.doctorId?'（组长）':''}}</strong>
      <span>{{m.labels.join('、')}}</span>
      <b v-if="appointment?.arrivedAt" :class="{done:appointment.status==='已完成'||appointment.submittedDoctors?.includes(m.doctorId)}">
        {{appointment.status==='已完成'||appointment.submittedDoctors?.includes(m.doctorId)?'已提交':'待提交'}}
      </b>
    </p>
    <small v-if="appointment?.status==='已完成'">全组检查已完成，报告已归档。</small>
    <small v-else-if="!appointment||['待确认','已确认'].includes(appointment.status)">一次预约包含以上全部项目。分项提交后由组长统一审核，报告归档后可在健康档案查看。</small>
  </section>
  <div v-if="role==='student'&&guide.doctorId" class="guide-doctor-visit"><DoctorVisitStatus :doctor-id="guide.doctorId"/><small>在岗信息实时更新，体检时间仍以本次预约为准。</small></div>
  <div class="guide-layout"><div class="guide-main"><h3>去哪检查</h3><strong class="guide-hospital">{{guide.hospitalName||'医院安排待补充'}}</strong><p class="guide-type">{{guide.typeName}} <span v-if="guide.duration">· 预计 {{guide.duration}} 分钟</span></p><dl class="guide-facts"><div><dt><UiIcon name="calendar" :size="16"/>预约时间</dt><dd>{{guide.date}}<strong>{{guide.start}}–{{guide.end}}</strong></dd></div><div><dt><UiIcon name="hospital" :size="16"/>报到地点</dt><dd>{{guide.checkinLocation||guide.address||'请联系科室确认报到地点'}}<small v-if="guide.checkinLocation&&guide.address">服务地址：{{guide.address}}</small></dd></div><div><dt><UiIcon name="user" :size="16"/>{{guide.team?'组长':'负责医生'}}</dt><dd>{{guide.doctorName||'本院体检医生协作接待'}}<small>{{guide.doctorDepartment||'具体检查顺序以现场工作人员指引为准'}}</small></dd></div><div><dt><UiIcon name="info" :size="16"/>联系信息</dt><dd>{{guide.phone||'未登记联系电话'}}<small v-if="guide.hours">服务时间：{{guide.hours}}</small></dd></div></dl><div class="guide-preparation"><h3>检查前准备</h3><p>{{guide.preparation||'请提前向服务科室确认检查准备要求。'}}</p><p v-if="guide.notes" class="guide-extra">{{guide.notes}}</p></div><details v-if="guide.description" class="guide-description"><summary>本次检查包含哪些内容</summary><p>{{guide.description}}</p></details></div>
   <aside class="guide-process"><h3>这次体检怎么进行</h3><ol><li v-for="(step,i) in steps" :key="i" :class="{reached:appointment?.status==='已完成'}"><span>{{String(i+1).padStart(2,'0')}}</span><p>{{step}}</p></li></ol><p class="front-note">{{preview?'提交后先等待预约确认。':appointment?.status==='已完成'&&role==='student'?'查看报告后，如有疑问可带报告发起问诊。':'到场后的具体检查顺序由现场工作人员安排。'}}</p><button v-if="appointment?.status==='已完成'&&record&&role!=='admin'" class="btn btn-primary" @click="viewResult">查看本次体检结果<UiIcon name="arrow" :size="16"/></button><p v-else-if="appointment?.status==='已完成'&&!record" class="front-note">本次历史结果暂未关联档案，请联系管理员核对。</p></aside>
  </div>
 </section>
</template>

<style scoped>
.team-plan{padding:16px;border:1px solid #d8e6f8;background:#f7faff;border-radius:12px;margin:14px 0;overflow-wrap:anywhere}
.team-plan h3{margin:0 0 8px;font-size:16px}
.team-plan p{display:flex;gap:8px 16px;flex-wrap:wrap;align-items:baseline;padding:8px 0;margin:0;border-top:1px solid #e1eaf6;font-size:14px}
.team-plan p span{flex:1;min-width:95px}
.team-plan b{font-size:12px;color:#6d7c91}
.team-plan b.done{color:#087360}
.team-plan small{color:#4e6587;line-height:1.6}
</style>
